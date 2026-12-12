# Imagem do AryFit para a nuvem: backend Spring Boot servindo as páginas de docs/.
# Fica na raiz do repositório porque o build do backend copia a pasta docs/ pro .jar.

# ---------- 1. Build: compila e gera o .jar ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app/backend

# Primeiro só o Maven e o pom: enquanto eles não mudam, o Docker reaproveita
# a camada com as dependências baixadas e o build fica bem mais rápido
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

COPY backend/src src
COPY docs /app/docs
# Os testes precisam de um PostgreSQL; eles rodam antes, no computador (./mvnw test)
RUN ./mvnw -q -DskipTests package && cp target/app-treino-*.jar /app/app.jar

# ---------- 2. Execução: só o Java e o .jar ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home app
COPY --from=build /app/app.jar app.jar
USER app

ENV SPRING_PROFILES_ACTIVE=prod
# Planos grátis têm pouca memória (512 MB): o Java usa até 75% dela e um coletor simples
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
