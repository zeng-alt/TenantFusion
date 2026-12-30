ARG TF_SERVICE=admin
FROM eclipse-temurin:21-jre-jammy AS runtime
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
      nginx-light apache2-utils gettext-base openssl fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app

FROM eclipse-temurin:21-jdk-jammy AS backend
WORKDIR /src
COPY gradle/ gradle/
COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY backend/ backend/
ARG TF_SERVICE
RUN sh gradlew --no-daemon --max-workers=2 :backend:${TF_SERVICE}:bootJar \
    && cp backend/${TF_SERVICE}/build/libs/${TF_SERVICE}-*.jar /service.jar

FROM node:22-bookworm-slim AS web
WORKDIR /src/frontend
RUN npm install -g pnpm@12.5.1
COPY frontend/ ./
RUN if [ -d web ]; then cd web; fi \
    && pnpm install --frozen-lockfile --ignore-scripts --registry=https://registry.npmjs.org \
    && VITE_USE_HASH=true VITE_AXIOS_BASE_URL=/ ./node_modules/.bin/vite build \
    && mv dist /web

FROM runtime AS service
COPY --from=backend /service.jar ./
COPY deploy/render/ ./
ENV PORT=10000 MALLOC_ARENA_MAX=2
EXPOSE 10000
RUN install -d -m 700 -o www-data -g www-data /app/data
USER www-data
ENTRYPOINT ["bash", "/app/entrypoint.sh"]

FROM service AS workflow
ENV TF_SERVICE=workflow

FROM service AS admin
ENV TF_SERVICE=admin
COPY --from=web /web ./web/

FROM ${TF_SERVICE}
