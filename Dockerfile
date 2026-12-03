# Imagem do jogo para a publicação na internet (veja docs/PUBLICAR.md).
# O Render constrói esta imagem sozinho, a partir do GitHub, a cada versão
# nova na branch main. No computador, o jogo continua rodando como antes, sem ela.

# 1) Constrói o jar com o Maven. Os testes ficam de fora: eles precisam do
#    Docker e já rodam no computador antes de cada push.
FROM maven:3.9.11-eclipse-temurin-21 AS construcao
WORKDIR /construcao
# Primeiro só o pom.xml: as dependências ficam numa camada própria e não são
# baixadas de novo quando só o código do jogo muda
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src/main src/main
# Depois de construído, o jar é desempacotado em target/jogo, como o Spring Boot
# recomenda: o Java sobe uns segundos mais rápido do que lendo os jars de dentro
# de outro jar
RUN mvn -B -q -Dmaven.test.skip=true package \
    && cp target/detetive-sql-*.jar target/app.jar \
    && java -Djarmode=tools -jar target/app.jar extract --destination target/jogo

# 2) A imagem final tem só o Java para rodar o jogo, sem o Maven e sem o código
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# O jogo não roda como administrador do sistema
RUN addgroup -S detetive && adduser -S -G detetive detetive
COPY --from=construcao /construcao/target/jogo jogo
USER detetive

# Ajustes para o plano gratuito do Render (512 MB de memória e 0,1 de CPU): o
# Java usa até 70% da memória, um coletor de lixo simples e compila menos na
# subida, que fica mais rápida quando o site acorda.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "jogo/app.jar"]
