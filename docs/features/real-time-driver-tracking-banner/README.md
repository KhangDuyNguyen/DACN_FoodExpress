# Real-Time Driver Tracking Banner

## 📋 Overview

Persistent banner at the top of all pages showing real-time driver location and order status when customer has an active delivery.

**Status:** 📝 Design Phase  
**Priority:** High  
**Estimated Effort:** 8-13 hours

---

## 🎯 Key Features

✅ **Persistent Banner** - Shows on all pages while order is DELIVERING  
✅ **Real-Time Tracking** - WebSocket updates for driver location  
✅ **Mini Map** - Collapsible map view with driver marker  
✅ **ETA Display** - Estimated arrival time and distance  
✅ **Responsive Design** - Mobile-first, works on all devices  

---

## 📂 Documentation

- **[requirements.md](./requirements.md)** - Business & technical requirements
- **[design.md](./design.md)** - System architecture & design decisions  
- **[tasks.md](./tasks.md)** - Implementation tasks breakdown (21 tasks)

---

## 🚀 Quick Start

### For Developers

**1. Read Documents in Order:**
```
1. requirements.md → Understand what we're building
2. design.md → Understand how it works
3. tasks.md → See implementation steps
```

**2. Backend First (1-2 hours):**
- Create `GET /api/customer/active-delivery-order` endpoint
- Add database index
- Write tests

**3. Frontend Next (6-11 hours):**
- Create `useActiveDeliveryOrder` hook
- Build `TrackingBanner` component
- Integrate WebSocket real-time updates
- Add mini map view
- Polish & test

### For Project Managers

**Timeline:** 1-2 days (1 developer)  
**Risk Level:** Medium (reuses existing infrastructure)  
**Dependencies:** WebSocket, Vietmap SDK (already configured)

---

## 🏗️ Architecture

```
Customer places order
       ↓
Driver accepts
       ↓
Backend: GET /api/customer/active-delivery-order
       ↓
Frontend: useActiveDeliveryOrder hook polls every 15s
       ↓
TrackingBanner component renders
       ↓
WebSocket: /topic/orders/{id}/location (real-time updates)
       ↓
Driver marker moves on mini map
       ↓
Order delivered → Banner hides
```

---

## 📸 UI Mockup

### Collapsed State (Default)
```
┌─────────────────────────────────────────────────┐
│ 🏍  Đơn hàng đang đến! • ETA: 15 phút [Xem] [▼]│
└─────────────────────────────────────────────────┘
```

### Expanded State
```
┌─────────────────────────────────────────────────────┐
│ 🏍  Đơn hàng đang đến!                      [▲]    │
│ ┌──────────┐  • Tài xế: Nguyễn Văn A              │
│ │ Mini Map │  • ETA: 15 phút (3.2 km)              │
│ │          │  • Mã đơn: #FE12345                   │
│ └──────────┘  • Giao đến: 123 Nguyễn Huệ         │
│               [Xem chi tiết đơn hàng]              │
└─────────────────────────────────────────────────────┘
```

---

## 🧪 Testing

### Manual Testing Checklist
- [ ] Place order → Driver accepts → Banner appears
- [ ] Navigate between pages → Banner persists  
- [ ] Driver moves → Location updates in real-time
- [ ] Expand/collapse works smoothly
- [ ] Order delivered → Banner disappears
- [ ] Offline handling works (show "Offline" badge)
- [ ] Mobile responsive (iPhone, iPad, Desktop)
- [ ] Accessibility (keyboard nav, screen reader)

### Automated Tests
- [ ] Backend: ActiveDeliveryService tests (≥80% coverage)
- [ ] Frontend: TrackingBanner component tests
- [ ] Frontend: useActiveDeliveryOrder hook tests
- [ ] Integration: WebSocket connection tests
- [ ] E2E: Full order lifecycle with banner

---

## 📦 Deliverables

**Backend:**
- ✅ `GET /api/customer/active-delivery-order` endpoint
- ✅ Database index for performance
- ✅ Unit tests

**Frontend:**
- ✅ `TrackingBanner` component (collapsed & expanded states)
- ✅ `TrackingBannerMiniMap` component (lazy-loaded)
- ✅ `useActiveDeliveryOrder` hook (polling)
- ✅ `useTrackingBannerRealtime` hook (WebSocket)
- ✅ Responsive design (mobile, tablet, desktop)
- ✅ Accessibility (WCAG AA)
- ✅ Unit tests (≥80% coverage)

**Documentation:**
- ✅ Requirements document
- ✅ Design document
- ✅ Tasks breakdown
- ✅ This README

---

## 🔧 Configuration

### Environment Variables

```env
# Feature flag (default: false)
VITE_TRACKING_BANNER_ENABLED=true

# Vietmap key (required for mini map)
VITE_VIETMAP_TILEMAP_KEY=your_key_here
```

### Rollout Strategy

1. **Stage 1:** Deploy to staging, internal testing
2. **Stage 2:** Enable for 10% users (A/B test)
3. **Stage 3:** Monitor metrics (engagement, errors)
4. **Stage 4:** Roll out to 100%

---

## 📊 Success Metrics

- **Adoption:** ≥60% of customers interact with banner
- **Engagement:** Average 2-3 expansions per delivery
- **Support Tickets:** 20% reduction in "Where's my order?" calls
- **Performance:** Banner loads in <500ms, no page impact

---

## 🚨 Known Limitations

**MVP Scope:**
- Only 1 active delivery order per customer
- No push notifications
- No driver photo/avatar
- No chat from banner
- No offline mode (requires service worker)

**Future Enhancements (V2):**
- Push notifications when driver is close
- Voice navigation
- Multiple active orders (carousel)
- Driver chat integration

---

## 🤝 Contributing

**Before Starting:**
1. Read all 3 documents (requirements, design, tasks)
2. Check existing tracking infrastructure:
   - `web/src/pages/customer/tracking/` (reuse components)
   - `backend/src/main/java/vn/hutech/fooddelivery/tracking/` (reuse services)
3. Follow coding standards (ESLint, Prettier, Checkstyle)

**Task Assignment:**
- Pick tasks from `tasks.md` in order (follow dependencies)
- Update task checklist as you complete acceptance criteria
- Write tests before marking task complete

---

## 📞 Support

**Questions about:**
- **Requirements:** See requirements.md or ask PM
- **Design decisions:** See design.md sections
- **Implementation:** See tasks.md step-by-step guide
- **Bugs/Issues:** Create GitHub issue with "tracking-banner" label

---

## 📝 Change Log

- **2026-12-26:** Initial design documents created
  - requirements.md
  - design.md
  - tasks.md
  - README.md

---

**End of README**
