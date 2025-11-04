FROM eclipse-temurin:21-jre as builder

# Use an explicit build directory to avoid path confusion
WORKDIR /builddir
ARG JAR_FILE=application/build/libs/*.jar
COPY ${JAR_FILE} app.jar

# Extract layers produced by Spring Boot's layertools so we can copy only what's
# needed into the runtime image. This produces directories like 'dependencies',
# 'spring-boot-loader', 'snapshot-dependencies' and 'application'.
RUN java -Djarmode=layertools -jar app.jar extract

################################

FROM eclipse-temurin:21-jre
LABEL maintainer="johnniang <johnniang@foxmail.com>"
WORKDIR /application

# Copy the extracted layout from the builder stage. Use absolute paths to be explicit.
COPY --from=builder /builddir/dependencies/ ./dependencies/
COPY --from=builder /builddir/spring-boot-loader/ ./spring-boot-loader/
COPY --from=builder /builddir/snapshot-dependencies/ ./snapshot-dependencies/
COPY --from=builder /builddir/application/ ./application/
COPY --from=builder /builddir/app.jar ./app.jar

ENV JVM_OPTS="-Xmx256m -Xms256m" \
    HALO_WORK_DIR="/root/.halo2" \
    SPRING_CONFIG_LOCATION="optional:classpath:/;optional:file:/root/.halo2/" \
    TZ=Asia/Shanghai

RUN ln -sf /usr/share/zoneinfo/$TZ /etc/localtime \
    && echo $TZ > /etc/timezone

EXPOSE 8090

# At container start we print the classpath-ish directories for quick debugging
# (this will show whether BOOT-INF/lib or dependencies are present inside the image)
ENTRYPOINT ["sh", "-c", "echo '=== /application/application/BOOT-INF/lib (if present) ==='; ls -1 /application/application/BOOT-INF/lib || true; echo '=== /application/dependencies ==='; ls -1 /application/dependencies || true; echo '=== /application/app.jar ==='; ls -la /application/app.jar || true; exec java -Dreactor.schedulers.defaultBoundedElasticOnVirtualThreads=true ${JVM_OPTS} -jar /application/app.jar ${0} ${@}"]
