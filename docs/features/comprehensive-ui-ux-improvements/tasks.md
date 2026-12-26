# Comprehensive UI/UX Improvements - Tasks Breakdown

**Feature:** Toàn diện cải thiện UI/UX cho FoodExpress Customer App  
**Created:** 2025-01-26  
**Status:** Planning Phase  
**Timeline:** 8-10 weeks (40-50 days)  
**Team:** 2-3 Frontend Developers

---

## Task Organization

### Phases Overview
- **Phase 1:** Design System Foundation (1-2 weeks, 8-10 days)
- **Phase 2:** Core Component Library (1-2 weeks, 8-10 days)
- **Phase 3:** Page-by-Page Migration (3-4 weeks, 15-20 days)
- **Phase 4:** Accessibility Audit (1 week, 5 days)
- **Phase 5:** Performance Optimization (1 week, 5 days)
- **Phase 6:** Testing & QA (1 week, 5 days)

### Story Points Guide
- **1 point:** 1-2 hours (simple task)
- **2 points:** 2-4 hours (small task)
- **3 points:** 4-8 hours (half day to full day)
- **5 points:** 1-2 days (medium task)
- **8 points:** 2-3 days (large task)
- **13 points:** 3-5 days (very large task, should be broken down)

---

## Phase 1: Design System Foundation

**Duration:** 8-10 days  
**Story Points:** 38  
**Goal:** Establish design tokens, base styles, and theme infrastructure

### Task 1.1: Create Theme Configuration
**US:** US-1.1, US-1.2, US-1.3  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Create centralized theme configuration with all design tokens.

**Sub-tasks:**
- [ ] Create `src/styles/theme.ts` with TypeScript types
- [ ] Define color palette (primary, semantic, neutrals) with all variants (50-900)
- [ ] Define typography scale (10 font sizes, weights, line heights)
- [ ] Define spacing system (4px base grid, 15 tokens)
- [ ] Define border radius values (6 levels)
- [ ] Define shadow elevation levels (7 levels)
- [ ] Define animation durations and easing functions
- [ ] Export as TypeScript constants and types

**Acceptance Criteria:**
- [ ] theme.ts file created with all design tokens
- [ ] TypeScript types exported for type safety
- [ ] All color contrast ratios meet WCAG AA (verified with tool)
- [ ] Documentation comments in code

**Dependencies:** None  
**Blocks:** All other tasks

---

### Task 1.2: Setup CSS Variables
**US:** US-1.1, US-1.2, US-1.3  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Export theme tokens as CSS variables in global styles.

**Sub-tasks:**
- [ ] Update `src/index.css` with CSS variable definitions
- [ ] Convert all theme.ts values to CSS custom properties
- [ ] Organize variables by category (colors, spacing, typography, etc.)
- [ ] Add comments for clarity
- [ ] Test CSS variables work in browser DevTools

**Acceptance Criteria:**
- [ ] All design tokens available as CSS variables (--primary-500, --space-4, etc.)
- [ ] Variables organized and commented
- [ ] No breaking changes to existing styles

**Dependencies:** Task 1.1  
**Blocks:** Task 1.3, 1.4

---

### Task 1.3: Create Base Component: Button
**US:** US-2.1  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Build reusable Button component with all variants, sizes, and states.

**Sub-tasks:**
- [ ] Create `src/components/common/Button.tsx`
- [ ] Implement 4 variants (primary, secondary, ghost, danger)
- [ ] Implement 3 sizes (small, medium, large)
- [ ] Implement 6 states (default, hover, active, focus, disabled, loading)
- [ ] Add loading spinner integration
- [ ] Ensure min touch target 44x44px on all sizes
- [ ] Add TypeScript props interface
- [ ] Add JSDoc comments
- [ ] Create Button.stories.tsx (if using Storybook)

**Acceptance Criteria:**
- [ ] All variants render correctly
- [ ] All sizes meet touch target requirements
- [ ] Focus indicator visible (3px outline, 2px offset)
- [ ] Loading state disables interaction and shows spinner
- [ ] Keyboard accessible (Enter/Space activation)
- [ ] TypeScript types exported

**Dependencies:** Task 1.2  
**Blocks:** None

---

### Task 1.4: Create Base Component: FormField
**US:** US-2.2  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 2

**Description:**
Build reusable form input components with validation support.

**Sub-tasks:**
- [ ] Create `src/components/common/FormField.tsx`
- [ ] Support input types: text, email, tel, password, textarea
- [ ] Implement states: default, focus, error, disabled, read-only
- [ ] Add error message display (below input, red text + icon)
- [ ] Add helper text display
- [ ] Add required field indicator (asterisk)
- [ ] Add password show/hide toggle
- [ ] Associate labels with inputs (htmlFor/id)
- [ ] Add icon support (prefix icon)
- [ ] Add TypeScript props interface
- [ ] Create FormField.stories.tsx

**Acceptance Criteria:**
- [ ] All input types supported
- [ ] Error state shows red border + ring + message
- [ ] Focus state shows colored border + ring
- [ ] Labels properly associated (passes a11y tests)
- [ ] Required fields marked with asterisk
- [ ] Password toggle works correctly
- [ ] TypeScript types exported

**Dependencies:** Task 1.2  
**Blocks:** None

---

### Task 1.5: Create Base Component: Card
**US:** US-2.3  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Build base Card component for consistent card styling.

**Sub-tasks:**
- [ ] Create `src/components/common/Card.tsx`
- [ ] Implement base card styles (background, border, radius, shadow)
- [ ] Add hover effect (lift + shadow increase)
- [ ] Support clickable variant (entire card is link)
- [ ] Add TypeScript props interface
- [ ] Create Card.stories.tsx

**Acceptance Criteria:**
- [ ] Card renders with consistent styling
- [ ] Hover effect smooth (200ms transition)
- [ ] Clickable variant has proper link semantics
- [ ] Respects prefers-reduced-motion
- [ ] TypeScript types exported

**Dependencies:** Task 1.2  
**Blocks:** Task 2.1, 2.2

---

### Task 1.6: Create Base Component: Modal
**US:** US-2.7  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 2

**Description:**
Build Modal/Dialog component with focus trap and animations.

**Sub-tasks:**
- [ ] Create `src/components/common/Modal.tsx`
- [ ] Implement native `<dialog>` element
- [ ] Add backdrop with click-outside-to-close
- [ ] Add close button (top-right X icon)
- [ ] Add ESC key to close
- [ ] Implement focus trap (focus stays inside modal)
- [ ] Add fade + slide animation (200ms)
- [ ] Support scrollable content
- [ ] Mobile: full-screen on small devices
- [ ] Add TypeScript props interface
- [ ] Create Modal.stories.tsx

**Acceptance Criteria:**
- [ ] Modal opens/closes smoothly with animation
- [ ] Focus trapped inside modal while open
- [ ] ESC key closes modal
- [ ] Click backdrop closes modal (unless disabled)
- [ ] Scrollable if content exceeds viewport
- [ ] Full-screen on mobile (< 640px)
- [ ] Keyboard accessible
- [ ] TypeScript types exported

**Dependencies:** Task 1.2  
**Blocks:** Task 2.6, 3.4

---

