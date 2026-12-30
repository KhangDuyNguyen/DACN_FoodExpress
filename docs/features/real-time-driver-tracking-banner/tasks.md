# Tasks: Real-Time Driver Tracking Banner

**Feature:** `real-time-driver-tracking-banner`  
**Total Estimated Time:** 8-13 hours

---

## Phase 1: Backend Implementation (1-2 hours)

### Task 1.1: Create Active Delivery Order Endpoint
**ID:** `TRACK-BANNER-BE-001`  
**Estimated Time:** 1 hour  
**Priority:** High  
**Dependencies:** None

**Description:**  
Create `GET /api/customer/active-delivery-order` endpoint that returns the customer's current active delivery order if one exists.

**Acceptance Criteria:**
- [ ] Endpoint returns 200 with order data if status is `DELIVERING`
- [ ] Endpoint returns 404 if no active delivery order
- [ ] Only returns orders owned by authenticated customer
- [ ] Response matches schema in requirements.md
- [ ] Handle edge cases (multiple DELIVERING orders → return most recent)

**Files to Create/Modify:**
- `backend/src/main/java/vn/hutech/fooddelivery/order/ActiveDeliveryController.java` (new)
- `backend/src/main/java/vn/hutech/fooddelivery/order/ActiveDeliveryService.java` (new)
- `backend/src/main/java/vn/hutech/fooddelivery/order/ActiveDeliveryResponse.java` (new)
- `backend/src/main/java/vn/hutech/fooddelivery/order/OrderRepository.java` (modify - add query method)

**Implementation Steps:**
1. Add query method to OrderRepository:
   ```java
   Optional<Order> findTopByCustomerIdAndStatusOrderByCreatedAtDesc(
       Long customerId, OrderStatus status);
   ```
2. Create ActiveDeliveryResponse DTO
3. Create ActiveDeliveryService with logic to fetch order
4. Create ActiveDeliveryController with GET endpoint
5. Add Swagger documentation

---

### Task 1.2: Add Database Index for Performance
**ID:** `TRACK-BANNER-BE-002`  
**Estimated Time:** 15 minutes  
**Priority:** Medium  
**Dependencies:** None

**Description:**  
Add database index to optimize query for active delivery orders.

**Acceptance Criteria:**
- [ ] Index created on `(customer_id, status)` columns
- [ ] Query performance improved (measure with EXPLAIN)
- [ ] Migration script added

**Files to Create/Modify:**
- `backend/src/main/resources/db/migration/V[N]__add_active_delivery_index.sql` (new)

**Implementation Steps:**
1. Create Flyway migration:
   ```sql
   CREATE INDEX idx_orders_customer_delivering 
   ON orders(customer_id, status) 
   WHERE status = 'DELIVERING';
   ```
2. Test migration locally
3. Verify query uses index (EXPLAIN)

---

### Task 1.3: Write Backend Unit Tests
**ID:** `TRACK-BANNER-BE-003`  
**Estimated Time:** 30 minutes  
**Priority:** High  
**Dependencies:** TRACK-BANNER-BE-001

**Description:**  
Write unit tests for ActiveDeliveryService and ActiveDeliveryController.

**Acceptance Criteria:**
- [ ] Test: Returns active order when status is DELIVERING
- [ ] Test: Returns 404 when no active order
- [ ] Test: Returns 403 if order doesn't belong to customer
- [ ] Test: Returns most recent order if multiple DELIVERING orders exist
- [ ] Code coverage ≥80%

**Files to Create/Modify:**
- `backend/src/test/java/vn/hutech/fooddelivery/order/ActiveDeliveryServiceTest.java` (new)
- `backend/src/test/java/vn/hutech/fooddelivery/order/ActiveDeliveryControllerTest.java` (new)

---

## Phase 2: Frontend Core (2-3 hours)

### Task 2.1: Create useActiveDeliveryOrder Hook
**ID:** `TRACK-BANNER-FE-001`  
**Estimated Time:** 45 minutes  
**Priority:** High  
**Dependencies:** TRACK-BANNER-BE-001

**Description:**  
Create React hook to fetch and poll for active delivery orders.

**Acceptance Criteria:**
- [ ] Hook fetches `/api/customer/active-delivery-order`
- [ ] Polls every 15 seconds using React Query
- [ ] Returns `null` if no active order
- [ ] Stops polling when order is delivered/cancelled
- [ ] Handle loading and error states

