FROM eclipse-temurin:27.0.1.1_4-jre-alpine-3.24

RUN addgroup -S -g 10001 karabakom && adduser -S -D -H -u 10001 -G karabakom karabakom
WORKDIR /opt/karabakom
COPY --chown=karabakom:karabakom infrastructure/docker/payload/ /opt/karabakom/
RUN grep -E '^(P|V|L):' /lib/apk/db/installed | paste - - - | cmp - notices/licenses/alpine/packages.tsv \
    && test -s /opt/java/openjdk/NOTICE && test -s /opt/java/openjdk/legal/java.base/LICENSE
COPY --chown=karabakom:karabakom --chmod=755 infrastructure/docker/entrypoint.sh /opt/karabakom/entrypoint.sh
RUN mkdir -p /var/log/karabakom /var/lib/karabakom \
    && chown 10001:10001 /var/log/karabakom /var/lib/karabakom \
    && chmod 700 /var/log/karabakom /var/lib/karabakom
USER 10001:10001
EXPOSE 8443 8553
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["/opt/karabakom/entrypoint.sh"]
CMD ["/var/lib/karabakom","8443","https"]