### Task 1.7: Create Base Component: Skeleton Loader
**US:** US-2.4  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Build skeleton loader components with pulse animation.

**Sub-tasks:**
- [ ] Create `src/components/common/Skeleton.tsx`
- [ ] Implement base Skeleton component (rectangle with rounded corners)
- [ ] Add pulse animation (opacity 1 → 0.5 → 1)
- [ ] Create SkeletonText component (multiple lines)
- [ ] Create SkeletonCircle component (for avatars)
- [ ] Add TypeScript props interface
- [ ] Create Skeleton.stories.tsx

**Acceptance Criteria:**
- [ ] Skeleton renders with pulse animation
- [ ] Animation respects prefers-reduced-motion
- [ ] Variants: rectangle, circle, text
- [ ] Customizable width, height, count (for text)
- [ ] TypeScript types exported

**Dependencies:** Task 1.2  
**Blocks:** Task 2.1, 2.2, 3.1

---

### Task 1.8: Create Base Component: EmptyState
**US:** US-2.5  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 2

**Description:**
Build EmptyState component for no-data scenarios.

**Sub-tasks:**
- [ ] Create `src/components/common/EmptyState.tsx`
- [ ] Support emoji/icon prop
- [ ] Support heading, description, CTA button props
- [ ] Center layout with max-width constraint
- [ ] Add TypeScript props interface
- [ ] Create EmptyState.stories.tsx

**Acceptance Criteria:**
- [ ] EmptyState renders with emoji, heading, description, CTA
- [ ] Centered layout, max-width 600px
- [ ] Friendly, encouraging tone
- [ ] TypeScript types exported

**Dependencies:** Task 1.3 (Button)  
**Blocks:** Task 3.3, 3.6

---

### Task 1.9: Create ErrorBoundary Component
**US:** Cross-cutting  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Implement React ErrorBoundary to catch and display errors gracefully.

**Sub-tasks:**
- [ ] Create `src/components/common/ErrorBoundary.tsx`
- [ ] Implement class component with componentDidCatch
- [ ] Add error state and fallback UI
- [ ] Add "Reload page" button
- [ ] Log errors to console (future: send to Sentry)
- [ ] Add TypeScript types
- [ ] Wrap App component with ErrorBoundary

**Acceptance Criteria:**
- [ ] Catches React errors without crashing entire app
- [ ] Shows friendly error UI with reload option
- [ ] Logs error details for debugging
- [ ] TypeScript types exported

**Dependencies:** Task 1.3 (Button)  
**Blocks:** None

---

### Task 1.10: Document Design System
**US:** Cross-cutting  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 1 or 2

**Description:**
Create documentation for design system (README or Storybook).

**Sub-tasks:**
- [ ] Create `src/styles/DESIGN_SYSTEM.md` or Storybook intro page
- [ ] Document color palette with contrast ratios
- [ ] Document typography scale with examples
- [ ] Document spacing system with visual guide
- [ ] Document component usage with code examples
- [ ] Add links to Figma (if applicable)

**Acceptance Criteria:**
- [ ] Design system documented and accessible to team
- [ ] Examples clear and copy-pasteable
- [ ] Color contrast ratios listed

**Dependencies:** Task 1.1, 1.2, 1.3, 1.4, 1.5  
**Blocks:** None

---

## Phase 2: Core Component Library

**Duration:** 8-10 days  
**Story Points:** 46  
**Goal:** Build reusable components and systems (Toast, ConfirmDialog, Cards)

### Task 2.1: Create RestaurantCard Component
**US:** US-6.1  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 1

**Description:**
Refactor and enhance RestaurantCard with new design.

**Sub-tasks:**
- [ ] Create `src/components/restaurant/RestaurantCard.tsx` (or refactor existing)
- [ ] Implement new card design with 16:10 image aspect ratio
- [ ] Add status badge (Đang mở / Đóng cửa)
- [ ] Show logo, name, cuisine, rating, prep time, address
- [ ] Show distance or min order based on location filter
- [ ] Add hover effect (lift + shadow)
- [ ] Create RestaurantCardSkeleton component
- [ ] Ensure entire card is clickable (Link wrapper)
- [ ] Add TypeScript props interface
- [ ] Update existing usage in RestaurantList

**Acceptance Criteria:**
- [ ] Card matches design spec (design.md Section 8.1)
- [ ] Image loads with lazy loading
- [ ] Hover effect smooth (200ms transition)
- [ ] Skeleton loader matches card shape
- [ ] Entire card clickable, keyboard accessible
- [ ] TypeScript types exported

**Dependencies:** Task 1.5 (Card), 1.7 (Skeleton)  
**Blocks:** Task 3.1

---

### Task 2.2: Create DishCard Component
**US:** US-6.2  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 2

**Description:**
Build DishCard component for menu items.

**Sub-tasks:**
- [ ] Create `src/components/restaurant/DishCard.tsx`
- [ ] Implement card design with 16:10 or 1:1 image aspect ratio
- [ ] Show image, name, description (2 line clamp), price
- [ ] Add "Combo" badge for combo items
- [ ] Add "Hết món" state (grayed out, unavailable)
- [ ] Add "Thêm" button (opens ProductDetailModal)
- [ ] Add hover effect
- [ ] Create DishCardSkeleton component
- [ ] Add TypeScript props interface

**Acceptance Criteria:**
- [ ] Card matches design spec (design.md Section 8.2)
- [ ] Image loads with lazy loading
- [ ] Description truncates to 2 lines with ellipsis
- [ ] Unavailable state visually distinct
- [ ] "Thêm" button opens modal (integration in Task 3.2)
- [ ] TypeScript types exported

**Dependencies:** Task 1.5 (Card), 1.7 (Skeleton)  
**Blocks:** Task 3.2

---

### Task 2.3: Create Toast Notification System
**US:** US-2.8  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Build global toast notification system for user feedback.

**Sub-tasks:**
- [ ] Create `src/components/common/Toast.tsx`
- [ ] Create ToastProvider context
- [ ] Create useToast hook
- [ ] Implement 4 toast types (success, error, warning, info)
- [ ] Add auto-dismiss after configurable duration (default 5s)
- [ ] Add manual dismiss via close button
- [ ] Support multiple toasts (stack, max 3)
- [ ] Add slide-in animation from right
- [ ] Position bottom-right on desktop, top-center on mobile
- [ ] Add TypeScript types
- [ ] Wrap App in ToastProvider

**Acceptance Criteria:**
- [ ] Toasts appear/disappear smoothly with animation
- [ ] Auto-dismiss after 5s (configurable)
- [ ] Manual dismiss works
- [ ] Max 3 toasts, oldest disappears when new arrives
- [ ] Accessible (role="alert", aria-live)
- [ ] TypeScript types exported

**Dependencies:** Task 1.3 (Button for close icon)  
**Blocks:** Task 3.2, 3.3, 3.4, 3.8, 3.9

---

### Task 2.4: Create ConfirmDialog Hook
**US:** US-2.6 (Error States - confirmation)  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 2

**Description:**
Build reusable confirmation dialog system.

