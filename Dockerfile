FROM eclipse-temurin:17-jdk-alpine
WORKDIR /app
COPY . .

RUN mkdir -p out data && \
    javac -encoding UTF-8 -d out -cp "lib/mysql-connector-j-8.3.0.jar:src/main/java" \
    src/main/java/com/auraprive/exception/*.java \
    src/main/java/com/auraprive/model/*.java \
    src/main/java/com/auraprive/service/*.java \
    src/main/java/com/auraprive/dao/*.java \
    src/main/java/com/auraprive/*.java

EXPOSE 8080
CMD ["java", "-cp", "lib/mysql-connector-j-8.3.0.jar:out", "com.auraprive.StandaloneWebRunner"]