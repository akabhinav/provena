FROM python:3.14.11-slim-trixie@sha256:f184ac0582d6fbb935f7398493e0e2dc0a378afb0ee0ce9fe9cf42529e419f76
# The program comes in through standard input. Nothing is installed at run time, because there is no network.
RUN pip install --no-cache-dir --disable-pip-version-check numpy==2.5.5 pandas==3.1.2 \
    && pip uninstall --yes --root-user-action=ignore setuptools pip
USER 65534:65534
WORKDIR /tmp
ENTRYPOINT ["python", "-I", "-"]
