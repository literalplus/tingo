FROM docker.io/eclipse-temurin:27-jdk-alpine as jre-build

# Create a custom Java runtime
# https://github.com/adoptium/containers/issues/80
# java.desktop: For java/beans/PropertyEditorSupport -> Spring-Context
# java.logging: For java/util/logging/Logger -> org.yaml.snakeyaml.TypeDescription
# java.sql: For java/sql/DataSource -> database
# java.naming: For javax.naming.NamingException -> DataSourceBuilder$HikariDataSourceProperties
# java.management: For javax.management.NotificationEmitter
# java.instrument: For java.lang.instrument.ClassFileTransformer -> PersistenceUnit something
RUN $JAVA_HOME/bin/jlink \
         --add-modules java.base \
         --add-modules java.desktop \
         --add-modules java.logging \
         --add-modules java.sql \
         --add-modules java.naming \
         --add-modules java.management \
         --add-modules java.instrument \
         --strip-java-debug-attributes \
         --no-man-pages \
         --no-header-files \
         --compress=2 \
         --output /javaruntime

FROM docker.io/gradle:7.6-jdk17 AS build

COPY . .

RUN gradle --no-daemon build

FROM docker.io/alpine:3 AS run
ENV JAVA_HOME=/opt/java/openjdk
ENV PATH "${JAVA_HOME}/bin:${PATH}"
COPY --from=jre-build /javaruntime $JAVA_HOME
COPY --from=build /home/gradle/build/libs/tingo.jar /tingo.jar

RUN chmod a+rx /opt /opt/java && chmod -R a+rX "$JAVA_HOME" \
    && chmod a+rx "$JAVA_HOME/bin/java" && chmod a+r /tingo.jar \
    && stat -c '%A %a %u:%g %n' /opt /opt/java "$JAVA_HOME" "$JAVA_HOME/bin" "$JAVA_HOME/bin/java" \
    && "$JAVA_HOME/bin/java" -version

USER 1001
RUN id && stat -c '%A %a %u:%g %n' /opt /opt/java "$JAVA_HOME" "$JAVA_HOME/bin" "$JAVA_HOME/bin/java" \
    && "$JAVA_HOME/bin/java" -version
USER 0

EXPOSE 8080
ENTRYPOINT ["/opt/java/openjdk/bin/java", "-jar"]
CMD ["-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=80.0", "/tingo.jar"]
