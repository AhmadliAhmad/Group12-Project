# Mərhələ 1: Build (Node.js)
FROM node:20-alpine AS build

WORKDIR /app

# Paketləri yükləyirik
COPY package*.json ./
RUN npm ci

# Kodu kopyalayıb build edirik
COPY . .
ARG REACT_APP_API_BASE_URL=/api
ENV REACT_APP_API_BASE_URL=$REACT_APP_API_BASE_URL
RUN npm run build

# Mərhələ 2: Serve (Nginx)
FROM nginx:alpine

# YENİ ƏLAVƏ: Yaratdığımız nginx.conf faylını konteynerin içinə kopyalayırıq
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Build olunmuş faylları Nginx-ə kopyalayırıq
COPY --from=build /app/build /usr/share/nginx/html

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