**Files to Create/Modify:**
- `web/src/hooks/useActiveDeliveryOrder.ts` (new)
- `web/src/api/activeDelivery.ts` (new - API client)

**Implementation Steps:**
1. Create API client function:
   ```typescript
   export async function fetchActiveDeliveryOrder(signal?: AbortSignal): Promise<ActiveDeliveryOrder | null>
   ```
2. Create hook using `useQuery`:
   ```typescript
   export function useActiveDeliveryOrder() {
     const { data, isLoading, error } = useQuery({
       queryKey: ['active-delivery-order'],
       queryFn: ({ signal }) => fetchActiveDeliveryOrder(signal),
       refetchInterval: 15_000,
       retry: 2,
     })
     return { order: data, loading, error }
   }
   ```

---

### Task 2.2: Create TrackingBanner Component (Collapsed State)
**ID:** `TRACK-BANNER-FE-002`  
**Estimated Time:** 1 hour  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-001

**Description:**  
Create main TrackingBanner component with collapsed state only (no map yet).

**Acceptance Criteria:**
- [ ] Component renders when `useActiveDeliveryOrder` returns order
- [ ] Shows driver name, ETA, order code
- [ ] "View Details" button navigates to `/orders/:id/tracking`
- [ ] Expand/collapse button (▼/▲)
- [ ] Responsive design (mobile-first)
- [ ] Smooth slide-down animation on mount

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (new)
- `web/src/components/TrackingBanner/index.ts` (new - barrel export)

**Implementation Steps:**
1. Create component structure
2. Use `useActiveDeliveryOrder` hook
3. Add collapsed state UI:
   ```tsx
   <div className="fixed top-[64px] left-0 right-0 z-[900] bg-gradient-to-r from-green-50 to-green-100 border-b-2 border-green-300 shadow-md">
     <div className="container mx-auto flex items-center justify-between p-3">
       <div className="flex items-center gap-3">
         <span>🏍</span>
         <div>
           <p className="font-semibold">Đơn hàng đang đến!</p>
           <p className="text-xs text-slate-600">ETA: {eta} phút • {driverName}</p>
         </div>
       </div>
       <div className="flex gap-2">
         <Link to={`/orders/${orderId}/tracking`}>Xem chi tiết</Link>
         <button onClick={() => setExpanded(!expanded)}>▼</button>
       </div>
     </div>
   </div>
   ```
4. Add Framer Motion for slide animation

---

### Task 2.3: Integrate TrackingBanner into App Layout
**ID:** `TRACK-BANNER-FE-003`  
**Estimated Time:** 30 minutes  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-002

**Description:**  
Add TrackingBanner component to App.tsx so it appears on all pages.

**Acceptance Criteria:**
- [ ] Banner renders above page content, below navbar
- [ ] Banner persists across route changes
- [ ] Banner only shows for authenticated users
- [ ] z-index correct (above content, below modals)

**Files to Create/Modify:**
- `web/src/App.tsx` (modify - add TrackingBanner)

**Implementation Steps:**
1. Import TrackingBanner
2. Add conditional rendering:
   ```tsx
   {user && <TrackingBanner />}
   ```
3. Test navigation between pages

---

### Task 2.4: Add Expand/Collapse State Management
**ID:** `TRACK-BANNER-FE-004`  
**Estimated Time:** 30 minutes  
**Priority:** Medium  
**Dependencies:** TRACK-BANNER-FE-002

**Description:**  
Implement expand/collapse functionality with localStorage persistence.

**Acceptance Criteria:**
- [ ] Click ▼/▲ button toggles expanded state
- [ ] State persists in `localStorage`
- [ ] Smooth height animation on expand/collapse
- [ ] Mobile: Collapsed by default
- [ ] Desktop: Remember last state

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (modify)

**Implementation Steps:**
1. Add state: `const [expanded, setExpanded] = useState(() => localStorage.getItem('trackingBannerExpanded') === 'true')`
2. Save to localStorage on change:
   ```typescript
   useEffect(() => {
     localStorage.setItem('trackingBannerExpanded', String(expanded))
   }, [expanded])
   ```
3. Add CSS transition for height

---

## Phase 3: Mini Map Integration (2-3 hours)

