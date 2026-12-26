FROM foodexpress-vps-ai:full04g-r1-verified
COPY --chmod=0444 production.lock /srv/.foodexpress-production
COPY app/ /srv/app/
ENV CHAT_POLICY=production
