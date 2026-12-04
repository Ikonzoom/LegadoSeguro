# LegadoSeguro — imagen Docker para desplegar en la nube (Render, Railway u otro servicio con Docker).
# No hace falta Docker en la computadora: el servicio construye la imagen en sus servidores a partir de este archivo.
#
# Etapa 1: compila el .jar con el Maven Wrapper del proyecto (las pruebas ya se corren antes, en la laptop)
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# mvnw puede llegar con fin de línea de Windows (CRLF): se corrige para que corra en Linux
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -q -B -DskipTests package && mv target/legadoseguro-*.jar app.jar

# Etapa 2: imagen liviana solo con el Java necesario para ejecutar (JRE 21)
FROM eclipse-temurin:21-jre
WORKDIR /app
# Usuario sin privilegios: si alguien vulnera la aplicación, no es root dentro del contenedor
RUN useradd --system --create-home legadoseguro && mkdir -p logs && chown legadoseguro logs
USER legadoseguro
COPY --from=compilacion /app/app.jar app.jar
ENV TZ=America/Lima \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
# Salud: en Render configurar "Health Check Path" = /actuator/health (responde {"status":"UP"})
# El perfil y las claves (SPRING_PROFILES_ACTIVE, SUPABASE_*, JWT_SECRET, ENCRYPTION_KEY...) se configuran en el servicio,
# nunca dentro de la imagen
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