**Sub-tasks:**
- [ ] Create `src/components/common/ConfirmDialog.tsx`
- [ ] Create useConfirm hook
- [ ] Implement dialog with title, message, confirm/cancel buttons
- [ ] Return Promise<boolean> from confirm function
- [ ] Add animation (fade + scale)
- [ ] Add TypeScript types

**Acceptance Criteria:**
- [ ] Confirmation dialog shows with title, message, 2 buttons
- [ ] Returns true if confirmed, false if cancelled
- [ ] ESC key cancels
- [ ] Backdrop click cancels (optional)
- [ ] Accessible (focus management, ARIA)
- [ ] TypeScript types exported

**Dependencies:** Task 1.6 (Modal), 1.3 (Button)  
**Blocks:** Task 3.3, 3.8

---

### Task 2.5: Create OrderCard Component
**US:** US-6.6  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Build OrderCard component for order history.

**Sub-tasks:**
- [ ] Create `src/components/customer/OrderCard.tsx`
- [ ] Implement card design with restaurant logo, name, order code
- [ ] Show items preview (first 2 + count if more)
- [ ] Show status badge with color coding
- [ ] Show date and total price
- [ ] Add quick action buttons (Theo dõi, Đánh giá)
- [ ] Entire card clickable (Link to order detail)
- [ ] Add hover effect
- [ ] Add TypeScript props interface

**Acceptance Criteria:**
- [ ] Card matches design spec (design.md Section 8.6)
- [ ] Status badge colors match design system
- [ ] Quick actions show based on order status
- [ ] Entire card clickable, keyboard accessible
- [ ] TypeScript types exported

**Dependencies:** Task 1.5 (Card), 1.3 (Button)  
**Blocks:** Task 3.6

---

### Task 2.6: Enhance ProductDetailModal
**US:** US-6.2  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 2

**Description:**
Refactor ProductDetailModal with new design and UX improvements.

**Sub-tasks:**
- [ ] Update `src/components/cart/ProductDetailModal.tsx`
- [ ] Improve mobile layout (full-screen on mobile)
- [ ] Add better image display
- [ ] Improve option selection UI
- [ ] Add quantity controls (+/-)
- [ ] Add note textarea
- [ ] Sticky "Thêm vào giỏ" button at bottom
- [ ] Show total price dynamically
- [ ] Add loading state on submit
- [ ] Integrate with toast system for success message
- [ ] Ensure accessibility (focus trap, ARIA)

**Acceptance Criteria:**
- [ ] Modal full-screen on mobile (< 640px), centered on desktop
- [ ] All interactions smooth and intuitive
- [ ] "Thêm vào giỏ" button sticky at bottom
- [ ] Success toast shows after adding to cart
- [ ] Keyboard accessible (ESC to close, Tab navigation)
- [ ] Loading state during add to cart

**Dependencies:** Task 1.6 (Modal), 2.3 (Toast)  
**Blocks:** Task 3.2

---

### Task 2.7: Create Image Optimization Utilities
**US:** US-5.2  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Build image component with lazy loading and responsive images.

**Sub-tasks:**
- [ ] Create `src/components/common/Image.tsx`
- [ ] Support native lazy loading (loading="lazy")
- [ ] Support responsive images (srcset with 400w, 800w, 1200w)
- [ ] Add blur-up placeholder while loading
- [ ] Support WebP format with fallback
- [ ] Add TypeScript props interface

**Acceptance Criteria:**
- [ ] Images lazy load correctly
- [ ] Responsive images load appropriate size based on viewport
- [ ] Blur placeholder shows while loading
- [ ] WebP format used when supported
- [ ] TypeScript types exported

**Dependencies:** None  
**Blocks:** Task 2.1, 2.2, 3.1, 3.2

---

### Task 2.8: Setup Form Validation System
**US:** US-2.2  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 2

**Description:**
Document form validation patterns using React Hook Form + Zod.

**Sub-tasks:**
- [ ] Create `src/utils/validation.ts` with common Zod schemas
- [ ] Create example form with validation
- [ ] Document integration with FormField component
- [ ] Add error message translations (Vietnamese)

**Acceptance Criteria:**
- [ ] Common validation schemas available (email, phone, password, etc.)
- [ ] Error messages in Vietnamese
- [ ] Example form demonstrating usage

**Dependencies:** Task 1.4 (FormField)  
**Blocks:** Task 3.9, 3.10, 3.11

---

---

## Phase 3: Page-by-Page Migration

**Duration:** 15-20 days  
**Story Points:** 93  
**Goal:** Update all 11 customer pages with new design and components

### Week 1: Search & Browse (Day 1-5)

#### Task 3.1: Update RestaurantList Page
**US:** US-6.1  
**Story Points:** 13  
**Duration:** 3-5 days  
**Assignee:** Frontend Dev 1

**Description:**
Refactor RestaurantList page with new components and improved UX.

**Sub-tasks:**
- [ ] Update banner carousel with accessibility improvements
- [ ] Add play/pause button for auto-advance
- [ ] Add keyboard controls (Left/Right arrows)
- [ ] Update cuisine filter layout (grid on desktop, horizontal scroll on mobile)
- [ ] Update "Gần tôi" button with better loading state
- [ ] Replace restaurant cards with new RestaurantCard component
- [ ] Add skeleton loading (3-6 cards)
- [ ] Add empty state component
- [ ] Implement infinite scroll on mobile
- [ ] Keep pagination on desktop
- [ ] Debounce search input (300ms)
- [ ] Add error handling with retry

**Acceptance Criteria:**
- [ ] Banner carousel keyboard accessible
- [ ] Cuisine filter responsive (grid on desktop, scroll on mobile)
- [ ] "Gần tôi" button shows loading state
- [ ] Restaurant cards use new component
- [ ] Skeleton loading shows while fetching
- [ ] Empty state shows when no results
- [ ] Infinite scroll works on mobile
- [ ] Search debounced (300ms)
- [ ] All functionality works as before

**Dependencies:** Task 2.1 (RestaurantCard), 1.7 (Skeleton), 1.8 (EmptyState)  
**Blocks:** None

---

#### Task 3.2: Update RestaurantDetail Page
**US:** US-6.2  
**Story Points:** 13  
**Duration:** 3-5 days  
**Assignee:** Frontend Dev 2

**Description:**
Refactor RestaurantDetail page with new header, sticky tabs, and dish cards.

**Sub-tasks:**
- [ ] Update restaurant header with new design (cover photo, logo, badges)
- [ ] Make menu category tabs sticky below header
- [ ] Implement active category highlight on scroll
- [ ] Add smooth scroll when category tab clicked
- [ ] Replace dish display with new DishCard component
- [ ] Update ProductDetailModal integration
- [ ] Add "Combo" badges
- [ ] Handle unavailable items (gray out, "Hết món" label)
- [ ] Integrate toast notification on add to cart
- [ ] Add skeleton loading for menu
- [ ] Add error handling

**Acceptance Criteria:**
- [ ] Restaurant header matches design spec
- [ ] Category tabs sticky and highlight active category
- [ ] Smooth scroll to category on tab click
- [ ] Dish cards use new component
- [ ] Product modal enhanced with new design
- [ ] Success toast shows after add to cart
- [ ] Skeleton loading shows while fetching menu
- [ ] All functionality works as before

