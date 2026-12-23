# syntax=docker/dockerfile:1

# ==============================================================================
# Stage 1: Build React + TypeScript + Vite production bundle
# ==============================================================================
FROM node:22-alpine AS build
WORKDIR /workspace

COPY package.json package-lock.json ./
RUN npm ci

COPY . .

ARG VITE_API_BASE_URL=/api/v1
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}

RUN npm run typecheck && npm run build

# ==============================================================================
# Stage 2: Nginx serving static SPA (overridable by compose reverse-proxy conf)
# ==============================================================================
FROM nginx:1.27-alpine AS runtime

COPY --from=build /workspace/dist /usr/share/nginx/html
COPY nginx.default.conf /etc/nginx/conf.d/default.conf

# Run Nginx unprivileged-friendly healthcheck
EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:80/ || exit 1

CMD ["nginx", "-g", "daemon off;"]
