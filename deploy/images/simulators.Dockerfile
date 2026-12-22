# Only for local use and for tests: a model, a finance app and a business app that need no account and cost nothing.
FROM python:3.15-slim-trixie
RUN pip install --no-cache-dir --disable-pip-version-check "uv>=0.11,<0.12"
WORKDIR /app
COPY tests/simulators ./
RUN uv sync --frozen --no-dev
USER nobody
ENV PATH=/app/.venv/bin:$PATH
CMD ["uvicorn", "simulators.model:app", "--host", "0.0.0.0", "--port", "9100", "--no-access-log"]