**Dependencies:** Task 2.2 (DishCard), 2.6 (ProductDetailModal), 2.3 (Toast)  
**Blocks:** None

---

### Week 2: Cart & Checkout (Day 6-10)

#### Task 3.3: Update Cart Page
**US:** US-6.3  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 1

**Description:**
Polish Cart page with better quantity controls and empty state.

**Sub-tasks:**
- [ ] Update cart item layout with new design
- [ ] Enhance quantity controls (+/- buttons, larger touch targets)
- [ ] Update "Remove" button with confirmation dialog
- [ ] Update order summary card (sticky on desktop)
- [ ] Update min order warning UI
- [ ] Update empty cart state with new EmptyState component
- [ ] Add loading states for mutations
- [ ] Integrate toast for feedback (item removed, quantity updated)
- [ ] Update "Thanh toán" button styling

**Acceptance Criteria:**
- [ ] Cart items match design spec
- [ ] Quantity controls easy to use on mobile (44x44px)
- [ ] Remove shows confirmation dialog
- [ ] Order summary sticky on desktop
- [ ] Empty state matches design
- [ ] Toast shows for successful actions
- [ ] All functionality works as before

**Dependencies:** Task 1.3 (Button), 1.8 (EmptyState), 2.3 (Toast), 2.4 (ConfirmDialog)  
**Blocks:** None

---

#### Task 3.4: Update Checkout Page
**US:** US-6.4  
**Story Points:** 13  
**Duration:** 3-5 days  
**Assignee:** Frontend Dev 2

**Description:**
Redesign Checkout page with progress stepper, address selection, and payment methods.

**Sub-tasks:**
- [ ] Add progress stepper component (Cart → Delivery → Payment)
- [ ] Redesign address selection (grid of cards with visual selection)
- [ ] Add "Thêm địa chỉ mới" button (opens modal)
- [ ] Implement address modal with map picker (placeholder for now, full implementation in Task 3.8)
- [ ] Redesign payment method selection (COD, VNPay with radio buttons + descriptions)
- [ ] Update order summary sidebar (sticky on mobile)
- [ ] Add form validation
- [ ] Add loading state for order placement
- [ ] Integrate toast for success/error
- [ ] Handle redirect to OrderSuccess on success

**Acceptance Criteria:**
- [ ] Progress stepper shows current step
- [ ] Address selection visual and intuitive
- [ ] Payment methods clear with descriptions
- [ ] Order summary sticky at bottom on mobile
- [ ] Validation prevents invalid submission
- [ ] Loading state shown during order placement
- [ ] Toast shows success/error message
- [ ] Redirects to OrderSuccess on success

**Dependencies:** Task 1.6 (Modal), 1.4 (FormField), 2.3 (Toast)  
**Blocks:** Task 3.8 (depends on map picker)

---

#### Task 3.5: Update OrderSuccess Page
**US:** US-6.5  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Enhance OrderSuccess page with animation and clear next steps.

**Sub-tasks:**
- [ ] Add animated checkmark icon (scale in with spring animation)
- [ ] Update heading and order code display
- [ ] Add order timeline component (4 steps, current highlighted)
- [ ] Display order details (items, prices, total)
- [ ] Update next action buttons ("Theo dõi đơn hàng", "Về trang chủ")
- [ ] Add Framer Motion animations

**Acceptance Criteria:**
- [ ] Checkmark animates in smoothly
- [ ] Order timeline clear and visual
- [ ] Order details displayed correctly
- [ ] Next action buttons prominent
- [ ] Celebratory tone in copy

**Dependencies:** Task 1.3 (Button)  
**Blocks:** None

---

### Week 3: Orders & Tracking (Day 11-15)

#### Task 3.6: Update MyOrders Page
**US:** US-6.6  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 2

**Description:**
Add filters and enhance order cards in MyOrders page.

**Sub-tasks:**
- [ ] Add filter bar (All, Pending, Delivering, Completed, Cancelled)
- [ ] Update order list with new OrderCard component
- [ ] Add quick action buttons (Theo dõi, Đánh giá)
- [ ] Add empty state for no orders
- [ ] Add skeleton loading
- [ ] Implement infinite scroll or pagination
- [ ] Handle filter changes (update URL query params)

**Acceptance Criteria:**
- [ ] Filter bar sticky at top
- [ ] Order cards use new component
- [ ] Quick actions show based on status
- [ ] Empty state shows when no orders
- [ ] Skeleton loading shows while fetching
- [ ] Filter persists in URL (shareable links)
- [ ] All functionality works as before

**Dependencies:** Task 2.5 (OrderCard), 1.7 (Skeleton), 1.8 (EmptyState)  
**Blocks:** None

---

#### Task 3.7: Update OrderTracking Page
**US:** US-6.7  
**Story Points:** 13  
**Duration:** 3-5 days  
**Assignee:** Frontend Dev 1

**Description:**
Enhance OrderTracking page with better timeline, map, and driver info.

**Sub-tasks:**
- [ ] Update status timeline (vertical, 5 steps, animated icons)
- [ ] Enhance map display (larger, better markers)
- [ ] Add ETA overlay on map
- [ ] Update driver info card with better layout
- [ ] Add "Call driver" and "Message driver" buttons
- [ ] Update order details section
- [ ] Ensure real-time updates work (WebSocket)
- [ ] Add loading state for initial data
- [ ] Handle error if order not found

**Acceptance Criteria:**
- [ ] Status timeline clear and animated
- [ ] Map shows driver, customer, route
- [ ] ETA prominently displayed
- [ ] Driver info card shows all details
- [ ] Call/message buttons work correctly
- [ ] Real-time updates smooth (WebSocket)
- [ ] Loading state shown initially
- [ ] Error handled gracefully

**Dependencies:** None (uses existing map components)  
**Blocks:** None

---

#### Task 3.8: Polish TrackingBanner
**US:** US-6.12  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 2

**Description:**
Add minor polish improvements to existing TrackingBanner.

**Sub-tasks:**
- [ ] Add pulse animation to driver marker
- [ ] Add "Call driver" quick action button
- [ ] Add haptic feedback on mobile (optional)
- [ ] Verify all accessibility features working
- [ ] Code cleanup and optimization

**Acceptance Criteria:**
- [ ] Driver marker pulses
- [ ] "Call driver" button works
- [ ] Haptic feedback on mobile (if supported)
- [ ] Accessibility verified (keyboard nav, ARIA)
- [ ] Code clean and optimized

**Dependencies:** None  
**Blocks:** None

---

### Week 4: Profile & Auth (Day 16-20)

#### Task 3.9: Update Addresses Page
**US:** US-6.8  
**Story Points:** 13  
**Duration:** 3-5 days  
**Assignee:** Frontend Dev 1

**Description:**
Redesign Addresses page with better list, add/edit modal, and map picker.

**Sub-tasks:**
- [ ] Update address list layout with new design
- [ ] Add "Set as default" action
- [ ] Add "Edit" and "Delete" actions (delete with confirmation)
- [ ] Create add/edit address modal
- [ ] Implement map picker in modal (click to select location)
- [ ] Add "Use current location" button in map picker
- [ ] Add form validation (label, address, phone required)
- [ ] Integrate toast for success messages
- [ ] Add empty state for no addresses

