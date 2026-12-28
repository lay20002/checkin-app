# 1. Build the Vue pages
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend .
RUN npm run build

# 2. Build the Java server, with the Vue pages inside it
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn -q dependency:go-offline
COPY backend/src src
COPY --from=web /web/dist src/main/resources/static
RUN mvn -q package

# 3. The small image that runs
FROM eclipse-temurin:21-jre
COPY --from=build /app/target/checkin-app.jar /app.jar
CMD ["java", "-jar", "/app.jar"]
