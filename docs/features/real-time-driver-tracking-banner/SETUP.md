# Quick Setup Guide

## Enable Feature

1. Backend - Migration runs automatically on start
2. Frontend - Add to web/.env.local:
   VITE_TRACKING_BANNER_ENABLED=true
   VITE_VIETMAP_TILEMAP_KEY=your_key
3. Start: backend (./mvnw spring-boot:run) + frontend (npm run dev)

## Test

1. Login as customer
2. Place order  
3. Set status=DELIVERING via SQL
4. Banner should appear at top!

See full docs in design.md and requirements.md