**Acceptance Criteria:**
- [ ] Address list matches design spec
- [ ] Default address marked with badge
- [ ] Set default, edit, delete actions work
- [ ] Add/edit modal with map picker functional
- [ ] Map picker allows clicking to select location
- [ ] "Use current location" works
- [ ] Form validation prevents invalid submission
- [ ] Toast shows success messages
- [ ] Empty state shows when no addresses

**Dependencies:** Task 1.6 (Modal), 1.4 (FormField), 2.3 (Toast), 2.4 (ConfirmDialog)  
**Blocks:** Task 3.4 (address selection uses this)

---

#### Task 3.10: Update Profile Page
**US:** US-6.9  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 2

**Description:**
Add avatar upload and statistics cards to Profile page.

**Sub-tasks:**
- [ ] Add avatar upload functionality (click to upload)
- [ ] Update profile form layout
- [ ] Add statistics cards (total orders, favorites, loyalty points) - optional
- [ ] Update form validation
- [ ] Integrate toast for success messages
- [ ] Update password change form
- [ ] Ensure phone is read-only

**Acceptance Criteria:**
- [ ] Avatar upload works (click to open file picker)
- [ ] Profile form matches design spec
- [ ] Statistics cards displayed (if data available)
- [ ] Form validation prevents invalid submission
- [ ] Toast shows success messages
- [ ] Password change works in separate form
- [ ] Phone field read-only

**Dependencies:** Task 1.4 (FormField), 2.3 (Toast)  
**Blocks:** None

---

#### Task 3.11: Update Login/Register Pages
**US:** US-6.10, US-6.11  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 1

**Description:**
Redesign Login and Register pages with better UX.

**Sub-tasks:**
- [ ] Update Login page layout (centered card, logo, welcome message)
- [ ] Add show/hide password toggle
- [ ] Add "Remember me" checkbox
- [ ] Add "Forgot password" link
- [ ] Update form validation and error messages
- [ ] Update Register page layout
- [ ] Add confirm password field with validation
- [ ] Add terms and privacy checkboxes
- [ ] Integrate toast for errors
- [ ] Add loading states

**Acceptance Criteria:**
- [ ] Login page matches design spec
- [ ] Register page matches design spec
- [ ] Show/hide password works
- [ ] Form validation prevents invalid submission
- [ ] Error messages clear and in Vietnamese
- [ ] Toast shows errors
- [ ] Loading state shown during submission
- [ ] Redirect works after successful login/register

**Dependencies:** Task 1.4 (FormField), 1.3 (Button), 2.3 (Toast)  
**Blocks:** None

---


## Phase 4: Accessibility Audit

**Duration:** 5 days  
**Story Points:** 23  
**Goal:** Ensure WCAG AA compliance and fix all accessibility issues

### Task 4.1: Setup Accessibility Testing Tools
**US:** NFR-A11Y-001, NFR-A11Y-002, NFR-A11Y-003  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 1

**Description:**
Setup automated accessibility testing tools.

**Sub-tasks:**
- [ ] Install @axe-core/playwright
- [ ] Install Lighthouse CI
- [ ] Create accessibility test script
- [ ] Add to CI/CD pipeline
- [ ] Document how to run tests locally

**Acceptance Criteria:**
- [ ] axe-core tests run in CI
- [ ] Lighthouse accessibility audit in CI
- [ ] Tests fail if violations found
- [ ] Documentation available for local testing

**Dependencies:** None  
**Blocks:** Task 4.2, 4.3

---

### Task 4.2: Run Automated Accessibility Tests
**US:** NFR-A11Y-001, NFR-A11Y-002, NFR-A11Y-003  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Run automated accessibility tests on all pages and document violations.

**Sub-tasks:**
- [ ] Run axe-core on all 11 customer pages
- [ ] Run Lighthouse accessibility audit on all pages
- [ ] Document all violations in spreadsheet or issue tracker
- [ ] Prioritize violations (critical, high, medium, low)
- [ ] Assign violations to team members

**Acceptance Criteria:**
- [ ] All pages tested with axe-core and Lighthouse
- [ ] Violations documented with page, severity, rule, element
- [ ] Violations prioritized and assigned

**Dependencies:** Task 4.1  
**Blocks:** Task 4.3

---

### Task 4.3: Fix Automated Accessibility Violations
**US:** NFR-A11Y-001, NFR-A11Y-002, NFR-A11Y-003  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 1 & 2

**Description:**
Fix all critical and high-priority accessibility violations.

**Sub-tasks:**
- [ ] Fix missing alt text on images
- [ ] Fix missing labels on form inputs
- [ ] Fix color contrast issues
- [ ] Fix missing ARIA labels on icon buttons
- [ ] Fix heading hierarchy issues
- [ ] Fix missing landmarks (header, nav, main, footer)
- [ ] Fix tab order issues
- [ ] Re-run tests to verify fixes

**Acceptance Criteria:**
- [ ] All critical violations fixed
- [ ] All high-priority violations fixed
- [ ] axe-core tests pass with 0 violations
- [ ] Lighthouse accessibility score >= 95

**Dependencies:** Task 4.2  
**Blocks:** None

---

### Task 4.4: Manual Keyboard Navigation Testing
**US:** US-4.1, NFR-A11Y-004  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 2

**Description:**
Manually test keyboard navigation on all pages.

**Sub-tasks:**
- [ ] Test tab order on all pages (should be logical)
- [ ] Test focus indicators visible on all interactive elements
- [ ] Test ESC key closes modals, dropdowns, expandable content
- [ ] Test Enter/Space activates buttons and links
- [ ] Test Arrow keys navigate carousels and select inputs
- [ ] Document any issues found
- [ ] Fix issues found

**Acceptance Criteria:**
- [ ] All pages fully keyboard accessible
- [ ] Tab order logical on all pages
- [ ] Focus indicators visible (3px outline, 2px offset)
- [ ] ESC, Enter, Space, Arrow keys work as expected
- [ ] No keyboard traps

**Dependencies:** Task 4.3  
**Blocks:** None

---

### Task 4.5: Screen Reader Testing
**US:** US-4.2, NFR-A11Y-005  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Test all pages with NVDA (Windows) and VoiceOver (Mac/iOS).

**Sub-tasks:**
- [ ] Install NVDA on Windows (or use VM)
- [ ] Test all 11 pages with NVDA
- [ ] Test all 11 pages with VoiceOver (Mac/iOS if available)
- [ ] Document issues (missing labels, incorrect announcements, etc.)
- [ ] Fix issues found
- [ ] Re-test to verify fixes

**Acceptance Criteria:**
- [ ] All pages tested with NVDA
- [ ] All pages tested with VoiceOver (if available)
- [ ] All images have proper alt text
- [ ] All buttons have accessible names
- [ ] All form inputs have associated labels
- [ ] Live regions announce dynamic content
- [ ] Loading states announced
- [ ] Modals announce open/close

**Dependencies:** Task 4.3  
**Blocks:** None

---

### Task 4.6: Color Contrast Verification
**US:** US-4.3, NFR-A11Y-006, NFR-A11Y-007  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 2

**Description:**
Verify all color combinations meet WCAG AA contrast requirements.

