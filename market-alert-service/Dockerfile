# Stage 1: Build JAR (Java 21 required)
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .

# Use Google's Maven Central mirror to avoid HTTP 429 rate-limits on Render shared IPs
RUN mkdir -p /root/.m2 && printf '<settings><mirrors><mirror><id>google-maven-central</id><mirrorOf>central</mirrorOf><url>https://maven-central.storage-download.googleapis.com/maven2</url></mirror></mirrors></settings>' > /root/.m2/settings.xml

COPY src ./src
RUN mvn clean package -Dmaven.test.skip=true -B -Dmaven.artifact.threads=2

# Stage 2: Run JAR
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8085
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-8085} -jar app.jar"]
