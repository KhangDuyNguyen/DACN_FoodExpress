# Design Document: Real-Time Driver Tracking Banner

**Feature Name:** `real-time-driver-tracking-banner`  
**Created:** 2026-12-26  
**Status:** Design Phase

---

## 1. Overview

### 1.1 Feature Description
Add a **persistent banner at the top of the page** that displays real-time driver location and order status when a customer has an active delivery order. The banner should be visible across all pages while the order is in progress.

### 1.2 User Story
- **As a customer**, when I place an order and a driver accepts it
- **I want** to see a tracking banner at the top of every page
- **So that** I can monitor my order status and driver location without staying on the tracking page

### 1.3 Key Requirements
✅ Show banner when order status is `DELIVERING`  
✅ Display driver's current location on a mini-map  
✅ Show estimated arrival time (ETA)  
✅ Update location in real-time via WebSocket  
✅ Persist across page navigation  
✅ Collapsible/expandable for better UX  
✅ Click banner to go to full tracking page  
✅ Auto-hide when order is delivered or cancelled

---

## 2. System Architecture

### 2.1 Component Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     App.tsx (Root)                          │
│  ┌───────────────────────────────────────────────────────┐  │
│  │         <TrackingBanner /> (New Component)            │  │
│  │  - Checks for active delivery orders                  │  │
│  │  - Subscribes to WebSocket updates                    │  │
│  │  - Displays mini map + ETA + order info               │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
│  ┌───────────────────────────────────────────────────────┐  │
│  │              Existing Routes/Pages                     │  │
│  │  - Home, Restaurant List, Cart, Checkout, etc.        │  │
│  └───────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### 2.2 New Components

#### **1. `TrackingBanner.tsx`** (Main component)
- Fetches active delivery orders from API
- Renders banner if order status is `DELIVERING`
- Manages expanded/collapsed state
- Links to full tracking page

#### **2. `TrackingBannerMiniMap.tsx`** (Mini map view)
- Smaller version of VietmapStreetMap
- Shows driver marker + delivery point
- No route visualization (keep it simple)
- Fixed height (150-200px)

#### **3. `useActiveDeliveryOrder.ts`** (Hook)
- Fetches current user's active delivery order
- Polls every 10-15 seconds
- Returns `null` if no active order

#### **4. `TrackingBannerContext.tsx`** (Optional)
- Global context to share tracking state
- Prevents duplicate WebSocket connections
- Reuses existing tracking session if on tracking page

---

## 3. UI/UX Design

### 3.1 Banner States

#### **Collapsed State** (Default)
```
┌──────────────────────────────────────────────────────────────┐
│ 🏍️  Đơn hàng đang đến! • ETA: 15 phút • Xem chi tiết  [▼]   │
└──────────────────────────────────────────────────────────────┘
```

#### **Expanded State**
```
┌──────────────────────────────────────────────────────────────┐
│ 🏍️  Đơn hàng đang đến!                              [▲]     │
│ ┌────────────┐                                                │
│ │            │  • Tài xế: Nguyễn Văn A                       │
│ │  Mini Map  │  • ETA: 15 phút (3.2 km)                      │
│ │            │  • Mã đơn: #FE12345                           │
│ └────────────┘  • Giao đến: 123 Nguyễn Huệ, Q1              │
│                                                               │
│                 [Xem chi tiết đơn hàng] [Thu gọn]            │
└──────────────────────────────────────────────────────────────┘
```

### 3.2 Visual Design
- **Position:** Fixed at top, below navbar
- **z-index:** High (e.g., 900) but below modals
- **Background:** Green gradient (`bg-gradient-to-r from-green-50 to-green-100`)
- **Border:** `border-b-2 border-green-300`
- **Height:** 
  - Collapsed: 48-56px
  - Expanded: 200-250px
- **Animation:** Smooth slide-down on mount, slide-up on unmount
- **Shadow:** `shadow-md` for depth

### 3.3 Responsive Design
- **Mobile (<640px):** 
  - Collapsed by default
  - Mini map hidden in collapsed state
  - Full-width layout
- **Tablet/Desktop (≥640px):**
  - Show mini map thumbnail in collapsed state
  - Side-by-side layout (map left, info right)

---

## 4. API Design

### 4.1 New Endpoint: Get Active Delivery Order

**GET** `/api/customer/active-delivery-order`

**Headers:**
```
Authorization: Bearer <token>
```