### Task 3.1: Create TrackingBannerMiniMap Component
**ID:** `TRACK-BANNER-FE-005`  
**Estimated Time:** 1.5 hours  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-004

**Description:**  
Create mini map component that reuses VietmapStreetMap with smaller size.

**Acceptance Criteria:**
- [ ] Map renders with fixed height (150-200px)
- [ ] Shows driver marker (vehicle icon)
- [ ] Shows delivery destination marker (green pin)
- [ ] No route visualization (keep it simple)
- [ ] Lazy-loaded on expand (React.lazy)
- [ ] Fallback UI if Vietmap key missing

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBannerMiniMap.tsx` (new)

**Implementation Steps:**
1. Create component:
   ```tsx
   export default function TrackingBannerMiniMap({ 
     driverLocation, 
     deliveryLocation, 
     vehicleType 
   }: Props) {
     const tilemapKey = import.meta.env.VITE_VIETMAP_TILEMAP_KEY
     if (!tilemapKey) return <div>Map not configured</div>
     
     return (
       <div className="h-[180px] rounded-lg overflow-hidden">
         <MapContainer center={[driverLocation.lat, driverLocation.lng]} zoom={14}>
           <TileLayer url="..." />
           <CircleMarker center={driverLocation} />
           <CircleMarker center={deliveryLocation} />
         </MapContainer>
       </div>
     )
   }
   ```
2. Add lazy loading in TrackingBanner:
   ```tsx
   const MiniMap = lazy(() => import('./TrackingBannerMiniMap'))
   ```

---

### Task 3.2: Integrate Mini Map into Expanded State
**ID:** `TRACK-BANNER-FE-006`  
**Estimated Time:** 1 hour  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-005

**Description:**  
Add mini map to expanded banner state with proper layout.

**Acceptance Criteria:**
- [ ] Map shows in expanded state
- [ ] Responsive layout (side-by-side on desktop, stacked on mobile)
- [ ] Loading state while map loads
- [ ] Error boundary if map fails

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (modify)

**Implementation Steps:**
1. Add Suspense wrapper:
   ```tsx
   {expanded && (
     <Suspense fallback={<div>Loading map...</div>}>
       <MiniMap 
         driverLocation={driverLocation} 
         deliveryLocation={deliveryPoint} 
         vehicleType={driver?.vehicleType}
       />
     </Suspense>
   )}
   ```
2. Add responsive grid layout
3. Test on mobile and desktop

---

## Phase 4: WebSocket Integration (2-3 hours)

### Task 4.1: Reuse Tracking Session for Banner
**ID:** `TRACK-BANNER-FE-007`  
**Estimated Time:** 1.5 hours  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-003

**Description:**  
Integrate existing `useOrderTrackingRealtime` hook into TrackingBanner for real-time location updates.

**Acceptance Criteria:**
- [ ] Banner subscribes to WebSocket topic `/topic/orders/{orderId}/location`
- [ ] Driver marker updates in real-time
- [ ] Handle connection states (connecting, live, offline, reconnecting)
- [ ] No duplicate WebSocket connections
- [ ] Cleanup on unmount

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (modify)
- `web/src/components/TrackingBanner/useTrackingBannerRealtime.ts` (new - wrapper hook)

**Implementation Steps:**
1. Create wrapper hook:
   ```typescript
   export function useTrackingBannerRealtime(orderId: number, token: string) {
     const requests = useMemo(() => createTrackingRequests(API_URL, token), [token])
     const { state, refresh } = useOrderTrackingRealtime(orderId, 'DELIVERING', token, requests)
     return { 
       driverLocation: state.location, 
       connection: state.connection,
       refresh 
     }
   }
   ```
2. Use in TrackingBanner:
   ```tsx
   const { driverLocation, connection } = useTrackingBannerRealtime(order.orderId, token)
   ```
3. Update map when driverLocation changes

---

### Task 4.2: Add Connection Status Indicators
**ID:** `TRACK-BANNER-FE-008`  
**Estimated Time:** 45 minutes  
**Priority:** Medium  
**Dependencies:** TRACK-BANNER-FE-007

**Description:**  
Display connection status (live, offline, reconnecting) in banner.

**Acceptance Criteria:**
- [ ] "Live" indicator (green dot) when connected
- [ ] "Offline" badge when disconnected
- [ ] "Reconnecting..." when reconnecting
- [ ] Update driver location timestamp

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (modify)

**Implementation Steps:**
1. Add status indicator:
   ```tsx
   {connection === 'live' && (
     <span className="flex items-center gap-1 text-xs text-green-800">
       <span className="size-2 rounded-full bg-green-700" />
       Đang theo dõi trực tiếp
     </span>
   )}
   {connection === 'offline' && (
     <span className="text-xs text-amber-800">⚠ Offline</span>
   )}
   ```

---

### Task 4.3: Integrate ETA Updates
**ID:** `TRACK-BANNER-FE-009`  
**Estimated Time:** 30 minutes  
**Priority:** Medium  
**Dependencies:** TRACK-BANNER-FE-007

**Description:**  
Fetch and display ETA from `/api/orders/{id}/eta` endpoint.

**Acceptance Criteria:**
- [ ] ETA displayed as "X phút (Y km)"
- [ ] ETA updates every 30 seconds
- [ ] Handle missing ETA gracefully

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (modify)

**Implementation Steps:**
1. Add ETA query:
   ```typescript
   const { data: eta } = useQuery({
     queryKey: ['order-eta', orderId],
     queryFn: ({ signal }) => fetchOrderEta(orderId, signal),
     refetchInterval: 30_000,
   })
   ```
2. Display ETA in banner

---

## Phase 5: Polish & Testing (1-2 hours)

### Task 5.1: Add Animations and Transitions
**ID:** `TRACK-BANNER-FE-010`  
**Estimated Time:** 30 minutes  
**Priority:** Low  
**Dependencies:** TRACK-BANNER-FE-006

**Description:**  
Add smooth animations for banner mount/unmount and expand/collapse.

**Acceptance Criteria:**
- [ ] Slide-down animation on banner mount
- [ ] Slide-up animation on banner unmount
- [ ] Smooth height transition on expand/collapse
- [ ] 60fps performance (no jank)

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.tsx` (modify)

