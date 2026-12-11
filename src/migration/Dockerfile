ARG FLYWAY_VERSION
FROM flyway/flyway:${FLYWAY_VERSION}

RUN groupadd --system flyway \
    && useradd --system --gid flyway --home-dir /flyway --shell /usr/sbin/nologin flyway \
    && mkdir -p /flyway/sql \
    && chown -R flyway:flyway /flyway

COPY --chown=flyway:flyway db/ /flyway/sql/

USER flyway
