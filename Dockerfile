FROM eclipse-temurin:17-jre

RUN useradd --create-home --uid 10001 appuser
WORKDIR /app

COPY target/java-maven-app-1.0.0.jar app.jar

USER appuser
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
