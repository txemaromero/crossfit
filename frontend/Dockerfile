# syntax=docker/dockerfile:1

# ---- Build: static bundle with Vite --------------------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# ---- Runtime: Nginx serves the SPA and proxies /api to the microservices -------------------------------------
FROM nginx:alpine
# Upstreams, substituted into the template by the image entrypoint (envsubst) at start-up.
ENV USER_SERVICE_URL=http://user-service:8081 \
    WOD_SERVICE_URL=http://wod-service:8082
COPY nginx/security-headers.conf nginx/proxy-headers.conf /etc/nginx/snippets/
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=20s --retries=5 \
    CMD wget -q --spider http://127.0.0.1:8080/healthz || exit 1
