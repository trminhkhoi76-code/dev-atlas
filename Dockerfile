FROM node:22-bookworm-slim AS frontend-build
WORKDIR /app
COPY frontend/package*.json ./
RUN if [ -f package-lock.json ]; then npm ci --no-audit --no-fund; else npm install --no-audit --no-fund; fi
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /app
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=frontend-build /app/dist/ ./src/main/resources/static/
RUN mvn -B verify

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend-build /app/target/dev-atlas-0.1.0-SNAPSHOT.jar app.jar
USER 10001:10001
ENV SERVER_ADDRESS=0.0.0.0 PORT=8080
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=60.0","-jar","/app/app.jar"]
