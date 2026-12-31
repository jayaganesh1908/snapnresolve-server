# How Render builds and runs the Java server (Render runs Java apps through Docker).
#
# Step 1: build the .jar file with Maven (a full JDK image)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
# download the libraries first, so Docker can reuse them when only our code changes
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

# Step 2: run the .jar on a small Java-only image
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Render's free plan has 512 MB of memory: keep Java inside 75% of it, start faster
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
# Render tells the app which port to use in the PORT setting (application.properties reads it)
EXPOSE 10000
CMD ["java", "-jar", "app.jar"]
