# 使用基础镜像
FROM swr.cn-south-1.myhuaweicloud.com/mldong/8u212-jdk-alpine-mldong:latest

# 将本地的 JAR 文件复制到容器中的 /app 目录
COPY mldong-admin/target/mldong-admin-2.0.jar /app/mldong-admin-2.0.jar

# 设置工作目录
WORKDIR /app

# 创建启动脚本并设置权限
RUN echo 'java -jar mldong-admin-2.0.jar --spring.profiles.active=prod --server.port=8080' > start.sh && \
    chmod 750 start.sh

# 暴露端口
EXPOSE 8080

# 启动命令
CMD ["sh", "-c", "./start.sh"]