**Implementation Steps:**
1. Add Framer Motion AnimatePresence:
   ```tsx
   <AnimatePresence>
     {order && (
       <motion.div
         initial={{ y: -100, opacity: 0 }}
         animate={{ y: 0, opacity: 1 }}
         exit={{ y: -100, opacity: 0 }}
         transition={{ duration: 0.3 }}
       >
         {/* Banner content */}
       </motion.div>
     )}
   </AnimatePresence>
   ```

---

### Task 5.2: Responsive Design Testing
**ID:** `TRACK-BANNER-FE-011`  
**Estimated Time:** 30 minutes  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-006

**Description:**  
Test banner on mobile, tablet, and desktop viewports.

**Acceptance Criteria:**
- [ ] Mobile (<640px): Collapsed by default, stacked layout
- [ ] Tablet (640-1024px): Show thumbnail map in collapsed state
- [ ] Desktop (≥1024px): Side-by-side layout
- [ ] No horizontal scrolling
- [ ] Touch targets ≥44px

**Manual Testing:**
- [ ] iPhone SE (375px)
- [ ] iPhone 13 (390px)
- [ ] iPad (768px)
- [ ] Desktop (1280px)

---

### Task 5.3: Accessibility Audit
**ID:** `TRACK-BANNER-FE-012`  
**Estimated Time:** 30 minutes  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-011

**Description:**  
Ensure banner meets WCAG AA accessibility standards.

**Acceptance Criteria:**
- [ ] All interactive elements have ARIA labels
- [ ] Keyboard navigation works (Tab, Enter, Escape)
- [ ] Color contrast ≥4.5:1
- [ ] Screen reader announces status changes
- [ ] Focus indicators visible

**Implementation Steps:**
1. Add ARIA attributes:
   ```tsx
   <div role="banner" aria-label="Theo dõi đơn hàng đang giao">
     <button 
       aria-expanded={expanded} 
       aria-controls="banner-content"
       aria-label={expanded ? "Thu gọn banner" : "Mở rộng banner"}
     >
       {expanded ? "▲" : "▼"}
     </button>
     <div id="banner-content" aria-live="polite">
       {/* Real-time updates */}
     </div>
   </div>
   ```
2. Test with screen reader (VoiceOver/NVDA)
3. Test keyboard navigation

---

### Task 5.4: Write Frontend Unit Tests
**ID:** `TRACK-BANNER-FE-013`  
**Estimated Time:** 1 hour  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-012

