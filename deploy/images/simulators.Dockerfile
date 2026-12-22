# Only for local use and for tests: a model, a finance app and a business app that need no account and cost nothing.
FROM python:3.15.2-slim-trixie@sha256:08a4c22c92b79ec821a7ad49768480039ee5b7accac3955228e75366e30abc8e
RUN pip install --no-cache-dir --disable-pip-version-check "uv==0.13.13"
WORKDIR /app
COPY tests/simulators ./
RUN uv sync --frozen --no-dev
USER nobody
ENV PATH=/app/.venv/bin:$PATH
CMD ["uvicorn", "simulators.model:app", "--host", "0.0.0.0", "--port", "9100", "--no-access-log"]
