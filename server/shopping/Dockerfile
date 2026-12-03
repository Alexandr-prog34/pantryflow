FROM gradle:9.5.1-jdk17-noble AS builder
WORKDIR /app
COPY . .
RUN --mount=type=cache,target=/tmp/gradle-cache,sharing=locked GRADLE_USER_HOME=/tmp/gradle-cache gradle :shopping:installDist --no-daemon --max-workers=2

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /app/shopping/build/install/shopping/ /app/
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["/app/bin/shopping"]