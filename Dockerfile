FROM cngongbao-registry.cn-hangzhou.cr.aliyuncs.com/base/eclipse-temurin:21-jre-jammy-diy-env

WORKDIR /app

COPY ./artifactoryfiles/* /app/

# 如果基础镜像里有 entrypoint.sh，并且会自动找 jar，就用这个
ENTRYPOINT ["/usr/bin/tini", "--", "/app/entrypoint.sh"]
