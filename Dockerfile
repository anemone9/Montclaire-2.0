FROM eclipse-temurin:17-jre
WORKDIR /app
ARG MODULE=store-app
COPY ${MODULE}/target/${MODULE}-0.0.1-SNAPSHOT.jar service.jar
ENTRYPOINT ["java","-jar","/app/service.jar"]
