# Comprehensive UI/UX Improvements - Requirements Document

**Feature:** Toàn diện cải thiện UI/UX cho FoodExpress Customer App  
**Created:** 2025-01-26  
**Status:** Requirements Phase  
**Priority:** High  
**Type:** Enhancement

---

## 1. Executive Summary

### 1.1 Business Objective
Nâng cấp toàn diện giao diện và trải nghiệm người dùng của FoodExpress customer app để tăng conversion rate, giảm bounce rate, và cải thiện satisfaction score.

### 1.2 Target Users
- **Primary**: Khách hàng đặt đồ ăn qua web (mobile + desktop)
- **Secondary**: Người dùng mới chưa từng dùng app
- **Tertiary**: Người khuyết tật cần accessibility support

### 1.3 Business Impact
- **Revenue**: Tăng conversion rate 20% → tăng doanh thu 15-20%
- **Retention**: Giảm bounce rate 15% → tăng user retention
- **Satisfaction**: Tăng user satisfaction score từ 3.8 lên 4.5/5
- **Support Cost**: Giảm 30% support tickets liên quan đến UX issues

---

## 2. User Stories

### Epic 1: Design System Foundation

#### US-1.1: Consistent Color Palette
**As a** user  
**I want** to see consistent colors across all pages  
**So that** the app feels cohesive and professional

