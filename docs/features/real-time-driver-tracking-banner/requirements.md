# Requirements: Real-Time Driver Tracking Banner

**Feature Name:** `real-time-driver-tracking-banner`  
**Priority:** High  
**Complexity:** Medium  
**Estimated Effort:** 8-13 hours

---

## 1. Business Requirements

### 1.1 Problem Statement
Currently, customers must stay on the `/orders/:id/tracking` page to monitor their delivery status. If they navigate away (e.g., to browse more restaurants or check other orders), they lose visibility of their active delivery.

### 1.2 Business Goals
- **Increase engagement:** Keep customers engaged while waiting for delivery
- **Reduce support calls:** Customers can self-serve delivery status
- **Improve UX:** Provide at-a-glance tracking without page-switching
- **Competitive parity:** Match features from Grab, Uber Eats, etc.

### 1.3 Success Metrics
- **Adoption:** ≥60% of customers interact with banner during delivery
- **Engagement:** Average 2-3 banner expansions per delivery
- **Retention:** 20% reduction in "Where's my order?" support tickets
- **Performance:** Banner loads in <500ms, no negative impact on page speed

---

## 2. User Requirements

### 2.1 Target Users
- **Primary:** Customers with active delivery orders (status = `DELIVERING`)
- **Secondary:** Customers checking order history or browsing restaurants

### 2.2 User Stories

#### **US-1: See Banner When Order is Being Delivered**
**As a** customer with an active delivery  
**I want** to see a banner at the top of every page  
**So that** I know my order is on the way without navigating to the tracking page

**Acceptance Criteria:**
- Banner appears when order status is `DELIVERING`
- Banner persists across all pages (Home, Restaurant List, Cart, etc.)
- Banner auto-hides when order is `DELIVERED` or `CANCELLED`

---

#### **US-2: View Real-Time Driver Location**
**As a** customer  
**I want** to see the driver's current location on a map  
**So that** I know how close they are

**Acceptance Criteria:**
- Mini map shows driver's marker
- Driver location updates in real-time (via WebSocket)
- Map shows delivery destination marker
- "Live" indicator when connection is active

---

#### **US-3: Check Estimated Arrival Time**
**As a** customer  
**I want** to see when my order will arrive  
**So that** I can plan accordingly

**Acceptance Criteria:**
- ETA displayed prominently (e.g., "15 phút")
- ETA updates as driver gets closer
- Distance to destination shown (e.g., "3.2 km")

---

#### **US-4: Expand/Collapse Banner**
**As a** customer  
**I want** to collapse the banner when I don't need details  
**So that** I have more screen space for browsing

**Acceptance Criteria:**
- Banner starts collapsed by default (mobile)
- Click to expand/collapse
- State persists in localStorage
- Smooth animation on expand/collapse

---

#### **US-5: Navigate to Full Tracking Page**
**As a** customer  
**I want** to click the banner to see full tracking details  
**So that** I can get more information about my order

**Acceptance Criteria:**
- Click banner → Navigate to `/orders/:id/tracking`
- "View Details" button clearly visible
- Link works on mobile and desktop

---

## 3. Functional Requirements

### 3.1 Core Features

#### **FR-1: Active Order Detection**
- System polls `/api/customer/active-delivery-order` every 15 seconds
- If `status == DELIVERING`, show banner
- If no active order or status changes, hide banner

#### **FR-2: Real-Time Location Updates**
- Subscribe to WebSocket topic `/topic/orders/{orderId}/location`
- Update driver marker on map when new location received
- Handle connection states: connecting, live, offline, reconnecting

#### **FR-3: ETA Display**
- Fetch ETA from `/api/orders/{id}/eta`
- Display minutes and distance
- Refresh ETA every 30 seconds (throttled)

#### **FR-4: Mini Map Rendering**
- Reuse VietmapStreetMap component
- Show driver marker (vehicle icon based on type)
- Show delivery destination marker (green pin)
- Fixed height: 150-200px
- No route visualization (keep it simple)