**Response (200 OK):**
```json
{
  "orderId": 12345,
  "code": "FE12345",
  "status": "DELIVERING",
  "driver": {
    "name": "Nguyễn Văn A",
    "phone": "0912345678",
    "vehicleType": "MOTORBIKE",
    "licensePlate": "59A-12345"
  },
  "deliveryAddress": "123 Nguyễn Huệ, Quận 1, TP.HCM",
  "restaurantName": "Bếp Việt",
  "eta": {
    "minutes": 15,
    "distanceKm": 3.2
  }
}
```

**Response (404 Not Found):** No active delivery order
```json
{
  "status": 404,
  "message": "Không có đơn hàng đang giao"
}
```

### 4.2 Reuse Existing WebSocket
- **Topic:** `/topic/orders/{orderId}/location` (already exists)
- **Message Format:** Same as existing tracking
- TrackingBanner subscribes to same WebSocket as OrderTrackingPanel

### 4.3 Reuse Existing Endpoints
- **GET** `/api/orders/{id}/tracking/snapshot` - Get current location
- **GET** `/api/orders/{id}/eta` - Get ETA

---

## 5. Database Schema

### 5.1 No New Tables Required
✅ Reuse existing `orders`, `order_tracking_locations` tables

### 5.2 Query Optimization
Add index if not exists:
```sql
CREATE INDEX idx_orders_customer_delivering 
ON orders(customer_id, status) 
WHERE status = 'DELIVERING';
```

---

## 6. State Management

### 6.1 Component State
```typescript
interface TrackingBannerState {
  orderId: number | null
  expanded: boolean
  driverLocation: { lat: number; lng: number } | null
  eta: { minutes: number; distanceKm: number } | null
  wsConnection: 'connecting' | 'live' | 'offline'
}
```

### 6.2 Local Storage
Store collapsed/expanded preference:
```typescript
localStorage.setItem('trackingBannerExpanded', 'true' | 'false')
```

---

## 7. WebSocket Integration

### 7.1 Connection Strategy
1. **On Banner Mount:**
   - Fetch active delivery order
   - If exists, subscribe to WebSocket topic
2. **On Location Update:**
   - Update driver marker on mini map
   - Refresh ETA if needed (throttle to 30s)
3. **On Banner Unmount:**
   - Unsubscribe from WebSocket
   - Cleanup subscriptions

### 7.2 Connection Reuse
If user is on `/orders/:id/tracking` page:
- **Don't create duplicate WebSocket connection**
- Share connection via Context or singleton pattern

---

## 8. Performance Considerations

### 8.1 Lazy Loading
- Mini map component loaded only when banner is expanded
- Use `React.lazy()` and `Suspense`

### 8.2 Polling Frequency
- Check for active order every **15 seconds** (not 10s to reduce load)
- Stop polling when order is not `DELIVERING`

### 8.3 WebSocket Optimization
- Reuse existing `@stomp/stompjs` client
- One connection per order (not per component)
- Auto-reconnect with exponential backoff (already implemented)

### 8.4 Bundle Size
- Vietmap SDK already loaded
- No additional map libraries needed

---

## 9. Security & Privacy

### 9.1 Authorization
✅ Backend verifies customer owns the order  
✅ JWT token required for WebSocket connection  
✅ Driver location only shown for customer's active orders

### 9.2 Rate Limiting
✅ Reuse existing rate limits from OrderTrackingService  
✅ No additional rate limiting needed

---

## 10. Error Handling

### 10.1 Error Scenarios

| Error | Handling |
|-------|----------|
| No active order | Don't render banner |
| WebSocket connection failed | Show "Offline" badge, retry |
| Token expired | Show "Session expired" message |
| Driver location unavailable | Show last known location |
| Map API key missing | Hide map, show text-only info |

### 10.2 Fallback UI
If mini map fails to load:
- Show text-only info (ETA, driver name, address)
- Provide "View Full Map" button

---

## 11. Testing Strategy

### 11.1 Unit Tests
- `useActiveDeliveryOrder.spec.ts` - Hook logic
- `TrackingBanner.spec.tsx` - Component rendering
- `TrackingBannerMiniMap.spec.tsx` - Map component

### 11.2 Integration Tests
- WebSocket message handling
- Polling and state updates
- Expand/collapse interactions

