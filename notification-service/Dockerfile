FROM eclipse-temurin:21-jre
WORKDIR /app
COPY notification-service/target/notification-service-*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
