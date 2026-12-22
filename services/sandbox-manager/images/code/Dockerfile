FROM python:3.15.2-slim-trixie@sha256:08a4c22c92b79ec821a7ad49768480039ee5b7accac3955228e75366e30abc8e
# The program comes in through standard input. Nothing is installed at run time, because there is no network.
RUN pip install --no-cache-dir --disable-pip-version-check numpy==2.5.5 pandas==3.1.2 \
    && pip uninstall --yes --root-user-action=ignore setuptools pip
USER 65534:65534
WORKDIR /tmp
ENTRYPOINT ["python", "-I", "-"]
