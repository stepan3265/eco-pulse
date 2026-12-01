# Сборка
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline -Dskip.frontend
COPY src src
# Интерфейс здесь не собираем: он на Vercel
RUN mvn -q -B package -DskipTests -Dskip.frontend

# Запуск
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Бесплатный тариф Render даёт 512 МБ памяти
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