**Sub-tasks:**
- [ ] Use WebAIM Contrast Checker to verify all text colors
- [ ] Verify UI component colors (buttons, inputs, badges)
- [ ] Document any failures
- [ ] Fix failures (adjust colors to meet 4.5:1 for text, 3:1 for UI)
- [ ] Re-verify after fixes

**Acceptance Criteria:**
- [ ] All text meets 4.5:1 contrast ratio (normal text)
- [ ] All large text meets 3:1 contrast ratio
- [ ] All UI components meet 3:1 contrast ratio
- [ ] Focus indicators meet 3:1 contrast ratio with background
- [ ] No color-only indicators (use icons + color)

**Dependencies:** Task 4.3  
**Blocks:** None

---

---

## Phase 5: Performance Optimization

**Duration:** 5 days  
**Story Points:** 28  
**Goal:** Achieve Lighthouse Performance >= 90, FCP < 1.5s, LCP < 2.5s

### Task 5.1: Implement Code Splitting
**US:** US-5.1, NFR-PERF-001  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Implement route-based code splitting for all pages.

**Sub-tasks:**
- [ ] Wrap all route components with React.lazy()
- [ ] Add Suspense with PageLoader fallback
- [ ] Verify each page is a separate chunk in build output
- [ ] Test that pages load correctly
- [ ] Measure bundle size reduction

**Acceptance Criteria:**
- [ ] All pages lazy loaded
- [ ] Each page is separate chunk in build output
- [ ] Initial bundle size < 200KB gzipped
- [ ] Pages load correctly without errors
- [ ] Bundle size reduced by 20%+ compared to baseline

**Dependencies:** None  
**Blocks:** None

---

### Task 5.2: Optimize Images
**US:** US-5.2, NFR-PERF-002  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 2

**Description:**
Implement comprehensive image optimization strategy.

**Sub-tasks:**
- [ ] Replace all <img> tags with optimized Image component (Task 2.7)
- [ ] Add lazy loading to all images (loading="lazy")
- [ ] Add responsive images (srcset with 400w, 800w, 1200w)
- [ ] Compress existing images (thumbnails < 100KB, hero < 300KB)
- [ ] Add blur-up placeholders
- [ ] Test WebP support with fallback
- [ ] Measure impact on LCP

**Acceptance Criteria:**
- [ ] All images use optimized Image component
- [ ] Lazy loading works correctly
- [ ] Responsive images load appropriate size
- [ ] Blur placeholders show while loading
- [ ] WebP used when supported
- [ ] LCP improved by 20%+

**Dependencies:** Task 2.7 (Image component)  
**Blocks:** None

---

### Task 5.3: Optimize React Query Caching
**US:** US-5.3, NFR-PERF-006, NFR-PERF-007  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Fine-tune React Query caching strategy for optimal performance.

**Sub-tasks:**
- [ ] Review all useQuery calls and set appropriate staleTime
- [ ] Static data (cuisines, restaurant menu): 30 min stale time
- [ ] Dynamic data (cart, active order): 0 stale time
- [ ] Paginated data: enable keepPreviousData
- [ ] Add prefetching for next page on hover
- [ ] Add optimistic updates for mutations (cart)
- [ ] Measure impact on perceived performance

**Acceptance Criteria:**
- [ ] All queries have appropriate stale times
- [ ] Paginated data keeps previous data while fetching
- [ ] Prefetching improves perceived performance
- [ ] Optimistic updates make mutations feel instant
- [ ] No unnecessary refetches

**Dependencies:** None  
**Blocks:** None

---

### Task 5.4: Add Search Input Debouncing
**US:** US-5.3, NFR-PERF-005  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 2

**Description:**
Add debouncing to search inputs to reduce API calls.

**Sub-tasks:**
- [ ] Add debounce to RestaurantList search input (300ms)
- [ ] Add debounce to other search inputs if applicable
- [ ] Test that search works smoothly
- [ ] Measure reduction in API calls

**Acceptance Criteria:**
- [ ] Search input debounced 300ms
- [ ] Search works smoothly (no lag)
- [ ] API calls reduced by 70%+ during typing

**Dependencies:** None  
**Blocks:** None

---

### Task 5.5: Implement Virtualization (If Needed)
**US:** US-5.3, NFR-PERF-008  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Implement virtualization for long lists (MyOrders if > 100 orders).

**Sub-tasks:**
- [ ] Install @tanstack/react-virtual
- [ ] Implement virtualization for MyOrders list
- [ ] Test with 100+ orders
- [ ] Measure performance improvement
- [ ] Add fallback for lists < 100 items

**Acceptance Criteria:**
- [ ] MyOrders list virtualized when > 100 orders
- [ ] Smooth scrolling performance
- [ ] No visual glitches
- [ ] Performance improved by 50%+ for long lists

**Dependencies:** None  
**Blocks:** None  
**Note:** Only implement if MyOrders performance is poor with 100+ orders

---

### Task 5.6: Run Lighthouse Performance Audit
**US:** NFR-PERF-001 to NFR-PERF-009  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 2

**Description:**
Run Lighthouse performance audit on all pages and optimize further.

**Sub-tasks:**
- [ ] Run Lighthouse on all 11 pages (desktop & mobile)
- [ ] Document performance scores (FCP, LCP, TTI, TBT, CLS)
- [ ] Identify bottlenecks (slow images, large JS bundles, etc.)
- [ ] Fix bottlenecks
- [ ] Re-run Lighthouse to verify improvements
- [ ] Generate performance report

**Acceptance Criteria:**
- [ ] Lighthouse Performance >= 90 (desktop)
- [ ] Lighthouse Performance >= 85 (mobile)
- [ ] FCP < 1.5s
- [ ] LCP < 2.5s
- [ ] TTI < 3.5s
- [ ] TBT < 300ms
- [ ] CLS < 0.1
- [ ] Performance report generated

**Dependencies:** Task 5.1, 5.2, 5.3, 5.4  
**Blocks:** None

---

### Task 5.7: Setup Performance Monitoring
**US:** NFR-PERF-001 to NFR-PERF-009  
**Story Points:** 2  
**Duration:** 2-4 hours  
**Assignee:** Frontend Dev 1

**Description:**
Setup performance monitoring in CI/CD to prevent regressions.

**Sub-tasks:**
- [ ] Install Lighthouse CI
- [ ] Configure performance budgets
- [ ] Add to CI/CD pipeline
- [ ] Configure to fail build if budgets exceeded
- [ ] Document performance budgets

**Acceptance Criteria:**
- [ ] Lighthouse CI runs on every PR
- [ ] Performance budgets configured
- [ ] Build fails if performance regresses
- [ ] Performance budgets documented

**Dependencies:** Task 5.6  
**Blocks:** None

---

---

## Phase 6: Testing & QA

**Duration:** 5 days  
**Story Points:** 25  
**Goal:** Ensure quality, fix bugs, and verify cross-browser compatibility

### Task 6.1: Write Component Unit Tests
**US:** NFR-MAIN-007  
**Story Points:** 8  
**Duration:** 2-3 days  
**Assignee:** Frontend Dev 1

**Description:**
Write unit tests for new components.

