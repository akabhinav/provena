FROM python:3.15-slim-trixie AS build
RUN pip install --no-cache-dir --disable-pip-version-check "uv>=0.11,<0.12"
WORKDIR /app
ENV UV_COMPILE_BYTECODE=1 UV_LINK_MODE=copy
COPY services/knowledge/pyproject.toml services/knowledge/uv.lock services/knowledge/README.md ./
RUN uv sync --frozen --no-dev --no-install-project
COPY services/knowledge/src ./src
RUN uv sync --frozen --no-dev

FROM python:3.15-slim-trixie
RUN useradd --uid 10001 --no-create-home provena
WORKDIR /app
COPY --from=build /app /app
COPY services/knowledge/migrations ./migrations
USER 10001
ENV PATH=/app/.venv/bin:$PATH
CMD ["uvicorn", "--factory", "knowledge.app:create_app", "--host", "0.0.0.0", "--port", "8084", "--no-access-log"]
