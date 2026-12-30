FROM node:24-alpine@sha256:0b019592717d952c939500c73f855a8441f7b6d0b9ad4b4cdcaf086c7de477c4 AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts
COPY . .
ARG VITE_VIETMAP_TILEMAP_KEY=""
ENV VITE_API_URL=/api VITE_VIETMAP_TILEMAP_KEY=$VITE_VIETMAP_TILEMAP_KEY
ARG VITE_VNPAY_SANDBOX_ENABLED="false"
ARG VITE_MOMO_SANDBOX_ENABLED="false"
ARG VITE_VIETQR_SANDBOX_ENABLED="false"
ENV VITE_VNPAY_SANDBOX_ENABLED=$VITE_VNPAY_SANDBOX_ENABLED VITE_MOMO_SANDBOX_ENABLED=$VITE_MOMO_SANDBOX_ENABLED VITE_VIETQR_SANDBOX_ENABLED=$VITE_VIETQR_SANDBOX_ENABLED
RUN npm run build
FROM nginx:stable-alpine@sha256:f0727776f9401cbf050049551a438f4a5343b007220b14c9432af54a0bb9a849
RUN mv /usr/share/nginx/html /usr/share/nginx/previous-html
COPY --from=build /src/dist /usr/share/nginx/html
RUN test ! -e /usr/share/nginx/html/prototype.html
RUN chmod 0644 /usr/share/nginx/html/favicon.svg /usr/share/nginx/html/demo-placeholder.svg
# Publish only catalog WebP and PNG assets with deterministic read access.
RUN find /usr/share/nginx/html/catalog -type f \( -name '*.webp' -o -name '*.png' \) -exec chmod 0644 {} +
USER nginx
RUN test -s /usr/share/nginx/html/catalog/goal3/bepnuong-ba-chi-heo-nuong.webp && \
    find /usr/share/nginx/html/catalog -type f \( -name '*.webp' -o -name '*.png' \) -exec sh -c 'for f do test -s "$f" && test -r "$f" || exit 1; done' sh {} +
RUN test -r /usr/share/nginx/html/demo-placeholder.svg && test -s /usr/share/nginx/html/demo-placeholder.svg
USER root
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY proxy_params_foodexpress /etc/nginx/proxy_params_foodexpress
EXPOSE 80 443
