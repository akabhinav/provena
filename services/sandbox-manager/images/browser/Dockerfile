FROM mcr.microsoft.com/playwright/python:v1.56.0-noble
RUN pip install --no-cache-dir --disable-pip-version-check playwright==1.56.0
COPY run_steps.py /app/run_steps.py
USER pwuser
WORKDIR /tmp
ENTRYPOINT ["python", "-I", "/app/run_steps.py"]
