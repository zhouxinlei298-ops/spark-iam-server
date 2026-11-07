FROM cngongbao-registry.cn-hangzhou.cr.aliyuncs.com/base/oracle-jdk-env:8u241

WORKDIR /app

COPY ./artifactoryfiles/* /app/

# 如果基础镜像里有 entrypoint.sh，并且会自动找 jar，就用这个
ENTRYPOINT ["/usr/bin/tini", "--", "/app/entrypoint.sh"]
