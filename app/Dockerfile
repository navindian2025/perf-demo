# build stage
FROM maven:3.9.4-eclipse-temurin-17 as build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package spring-boot:repackage


# run stage
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]

