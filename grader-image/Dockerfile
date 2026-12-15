# Build this local-only judge image before enabling grading. Never mount host paths or Docker socket.
FROM eclipse-temurin:21-jdk
WORKDIR /opt/judge
COPY lib/ /opt/judge/lib/
COPY SqlWorker.java /opt/judge/SqlWorker.java
RUN javac -encoding UTF-8 -cp '/opt/judge/lib/*' -d /opt/judge /opt/judge/SqlWorker.java
COPY TraceWorker.java /opt/judge/TraceWorker.java
RUN javac --add-modules jdk.jdi -encoding UTF-8 -d /opt/judge /opt/judge/TraceWorker.java
USER 65534:65534
WORKDIR /tmp