**Sub-tasks:**
- [ ] Setup Vitest + React Testing Library (if not already)
- [ ] Write tests for Button component (all variants, sizes, states)
- [ ] Write tests for FormField component (validation, error display)
- [ ] Write tests for Card component
- [ ] Write tests for Modal component (open/close, ESC, focus trap)
- [ ] Write tests for Toast system
- [ ] Write tests for ConfirmDialog
- [ ] Run tests and ensure 80%+ coverage

**Acceptance Criteria:**
- [ ] All new components have unit tests
- [ ] Tests cover happy path and edge cases
- [ ] Tests pass in CI
- [ ] Coverage >= 80% for new components

**Dependencies:** None  
**Blocks:** None

---

### Task 6.2: Write Visual Regression Tests
**US:** NFR-MAIN-008  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 2

**Description:**
Write visual regression tests for critical pages.

**Sub-tasks:**
- [ ] Setup Playwright with screenshot comparison
- [ ] Write visual tests for RestaurantList
- [ ] Write visual tests for RestaurantDetail
- [ ] Write visual tests for Cart
- [ ] Write visual tests for Checkout
- [ ] Write visual tests for MyOrders
- [ ] Write visual tests for OrderTracking
- [ ] Generate baseline screenshots
- [ ] Add to CI/CD pipeline

**Acceptance Criteria:**
- [ ] Visual tests for 6 critical pages
- [ ] Baseline screenshots generated
- [ ] Tests fail if visual differences detected
- [ ] Tests run in CI on every PR

**Dependencies:** None  
**Blocks:** None

---

### Task 6.3: E2E Testing for Critical Flows
**US:** Quality acceptance  
**Story Points:** 5  
**Duration:** 1-2 days  
**Assignee:** Frontend Dev 1

**Description:**
Write end-to-end tests for critical user flows.

**Sub-tasks:**
- [ ] Setup Playwright for E2E tests (if not already)
- [ ] Write E2E test: Browse restaurants → Select restaurant → Add dish to cart → Checkout → Place order
- [ ] Write E2E test: Login → View orders → View order tracking
- [ ] Write E2E test: Register new account
- [ ] Write E2E test: Manage addresses (add, edit, delete, set default)
- [ ] Run tests locally and in CI

**Acceptance Criteria:**
- [ ] 4 critical flows tested end-to-end
- [ ] Tests pass consistently (< 5% flakiness)
- [ ] Tests run in CI on every PR

**Dependencies:** None  
**Blocks:** None

---

### Task 6.4: Cross-Browser Testing
**US:** NFR-BC-001 to NFR-BC-006  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 2

**Description:**
Test all pages on Chrome, Safari, Firefox, Edge.

**Sub-tasks:**
- [ ] Test all 11 pages on Chrome (desktop & mobile)
- [ ] Test all 11 pages on Safari (desktop & iOS)
- [ ] Test all 11 pages on Firefox (desktop)
- [ ] Test all 11 pages on Edge (desktop)
- [ ] Document any browser-specific issues
- [ ] Fix issues found
- [ ] Re-test to verify fixes

**Acceptance Criteria:**
- [ ] All pages work on Chrome 90+
- [ ] All pages work on Safari 14+
- [ ] All pages work on Firefox 88+
- [ ] All pages work on Edge 90+
- [ ] No critical bugs on any browser
- [ ] Browser-specific issues documented and fixed

**Dependencies:** None  
**Blocks:** None

---

### Task 6.5: Mobile Device Testing
**US:** NFR-DC-001 to NFR-DC-005  
**Story Points:** 3  
**Duration:** 4-8 hours  
**Assignee:** Frontend Dev 1

**Description:**
Test all pages on real mobile devices (iOS, Android).

**Sub-tasks:**
- [ ] Test on iPhone SE or similar (smallest iOS device)
- [ ] Test on iPhone 12/13/14 (medium iOS device)
- [ ] Test on iPhone 14 Pro Max (largest iOS device)
- [ ] Test on Android device 360x640 (smallest)
- [ ] Test on Android device 1080x1920 (medium)
- [ ] Test on iPad or similar tablet
- [ ] Document any device-specific issues
- [ ] Fix issues found
- [ ] Re-test to verify fixes

**Acceptance Criteria:**
- [ ] All pages work on iPhone SE and larger
- [ ] All pages work on Android 360x640 and larger
- [ ] All pages work on tablets
- [ ] Touch targets min 44x44px on all devices
- [ ] No device-specific critical bugs

**Dependencies:** None  
**Blocks:** None

---

### Task 6.6: Bug Fixing & Polish
**US:** Quality acceptance  
**Story Points:** 1  
**Duration:** Ongoing throughout QA  
**Assignee:** Frontend Dev 1 & 2

**Description:**
Fix all bugs found during testing phase.

**Sub-tasks:**
- [ ] Triage all bugs (critical, high, medium, low)
- [ ] Fix all critical bugs
- [ ] Fix all high-priority bugs
- [ ] Fix medium-priority bugs if time allows
- [ ] Document known low-priority issues for future work
- [ ] Re-test after fixes

**Acceptance Criteria:**
- [ ] Zero critical bugs
- [ ] Zero high-priority bugs
- [ ] All known bugs documented

**Dependencies:** Task 6.1, 6.2, 6.3, 6.4, 6.5  
**Blocks:** None

---

---

## Summary by Phase

| Phase | Duration | Story Points | Tasks | Key Deliverables |
|-------|----------|--------------|-------|------------------|
| **Phase 1** | 8-10 days | 38 | 10 | Theme config, base components (Button, FormField, Card, Modal, Skeleton, EmptyState), ErrorBoundary |
| **Phase 2** | 8-10 days | 46 | 8 | RestaurantCard, DishCard, OrderCard, Toast system, ConfirmDialog, Image optimization, Form validation |
| **Phase 3** | 15-20 days | 93 | 11 | All 11 pages updated with new design |
| **Phase 4** | 5 days | 23 | 6 | WCAG AA compliance, 0 axe violations, Lighthouse A11y >= 95 |
| **Phase 5** | 5 days | 28 | 7 | Code splitting, image optimization, React Query tuning, Lighthouse Perf >= 90 |
| **Phase 6** | 5 days | 25 | 6 | Unit tests (80%+ coverage), visual tests, E2E tests, cross-browser testing |
| **TOTAL** | **46-55 days** | **253** | **48** | Complete UI/UX overhaul with testing |

---

## Dependencies Map

