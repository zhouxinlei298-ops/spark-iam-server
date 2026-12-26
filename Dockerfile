FROM eclipse-temurin:8-jre-jammy

WORKDIR /app

COPY ./artifactoryfiles/* /app/

# 对外 HTTP 端口（默认 8701）
EXPOSE 8701

# JVM 参数通过 JAVA_OPTS 注入；artifactoryfiles 下放置可执行 jar
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/*.jar"]
