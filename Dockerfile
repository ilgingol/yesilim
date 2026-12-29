# syntax=docker/dockerfile:1
#
# Yeşilim çalışma imajı.
#
# İmaj yeniden derleme yapmaz: CI'ın Build aşamasında üretilen ve bütün test aşamalarından geçen jar'ı paketler.
# Böylece yayına çıkan paket, sınanan paketin bire bir aynısıdır. Yerelde:
#   mvn -f backend/pom.xml package -Pfrontend -DskipUnitTests=true
#   docker build --build-arg APP_COMMIT=$(git rev-parse HEAD) -t yesilim .
#
# Gereken ortam değişkenleri: DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET; isteğe bağlı OPENWEATHERMAP_API_KEY,
# YESILIM_ADMIN_EMAILS. Port PORT değişkeninden okunur (barındırma servisleri bunu verir).

ARG JAVA_IMAGE=eclipse-temurin:21-jre-alpine

# 1. aşama: jar'ı Spring Boot katmanlarına ayır. Bağımlılıklar nadiren değişir; ayrı katmanda olunca her sürümde
#    yalnızca uygulama katmanı (birkaç MB) yeniden gönderilir.
FROM ${JAVA_IMAGE} AS katmanlar
WORKDIR /paket
COPY backend/target/yesilim-*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination /katmanlar

# 2. aşama: çalışma imajı. Yalnızca JRE (JDK değil), root olmayan kullanıcı.
FROM ${JAVA_IMAGE}
RUN addgroup -S yesilim && adduser -S -G yesilim yesilim
WORKDIR /app
COPY --from=katmanlar /katmanlar/dependencies/ ./
COPY --from=katmanlar /katmanlar/spring-boot-loader/ ./
COPY --from=katmanlar /katmanlar/snapshot-dependencies/ ./
COPY --from=katmanlar /katmanlar/application/ ./

# Hangi commit'in yayında olduğu /actuator/info'da görünür; deploy işi yeni sürümün yayına çıktığını buradan anlar.
ARG APP_COMMIT=yerel
ENV APP_COMMIT=${APP_COMMIT} \
    PORT=8080 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

USER yesilim
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -qO- "http://127.0.0.1:${PORT}/actuator/health" | grep -q '"UP"' || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
