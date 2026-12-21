FROM foodexpress-vps-web:full04g-r1-verified
COPY --chmod=0644 https.conf /etc/nginx/conf.d/default.conf
# Isolate the inherited public tree. A COPY into an existing directory merges stale chunks.
RUN mv /usr/share/nginx/html /usr/share/nginx/previous-html
COPY dist/ /usr/share/nginx/html/
RUN test -s /usr/share/nginx/html/index.html && test ! -e /usr/share/nginx/html/prototype.html
RUN find /usr/share/nginx/html -type d -exec chmod 755 {} + && find /usr/share/nginx/html -type f -exec chmod 644 {} +
