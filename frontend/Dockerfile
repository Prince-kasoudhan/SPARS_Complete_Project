# ==============================================================================
# SPARS Frontend - Multi-Stage Production Dockerfile (React 19 / Vite / Nginx)
# ==============================================================================

# ------------------------------------------------------------------------------
# Stage 1: Build Static Production Distribution
# ------------------------------------------------------------------------------
FROM node:20-alpine AS builder
WORKDIR /app

# Install dependencies deterministically
COPY package.json package-lock.json ./
RUN npm ci

# Configure build-time environment variables
# In the container network, Nginx routes /api/ directly to the backend
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

# Copy source tree and compile bundle
COPY . .
RUN npm run build

# ------------------------------------------------------------------------------
# Stage 2: Serve Static Assets via Nginx Alpine
# ------------------------------------------------------------------------------
FROM nginx:1.27-alpine

# Clean out default Nginx assets
RUN rm -rf /usr/share/nginx/html/*

# Deploy custom Nginx reverse-proxy and SPA routing configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copy compiled static assets from builder stage
COPY --from=builder /app/dist /usr/share/nginx/html

EXPOSE 80

# Production Health Check probe
HEALTHCHECK --interval=15s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1/ || exit 1

CMD ["nginx", "-g", "daemon off;"]
