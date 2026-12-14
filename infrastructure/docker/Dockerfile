FROM eclipse-temurin:27.0.1.1_4-jre-alpine-3.24

RUN addgroup -S -g 10001 karabakom && adduser -S -D -H -u 10001 -G karabakom karabakom
WORKDIR /opt/karabakom
COPY --chown=karabakom:karabakom infrastructure/docker/payload/ /opt/karabakom/
USER 10001:10001
EXPOSE 8443
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java","-cp","/opt/karabakom/lib/*","org.karabakom.discovery.DiscoveryHttp"]
CMD ["/var/lib/karabakom","8443","https"]
