# Imagen del backend para desplegarlo en Render (ADR-027).
# Construir y probar en local:  docker build -t cartelera-backend backend
# La configuración llega por variables de entorno, igual que en local (ADR-019).

# 1) Compilación: un JAR con todas las dependencias (tarea buildFatJar del plugin de Ktor)
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
# En Windows el checkout puede dejar gradlew con finales CRLF, que Linux no ejecuta
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
COPY src src
RUN ./gradlew --no-daemon buildFatJar

# 2) Ejecución: solo el JRE y el JAR, para que la imagen ocupe menos
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/build/libs/*-all.jar app.jar
# El plan gratuito de Render da 512 MB: el heap usa como mucho el 75 % de esa memoria
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
# Render indica el puerto en la variable PORT; application.yaml la lee (ADR-010)
EXPOSE 8080
CMD ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
