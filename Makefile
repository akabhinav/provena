# Everything that you do every day. "make help" lists it.
SERVICES := model-gateway tool-gateway agent-runtime studio-api sandbox-manager
INFRA := docker compose -f deploy/local/infra.compose.yaml
WHOLE := $(INFRA) -f deploy/local/platform.compose.yaml --env-file deploy/local/data/secrets.env
TAG ?= latest
REGISTRY ?= provena
TRIVY_IMAGE := aquasec/trivy:0.76.2@sha256:8f6bb947dbc528902e11f2f5be52f7b519f6a39d5d148f41166f2040499768fb
TRIVY := docker run --rm -v /var/run/docker.sock:/var/run/docker.sock -v "$(CURDIR):/code:ro" -v provena-trivy:/root/.cache \
  $(TRIVY_IMAGE) --quiet
GITLEAKS := ghcr.io/gitleaks/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f

.PHONY: help first-run infra build start stop demo-data test test-java test-knowledge test-web test-whole load test-browser \
        scan scan-secrets scan-libraries scan-images lint format contracts images sandbox-images secrets check-models up down check-deploy

help: ## Show this list
	@grep -hE '^[a-z-]+:.*##' $(MAKEFILE_LIST) | awk -F ':.*## ' '{printf "  %-16s %s\n", $$1, $$2}'

first-run: infra build sandbox-images start demo-data ## From a fresh clone to a working studio on http://localhost:3000

infra: ## Start the database, cache, sign-in, workflow engine and test mailbox
	$(INFRA) up -d --wait

build: ## Build all services, without tests
	mvn -B -ntp -q install -DskipTests
	uv sync --project services/knowledge -q
	uv sync --project tests/simulators -q
	cd apps/studio-web && pnpm install --frozen-lockfile && pnpm build

start: ## Start all services on this machine
	python3 tools/local.py start

stop: ## Stop all services on this machine
	python3 tools/local.py stop

demo-data: ## Connect the practice apps and publish the example agents of all ten domains
	uv run --project tests/e2e python tests/e2e/setup_company.py

test: test-java test-knowledge test-web ## All tests of single services

test-java:
	mvn -B -ntp verify

test-knowledge:
	cd services/knowledge && uv run pytest -q

test-web:
	cd apps/studio-web && pnpm test && pnpm typecheck

test-whole: ## Test the running platform from the outside
	uv run --project tests/e2e pytest -q tests/e2e

load: ## Start 200 runs at once and show how long the answers take
	uv run --project tests/e2e python tests/e2e/load.py 200

test-browser: ## Click through the running studio in a real browser
	cd apps/studio-web && pnpm test:browser

lint: ## Check style and layout of all code
	mvn -B -ntp -q spotless:check checkstyle:check
	cd services/knowledge && uv run ruff check . && uv run ruff format --check .
	cd apps/studio-web && pnpm lint

format: ## Fix the layout of all code
	mvn -B -ntp -q spotless:apply
	cd services/knowledge && uv run ruff check --fix . && uv run ruff format .
	cd apps/studio-web && pnpm format

contracts: ## Save the API descriptions of the running services in contracts/
	python3 tools/save_contracts.py

images: ## Build a container image for every service. Run "make build" first
	for name in $(SERVICES); do \
	  target=service; [ $$name = sandbox-manager ] && target=sandbox-manager; \
	  docker build -q -f deploy/images/java.Dockerfile --build-arg SERVICE=$$name --target $$target \
	    -t $(REGISTRY)/$$name:$(TAG) . || exit 1; \
	done
	for name in knowledge studio-web simulators; do \
	  docker build -q -f deploy/images/$$name.Dockerfile -t $(REGISTRY)/$$name:$(TAG) . || exit 1; \
	done

sandbox-images: ## Build the images in which code of agents runs
	docker build -q -t $(REGISTRY)/sandbox-code:$(TAG) services/sandbox-manager/images/code
	docker build -q -t $(REGISTRY)/sandbox-browser:$(TAG) services/sandbox-manager/images/browser
	docker build -q -t registry.provena.local/reorder-planner services/sandbox-manager/images/custom-example

check-models: ## Ask each real model that has a key a few small questions
	python3 tools/local.py check-models

secrets: ## Make the secrets for this machine
	python3 tools/local.py secrets

up: secrets ## Start the whole platform in containers. Run "make images" first
	$(WHOLE) up -d --wait

down: ## Stop the containers. Data stays
	$(WHOLE) down

scan: scan-secrets scan-libraries scan-images ## Look for leaked secrets and known holes. Run "make build images" first

scan-secrets: ## Look for secrets in every commit
	docker run --rm -v "$(CURDIR):/code:ro" $(GITLEAKS) git --no-banner --redact --verbose /code

# The finished jars name every Java library that we ship. Reading the pom files too would ask Maven Central for hundreds of
# files, and it then blocks the build machine.
scan-libraries: ## Look for known holes in all libraries. Run "make build" first
	$(TRIVY) fs --exit-code 1 --scanners vuln --skip-dirs '**/node_modules,**/.venv,**/target' \
	  --skip-files '**/pom.xml' /code
	$(TRIVY) rootfs --exit-code 1 --scanners vuln /code/services

# A hole without a fix is not counted, because nobody could do anything about it yet.
scan-images: ## Look for known holes in the finished containers
	for name in $(SERVICES) knowledge studio-web sandbox-code sandbox-browser; do \
	  $(TRIVY) image --exit-code 1 --scanners vuln --ignore-unfixed --severity HIGH,CRITICAL \
	    $(REGISTRY)/$$name:$(TAG) || exit 1; \
	done

# The schemas come from GitHub, which refuses a download now and then. A real mistake fails all three times.
check-deploy: ## Check the Kubernetes and cloud files without a cluster
	helm lint --strict deploy/helm/provena -f deploy/helm/provena/ci-values.yaml
	@mkdir -p /tmp/kube-schemas
	for try in 1 2 3; do \
	  helm template provena deploy/helm/provena -f deploy/helm/provena/ci-values.yaml \
	    | kubeconform -strict -summary -ignore-missing-schemas -cache /tmp/kube-schemas && exit 0; \
	  sleep $$((try * 10)); \
	done; exit 1
	tofu fmt -check -recursive deploy/tofu
	tofu -chdir=deploy/tofu init -backend=false && tofu -chdir=deploy/tofu validate