**Description:**  
Write unit tests for TrackingBanner component and hooks.

**Acceptance Criteria:**
- [ ] Test: Banner renders when active order exists
- [ ] Test: Banner hides when no active order
- [ ] Test: Expand/collapse works
- [ ] Test: WebSocket connection updates driver location
- [ ] Test: Navigate to tracking page on click
- [ ] Code coverage ≥80%

**Files to Create/Modify:**
- `web/src/components/TrackingBanner/TrackingBanner.spec.tsx` (new)
- `web/src/hooks/useActiveDeliveryOrder.spec.ts` (new)

**Implementation Steps:**
1. Test hook:
   ```typescript
   it('should fetch active delivery order', async () => {
     const { result } = renderHook(() => useActiveDeliveryOrder())
     await waitFor(() => expect(result.current.order).toBeDefined())
   })
   ```
2. Test component:
   ```typescript
   it('should render banner when order is delivering', () => {
     render(<TrackingBanner />)
     expect(screen.getByText(/đang giao/i)).toBeInTheDocument()
   })
   ```

---

### Task 5.5: Integration Testing
**ID:** `TRACK-BANNER-TEST-001`  
**Estimated Time:** 30 minutes  
**Priority:** High  
**Dependencies:** TRACK-BANNER-FE-013

**Description:**  
Test full banner lifecycle with real API and WebSocket.

**Manual Test Scenarios:**
1. **Happy Path:**
   - [ ] Place order
   - [ ] Driver accepts → banner appears
   - [ ] Navigate between pages → banner persists
   - [ ] Driver moves → location updates in real-time
   - [ ] Order delivered → banner disappears

2. **Error Handling:**
   - [ ] Network offline → show offline badge
   - [ ] WebSocket disconnects → auto-reconnect
   - [ ] Token expired → show error message

3. **Edge Cases:**
   - [ ] Multiple tabs → no duplicate connections
   - [ ] Rapid expand/collapse → no visual glitches

---

### Task 5.6: Add Feature Flag
**ID:** `TRACK-BANNER-DEPLOY-001`  
**Estimated Time:** 15 minutes  
**Priority:** High  
**Dependencies:** None

**Description:**  
Add environment variable feature flag for gradual rollout.

**Acceptance Criteria:**
- [ ] Banner only renders if `VITE_TRACKING_BANNER_ENABLED=true`
- [ ] Default to `false` for safety
- [ ] Easy to toggle in production

**Files to Create/Modify:**
- `web/.env.example` (modify - add VITE_TRACKING_BANNER_ENABLED)
- `web/src/components/TrackingBanner/index.ts` (modify - add feature flag check)

**Implementation Steps:**
1. Add to `.env.example`:
   ```
   VITE_TRACKING_BANNER_ENABLED=false
   ```
2. Wrap component:
   ```typescript
   const ENABLED = import.meta.env.VITE_TRACKING_BANNER_ENABLED === 'true'
   export default function TrackingBanner() {
     if (!ENABLED) return null
     return <TrackingBannerImpl />
   }
   ```

---

## Summary

**Total Tasks:** 21  
**Total Estimated Time:** 8-13 hours

**Task Breakdown by Phase:**
- Phase 1 (Backend): 3 tasks, 1-2 hours
- Phase 2 (Frontend Core): 4 tasks, 2-3 hours
- Phase 3 (Mini Map): 2 tasks, 2-3 hours
- Phase 4 (WebSocket): 3 tasks, 2-3 hours
- Phase 5 (Polish & Testing): 6 tasks, 1-2 hours
- Deployment: 1 task, 15 minutes

**Critical Path:**
1. TRACK-BANNER-BE-001 (Backend endpoint)
2. TRACK-BANNER-FE-001 (Hook)
3. TRACK-BANNER-FE-002 (Banner component)
4. TRACK-BANNER-FE-003 (Integration)
5. TRACK-BANNER-FE-007 (WebSocket)
6. TRACK-BANNER-FE-013 (Testing)

**Suggested Order:**
Day 1: Backend (Tasks 1.1-1.3) + Frontend Core (Tasks 2.1-2.4)  
Day 2: Mini Map (Tasks 3.1-3.2) + WebSocket (Tasks 4.1-4.3)  
Day 3: Polish & Testing (Tasks 5.1-5.6)

---

**End of Tasks Document**
