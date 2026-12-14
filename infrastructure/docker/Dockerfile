FROM eclipse-temurin:27.0.1.1_4-jre-alpine-3.24

RUN addgroup -S -g 10001 karabakom && adduser -S -D -H -u 10001 -G karabakom karabakom
WORKDIR /opt/karabakom
COPY --chown=karabakom:karabakom infrastructure/docker/payload/ /opt/karabakom/
COPY --chown=karabakom:karabakom --chmod=755 infrastructure/docker/entrypoint.sh /opt/karabakom/entrypoint.sh
USER 10001:10001
EXPOSE 8443 8553
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["/opt/karabakom/entrypoint.sh"]
CMD ["/var/lib/karabakom","8443","https"]
