# Etapa 1: build Angular
FROM node:22-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

ARG BUILD_CONFIG=production
COPY . .
RUN npm run build -- --configuration=${BUILD_CONFIG}

# Etapa 2: servir SPA con Nginx
FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
