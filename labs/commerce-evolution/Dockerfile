FROM maven:3.9.11-eclipse-temurin-21
WORKDIR /opt/lab
COPY pom.xml .
COPY src src
RUN mvn -B -ntp -Dmaven.repo.local=/opt/m2 test && rm -rf target src/main/java && chmod -R a+rX /opt/lab /opt/m2
COPY JudgeReport.java /opt/JudgeReport.java
RUN javac -d /opt /opt/JudgeReport.java
COPY run-judge.sh /opt/run-judge.sh
RUN chmod 755 /opt/run-judge.sh
USER 65534:65534
WORKDIR /tmp
ENTRYPOINT ["/bin/bash","/opt/run-judge.sh"]
