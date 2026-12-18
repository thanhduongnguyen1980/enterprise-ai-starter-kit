# Stage 1: Build JAR bằng Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn package -Dmaven.test.skip=true -B \
    && rm -f target/*.jar.original

# Stage 2: Chạy ứng dụng với JRE gọn nhẹ & giới hạn RAM cho gói Free 512MB
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /app/logs && chown -R appuser:appgroup /app

COPY --chown=appuser:appgroup --from=build /app/target/*.jar app.jar

USER appuser
EXPOSE 8080

# Dự phòng thêm dư địa cho thread stack & native memory trên giới hạn 512MB
ENTRYPOINT ["java", "-XX:+UseSerialGC", "-Xms96m", "-Xmx240m", "-XX:MaxMetaspaceSize=110m", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]