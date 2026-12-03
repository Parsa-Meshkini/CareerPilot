FROM eclipse-temurin:17-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends python3-venv \
    && rm -rf /var/lib/apt/lists/*
RUN python3 -m venv /opt/runner
ENV PATH="/opt/runner/bin:${PATH}"
WORKDIR /lesson
RUN python -m pip install --no-cache-dir "kuma-defuzex[otlp]==0.3.10"
COPY evaluate.py preflight.py java_session.py local_model.py ./
COPY requirement.md my-agent.jar /workspace/
# demo student's saved jobs, read by the --eval-session entry point
COPY assets/jobs.csv /workspace/assets/jobs.csv
ENV CAREERPILOT_EVAL_ASSETS=/workspace/assets CAREERPILOT_HOME=/tmp/careerpilot
ENV OTEL_TRACES_EXPORTER=otlp OTEL_METRICS_EXPORTER=none OTEL_LOGS_EXPORTER=none
ENV PYTHONUNBUFFERED=1
CMD ["python", "evaluate.py"]
