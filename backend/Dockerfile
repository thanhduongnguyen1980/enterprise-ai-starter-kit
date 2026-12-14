# Stage 1: Build JAR bằng Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B \
    && rm -f target/*.jar.original

# Stage 2: Chạy ứng dụng với JRE gọn nhẹ & giới hạn RAM cho gói Free 512MB
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Tạo user non-root để chạy an toàn hơn
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=build /app/target/*.jar app.jar
RUN chown appuser:appgroup app.jar

USER appuser
EXPOSE 8080

# Giới hạn heap + metaspace để giữ tổng RAM dưới 512MB
ENTRYPOINT ["java", "-XX:+UseSerialGC", "-Xms128m", "-Xmx300m", "-XX:MaxMetaspaceSize=120m", "-jar", "app.jar"]
