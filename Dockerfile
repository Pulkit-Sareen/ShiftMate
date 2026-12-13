# One image with everything: the React PWA is built and served by Spring Boot.
#   docker build -t shiftmate .
#   docker run -p 8080:8080 -e SPRING_PROFILES_ACTIVE=h2 shiftmate

# ---------- 1. Build the React app
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# ---------- 2. Build the Spring Boot jar with the React app inside
FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /api
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
RUN rm -rf src/main/resources/static
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B -DskipTests package

# ---------- 3. Small runtime image
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=api /api/target/shiftmate.jar app.jar
ENV JAVA_OPTS="-Xmx384m" \
    APP_TIMEZONE="Asia/Kolkata"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
