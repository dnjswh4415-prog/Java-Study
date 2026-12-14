FROM maven:3.9.11-eclipse-temurin-21
WORKDIR /opt/lab
COPY pom.xml .
COPY src src
RUN mvn -B -ntp -Dmaven.repo.local=/opt/m2 -Dtest=PublicContractTest,FullContractTest test && rm -rf target && rm src/main/java/com/example/reservation/ReservationController.java src/main/java/com/example/reservation/ReservationService.java src/main/java/com/example/reservation/ProductRepository.java && chmod -R a+rX /opt/lab /opt/m2
COPY CaseReport.java /opt/CaseReport.java
RUN javac -d /opt /opt/CaseReport.java
COPY bundle-tests/BundleFullTest.java /opt/BundleFullTest.java
COPY compiler-location.sed /opt/compiler-location.sed
COPY run.sh /opt/run.sh
RUN chmod 755 /opt/run.sh
USER 65534:65534
WORKDIR /tmp
ENTRYPOINT ["/bin/bash","/opt/run.sh"]
