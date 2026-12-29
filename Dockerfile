# Imagen de la demo publica: base en memoria, asi cada arranque vuelve a sembrar los datos de ejemplo.
FROM maven:3.9-eclipse-temurin-21 AS compilar
WORKDIR /codigo
COPY pom.xml .
COPY src src
RUN mvn -q -B package -DskipTests && java -Djarmode=tools -jar target/*.jar extract --destination app && mv app/*.jar app/cineclick.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilar /codigo/app/ ./

# Los emails solo se mandan si el hosting define BREVO_API_KEY y MAIL_REMITENTE (ver CONFIGURAR_EMAIL.md).
# La consola de H2 no tiene que quedar publica.
ENV SPRING_DATASOURCE_URL="jdbc:h2:mem:cineclick;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1" \
    SPRING_H2_CONSOLE_ENABLED=false \
    SERVER_FORWARD_HEADERS_STRATEGY=native \
    SERVER_COMPRESSION_ENABLED=true \
    PORT=8080

# Guarda las clases ya cargadas (CDS): el arranque tarda menos de la mitad
RUN java -XX:ArchiveClassesAtExit=cineclick.jsa -Dspring.context.exit=onRefresh -jar cineclick.jar

RUN useradd --system cineclick
USER cineclick
EXPOSE 8080
CMD exec java -XX:SharedArchiveFile=cineclick.jsa -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx256m -Xss512k -Dserver.port=$PORT -jar cineclick.jar