#### **FR-5: Expand/Collapse**
- Collapsed: Show one-line summary (driver name, ETA, "View Details")
- Expanded: Show mini map + full details
- Toggle button with ▼/▲ icon
- Save preference to `localStorage`

#### **FR-6: Navigation**
- Click banner body → Go to full tracking page
- Click "Thu gọn" button → Collapse (don't navigate)

---

### 3.2 Non-Functional Requirements

#### **NFR-1: Performance**
- Banner loads in <500ms
- WebSocket connection reuse (no duplicate connections)
- Mini map lazy-loaded on expand
- No impact on existing page load times

#### **NFR-2: Responsiveness**
- Mobile (<640px): Collapsed by default, stack layout
- Tablet (640-1024px): Show thumbnail map in collapsed state
- Desktop (≥1024px): Side-by-side layout

#### **NFR-3: Accessibility**
- ARIA labels for screen readers
- Keyboard navigation (Tab, Enter, Escape)
- Color contrast meets WCAG AA standards
- Focus indicators visible

#### **NFR-4: Browser Support**
- Chrome/Edge (last 2 versions)
- Safari (last 2 versions)
- Firefox (last 2 versions)
- Mobile Safari (iOS 14+)

#### **NFR-5: Error Handling**
- Graceful degradation if map API fails
- Show text-only fallback if Vietmap key missing
- Handle WebSocket disconnections
- Retry logic for failed requests

---

## 4. Data Requirements

### 4.1 API Contract

#### **New Endpoint:** `GET /api/customer/active-delivery-order`
**Response Schema:**
```typescript
{
  orderId: number
  code: string              // e.g., "FE12345"
  status: "DELIVERING"
  driver: {
    name: string
    phone: string
    vehicleType: "MOTORBIKE" | "BICYCLE" | "CAR"
    licensePlate: string | null
  } | null
  deliveryAddress: string
  restaurantName: string
  eta: {
    minutes: number
    distanceKm: number
  } | null
}
```

#### **Reused Endpoints:**
- `GET /api/orders/{id}/tracking/snapshot` - Current location snapshot
- `GET /api/orders/{id}/eta` - Detailed ETA
- WebSocket `/topic/orders/{orderId}/location` - Real-time updates

---

## 5. UI Requirements

### 5.1 Visual Design Specs
- **Colors:**
  - Background: `bg-gradient-to-r from-green-50 to-green-100`
  - Border: `border-b-2 border-green-300`
  - Text: `text-slate-900`, `text-slate-700`
  - Live indicator: `bg-green-700` dot
- **Spacing:**
  - Padding: `p-3 sm:p-4`
  - Gap: `gap-3`
- **Typography:**
  - Title: `text-sm font-semibold`
  - ETA: `text-lg font-bold`
  - Details: `text-xs text-slate-600`

### 5.2 Layout States

#### **Collapsed (Mobile):**
```
┌────────────────────────────────────────────┐
│ 🏍 Đang giao • ETA: 15 phút [Xem] [▼]     │
└────────────────────────────────────────────┘
```

#### **Expanded (Desktop):**
```
┌────────────────────────────────────────────────────────┐
│ 🏍 Đơn hàng đang đến!                          [▲]    │
│ ┌──────────┐  • Tài xế: Nguyễn Văn A                  │
│ │ Mini Map │  • ETA: 15 phút (3.2 km)                 │
│ │          │  • Mã đơn: #FE12345                      │
│ └──────────┘  • Giao đến: 123 Nguyễn Huệ             │
│               [Xem chi tiết đơn hàng]                  │
└────────────────────────────────────────────────────────┘
```

---

## 6. Security & Privacy Requirements

### 6.1 Authorization
- **SR-1:** Only show banner if user is authenticated
- **SR-2:** Backend verifies `customer_id` matches order owner
- **SR-3:** JWT token required for WebSocket connection
- **SR-4:** Driver personal info (phone) only shown if order is active

### 6.2 Data Privacy
- **SR-5:** Driver location data not cached after delivery
- **SR-6:** No tracking data persisted in localStorage
- **SR-7:** WebSocket messages encrypted (WSS in production)

---

## 7. Testing Requirements

### 7.1 Test Coverage
- Unit tests: ≥80% coverage for hooks and components
- Integration tests: WebSocket and polling logic
- E2E tests: Happy path (order → delivering → banner → delivered)

### 7.2 Test Scenarios

#### **Scenario 1: Banner Lifecycle**
1. Customer places order
2. Driver accepts → status = `DELIVERING`
3. Banner appears on all pages
4. Driver delivers → status = `DELIVERED`
5. Banner disappears

#### **Scenario 2: Real-Time Updates**
1. Banner shows driver at location A
2. Driver moves to location B
3. WebSocket sends update
4. Banner updates marker to location B

#### **Scenario 3: Offline Handling**
1. Banner is live
2. Network goes offline
3. Banner shows "Offline" badge
4. Network reconnects
5. Banner resumes real-time updates

#### **Scenario 4: Multiple Tabs**
1. Customer opens 2 tabs
2. Only 1 WebSocket connection created
3. Both tabs show same state
4. Close tab → cleanup subscription

---

## 8. Constraints & Assumptions

### 8.1 Constraints
- **C-1:** Vietmap API key must be configured (`VITE_VIETMAP_TILEMAP_KEY`)
- **C-2:** WebSocket infrastructure must be healthy
- **C-3:** Customer must have GPS coordinates in order
- **C-4:** Only 1 active delivery order per customer (MVP)

### 8.2 Assumptions
- **A-1:** Customers have stable internet connection
- **A-2:** Driver app sends location updates every 5-10 seconds
- **A-3:** Existing tracking infrastructure is reliable
- **A-4:** Customers primarily use mobile devices

---

## 9. Out of Scope (Future Work)

The following are **NOT** included in this feature:
- ❌ Push notifications when driver is close
- ❌ Voice announcements
- ❌ Driver photo/avatar
- ❌ Chat with driver from banner
- ❌ Support for multiple active orders
- ❌ Order modification from banner
- ❌ Offline mode (requires service worker)

---

## 10. Dependencies

### 10.1 Technical Dependencies
- WebSocket infrastructure (`/ws` endpoint)
- Vietmap SDK and tilemap key
- ETA prediction service (AI backend)
- Order tracking database tables

### 10.2 Team Dependencies
- **Frontend Team:** Implement React components
- **Backend Team:** Create active order endpoint
- **QA Team:** Test scenarios, regression testing
- **DevOps:** Deploy feature flag

---

## 11. Acceptance Criteria (Definition of Done)

✅ **Backend:**
- [ ] `GET /api/customer/active-delivery-order` endpoint created
- [ ] Query optimized with database index
- [ ] Unit tests pass (≥80% coverage)

✅ **Frontend:**
- [ ] `TrackingBanner` component renders correctly
- [ ] `useActiveDeliveryOrder` hook polls every 15s
- [ ] WebSocket integration works
- [ ] Mini map displays driver location
- [ ] Expand/collapse functionality works
- [ ] Responsive design tested (mobile, tablet, desktop)
- [ ] Unit tests pass (≥80% coverage)

✅ **Integration:**
- [ ] Banner appears when order is DELIVERING
- [ ] Real-time location updates work
- [ ] ETA displays correctly
- [ ] Banner hides when order is DELIVERED/CANCELLED
- [ ] No duplicate WebSocket connections

✅ **Testing:**
- [ ] All unit tests pass
- [ ] E2E tests pass (happy path + error scenarios)
- [ ] Manual QA checklist completed
- [ ] Accessibility audit passed (WCAG AA)

✅ **Deployment:**
- [ ] Feature flag configured
- [ ] Deployed to staging
- [ ] Smoke tests passed
- [ ] Ready for production rollout

---

**End of Requirements Document**
