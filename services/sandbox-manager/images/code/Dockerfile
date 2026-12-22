FROM python:3.13-slim
# The program comes in through standard input. Nothing is installed at run time, because there is no network.
RUN pip install --no-cache-dir --disable-pip-version-check numpy==2.3.4 pandas==2.3.3
USER 65534:65534
WORKDIR /tmp
ENTRYPOINT ["python", "-I", "-"]