**Acceptance Criteria:**
- [ ] Primary green color (#16a34a) used consistently for all CTAs
- [ ] Semantic colors (success, error, warning, info) follow standard conventions
- [ ] All text meets WCAG AA contrast ratios (4.5:1 for normal text, 3:1 for large text)
- [ ] Color palette documented in theme.ts with all variants (50-900)

**Priority:** High  
**Story Points:** 3

---

#### US-1.2: Unified Typography System
**As a** user  
**I want** text to be readable and consistent in size/weight  
**So that** I can easily scan and understand content

**Acceptance Criteria:**
- [ ] Font sizes range from 10px (badges) to 48px (hero headings)
- [ ] Minimum font size on mobile is 16px to prevent zoom on iOS
- [ ] Headings use font-weight 700-900, body uses 400-500
- [ ] Line heights appropriate for readability (1.5 for body, 1.1-1.25 for headings)
- [ ] Typography scale documented in theme.ts

**Priority:** High  
**Story Points:** 2

---

#### US-1.3: Spacing System
**As a** developer  
**I want** a consistent spacing system  
**So that** layouts are uniform and predictable

**Acceptance Criteria:**
- [ ] 4px base grid implemented (multiples of 4: 4, 8, 12, 16, 24, 32...)
- [ ] Spacing tokens available in theme.ts
- [ ] Common patterns documented (tight: 4-8px, default: 12-16px, loose: 24-32px)
- [ ] All pages use spacing tokens instead of arbitrary values

**Priority:** Medium  
**Story Points:** 2

---

### Epic 2: Component Library

#### US-2.1: Reusable Button Component
**As a** developer  
**I want** a standardized Button component with variants  
**So that** all buttons look and behave consistently

**Acceptance Criteria:**
- [ ] Button variants: primary, secondary, ghost, danger
- [ ] Button sizes: small (32px), medium (40px), large (48px)
- [ ] States: default, hover, active, focus, disabled, loading
- [ ] Minimum touch target 44x44px on mobile
- [ ] Keyboard accessible (Enter/Space to activate)
- [ ] Loading state shows spinner and disables interaction
- [ ] Focus indicator visible (3px outline, 2px offset)

**Priority:** High  
**Story Points:** 5

**Example Usage:**
```tsx
<Button variant="primary" size="medium" onClick={handleClick}>
  Đặt hàng
</Button>
```

---

#### US-2.2: Form Input Components
**As a** user  
**I want** form inputs that clearly show errors and validation  
**So that** I know what to fix when I make mistakes

**Acceptance Criteria:**
- [ ] Input types: text, email, tel, password, textarea, select
- [ ] States: default, focus, error, disabled, read-only
- [ ] Error messages show below input with red text + icon
- [ ] Focus state shows colored border + ring
- [ ] Labels associated with inputs (htmlFor/id)
- [ ] Helper text displays below input when no error
- [ ] Required fields marked with asterisk
- [ ] Password inputs have show/hide toggle

**Priority:** High  
**Story Points:** 8

---

#### US-2.3: Card Components
**As a** user  
**I want** cards to have consistent styling and hover effects  
**So that** I know which items are clickable

**Acceptance Criteria:**
- [ ] Card variants: restaurant card, dish card, order card
- [ ] Hover effect: lift up 4px + shadow increase
- [ ] Loading state: skeleton with pulse animation
- [ ] Image aspect ratios consistent (16:10 for restaurants, 1:1 for dishes)
- [ ] All cards have border-radius 16-20px
- [ ] Touch-friendly: entire card is tappable area

**Priority:** High  
**Story Points:** 8

---

#### US-2.4: Loading States
**As a** user  
**I want** to see loading indicators when data is fetching  
**So that** I know the app is working and not frozen

**Acceptance Criteria:**
- [ ] Skeleton loaders for cards (restaurant, dish, order)
- [ ] Spinner for button loading states
- [ ] Shimmer animation for skeleton loaders
- [ ] Loading text: "Đang tải..." where appropriate
- [ ] aria-busy="true" for screen readers
- [ ] Minimum display time 300ms to prevent flashing

**Priority:** High  
**Story Points:** 5

---

#### US-2.5: Empty States
**As a** user  
**I want** friendly empty state messages  
**So that** I know what to do when there's no data

**Acceptance Criteria:**
- [ ] Empty states for: empty cart, no orders, no addresses, no search results
- [ ] Each empty state has: emoji/icon, heading, description, CTA button
- [ ] CTA button links to relevant action (e.g., "Khám phá quán ngon" for empty cart)
- [ ] Friendly, encouraging tone in copy
- [ ] Centered layout with max-width constraint

**Priority:** Medium  
**Story Points:** 3

---

#### US-2.6: Error States
**As a** user  
**I want** clear error messages when something goes wrong  
**So that** I understand the problem and know how to fix it

**Acceptance Criteria:**
- [ ] Inline errors for form validation (below input, red text)
- [ ] Page-level errors for API failures (centered with retry button)
- [ ] Toast notifications for quick feedback (success, error, warning, info)
- [ ] Error messages in Vietnamese, user-friendly language
- [ ] Avoid technical jargon (e.g., "Không thể kết nối" instead of "Network error 500")
- [ ] Retry button available for recoverable errors

**Priority:** High  
**Story Points:** 5

---

#### US-2.7: Modal/Dialog System
**As a** user  
**I want** modals to be easy to open, close, and navigate  
**So that** I can focus on the task without confusion

**Acceptance Criteria:**
- [ ] Modal opens with fade + slide animation (200ms)
- [ ] Backdrop darkens background (gray-900/50)
- [ ] Close button in top-right corner (X icon)
- [ ] ESC key closes modal
- [ ] Click outside modal closes it (unless specified otherwise)
- [ ] Focus trapped inside modal while open
- [ ] Scrollable content if modal exceeds viewport height
- [ ] Mobile: full-screen on small devices

**Priority:** High  
**Story Points:** 5

---

#### US-2.8: Toast Notification System
**As a** user  
**I want** brief notifications for actions I take  
**So that** I get immediate feedback without disrupting my flow

**Acceptance Criteria:**
- [ ] Toast types: success, error, warning, info
- [ ] Auto-dismiss after 5 seconds (configurable)
- [ ] Manual dismiss via close button
- [ ] Multiple toasts stack vertically
- [ ] Slide-in animation from right
- [ ] Max 3 toasts visible at once (oldest disappears)
- [ ] Position: bottom-right on desktop, top-center on mobile

**Priority:** High  
**Story Points:** 5

---

### Epic 3: Responsive Design

#### US-3.1: Mobile-First Layout
**As a** mobile user  
**I want** the app to look great and work smoothly on my phone  
**So that** I can order food easily on the go

**Acceptance Criteria:**
- [ ] All pages responsive from 320px to 2560px viewport width
- [ ] Touch targets minimum 44x44px
- [ ] Text inputs minimum 16px font size to prevent iOS zoom
- [ ] Single-column layout on mobile (< 640px)
- [ ] 2-column grid on tablet (640-1023px)
- [ ] 3-4 column grid on desktop (>= 1024px)
- [ ] Horizontal scrolling only where intentional (e.g., cuisine filter)

**Priority:** Critical  
**Story Points:** 13

---

#### US-3.2: Touch-Friendly Interactions
**As a** mobile user  
**I want** buttons and links to be easy to tap  
**So that** I don't accidentally tap the wrong thing

**Acceptance Criteria:**
- [ ] All interactive elements minimum 44x44px
- [ ] Adequate spacing between adjacent tap targets (min 8px)
- [ ] Active state visual feedback on tap (scale down or color change)
- [ ] No hover-dependent functionality (hover is bonus on desktop)
- [ ] Swipeable carousels with momentum scrolling

**Priority:** High  
**Story Points:** 5

---

#### US-3.3: Adaptive Navigation
**As a** user  
**I want** navigation that adapts to my screen size  
**So that** I can easily access all features

**Acceptance Criteria:**
- [ ] Desktop: persistent header with all nav links visible
- [ ] Mobile: compact header with icon-only links
- [ ] Search bar wraps to full-width row on mobile
- [ ] Account dropdown works on both mobile and desktop
- [ ] Cart badge shows item count
- [ ] Sticky header on scroll (with shadow)

**Priority:** High  
**Story Points:** 8

---

### Epic 4: Accessibility (WCAG AA)

#### US-4.1: Keyboard Navigation
**As a** keyboard user  
**I want** to navigate the entire app without a mouse  
**So that** I can use the app efficiently

**Acceptance Criteria:**
- [ ] All interactive elements reachable via Tab key
- [ ] Tab order logical (top to bottom, left to right)
- [ ] Focus indicators visible (3px outline, high contrast)
- [ ] ESC key closes modals, dropdowns, and expandable components
- [ ] Enter/Space activates buttons and links
- [ ] Arrow keys navigate carousels and select inputs
- [ ] Skip link to main content at top of page

**Priority:** High  
**Story Points:** 8

---

#### US-4.2: Screen Reader Support
**As a** screen reader user  
**I want** meaningful labels and announcements  
**So that** I understand what's on the page and what actions I can take

**Acceptance Criteria:**
- [ ] All images have alt text (or alt="" for decorative images)
- [ ] All buttons have accessible names (text or aria-label)
- [ ] Form inputs have associated labels (htmlFor/id)
- [ ] Live regions announce dynamic content (aria-live="polite")
- [ ] Loading states announced (aria-busy="true")
- [ ] Error messages associated with inputs (aria-describedby)
- [ ] Landmarks: header, nav, main, footer
- [ ] Page titles descriptive and unique

**Priority:** High  
**Story Points:** 8

---

#### US-4.3: Color Contrast
**As a** user with low vision  
**I want** sufficient color contrast  
**So that** I can read all text and see all UI elements

**Acceptance Criteria:**
- [ ] Normal text (< 18px): contrast ratio >= 4.5:1
- [ ] Large text (>= 18px or >= 14px bold): contrast ratio >= 3:1
- [ ] UI components (buttons, inputs): contrast ratio >= 3:1
- [ ] Link text distinguishable from body text (color + underline)
- [ ] No color-only indicators (use icons + color)
- [ ] All contrast ratios verified with WebAIM Contrast Checker

**Priority:** High  
**Story Points:** 5

---

### Epic 5: Performance Optimization

#### US-5.1: Fast Initial Load
**As a** user  
**I want** the page to load quickly  
**So that** I can start browsing immediately

**Acceptance Criteria:**
- [ ] First Contentful Paint (FCP) < 1.5s
- [ ] Largest Contentful Paint (LCP) < 2.5s
- [ ] Time to Interactive (TTI) < 3.5s
- [ ] Total Blocking Time (TBT) < 300ms
- [ ] Initial bundle size < 200KB gzipped
- [ ] Code split by route (each page lazy loaded)
- [ ] Critical CSS inlined in HTML

**Priority:** High  
**Story Points:** 13

---

#### US-5.2: Optimized Images
**As a** user  
**I want** images to load quickly without blocking the page  
**So that** I can see content fast

**Acceptance Criteria:**
- [ ] All images use lazy loading (loading="lazy")
- [ ] Responsive images with srcset (400w, 800w, 1200w)
- [ ] WebP format with JPEG/PNG fallback
- [ ] Image compression: thumbnails < 100KB, hero images < 300KB
- [ ] Blur-up placeholder while image loads
- [ ] Images outside viewport not loaded until scrolled into view

**Priority:** High  
**Story Points:** 8

---

#### US-5.3: Efficient Data Fetching
**As a** user  
**I want** data to load quickly and not refetch unnecessarily  
**So that** the app feels snappy

**Acceptance Criteria:**
- [ ] React Query caching: 5-30 min stale times based on data type
- [ ] Paginated data keeps previous page data while fetching next
- [ ] Search input debounced 300ms to prevent excessive API calls
- [ ] Prefetch next page data on hover (restaurant list)
- [ ] Optimistic updates for mutations (add to cart, update quantity)
- [ ] No unnecessary re-renders (memoization where needed)

**Priority:** High  
**Story Points:** 8

---

### Epic 6: Page-Specific Improvements

#### US-6.1: Restaurant List (Home Page)
**As a** user  
**I want** to easily browse restaurants and find what I'm looking for  
**So that** I can quickly decide where to order from

**Acceptance Criteria:**
- [ ] Banner carousel auto-advances every 5s, pausable
- [ ] Banner carousel keyboard navigable (Left/Right arrows)
- [ ] Cuisine filter: horizontal scroll on mobile, grid on desktop
- [ ] "Gần tôi" button shows loading state while getting location
- [ ] Location permission error handled gracefully
- [ ] Restaurant cards show: image, logo, name, cuisine, rating, prep time, address, min order
- [ ] Skeleton loading for 3-6 cards while fetching
- [ ] Empty state if no restaurants found
- [ ] Infinite scroll on mobile, pagination on desktop
- [ ] Search input debounced 300ms

**Priority:** Critical  
**Story Points:** 13

---

#### US-6.2: Restaurant Detail (Menu Page)
**As a** user  
**I want** to view the menu and add items to my cart easily  
**So that** I can build my order

**Acceptance Criteria:**
- [ ] Restaurant header: cover photo, logo, name, cuisine, rating, prep time
- [ ] Badges: free delivery, quality partner, etc.
- [ ] Menu category tabs sticky below header
- [ ] Active category highlights as user scrolls
- [ ] Click category tab scrolls to that section smoothly
- [ ] Dish cards: image, name, description, price, "Add" button
- [ ] "Combo" badge for combo items
- [ ] Unavailable items grayed out with "Hết món" label
- [ ] Click dish opens detail modal
- [ ] Product detail modal: full-screen on mobile, centered on desktop
- [ ] Modal shows: image, name, description, options, quantity, note, "Add to cart" button
- [ ] "Add to cart" button sticky at bottom of modal
- [ ] Success toast on add to cart

**Priority:** Critical  
**Story Points:** 13

---

#### US-6.3: Cart Page
**As a** user  
**I want** to review my order and adjust quantities  
**So that** I can finalize my order before checkout

**Acceptance Criteria:**
- [ ] Cart items show: image, name, options, note, quantity, line total
- [ ] Quantity controls: +/- buttons, minimum 1, maximum 99
- [ ] Remove button for each item (with confirmation)
- [ ] Sold-out items highlighted with error message
- [ ] Order summary: subtotal, item count, delivery fee (at checkout), total
- [ ] Min order amount check: show warning if below threshold
- [ ] "Thanh toán" button disabled if cart invalid (sold-out items or below min order)
- [ ] Empty cart state: emoji, heading, description, "Khám phá quán ngon" CTA
- [ ] Loading state for quantity updates and removes
- [ ] Error handling for failed mutations

**Priority:** Critical  
**Story Points:** 8

---

#### US-6.4: Checkout Page
**As a** user  
**I want** a clear and simple checkout flow  
**So that** I can place my order without confusion

**Acceptance Criteria:**
- [ ] Progress stepper: Cart → Delivery → Payment
- [ ] Address selection: grid of address cards, visual selection indicator
- [ ] "Thêm địa chỉ mới" button opens modal with map picker
- [ ] Payment method selection: COD, VNPay (radio buttons with descriptions)
- [ ] Order summary sidebar: items, subtotal, delivery fee, discount, total
- [ ] "Đặt hàng" button prominent and sticky on mobile
- [ ] Validation: address required, payment method required
- [ ] Loading state while placing order
- [ ] Error handling for failed order creation
- [ ] Redirect to OrderSuccess page on success

**Priority:** Critical  
**Story Points:** 13

---

#### US-6.5: Order Success Page
**As a** user  
**I want** confirmation that my order was placed  
**So that** I feel assured and know what happens next

**Acceptance Criteria:**
- [ ] Animated checkmark icon (scale in with spring animation)
- [ ] Heading: "Đặt hàng thành công!"
- [ ] Order code displayed prominently
- [ ] Order timeline: 4 steps (Placed, Confirmed, Preparing, Delivering)
- [ ] Current step highlighted
- [ ] Order details: items, prices, total
- [ ] Next actions: "Theo dõi đơn hàng" (primary), "Về trang chủ" (secondary)
- [ ] Celebratory tone in copy

**Priority:** High  
**Story Points:** 5

---

#### US-6.6: My Orders Page
**As a** user  
**I want** to see my order history and filter by status  
**So that** I can find specific orders easily

**Acceptance Criteria:**
- [ ] Filter bar: All, Pending, Delivering, Completed, Cancelled
- [ ] Order cards show: restaurant logo/name, order code, items (first 2 + count), status badge, date, total
- [ ] Status badge colors: Pending (amber), Confirmed (blue), Preparing (purple), Delivering (green), Completed (green), Cancelled (gray)
- [ ] Click order card opens detail page
- [ ] Quick action buttons: "Theo dõi đơn hàng" (if delivering), "Đánh giá" (if completed and not reviewed)
- [ ] Empty state: "Chưa có đơn hàng nào"
- [ ] Skeleton loading for order cards
- [ ] Infinite scroll or pagination for long lists
- [ ] Virtualization if 100+ orders

**Priority:** High  
**Story Points:** 8

---

#### US-6.7: Order Tracking Page
**As a** user  
**I want** to see my order status and driver location in real-time  
**So that** I know when to expect my food

**Acceptance Criteria:**
- [ ] Status timeline: vertical with 5 steps (Placed, Confirmed, Preparing, Delivering, Completed)
- [ ] Current step highlighted with animated icon
- [ ] Map shows: driver location (animated marker), customer location, route
- [ ] ETA overlay on map: "Dự kiến giao hàng X phút"
- [ ] Driver info card: avatar, name, phone, vehicle number, rating
- [ ] "Gọi tài xế" button (opens tel: link)
- [ ] "Nhắn tin" button (opens chat)
- [ ] Order details: items, prices, total
- [ ] Real-time updates via WebSocket
- [ ] Loading state while fetching initial data
- [ ] Error handling if order not found

**Priority:** Critical  
**Story Points:** 13

---

#### US-6.8: Addresses Page
**As a** user  
**I want** to manage my delivery addresses  
**So that** checkout is faster next time

**Acceptance Criteria:**
- [ ] Address list: each address shows label, full address, phone, note
- [ ] Default address marked with badge
- [ ] Actions per address: Set as default, Edit, Delete
- [ ] Delete confirmation dialog
- [ ] "Thêm địa chỉ mới" button opens modal
- [ ] Add/edit modal: label tags (Home, Office, Other), map picker, full address textarea, phone, note, "set as default" checkbox
- [ ] Map picker: click to select location, "Use current location" button
- [ ] Validation: label, address, phone required
- [ ] Empty state: "Chưa có địa chỉ nào"
- [ ] Success toast on add/edit/delete

**Priority:** High  
**Story Points:** 13

---

#### US-6.9: Profile Page
**As a** user  
**I want** to view and update my profile information  
**So that** my account stays up to date

**Acceptance Criteria:**
- [ ] Profile section: avatar (with upload button), name, phone (read-only), email
- [ ] Avatar: show initials if no photo, click to upload
- [ ] Edit profile form: name, email (optional)
- [ ] Change password form: current password, new password, confirm password
- [ ] Forms separate (profile and password)
- [ ] Validation: name required, email format, password min 8 chars
- [ ] Success message on save
- [ ] Error handling for failed updates
- [ ] Loading state on submit buttons
- [ ] Statistics cards (optional): total orders, favorite restaurants, loyalty points

**Priority:** Medium  
**Story Points:** 8

---

#### US-6.10: Login Page
**As a** user  
**I want** a simple and secure login experience  
**So that** I can access my account quickly

**Acceptance Criteria:**
- [ ] Logo and welcome message centered
- [ ] Login form: phone, password
- [ ] Show/hide password toggle
- [ ] "Remember me" checkbox
- [ ] "Forgot password?" link
- [ ] "Đăng nhập" button (primary)
- [ ] Error messages inline and user-friendly
- [ ] Loading state on submit
- [ ] Redirect to previous page or home after login
- [ ] Link to register page
- [ ] Mobile-friendly layout (single column, large inputs)

**Priority:** High  
**Story Points:** 5

---

#### US-6.11: Register Page
**As a** new user  
**I want** to create an account easily  
**So that** I can start ordering food

**Acceptance Criteria:**
- [ ] Register form: phone, full name, email (optional), password, confirm password
- [ ] Validation: phone unique, name required, password min 8 chars, passwords match
- [ ] Show/hide password toggles
- [ ] "Đăng ký" button (primary)
- [ ] Terms of service and privacy policy checkboxes
- [ ] Error messages inline and user-friendly
- [ ] Success: auto-login and redirect to home
- [ ] Link to login page
- [ ] Mobile-friendly layout

**Priority:** High  
**Story Points:** 8

---

#### US-6.12: Tracking Banner (Already Built)
**As a** user with an active delivery  
**I want** a persistent banner showing my order status  
**So that** I can track my order from any page

**Acceptance Criteria:**
- [x] Banner shows only when order status is DELIVERING
- [x] Collapsed by default on mobile, expanded on desktop
- [x] Click to expand/collapse (smooth animation)
- [x] ESC key to collapse
- [x] Expanded view: restaurant name, order code, driver name/phone, ETA, mini map
- [x] Mini map: driver marker, customer marker, route
- [x] Real-time driver location updates via WebSocket
- [x] "Xem chi tiết" link to full tracking page
- [x] Responsive: full-width on mobile, max-width on desktop
- [x] Accessible: keyboard nav, ARIA labels, focus management

**Priority:** High (Already done!)  
**Story Points:** 0 (Complete)


---

## 3. Functional Requirements

### 3.1 Design System
- **FR-DS-001**: System MUST provide a comprehensive color palette with primary, semantic, and neutral colors
- **FR-DS-002**: System MUST support both light theme (MVP) with infrastructure for dark theme (future)
- **FR-DS-003**: All colors MUST meet WCAG AA contrast requirements (4.5:1 for text, 3:1 for UI)
- **FR-DS-004**: Typography scale MUST include 10 font sizes from 10px to 48px
- **FR-DS-005**: Spacing system MUST use 4px base grid with 15 tokens (0, 4, 8, 12...128px)
- **FR-DS-006**: Border radius MUST have 6 values (sm, md, lg, xl, 2xl, full)
- **FR-DS-007**: Shadow system MUST have 7 elevation levels (xs to 2xl)
- **FR-DS-008**: Animation durations MUST have 4 values (fast, normal, slow, slower)
- **FR-DS-009**: Design tokens MUST be exportable as CSS variables and TypeScript constants

### 3.2 Component Library
- **FR-CL-001**: Button component MUST support 4 variants (primary, secondary, ghost, danger)
- **FR-CL-002**: Button component MUST support 3 sizes (small, medium, large)
- **FR-CL-003**: Button component MUST support 6 states (default, hover, active, focus, disabled, loading)
- **FR-CL-004**: Form components MUST support validation error display
- **FR-CL-005**: Form components MUST associate labels with inputs via htmlFor/id
- **FR-CL-006**: Card components MUST support hover effects on devices with hover capability
- **FR-CL-007**: Loading skeletons MUST match the shape of content they're replacing
- **FR-CL-008**: Empty states MUST include emoji/icon, heading, description, and CTA
- **FR-CL-009**: Modal component MUST trap focus while open
- **FR-CL-010**: Modal component MUST close on ESC key or backdrop click
- **FR-CL-011**: Toast system MUST support 4 types (success, error, warning, info)
- **FR-CL-012**: Toast system MUST auto-dismiss after configurable duration (default 5s)
- **FR-CL-013**: Toast system MUST stack up to 3 toasts, dismissing oldest when limit reached

### 3.3 Responsive Design
- **FR-RD-001**: All pages MUST be responsive from 320px to 2560px viewport width
- **FR-RD-002**: Touch targets MUST be minimum 44x44px on mobile
- **FR-RD-003**: Text inputs MUST use minimum 16px font size on iOS to prevent zoom
- **FR-RD-004**: Layout MUST adapt to 5 breakpoints (base, sm, md, lg, xl)
- **FR-RD-005**: Navigation MUST adapt: full nav on desktop, compact on mobile
- **FR-RD-006**: Search bar MUST wrap to full-width on mobile viewports
- **FR-RD-007**: Modals MUST display full-screen on mobile, centered on desktop
- **FR-RD-008**: Tables MUST scroll horizontally or reflow on mobile
- **FR-RD-009**: Images MUST use srcset for responsive image loading

### 3.4 Accessibility
- **FR-A11Y-001**: All interactive elements MUST be keyboard accessible
- **FR-A11Y-002**: Tab order MUST be logical (top to bottom, left to right)
- **FR-A11Y-003**: Focus indicators MUST be visible (3px outline, 2px offset, high contrast color)
- **FR-A11Y-004**: Skip link MUST be provided to jump to main content
- **FR-A11Y-005**: All images MUST have alt text (descriptive or empty for decorative)
- **FR-A11Y-006**: All buttons MUST have accessible names (text or aria-label)
- **FR-A11Y-007**: Form inputs MUST have associated labels
- **FR-A11Y-008**: Form errors MUST be announced to screen readers (aria-live or aria-describedby)
- **FR-A11Y-009**: Loading states MUST announce to screen readers (aria-busy)
- **FR-A11Y-010**: Modal open/close MUST announce to screen readers
- **FR-A11Y-011**: Page titles MUST be descriptive and unique
- **FR-A11Y-012**: Landmarks MUST be used (header, nav, main, footer)
- **FR-A11Y-013**: Color MUST NOT be the only means of conveying information
- **FR-A11Y-014**: ESC key MUST close modals, dropdowns, and expandable content
- **FR-A11Y-015**: Enter/Space MUST activate buttons and links
- **FR-A11Y-016**: Arrow keys MUST navigate carousels and select menus

### 3.5 Performance
- **FR-PERF-001**: Each route MUST be code-split (lazy loaded)
- **FR-PERF-002**: Images MUST use native lazy loading (loading="lazy")
- **FR-PERF-003**: Images MUST use responsive images (srcset with 400w, 800w, 1200w)
- **FR-PERF-004**: Images MUST be compressed (thumbnails < 100KB, hero < 300KB)
- **FR-PERF-005**: Search inputs MUST debounce API calls (300ms)
- **FR-PERF-006**: React Query MUST cache data with appropriate stale times (5-30min)
- **FR-PERF-007**: Paginated lists MUST keep previous data while fetching next page
- **FR-PERF-008**: Lists with 100+ items MUST use virtualization
- **FR-PERF-009**: Critical resources MUST be preloaded (fonts, above-fold images)
- **FR-PERF-010**: Animations MUST respect prefers-reduced-motion user preference

### 3.6 Page-Specific Requirements

#### Restaurant List
- **FR-RL-001**: MUST display banner carousel with auto-advance (pausable)
- **FR-RL-002**: MUST display cuisine filter (horizontal scroll on mobile)
- **FR-RL-003**: MUST support location-based search ("Gần tôi" button)
- **FR-RL-004**: MUST display restaurant cards in responsive grid (1 col mobile, 2 col tablet, 3-4 col desktop)
- **FR-RL-005**: MUST show skeleton loading while fetching restaurants
- **FR-RL-006**: MUST support search with debouncing (300ms)
- **FR-RL-007**: MUST use infinite scroll on mobile, pagination on desktop
- **FR-RL-008**: MUST show empty state when no restaurants found

#### Restaurant Detail
- **FR-RD-001**: MUST display restaurant header with cover, logo, name, cuisine, rating, badges
- **FR-RD-002**: MUST display menu categories in sticky tabs
- **FR-RD-003**: MUST highlight active category as user scrolls
- **FR-RD-004**: MUST smooth scroll to category when tab clicked
- **FR-RD-005**: MUST display dish cards with image, name, price, availability
- **FR-RD-006**: MUST show "Combo" badge for combo items
- **FR-RD-007**: MUST disable unavailable dishes with "Hết món" label
- **FR-RD-008**: MUST open product detail modal on dish click
- **FR-RD-009**: MUST show success toast after adding to cart

#### Cart
- **FR-CA-001**: MUST display cart items with image, name, options, note, quantity, price
- **FR-CA-002**: MUST support quantity adjustment (+/- buttons, min 1, max 99)
- **FR-CA-003**: MUST support item removal (with confirmation)
- **FR-CA-004**: MUST display order summary with subtotal, item count
- **FR-CA-005**: MUST check minimum order amount and show warning if below
- **FR-CA-006**: MUST disable checkout if cart invalid (sold-out items or below min)
- **FR-CA-007**: MUST show empty state with CTA when cart is empty
- **FR-CA-008**: MUST show loading state during quantity updates

#### Checkout
- **FR-CO-001**: MUST display progress stepper (Cart, Delivery, Payment)
- **FR-CO-002**: MUST support address selection from saved addresses
- **FR-CO-003**: MUST support adding new address via modal with map picker
- **FR-CO-004**: MUST support payment method selection (COD, VNPay)
- **FR-CO-005**: MUST display order summary sidebar (sticky on desktop)
- **FR-CO-006**: MUST validate address and payment method selection
- **FR-CO-007**: MUST show loading state while placing order
- **FR-CO-008**: MUST redirect to success page after successful order
- **FR-CO-009**: MUST show error message if order fails

#### Order Success
- **FR-OS-001**: MUST display animated checkmark icon
- **FR-OS-002**: MUST display order code prominently
- **FR-OS-003**: MUST display order timeline with current step highlighted
- **FR-OS-004**: MUST display order details (items, prices, total)
- **FR-OS-005**: MUST provide "Theo dõi đơn hàng" and "Về trang chủ" actions

#### My Orders
- **FR-MO-001**: MUST display filter bar (All, Pending, Delivering, Completed, Cancelled)
- **FR-MO-002**: MUST display order cards with restaurant, code, items preview, status, date, total
- **FR-MO-003**: MUST use color-coded status badges
- **FR-MO-004**: MUST link to order detail/tracking page on card click
- **FR-MO-005**: MUST show quick action buttons based on status (Track, Review)
- **FR-MO-006**: MUST show empty state when no orders
- **FR-MO-007**: MUST support pagination or infinite scroll for long lists

#### Order Tracking
- **FR-OT-001**: MUST display vertical status timeline with 5 steps
- **FR-OT-002**: MUST display map with driver location, customer location, route
- **FR-OT-003**: MUST display ETA overlay on map
- **FR-OT-004**: MUST display driver info card with avatar, name, phone, vehicle, rating
- **FR-OT-005**: MUST provide "Call driver" and "Message driver" actions
- **FR-OT-006**: MUST display order details (items, prices, total)
- **FR-OT-007**: MUST update driver location in real-time via WebSocket
- **FR-OT-008**: MUST show loading state while fetching initial data

#### Addresses
- **FR-AD-001**: MUST display list of saved addresses
- **FR-AD-002**: MUST mark default address with badge
- **FR-AD-003**: MUST support setting any address as default
- **FR-AD-004**: MUST support editing addresses via modal
- **FR-AD-005**: MUST support deleting addresses (with confirmation)
- **FR-AD-006**: MUST support adding new address via modal with map picker
- **FR-AD-007**: Map picker MUST allow clicking to select location
- **FR-AD-008**: Map picker MUST support "Use current location" button
- **FR-AD-009**: MUST validate address fields (label, address, phone required)
- **FR-AD-010**: MUST show success toast after add/edit/delete

#### Profile
- **FR-PR-001**: MUST display user avatar (initials if no photo)
- **FR-PR-002**: MUST support avatar upload (click to upload)
- **FR-PR-003**: MUST display profile info (name, phone, email)
- **FR-PR-004**: Phone MUST be read-only (used for login)
- **FR-PR-005**: MUST support editing name and email
- **FR-PR-006**: MUST support changing password in separate form
- **FR-PR-007**: MUST validate name required, email format, password min 8 chars
- **FR-PR-008**: MUST show success message after save
- **FR-PR-009**: MUST show loading state on submit

#### Login
- **FR-LG-001**: MUST display login form (phone, password)
- **FR-LG-002**: MUST support show/hide password toggle
- **FR-LG-003**: MUST support "Remember me" checkbox
- **FR-LG-004**: MUST provide "Forgot password" link
- **FR-LG-005**: MUST validate phone and password format
- **FR-LG-006**: MUST show inline error messages
- **FR-LG-007**: MUST show loading state on submit
- **FR-LG-008**: MUST redirect to previous page or home after login
- **FR-LG-009**: MUST provide link to register page

#### Register
- **FR-RG-001**: MUST display register form (phone, name, email, password, confirm password)
- **FR-RG-002**: MUST validate phone unique, name required, passwords match
- **FR-RG-003**: MUST support show/hide password toggles
- **FR-RG-004**: MUST require acceptance of terms and privacy policy
- **FR-RG-005**: MUST show inline error messages
- **FR-RG-006**: MUST auto-login and redirect to home after successful registration
- **FR-RG-007**: MUST provide link to login page

---

## 4. Non-Functional Requirements

### 4.1 Performance
- **NFR-PERF-001**: First Contentful Paint (FCP) MUST be < 1.5 seconds on 4G
- **NFR-PERF-002**: Largest Contentful Paint (LCP) MUST be < 2.5 seconds on 4G
- **NFR-PERF-003**: Time to Interactive (TTI) MUST be < 3.5 seconds on 4G
- **NFR-PERF-004**: Total Blocking Time (TBT) MUST be < 300ms
- **NFR-PERF-005**: Cumulative Layout Shift (CLS) MUST be < 0.1
- **NFR-PERF-006**: Initial bundle size MUST be < 200KB gzipped
- **NFR-PERF-007**: Lighthouse Performance score MUST be >= 90 on desktop, >= 85 on mobile
- **NFR-PERF-008**: API response time MUST be < 500ms for 95th percentile
- **NFR-PERF-009**: Page load time MUST be < 3 seconds on 3G

### 4.2 Accessibility
- **NFR-A11Y-001**: Lighthouse Accessibility score MUST be >= 95
- **NFR-A11Y-002**: WCAG 2.1 Level AA compliance MUST be achieved
- **NFR-A11Y-003**: All automated axe-core tests MUST pass with 0 violations
- **NFR-A11Y-004**: Keyboard navigation MUST work for all interactive elements
- **NFR-A11Y-005**: Screen reader compatibility MUST be verified with NVDA and VoiceOver
- **NFR-A11Y-006**: Color contrast MUST meet WCAG AA requirements (4.5:1 for text, 3:1 for UI)
- **NFR-A11Y-007**: Focus indicators MUST be visible and have 3:1 contrast ratio with background

### 4.3 Browser Compatibility
- **NFR-BC-001**: MUST support Chrome 90+ (desktop & mobile)
- **NFR-BC-002**: MUST support Safari 14+ (desktop & mobile, iOS)
- **NFR-BC-003**: MUST support Firefox 88+ (desktop)
- **NFR-BC-004**: MUST support Edge 90+ (desktop)
- **NFR-BC-005**: SHOULD work on Samsung Internet (Android)
- **NFR-BC-006**: MUST gracefully degrade on older browsers (show message to upgrade)

### 4.4 Device Compatibility
- **NFR-DC-001**: MUST support iPhone SE (375x667) and larger iOS devices
- **NFR-DC-002**: MUST support Android devices 360x640 and larger
- **NFR-DC-003**: MUST support tablets 768x1024 and larger
- **NFR-DC-004**: MUST support desktop resolutions up to 2560x1440
- **NFR-DC-005**: SHOULD adapt to ultra-wide monitors (3440x1440)

### 4.5 Usability
- **NFR-UX-001**: User satisfaction score MUST be >= 4.5/5
- **NFR-UX-002**: Task completion rate MUST be >= 95%
- **NFR-UX-003**: Average time to complete order MUST be < 3 minutes
- **NFR-UX-004**: Bounce rate MUST decrease by 15% compared to baseline
- **NFR-UX-005**: Conversion rate MUST increase by 20% compared to baseline
- **NFR-UX-006**: Support tickets related to UX issues MUST decrease by 30%
- **NFR-UX-007**: Mobile cart abandonment rate MUST be < 25%

### 4.6 Reliability
- **NFR-REL-001**: UI MUST handle API errors gracefully (show user-friendly messages)
- **NFR-REL-002**: UI MUST implement retry logic for transient failures
- **NFR-REL-003**: UI MUST implement offline detection and show appropriate message
- **NFR-REL-004**: UI MUST implement error boundaries to prevent full page crashes
- **NFR-REL-005**: UI MUST log errors to monitoring service (Sentry, LogRocket, etc.)
- **NFR-REL-006**: UI MUST recover from WebSocket disconnections automatically

### 4.7 Maintainability
- **NFR-MAIN-001**: Component library MUST be documented (Storybook or similar)
- **NFR-MAIN-002**: Design system MUST be documented in central location
- **NFR-MAIN-003**: Code MUST follow consistent naming conventions
- **NFR-MAIN-004**: Components MUST be reusable and composable
- **NFR-MAIN-005**: CSS MUST be organized (Tailwind utilities + scoped custom CSS)
- **NFR-MAIN-006**: TypeScript MUST be used for type safety
- **NFR-MAIN-007**: Unit test coverage MUST be >= 80% for new components
- **NFR-MAIN-008**: Visual regression tests MUST be in place for critical pages

### 4.8 Security
- **NFR-SEC-001**: User input MUST be sanitized to prevent XSS attacks
- **NFR-SEC-002**: Sensitive data (tokens, passwords) MUST NOT be logged
- **NFR-SEC-003**: External links MUST use rel="noopener noreferrer"
- **NFR-SEC-004**: Images MUST be loaded from trusted CDN only
- **NFR-SEC-005**: API requests MUST include CSRF tokens where required
- **NFR-SEC-006**: User sessions MUST expire after inactivity (backend enforced)

### 4.9 Internationalization (Future)
- **NFR-I18N-001**: UI SHOULD be built with i18n support in mind
- **NFR-I18N-002**: Text SHOULD be extracted to translation files (future)
- **NFR-I18N-003**: Date/time/number formats SHOULD use locale-aware formatting

---

## 5. Constraints

### 5.1 Technical Constraints
- **TC-001**: MUST use existing tech stack (React 19, Tailwind CSS v4, Ant Design, React Query, Vite)
- **TC-002**: MUST maintain backward compatibility with existing backend APIs
- **TC-003**: MUST NOT introduce new heavy dependencies (keep bundle size < 200KB)
- **TC-004**: MUST work with existing authentication system
- **TC-005**: MUST integrate with existing WebSocket infrastructure

### 5.2 Business Constraints
- **BC-001**: Implementation MUST be completed within 8-10 weeks
- **BC-002**: MUST NOT break existing functionality during migration
- **BC-003**: MUST use incremental rollout (feature flags) for safety
- **BC-004**: MUST maintain current API contracts (no breaking changes)
- **BC-005**: MUST support existing user workflows (no forced re-training)

### 5.3 Design Constraints
- **DC-001**: MUST maintain Food Express brand identity (green primary color)
- **DC-002**: MUST use existing logo and brand assets
- **DC-003**: MUST follow Material Design or similar established design system principles
- **DC-004**: MUST be mobile-first (70% of traffic is mobile)

---

## 6. Assumptions

- **A-001**: Users have modern browsers (Chrome 90+, Safari 14+, Firefox 88+)
- **A-002**: Users have internet connection (3G or better)
- **A-003**: Users have JavaScript enabled
- **A-004**: Backend APIs have adequate performance (< 500ms response time)
- **A-005**: Backend supports WebSocket connections for real-time updates
- **A-006**: Image CDN supports on-the-fly transformations (resize, format conversion)
- **A-007**: Users grant location permission for "Gần tôi" feature (optional)

---

## 7. Dependencies

### 7.1 Internal Dependencies
- **D-INT-001**: Backend API endpoints for restaurants, menu, cart, orders, addresses, profile
- **D-INT-002**: WebSocket infrastructure for real-time order tracking
- **D-INT-003**: Image CDN for optimized image delivery
- **D-INT-004**: Authentication service for login/register/session management
- **D-INT-005**: Map service integration (Vietmap GL JS already in use)

### 7.2 External Dependencies
- **D-EXT-001**: Vietmap GL JS for map rendering
- **D-EXT-002**: Payment gateway (VNPay) integration (already exists)
- **D-EXT-003**: SMS service for OTP (if applicable)
- **D-EXT-004**: CDN for static assets

### 7.3 Third-Party Libraries
- **D-LIB-001**: React 19
- **D-LIB-002**: Tailwind CSS v4
- **D-LIB-003**: Ant Design (icons + select components)
- **D-LIB-004**: React Query (TanStack Query)
- **D-LIB-005**: React Router v7
- **D-LIB-006**: Framer Motion (animations)
- **D-LIB-007**: React Hook Form (form handling)
- **D-LIB-008**: Zod (validation)
- **D-LIB-009**: Axios (HTTP client)

---

## 8. Acceptance Criteria (Overall)

### 8.1 Functional Acceptance
- [ ] All 11 customer pages updated with new design
- [ ] All user stories completed and accepted
- [ ] All functional requirements implemented
- [ ] Component library with 15+ reusable components
- [ ] Design system documented and exported as theme.ts

### 8.2 Performance Acceptance
- [ ] Lighthouse Performance score >= 90 (desktop), >= 85 (mobile)
- [ ] FCP < 1.5s, LCP < 2.5s, TTI < 3.5s
- [ ] Bundle size < 200KB gzipped

### 8.3 Accessibility Acceptance
- [ ] Lighthouse Accessibility score >= 95
- [ ] WCAG 2.1 Level AA compliance verified
- [ ] All automated axe-core tests pass
- [ ] Manual keyboard navigation tests pass
- [ ] Screen reader tests pass (NVDA, VoiceOver)

### 8.4 Quality Acceptance
- [ ] Zero critical bugs
- [ ] No high-priority bugs
- [ ] 80%+ unit test coverage for new components
- [ ] Visual regression tests in place
- [ ] Cross-browser tests pass (Chrome, Safari, Firefox, Edge)
- [ ] Mobile device tests pass (iOS, Android)

### 8.5 UX Acceptance
- [ ] User satisfaction score >= 4.5/5
- [ ] Task completion rate >= 95%
- [ ] Bounce rate decrease >= 15%
- [ ] Conversion rate increase >= 20%
- [ ] Support tickets decrease >= 30%

---

## 9. Out of Scope

The following are explicitly OUT OF SCOPE for this phase:

- **Dark mode** - Future enhancement
- **Internationalization (i18n)** - Vietnamese only for MVP
- **PWA features** (offline mode, push notifications) - Future enhancement
- **Admin/Merchant UI** - Separate project
- **Backend API changes** - Working with existing APIs
- **Payment gateway integration** - Already exists
- **Social login** (Google, Facebook) - Future enhancement
- **Loyalty program UI** - Future enhancement
- **Referral program UI** - Future enhancement
- **Advanced animations** (page transitions beyond basic fade) - Future enhancement
- **A/B testing infrastructure** - Future enhancement
- **Analytics dashboard** - Future enhancement

---

## 10. Success Criteria Summary

| Category | Metric | Target | Measurement |
|----------|--------|--------|-------------|
| **Performance** | Lighthouse Performance | >= 90 (desktop) | Lighthouse audit |
| **Performance** | Lighthouse Performance | >= 85 (mobile) | Lighthouse audit |
| **Performance** | FCP | < 1.5s | Chrome DevTools |
| **Performance** | LCP | < 2.5s | Chrome DevTools |
| **Performance** | TTI | < 3.5s | Chrome DevTools |
| **Performance** | Bundle Size | < 200KB gzipped | Build output |
| **Accessibility** | Lighthouse A11y | >= 95 | Lighthouse audit |
| **Accessibility** | WCAG Compliance | Level AA | Manual audit |
| **Accessibility** | Axe Violations | 0 | Automated tests |
| **UX** | User Satisfaction | >= 4.5/5 | User surveys |
| **UX** | Task Completion | >= 95% | User testing |
| **UX** | Bounce Rate | -15% | Google Analytics |
| **UX** | Conversion Rate | +20% | Google Analytics |
| **UX** | Support Tickets | -30% | Support system |
| **Quality** | Critical Bugs | 0 | Bug tracker |
| **Quality** | Test Coverage | >= 80% | Jest/Vitest |
| **Quality** | Browser Support | 4 major browsers | Manual testing |

---

## 11. Approval

### Sign-off Required From:
- [ ] Product Manager - Business requirements approval
- [ ] Design Lead - Design system approval
- [ ] Engineering Lead - Technical feasibility approval
- [ ] QA Lead - Testing strategy approval
- [ ] Accessibility Specialist - A11y requirements approval

### Approval Date: __________

---

**Document Version:** 1.0  
**Last Updated:** 2025-01-26  
**Next Review:** After Phase 1 completion

