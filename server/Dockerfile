FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# Tải thư viện ở lớp riêng: sửa mã thì không phải tải lại.
COPY pom.xml ./
COPY domain/pom.xml domain/
COPY application/pom.xml application/
COPY adapter-persistence/pom.xml adapter-persistence/
COPY adapter-web/pom.xml adapter-web/
COPY adapter-infra/pom.xml adapter-infra/
COPY bootstrap/pom.xml bootstrap/
RUN mvn -B -q dependency:go-offline -DexcludeGroupIds=vn.songtu.clinic || true
COPY . .
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 songtu && mkdir -p /data/files && chown -R songtu /data
COPY --from=build /src/bootstrap/target/clinic.jar /app/clinic.jar
USER songtu
ENV FILES_DIR=/data/files TZ=UTC
VOLUME /data/files
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/clinic.jar"]
