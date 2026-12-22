FROM python:3.14.11-slim-trixie@sha256:f184ac0582d6fbb935f7398493e0e2dc0a378afb0ee0ce9fe9cf42529e419f76 AS build
RUN pip install --no-cache-dir --disable-pip-version-check "uv==0.13.13"
WORKDIR /app
ENV UV_COMPILE_BYTECODE=1 UV_LINK_MODE=copy
COPY services/knowledge/pyproject.toml services/knowledge/uv.lock services/knowledge/README.md ./
RUN uv sync --frozen --no-dev --no-install-project
COPY services/knowledge/src ./src
RUN uv sync --frozen --no-dev

FROM python:3.14.11-slim-trixie@sha256:f184ac0582d6fbb935f7398493e0e2dc0a378afb0ee0ce9fe9cf42529e419f76
# Nothing is installed at run time, so the installer and its own weak points can go.
RUN pip uninstall --yes --root-user-action=ignore setuptools pip
RUN useradd --uid 10001 --no-create-home provena
WORKDIR /app
COPY --from=build /app /app
COPY services/knowledge/migrations ./migrations
USER 10001
ENV PATH=/app/.venv/bin:$PATH
CMD ["uvicorn", "--factory", "knowledge.app:create_app", "--host", "0.0.0.0", "--port", "8084", "--no-access-log"]