### 11.3 E2E Tests (Playwright)
- Place order → Driver accepts → Banner appears
- Navigate between pages → Banner persists
- Order delivered → Banner disappears

### 11.4 Manual Testing Checklist
- [ ] Banner shows when order is DELIVERING
- [ ] Real-time location updates work
- [ ] ETA displays correctly
- [ ] Expand/collapse works
- [ ] Click banner navigates to tracking page
- [ ] Banner hides when order is DELIVERED/CANCELLED
- [ ] Works on mobile/tablet/desktop
- [ ] Offline handling works

---

## 12. Implementation Plan

### Phase 1: Backend (1-2 hours)
1. Create `GET /api/customer/active-delivery-order` endpoint
2. Add query method in repository
3. Write unit tests

### Phase 2: Frontend Core (2-3 hours)
1. Create `useActiveDeliveryOrder` hook
2. Create `TrackingBanner` component (collapsed state)
3. Add banner to App.tsx layout
4. Test polling and state management

### Phase 3: Mini Map (2-3 hours)
1. Create `TrackingBannerMiniMap` component
2. Reuse VietmapStreetMap with smaller props
3. Add expand/collapse functionality
4. Test responsive design

### Phase 4: WebSocket Integration (2-3 hours)
1. Integrate existing tracking session
2. Subscribe to driver location updates
3. Handle connection states (live/offline/reconnecting)
4. Test real-time updates

### Phase 5: Polish & Testing (1-2 hours)
1. Add animations (slide-in/out)
2. Responsive design testing
3. Error handling
4. Accessibility (ARIA labels, keyboard navigation)

**Total Estimated Time:** 8-13 hours

---

## 13. Dependencies

### 13.1 Existing Dependencies (Reuse)
✅ `@stomp/stompjs` - WebSocket client  
✅ `react-leaflet` - Map rendering  
✅ `@tanstack/react-query` - Data fetching  
✅ Vietmap SDK - Already configured

### 13.2 New Dependencies
❌ None required!

---

## 14. Accessibility (a11y)

### 14.1 ARIA Attributes
```tsx
<div role="banner" aria-label="Theo dõi đơn hàng đang giao">
  <button aria-expanded={expanded} aria-controls="tracking-banner-content">
    Xem chi tiết
  </button>
  <div id="tracking-banner-content" aria-live="polite">
    {/* Real-time updates */}
  </div>
</div>
```

### 14.2 Keyboard Navigation
- `Tab` to focus banner
- `Enter/Space` to expand/collapse
- `Escape` to collapse when expanded

---

## 15. Deployment & Rollout

### 15.1 Feature Flag
```typescript
const TRACKING_BANNER_ENABLED = import.meta.env.VITE_TRACKING_BANNER_ENABLED === 'true'
```

### 15.2 Rollout Plan
1. **Stage 1:** Deploy to staging, internal testing
2. **Stage 2:** Enable for 10% users (A/B test)
3. **Stage 3:** Monitor metrics (engagement, errors)
4. **Stage 4:** Roll out to 100% if successful

### 15.3 Monitoring
- Track banner impression rate
- Track expand/collapse interactions
- Monitor WebSocket connection errors
- Measure page load impact

---

## 16. Future Enhancements (Out of Scope)

🔮 **V2 Features:**
- Push notifications when driver is close
- Voice navigation ("Driver is 2 minutes away")
- Multiple active orders (show carousel)
- Driver photo in banner
- Chat with driver from banner
- Order modification from banner

---

## 17. Open Questions

1. ❓ Should banner show for `READY_FOR_PICKUP` status too?
   - **Decision:** No, only `DELIVERING`
2. ❓ What if user has multiple active delivery orders?
   - **Decision:** Show the most recent one
3. ❓ Should banner be dismissible?
   - **Decision:** No, only collapsible. Auto-hide when delivered.

---

## 18. References

### Existing Codebase
- `web/src/pages/customer/OrderTracking.tsx` - Full tracking page
- `web/src/pages/customer/tracking/OrderTrackingPanel.tsx` - Map panel
- `web/src/pages/customer/tracking/useOrderTrackingRealtime.ts` - WebSocket hook
- `backend/src/main/java/vn/hutech/fooddelivery/tracking/` - Tracking backend

### Design Inspiration
- Grab: Persistent bottom sheet for active rides
- Uber Eats: Top banner with driver photo + ETA
- Shopee: Order tracking banner in app

---

**End of Design Document**