```
Phase 1 (Foundation)
├── Task 1.1 (Theme) → Blocks all
├── Task 1.2 (CSS Vars) → Blocks 1.3-1.9
├── Task 1.3 (Button) → Blocks 1.8, 1.9, Phase 2+3
├── Task 1.4 (FormField) → Blocks 2.8, Phase 3 (forms)
├── Task 1.5 (Card) → Blocks 2.1, 2.2, 2.5
├── Task 1.6 (Modal) → Blocks 2.4, 2.6, Phase 3 (modals)
├── Task 1.7 (Skeleton) → Blocks 2.1, 2.2, 3.1, 3.2, 3.6
├── Task 1.8 (EmptyState) → Blocks 3.3, 3.6
└── Task 1.9 (ErrorBoundary) → No blockers

Phase 2 (Components)
├── Task 2.1 (RestaurantCard) → Blocks 3.1
├── Task 2.2 (DishCard) → Blocks 3.2
├── Task 2.3 (Toast) → Blocks 3.2, 3.3, 3.4, 3.8, 3.9, 3.10, 3.11
├── Task 2.4 (ConfirmDialog) → Blocks 3.3, 3.8
├── Task 2.5 (OrderCard) → Blocks 3.6
├── Task 2.6 (ProductDetailModal) → Blocks 3.2
├── Task 2.7 (Image) → Blocks 2.1, 2.2, 3.1, 3.2, 5.2
└── Task 2.8 (Form validation) → Blocks 3.9, 3.10, 3.11

Phase 3 (Pages) - Can be parallelized by week
├── Week 1: Task 3.1, 3.2 (independent)
├── Week 2: Task 3.3, 3.4, 3.5 (3.4 depends on 3.8 for map picker)
├── Week 3: Task 3.6, 3.7, 3.8 (independent)
└── Week 4: Task 3.9, 3.10, 3.11 (3.4 depends on 3.9)

Phase 4-6 (QA) - Can be parallelized
└── All tasks can run in parallel with proper coordination
```

---

## Risk Mitigation

### High-Risk Tasks (Potential Blockers)
1. **Task 3.9 (Addresses with map picker)** - 13 points, complex
   - Mitigation: Start early in Week 4, allocate extra time if needed
   - Fallback: Simplify map picker to text input + geocoding

2. **Task 3.4 (Checkout redesign)** - 13 points, depends on Task 3.9
   - Mitigation: Implement placeholder address modal first, full map picker later
   - Fallback: Keep existing address selection, enhance styling only

3. **Task 5.5 (Virtualization)** - Optional, only if needed
   - Mitigation: Test MyOrders performance first, skip if adequate
   - Fallback: Keep pagination for long lists

### Medium-Risk Tasks
1. **Task 4.5 (Screen reader testing)** - Requires NVDA/VoiceOver
   - Mitigation: Use BrowserStack or similar for cross-platform testing
   - Fallback: Focus on NVDA only (Windows), document VoiceOver as "not tested"

2. **Task 6.5 (Mobile device testing)** - Requires real devices
   - Mitigation: Use BrowserStack Device Lab
   - Fallback: Test on emulators + 1-2 real devices

---

## Tracking Progress

### Definition of Done (Per Task)
- [ ] All sub-tasks completed
- [ ] Code reviewed by peer
- [ ] Unit tests written and passing (if applicable)
- [ ] Accessibility verified (keyboard nav, screen reader)
- [ ] Responsive tested (mobile, tablet, desktop)
- [ ] Browser tested (Chrome, Safari, Firefox)
- [ ] Merged to main branch

### Weekly Check-ins
- **Monday:** Plan week, assign tasks, unblock issues
- **Wednesday:** Mid-week sync, adjust if behind
- **Friday:** Demo completed work, retrospective

### Metrics to Track
- Story points completed per week (target: 20-25 per developer)
- Lighthouse scores (Performance, Accessibility)
- Bundle size (target: < 200KB gzipped)
- Test coverage (target: >= 80%)
- Bug count (target: 0 critical, 0 high)

---

## Appendix: Task Checklist

### Phase 1: Design System Foundation
- [ ] Task 1.1: Create Theme Configuration (5 pts)
- [ ] Task 1.2: Setup CSS Variables (3 pts)
- [ ] Task 1.3: Create Base Component: Button (5 pts)
- [ ] Task 1.4: Create Base Component: FormField (8 pts)
- [ ] Task 1.5: Create Base Component: Card (3 pts)
- [ ] Task 1.6: Create Base Component: Modal (5 pts)
- [ ] Task 1.7: Create Base Component: Skeleton Loader (3 pts)
- [ ] Task 1.8: Create Base Component: EmptyState (2 pts)
- [ ] Task 1.9: Create ErrorBoundary Component (3 pts)
- [ ] Task 1.10: Document Design System (2 pts)

### Phase 2: Core Component Library
- [ ] Task 2.1: Create RestaurantCard Component (8 pts)
- [ ] Task 2.2: Create DishCard Component (8 pts)
- [ ] Task 2.3: Create Toast Notification System (5 pts)
- [ ] Task 2.4: Create ConfirmDialog Hook (5 pts)
- [ ] Task 2.5: Create OrderCard Component (5 pts)
- [ ] Task 2.6: Enhance ProductDetailModal (8 pts)
- [ ] Task 2.7: Create Image Optimization Utilities (5 pts)
- [ ] Task 2.8: Setup Form Validation System (2 pts)

### Phase 3: Page-by-Page Migration
- [ ] Task 3.1: Update RestaurantList Page (13 pts)
- [ ] Task 3.2: Update RestaurantDetail Page (13 pts)
- [ ] Task 3.3: Update Cart Page (8 pts)
- [ ] Task 3.4: Update Checkout Page (13 pts)
- [ ] Task 3.5: Update OrderSuccess Page (5 pts)
- [ ] Task 3.6: Update MyOrders Page (8 pts)
- [ ] Task 3.7: Update OrderTracking Page (13 pts)
- [ ] Task 3.8: Polish TrackingBanner (3 pts)
- [ ] Task 3.9: Update Addresses Page (13 pts)
- [ ] Task 3.10: Update Profile Page (8 pts)
- [ ] Task 3.11: Update Login/Register Pages (8 pts)

### Phase 4: Accessibility Audit
- [ ] Task 4.1: Setup Accessibility Testing Tools (2 pts)
- [ ] Task 4.2: Run Automated Accessibility Tests (3 pts)
- [ ] Task 4.3: Fix Automated Accessibility Violations (8 pts)
- [ ] Task 4.4: Manual Keyboard Navigation Testing (3 pts)
- [ ] Task 4.5: Screen Reader Testing (5 pts)
- [ ] Task 4.6: Color Contrast Verification (2 pts)

### Phase 5: Performance Optimization
- [ ] Task 5.1: Implement Code Splitting (5 pts)
- [ ] Task 5.2: Optimize Images (8 pts)
- [ ] Task 5.3: Optimize React Query Caching (3 pts)
- [ ] Task 5.4: Add Search Input Debouncing (2 pts)
- [ ] Task 5.5: Implement Virtualization (5 pts, optional)
- [ ] Task 5.6: Run Lighthouse Performance Audit (3 pts)
- [ ] Task 5.7: Setup Performance Monitoring (2 pts)

### Phase 6: Testing & QA
- [ ] Task 6.1: Write Component Unit Tests (8 pts)
- [ ] Task 6.2: Write Visual Regression Tests (5 pts)
- [ ] Task 6.3: E2E Testing for Critical Flows (5 pts)
- [ ] Task 6.4: Cross-Browser Testing (3 pts)
- [ ] Task 6.5: Mobile Device Testing (3 pts)
- [ ] Task 6.6: Bug Fixing & Polish (1 pt, ongoing)

---

**Total Tasks:** 48  
**Total Story Points:** 253  
**Estimated Duration:** 46-55 days (8-10 weeks)  
**Team Size:** 2-3 Frontend Developers

---

**Document Version:** 1.0  
**Last Updated:** 2025-01-26  
**Status:** Ready for Execution

