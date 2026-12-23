# An agent of your own is any image that reads JSON from standard input and prints its answer.
FROM python:3.14.11-slim-trixie@sha256:f184ac0582d6fbb935f7398493e0e2dc0a378afb0ee0ce9fe9cf42529e419f76
RUN pip uninstall --yes --root-user-action=ignore setuptools pip
COPY agent.py /app/agent.py
USER 65534:65534
WORKDIR /tmp
ENTRYPOINT ["python", "-I", "/app/agent.py"]
