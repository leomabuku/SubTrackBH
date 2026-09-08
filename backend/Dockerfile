FROM eclipse-temurin:17-jdk-jammy AS builder

WORKDIR /workspace

COPY gradlew ./gradlew
COPY gradle ./gradle
COPY backend ./backend

RUN chmod +x ./gradlew \
    && cd backend \
    && ../gradlew --no-daemon clean installDist

FROM eclipse-temurin:17-jre-jammy

RUN groupadd --system subtrack \
    && useradd --system --gid subtrack --home-dir /opt/subtrack subtrack

WORKDIR /opt/subtrack
COPY --from=builder --chown=subtrack:subtrack \
    /workspace/backend/build/install/subtrack-payment-backend/ ./

USER subtrack
EXPOSE 8080

ENTRYPOINT ["/opt/subtrack/bin/subtrack-payment-backend"]
