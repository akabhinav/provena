# Only for local use and for tests: a model, a finance app and a business app that need no account and cost nothing.
FROM python:3.14.11-slim-trixie@sha256:f184ac0582d6fbb935f7398493e0e2dc0a378afb0ee0ce9fe9cf42529e419f76
RUN pip install --no-cache-dir --disable-pip-version-check "uv==0.13.13"
WORKDIR /app
COPY tests/simulators ./
RUN uv sync --frozen --no-dev
USER nobody
ENV PATH=/app/.venv/bin:$PATH
CMD ["uvicorn", "simulators.model:app", "--host", "0.0.0.0", "--port", "9100", "--no-access-log"]
