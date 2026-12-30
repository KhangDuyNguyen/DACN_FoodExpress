# Comprehensive UI/UX Improvements - Design Document

**Feature:** Toàn diện cải thiện UI/UX cho FoodExpress Customer App  
**Created:** 2025-01-26  
**Status:** Design Phase  
**Owner:** Development Team

---

## 1. Executive Summary

### 1.1 Overview
Dự án này nhằm nâng cấp toàn diện trải nghiệm người dùng (UX) và giao diện (UI) cho toàn bộ ứng dụng FoodExpress customer-facing. Cải thiện bao gồm:

- **Design System**: Xây dựng hệ thống thiết kế nhất quán
- **Accessibility**: Đạt chuẩn WCAG AA compliance
- **Performance**: Tối ưu tốc độ load và tương tác
- **Responsive**: Mobile-first, mượt mà trên mọi kích thước màn hình
- **Component Library**: Thư viện component tái sử dụng
- **Page-by-page**: Cải thiện từng trang một cách có hệ thống

### 1.2 Goals

#### Primary Goals
1. **Consistency** - Trải nghiệm đồng nhất trên tất cả các trang
2. **Accessibility** - Người khuyết tật có thể sử dụng app dễ dàng
3. **Performance** - Trang load nhanh < 2s, tương tác < 100ms
4. **Mobile-First** - 70% traffic từ mobile, ưu tiên trải nghiệm di động

#### Success Metrics
- Time to Interactive (TTI) < 2.5s
- First Contentful Paint (FCP) < 1.5s
- Lighthouse Accessibility Score >= 95
- Bounce rate giảm 15%
- Conversion rate tăng 20%

### 1.3 Current State Analysis

**Strengths:**
- Đã có design tokens cơ bản (`--accent`, `--ink`, `--warm`)
- Component `fe-` prefix convention rõ ràng
- Responsive breakpoints đã được định nghĩa
- Shadow, spacing đã có hệ thống

**Pain Points:**
- **Inconsistent loading states** - Một số trang thiếu loading feedback
- **Limited accessibility** - Keyboard nav chưa đầy đủ, contrast chưa đủ ở một số chỗ
- **Mixed styling approach** - Vừa Tailwind utility, vừa custom CSS classes
- **No design system documentation** - Chưa có single source of truth
- **Performance gaps** - Chưa có code splitting, lazy loading chưa tối ưu
- **Mobile UX issues** - Touch targets đôi khi < 44px, text quá nhỏ

---

## 2. Design System

### 2.1 Color Palette

#### Primary Colors
```css
--primary-50: #f0fdf4;   /* Lightest green - backgrounds */
--primary-100: #dcfce7;  /* Light green - hover states */
--primary-200: #bbf7d0;  /* Soft green - badges */
--primary-300: #86efac;  /* Medium green - decorative */
--primary-400: #4ade80;  /* Bright green - secondary actions */
--primary-500: #16a34a;  /* Main brand green - primary buttons */
--primary-600: #15803d;  /* Dark green - hover on primary */
--primary-700: #166534;  /* Darker green - text */
--primary-800: #14532d;  /* Darkest green - headings */
--primary-900: #052e16;  /* Almost black green */
```

#### Neutral Colors (Grays)
```css
--gray-50: #fafafa;
--gray-100: #f4f5f8;     /* Current light background */
--gray-200: #e8e8ee;     /* Borders */
--gray-300: #d9dce3;     /* Dividers */
--gray-400: #bbc2d0;     /* Input borders */
--gray-500: #9095a3;     /* Muted text */
--gray-600: #6b7280;     /* Secondary text */
--gray-700: #536076;     /* Current --muted */
--gray-800: #374151;     /* Body text */
--gray-900: #101d32;     /* Current --ink, headings */
```

#### Semantic Colors
```css
/* Success */
--success-50: #f0fdf4;
--success-500: #16a34a;
--success-700: #15803d;

/* Warning */
--warning-50: #fffbeb;
--warning-500: #f59e0b;
--warning-700: #b45309;

/* Error */
--error-50: #fef2f2;
--error-500: #ef4444;
--error-700: #b91c1c;

/* Info */
--info-50: #eff6ff;
--info-500: #3b82f6;
--info-700: #1d4ed8;
```

#### Usage Guidelines
- **Primary buttons**: `--primary-500` background, white text
- **Text links**: `--primary-600`
- **Body text**: `--gray-900` for high emphasis, `--gray-700` for medium
- **Error messages**: `--error-700` text
- **Success messages**: `--success-700` text
- **Minimum contrast ratio**: 4.5:1 for text, 3:1 for UI components

### 2.2 Typography

#### Font Family
```css
--font-sans: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
--font-mono: "SF Mono", Monaco, "Cascadia Mono", "Roboto Mono", Consolas, monospace;
```

#### Type Scale
```css
/* Headings */
--text-5xl: 48px;  /* Hero headings (h1 on landing) */
--text-4xl: 36px;  /* Page titles (h1) */
--text-3xl: 30px;  /* Section titles (h2) */
--text-2xl: 24px;  /* Subsection titles (h3) */
--text-xl: 20px;   /* Card titles (h4) */
--text-lg: 18px;   /* Large body, button text */

/* Body */
--text-base: 16px; /* Default body text */
--text-sm: 14px;   /* Secondary text, labels */
--text-xs: 12px;   /* Captions, helper text */
--text-2xs: 10px;  /* Tiny labels, badges */
```

#### Font Weights
```css
--font-light: 300;
--font-normal: 400;
--font-medium: 500;
--font-semibold: 600;
--font-bold: 700;
--font-extrabold: 800;
--font-black: 900;
```

#### Line Heights
```css
--leading-none: 1;
--leading-tight: 1.25;
--leading-snug: 1.375;
--leading-normal: 1.5;
--leading-relaxed: 1.625;
--leading-loose: 2;
```

#### Usage Guidelines
- **Headings**: Font weight 700-900, tight line-height (1.1-1.25)
- **Body text**: Font weight 400-500, normal line-height (1.5)
- **Buttons**: Font weight 600-700, uppercase or sentence case
- **Small text**: Minimum 12px on mobile, 14px preferred
- **Line length**: Max 75 characters for readability

### 2.3 Spacing System

#### Scale (4px base grid)
```css
--space-0: 0;
--space-1: 4px;
--space-2: 8px;
--space-3: 12px;
--space-4: 16px;
--space-5: 20px;
--space-6: 24px;
--space-8: 32px;
--space-10: 40px;
--space-12: 48px;
--space-16: 64px;
--space-20: 80px;
--space-24: 96px;
--space-32: 128px;
```

#### Usage
- **Tight spacing**: 4-8px between related elements (icon + text)
- **Default spacing**: 12-16px between components
- **Section spacing**: 24-32px between major sections
- **Page padding**: 16px mobile, 24-52px desktop (current --gutter)

### 2.4 Border Radius
```css
--radius-sm: 6px;    /* Inputs, small cards */
--radius-md: 10px;   /* Buttons, medium cards */
--radius-lg: 16px;   /* Large cards, modals */
--radius-xl: 20px;   /* Hero sections */
--radius-2xl: 24px;  /* Full-page elements */
--radius-full: 9999px; /* Pills, circular avatars */
```

### 2.5 Shadows

#### Elevation Levels
```css
--shadow-xs: 0 1px 2px rgba(16, 29, 50, 0.05);
--shadow-sm: 0 1px 3px rgba(23, 42, 71, 0.08), 0 1px 2px rgba(23, 42, 71, 0.06);
--shadow-md: 0 4px 6px rgba(23, 42, 71, 0.07), 0 2px 4px rgba(23, 42, 71, 0.06);
--shadow-lg: 0 10px 15px rgba(23, 42, 71, 0.10), 0 4px 6px rgba(23, 42, 71, 0.05);
--shadow-xl: 0 20px 25px rgba(23, 42, 71, 0.10), 0 10px 10px rgba(23, 42, 71, 0.04);
--shadow-2xl: 0 25px 50px rgba(23, 42, 71, 0.15);
--shadow-inner: inset 0 2px 4px rgba(16, 29, 50, 0.06);
```

#### Current Shadow (from customer.css)
```css
--shadow: 0 4px 16px #172a4710, 0 1px 3px #172a4708; /* Similar to shadow-lg */
```

#### Usage
- **Cards**: `--shadow-sm` default, `--shadow-lg` on hover
- **Modals/Dialogs**: `--shadow-2xl`
- **Dropdowns**: `--shadow-xl`
- **Buttons**: `--shadow-xs` or none
- **Sticky header**: `--shadow-sm`

### 2.6 Animation Timing

#### Duration
```css
--duration-fast: 100ms;    /* Active states, micro-interactions */
--duration-normal: 200ms;  /* Hover states, transitions */
--duration-slow: 300ms;    /* Slide-ins, complex animations */
--duration-slower: 500ms;  /* Page transitions */
```

#### Easing Functions
```css
--ease-in: cubic-bezier(0.4, 0, 1, 1);
--ease-out: cubic-bezier(0, 0, 0.2, 1);
--ease-in-out: cubic-bezier(0.4, 0, 0.2, 1);
--ease-bounce: cubic-bezier(0.68, -0.55, 0.265, 1.55);
```

#### Usage
- **Hover effects**: 150-200ms, ease-in-out
- **Active states**: 100ms, ease-out
- **Modals opening**: 200ms fade + 300ms slide, ease-out
- **Loading spinners**: Linear rotation
- **Respect prefers-reduced-motion**: Disable all animations when user prefers

---

## 3. Component Design Patterns

### 3.1 Buttons

#### Variants

**Primary Button** (Main CTAs)
```tsx
className="inline-flex items-center justify-center gap-2 px-5 py-2.5 
  bg-primary-500 hover:bg-primary-600 active:bg-primary-700
  text-white font-semibold text-sm rounded-full
  shadow-sm hover:shadow-md
  transition-all duration-200
  disabled:opacity-50 disabled:cursor-not-allowed
  focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 
  focus-visible:outline-primary-500"
```

**Secondary Button** (Alternative actions)
```tsx
className="inline-flex items-center justify-center gap-2 px-5 py-2.5
  bg-white hover:bg-gray-50 active:bg-gray-100
  text-gray-900 font-semibold text-sm rounded-full
  border border-gray-300 hover:border-gray-400
  transition-all duration-200
  disabled:opacity-50 disabled:cursor-not-allowed"
```

**Ghost Button** (Tertiary actions)
```tsx
className="inline-flex items-center justify-center gap-2 px-4 py-2
  bg-transparent hover:bg-gray-100 active:bg-gray-200
  text-gray-700 font-medium text-sm rounded-lg
  transition-colors duration-150"
```

**Danger Button** (Destructive actions)
```tsx
className="inline-flex items-center justify-center gap-2 px-5 py-2.5
  bg-error-500 hover:bg-error-600 active:bg-error-700
  text-white font-semibold text-sm rounded-full
  transition-all duration-200"
```

#### Sizes
- **Small**: `px-3 py-1.5 text-xs` - Min height 32px
- **Medium** (default): `px-5 py-2.5 text-sm` - Min height 40px
- **Large**: `px-6 py-3 text-base` - Min height 48px

#### States
- **Default**: Normal colors
- **Hover**: Slightly darker background, elevation increase
- **Active/Pressed**: Darker background, slight scale down (transform: scale(0.98))
- **Focus**: Outline ring, 2px offset
- **Disabled**: 50% opacity, cursor not-allowed
- **Loading**: Show spinner, disable interaction

#### Accessibility
- Min touch target: 44x44px (add padding if needed)
- Clear focus indicators
- Use `<button type="button">` for non-submit buttons
- Include `aria-label` for icon-only buttons
- Use `aria-busy="true"` during loading states

### 3.2 Form Inputs

#### Text Input
```tsx
<div className="space-y-1.5">
  <label htmlFor="input-id" className="block text-sm font-medium text-gray-700">
    Label text
  </label>
  <input
    id="input-id"
    type="text"
    className="w-full px-3 py-2 
      border border-gray-300 rounded-lg
      bg-white text-gray-900
      placeholder:text-gray-400
      focus:border-primary-500 focus:ring-2 focus:ring-primary-100
      disabled:bg-gray-100 disabled:text-gray-500
      transition-colors duration-150"
    placeholder="Placeholder text"
  />
  <p className="text-xs text-gray-500">Helper text</p>
</div>
```

#### Error State
```tsx
<input
  aria-invalid="true"
  aria-describedby="error-id"
  className="border-error-500 focus:border-error-500 focus:ring-error-100"
/>
<p id="error-id" role="alert" className="text-xs text-error-700">
  Error message
</p>
```

#### Search Input
```tsx
<div className="relative">
  <SearchOutlined className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
  <input
    type="search"
    className="w-full pl-10 pr-4 py-2.5 ..."
    placeholder="Search..."
  />
</div>
```

### 3.3 Cards

#### Restaurant Card (Current: `.fe-restaurant`)
**Improvements:**
- Increase touch target for entire card
- Add skeleton loading state
- Improve image aspect ratio consistency
- Better status badge positioning

```tsx
<Link
  to={`/restaurants/${id}`}
  className="block group bg-white rounded-xl border border-gray-200 overflow-hidden
    shadow-sm hover:shadow-lg hover:-translate-y-1
    transition-all duration-200
    focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary-500"
>
  {/* Image Section - 16:10 aspect ratio */}
  <div className="relative aspect-[16/10] bg-gray-100">
    <img src={imageUrl} alt="" className="w-full h-full object-cover" loading="lazy" />
    <span className="absolute top-3 right-3 px-3 py-1 rounded-full text-xs font-bold
      bg-primary-600 text-white flex items-center gap-1.5">
      <span className="w-1.5 h-1.5 rounded-full bg-white"></span>
      Đang mở
    </span>
  </div>
  
  {/* Content Section */}
  <div className="p-4 space-y-2">
    <div className="flex items-start gap-3">
      {logoUrl && (
        <img src={logoUrl} alt="" className="w-12 h-12 rounded-full bg-primary-50 object-contain" />
      )}
      <div className="flex-1 min-w-0">
        <h3 className="font-bold text-lg text-gray-900 truncate">{name}</h3>
        <p className="text-sm text-gray-600">{cuisineName}</p>
      </div>
    </div>
    
    <div className="flex items-center gap-4 text-sm text-gray-600">
      <span className="flex items-center gap-1">
        <StarFilled className="text-amber-500" /> 4.5 (120)
      </span>
      <span className="flex items-center gap-1">
        <ClockCircleOutlined /> 25 phút
      </span>
    </div>
    
    <p className="text-sm text-gray-600 truncate flex items-center gap-1">
      <EnvironmentOutlined /> {address}
    </p>
    
    <div className="pt-2 border-t border-gray-100 flex items-center justify-between text-sm">
      <span className="text-gray-600">Tối thiểu 50.000đ</span>
      <span className="text-primary-700 font-semibold flex items-center gap-1">
        2.5 km <ArrowRightOutlined className="text-xs" />
      </span>
    </div>
  </div>
</Link>
```

#### Dish Card (Current: `.fe-dish`)
Similar improvements with consistent spacing, loading states, and hover effects.

### 3.4 Loading States

#### Skeleton Loader
```tsx
// Restaurant Card Skeleton
<div className="bg-white rounded-xl border border-gray-200 overflow-hidden animate-pulse">
  <div className="aspect-[16/10] bg-gray-200"></div>
  <div className="p-4 space-y-3">
    <div className="flex items-start gap-3">
      <div className="w-12 h-12 rounded-full bg-gray-200"></div>
      <div className="flex-1 space-y-2">
        <div className="h-5 bg-gray-200 rounded w-3/4"></div>
        <div className="h-4 bg-gray-200 rounded w-1/2"></div>
      </div>
    </div>
    <div className="h-4 bg-gray-200 rounded w-full"></div>
    <div className="h-4 bg-gray-200 rounded w-5/6"></div>
  </div>
</div>
```

#### Spinner
```tsx
<svg className="animate-spin h-5 w-5 text-primary-500" viewBox="0 0 24 24">
  <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" fill="none" />
  <path className="opacity-75" fill="currentColor" 
    d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z" />
</svg>
```

### 3.5 Empty States

```tsx
<div className="py-16 text-center">
  <div className="text-6xl mb-4">🛒</div>
  <h3 className="text-xl font-bold text-gray-900 mb-2">Giỏ hàng trống</h3>
  <p className="text-gray-600 mb-6">Hãy thêm món ăn vào giỏ để đặt hàng</p>
  <Link to="/restaurants" className="inline-flex items-center gap-2 px-6 py-3 
    bg-primary-500 text-white font-semibold rounded-full hover:bg-primary-600">
    <ShoppingOutlined /> Khám phá quán ngon
  </Link>
</div>
```

### 3.6 Error States

#### Inline Error (Form validation)
```tsx
<p role="alert" className="mt-1 text-sm text-error-700 flex items-center gap-1.5">
  <ExclamationCircleOutlined /> Email không hợp lệ
</p>
```

#### Page-Level Error
```tsx
<div className="py-16 text-center">
  <div className="text-6xl mb-4">⚠️</div>
  <h3 className="text-xl font-bold text-gray-900 mb-2">Không thể tải dữ liệu</h3>
  <p className="text-gray-600 mb-6">Đã có lỗi xảy ra. Vui lòng thử lại.</p>
  <button onClick={refetch} className="px-6 py-2.5 bg-primary-500 text-white font-semibold rounded-full">
    Thử lại
  </button>
</div>
```

#### Toast Notification
```tsx
<div className="fixed bottom-4 right-4 max-w-sm bg-white rounded-lg shadow-xl border border-gray-200 p-4
  animate-slide-up" role="alert">
  <div className="flex items-start gap-3">
    <div className="flex-shrink-0">
      <CheckCircleFilled className="text-2xl text-success-500" />
    </div>
    <div className="flex-1 min-w-0">
      <p className="font-semibold text-gray-900">Đã thêm vào giỏ</p>
      <p className="text-sm text-gray-600">Bánh mì thịt nguội</p>
    </div>
    <button className="flex-shrink-0 text-gray-400 hover:text-gray-600">
      <CloseOutlined />
    </button>
  </div>
</div>
```

### 3.7 Modal/Dialog Patterns

```tsx
<dialog
  ref={dialogRef}
  className="backdrop:bg-gray-900/50 w-full max-w-lg rounded-2xl shadow-2xl p-0 border-0
    animate-modal-open"
  onCancel={(e) => { e.preventDefault(); onClose(); }}
>
  <div className="relative bg-white rounded-2xl max-h-[90vh] overflow-y-auto">
    {/* Header */}
    <div className="sticky top-0 bg-white border-b border-gray-200 px-6 py-4 flex items-center justify-between">
      <h2 className="text-xl font-bold text-gray-900">Modal Title</h2>
      <button
        onClick={onClose}
        className="w-10 h-10 rounded-full hover:bg-gray-100 flex items-center justify-center"
        aria-label="Đóng"
      >
        <CloseOutlined />
      </button>
    </div>
    
    {/* Content */}
    <div className="px-6 py-4">
      Content goes here
    </div>
    
    {/* Footer */}
    <div className="sticky bottom-0 bg-white border-t border-gray-200 px-6 py-4 flex items-center justify-end gap-3">
      <button className="px-5 py-2.5 border border-gray-300 rounded-full font-semibold hover:bg-gray-50">
        Hủy
      </button>
      <button className="px-5 py-2.5 bg-primary-500 text-white rounded-full font-semibold hover:bg-primary-600">
        Xác nhận
      </button>
    </div>
  </div>
</dialog>
```


---

## 4. Responsive Design Strategy

### 4.1 Breakpoints

Using Tailwind CSS v4 default breakpoints:

```css
/* Mobile first approach */
/* Base: 0-639px - Mobile phones */
sm: 640px;  /* Small tablets */
md: 768px;  /* Tablets */
lg: 1024px; /* Laptops */
xl: 1280px; /* Desktops */
2xl: 1536px; /* Large desktops */
```

#### Current Breakpoints (from customer.css)
- 1320px - Hide name in header, icon-only nav links
- 1100px - Dish grid 4→3 columns, adjust card sizes
- 980px - Restaurant grid 2→1 column, search bar wraps
- 767px - Mobile adjustments (gutters, font sizes)
- 540px - Compact header, hide wide links
- 370px - Ultra-compact (smallest phones)

**Recommendation**: Align custom breakpoints with Tailwind defaults where possible.

### 4.2 Layout Patterns

#### Mobile (< 640px)
- **Single column layout**
- **Bottom navigation** (optional for quick access)
- **Full-width cards**
- **Stacked form fields**
- **Touch-friendly**: Min 44x44px tap targets
- **Larger text**: Min 16px to prevent zoom on iOS

#### Tablet (640-1023px)
- **2-column grid** for cards
- **Side-by-side** form fields where appropriate
- **Collapsible** filters/sidebars

#### Desktop (>= 1024px)
- **Multi-column layouts** (3-4 columns for dishes/restaurants)
- **Persistent sidebars** (filters, navigation)
- **Hover states** more prominent
- **Max width constraints** (1440px) for readability

### 4.3 Touch Targets

**WCAG 2.5.5 (AAA) Target Size**: Minimum 44x44px

#### Current Issues
- Some icon buttons < 44px (e.g., `.fe-close` is 36x36px)
- Pagination buttons may be too small on mobile
- Dropdown menu items could be taller

#### Improvements
- All interactive elements: Min 44x44px (or 48px for primary actions)
- Adequate spacing between adjacent tap targets (min 8px gap)
- Increase touch target with padding, not just visible size

```tsx
// Icon button with proper touch target
<button className="w-10 h-10 flex items-center justify-center rounded-full hover:bg-gray-100">
  <CloseOutlined className="text-lg" />
</button>
```

### 4.4 Typography Scaling

```css
/* Mobile */
h1: 24px (1.5rem)
h2: 20px (1.25rem)
h3: 18px (1.125rem)
body: 16px (1rem) - prevent iOS zoom
small: 14px (0.875rem)

/* Desktop */
h1: 36px (2.25rem)
h2: 28px (1.75rem)
h3: 22px (1.375rem)
body: 16px (1rem)
small: 14px (0.875rem)
```

Use `clamp()` for fluid typography:
```css
font-size: clamp(1.25rem, 2vw + 0.5rem, 2.25rem);
```

### 4.5 Navigation Patterns

#### Mobile Navigation
- **Sticky header** with search, cart, account
- **Bottom nav bar** (optional) with Home, Orders, Profile
- **Hamburger menu** for less-used links
- **Collapsible** tracking banner

#### Desktop Navigation
- **Persistent header** with all links visible
- **Hover dropdowns** for account menu
- **Search bar** always visible in header
- **Expanded** tracking banner by default

---

## 5. Accessibility (WCAG AA)

### 5.1 Color Contrast

**WCAG AA Requirements:**
- **Normal text** (< 18px): Contrast ratio >= 4.5:1
- **Large text** (>= 18px or >= 14px bold): Contrast ratio >= 3:1
- **UI components** (buttons, inputs): Contrast ratio >= 3:1

#### Current Issues
- Some gray text on light backgrounds may not meet 4.5:1
- Status badges need contrast check
- Link colors on hover need verification

#### Improvements
```css
/* Body text on white background */
color: --gray-900; /* #101d32 - Ratio: 14.5:1 ✅ */

/* Secondary text on white */
color: --gray-700; /* #536076 - Ratio: 7.2:1 ✅ */

/* Muted text - check carefully */
color: --gray-600; /* #6b7280 - Ratio: 5.9:1 ✅ */
color: --gray-500; /* #9095a3 - Ratio: 3.9:1 ⚠️ Use only for large text */

/* Primary button */
background: --primary-500; /* #16a34a */
color: white; /* Ratio: 3.4:1 ✅ for large text, use for buttons */

/* Error text */
color: --error-700; /* #b91c1c - Ratio: 6.5:1 ✅ */
```

**Tool**: Use https://webaim.org/resources/contrastchecker/ to verify all color combinations.

### 5.2 Keyboard Navigation

#### Focus Management
- **Visible focus indicators**: 2-3px outline, high contrast color
- **Focus order**: Logical tab order (top to bottom, left to right)
- **Skip links**: "Skip to main content" for screen readers
- **Trap focus**: In modals/dialogs

```css
/* Global focus style (already present) */
:is(a,button,input,textarea):focus-visible {
  outline: 3px solid #376bd0;
  outline-offset: 2px;
}
```

#### Keyboard Shortcuts
- **Esc**: Close modals, dropdowns, cancel search
- **Enter**: Submit forms, activate buttons, follow links
- **Space**: Toggle checkboxes, activate buttons
- **Arrow keys**: Navigate carousels, select options
- **Tab/Shift+Tab**: Navigate between interactive elements

#### Current Implementation
- Esc key already works in some modals
- TrackingBanner supports Esc to collapse
- Need to add keyboard nav for carousel

### 5.3 Screen Reader Support

#### Semantic HTML
```tsx
// Use semantic elements
<header> not <div className="header">
<nav aria-label="Main navigation">
<main>
<section aria-labelledby="section-heading">
<button> not <div onClick={...}>
```

#### ARIA Labels & Roles
```tsx
// Icon-only buttons
<button aria-label="Đóng modal">
  <CloseOutlined />
</button>

// Live regions for dynamic content
<div aria-live="polite" aria-atomic="true">
  Đã thêm vào giỏ hàng
</div>

// Loading states
<div aria-busy="true" aria-live="polite">
  Đang tải quán ăn...
</div>

// Image alt text
<img src={url} alt="Bánh mì thịt nguội" /> // For content images
<img src={logo} alt="" /> // For decorative images

// Form labels
<label htmlFor="email-input">Email</label>
<input id="email-input" type="email" />

// Error announcements
<p id="error-message" role="alert">Email không hợp lệ</p>
<input aria-invalid="true" aria-describedby="error-message" />
```

#### Current State
- Some ARIA labels present (TrackingBanner)
- Need more comprehensive labeling across all pages
- Missing live regions for notifications

### 5.4 Form Accessibility

```tsx
<form onSubmit={handleSubmit}>
  <fieldset>
    <legend className="text-lg font-semibold mb-4">Thông tin giao hàng</legend>
    
    <div className="space-y-4">
      <div>
        <label htmlFor="name" className="block text-sm font-medium mb-1">
          Họ tên <span className="text-error-500">*</span>
        </label>
        <input
          id="name"
          type="text"
          required
          aria-required="true"
          aria-invalid={errors.name ? "true" : "false"}
          aria-describedby={errors.name ? "name-error" : undefined}
          className="..."
        />
        {errors.name && (
          <p id="name-error" role="alert" className="mt-1 text-sm text-error-700">
            {errors.name.message}
          </p>
        )}
      </div>
    </div>
  </fieldset>
  
  <button type="submit" disabled={isSubmitting} aria-busy={isSubmitting}>
    {isSubmitting ? "Đang gửi..." : "Xác nhận"}
  </button>
</form>
```

### 5.5 Skip Links

Add skip link at the top of every page for keyboard/screen reader users:

```tsx
<a
  href="#main-content"
  className="sr-only focus:not-sr-only focus:absolute focus:top-4 focus:left-4 
    focus:z-50 focus:px-4 focus:py-2 focus:bg-primary-500 focus:text-white focus:rounded-lg"
>
  Bỏ qua đến nội dung chính
</a>

// Later in the document
<main id="main-content" tabIndex={-1}>
  ...
</main>
```

---

## 6. Performance Optimizations

### 6.1 Code Splitting by Route

```tsx
// App.tsx
import { lazy, Suspense } from 'react';

const RestaurantList = lazy(() => import('./pages/customer/RestaurantList'));
const RestaurantDetail = lazy(() => import('./pages/customer/RestaurantDetail'));
const Cart = lazy(() => import('./pages/customer/Cart'));
const Checkout = lazy(() => import('./pages/customer/Checkout'));
// ... other routes

function App() {
  return (
    <Suspense fallback={<PageLoader />}>
      <Routes>
        <Route path="/restaurants" element={<RestaurantList />} />
        <Route path="/restaurants/:id" element={<RestaurantDetail />} />
        <Route path="/cart" element={<Cart />} />
        <Route path="/checkout" element={<Checkout />} />
        {/* ... */}
      </Routes>
    </Suspense>
  );
}
```

### 6.2 Image Optimization

#### Lazy Loading
```tsx
<img src={url} alt={alt} loading="lazy" />
```

#### Responsive Images
```tsx
<img
  srcSet={`
    ${imageUrl}?w=400 400w,
    ${imageUrl}?w=800 800w,
    ${imageUrl}?w=1200 1200w
  `}
  sizes="(max-width: 640px) 100vw, (max-width: 1024px) 50vw, 400px"
  src={`${imageUrl}?w=800`}
  alt={alt}
  loading="lazy"
/>
```

#### Image Formats
- Use **WebP** with JPEG/PNG fallback
- Consider **AVIF** for even better compression
- Compress images before upload (target: < 100KB for thumbnails, < 300KB for hero images)

### 6.3 React Query Caching Strategy

```tsx
// Global defaults
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 1000 * 60 * 5, // 5 minutes - data considered fresh
      cacheTime: 1000 * 60 * 10, // 10 minutes - cache retained
      retry: 1, // Retry once on failure
      refetchOnWindowFocus: false, // Don't refetch on window focus (for better UX)
    },
  },
});

// Specific queries
// Static data (cuisines, restaurant menu) - longer stale time
useQuery({
  queryKey: ['cuisines'],
  queryFn: fetchCuisines,
  staleTime: 1000 * 60 * 30, // 30 minutes
});

// Dynamic data (cart, active order) - shorter stale time
useQuery({
  queryKey: ['cart'],
  queryFn: fetchCart,
  staleTime: 0, // Always fetch fresh data
});

// Paginated data - keep previous data while fetching
useQuery({
  queryKey: ['restaurants', page],
  queryFn: () => fetchRestaurants({ page }),
  keepPreviousData: true, // Prevent loading state between pages
});
```

### 6.4 Debounce Search Inputs

```tsx
import { useState, useEffect } from 'react';

function SearchInput() {
  const [keyword, setKeyword] = useState('');
  const [debouncedKeyword, setDebouncedKeyword] = useState('');

  // Debounce 300ms
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedKeyword(keyword);
    }, 300);
    return () => clearTimeout(timer);
  }, [keyword]);

  // Use debouncedKeyword for API calls
  const { data } = useQuery({
    queryKey: ['search', debouncedKeyword],
    queryFn: () => searchRestaurants(debouncedKeyword),
    enabled: debouncedKeyword.length > 0,
  });

  return (
    <input
      type="search"
      value={keyword}
      onChange={(e) => setKeyword(e.target.value)}
      placeholder="Tìm món ăn, quán ăn..."
    />
  );
}
```

### 6.5 Virtualization for Long Lists

For pages with 100+ items (e.g., MyOrders, long menus), use virtualization:

```tsx
import { useVirtualizer } from '@tanstack/react-virtual';

function OrderHistory({ orders }) {
  const parentRef = useRef(null);

  const virtualizer = useVirtualizer({
    count: orders.length,
    getScrollElement: () => parentRef.current,
    estimateSize: () => 120, // Estimated height of each row
    overscan: 5, // Render 5 extra items above/below viewport
  });

  return (
    <div ref={parentRef} className="h-screen overflow-auto">
      <div
        style={{
          height: `${virtualizer.getTotalSize()}px`,
          position: 'relative',
        }}
      >
        {virtualizer.getVirtualItems().map((virtualRow) => (
          <div
            key={virtualRow.index}
            style={{
              position: 'absolute',
              top: 0,
              left: 0,
              width: '100%',
              height: `${virtualRow.size}px`,
              transform: `translateY(${virtualRow.start}px)`,
            }}
          >
            <OrderCard order={orders[virtualRow.index]} />
          </div>
        ))}
      </div>
    </div>
  );
}
```

**When to use:**
- Lists with > 50-100 items
- Infinite scroll scenarios
- Mobile devices with limited memory

### 6.6 Preload Critical Resources

```tsx
// In index.html <head>
<link rel="preconnect" href="https://api.foodexpress.com" />
<link rel="dns-prefetch" href="https://cdn.vietmap.vn" />
<link rel="preload" as="font" href="/fonts/inter-var.woff2" type="font/woff2" crossOrigin />

// Programmatic preload for next page
<link rel="prefetch" href="/restaurants/123" />
```

### 6.7 Bundle Size Optimization

- **Tree shaking**: Import only used Ant Design components
  ```tsx
  // ❌ Bad - imports entire library
  import { Button } from 'antd';
  
  // ✅ Good - with Vite, default imports are already optimized
  import { Button } from 'antd';
  ```

- **Analyze bundle**: `npm run build -- --analyze`
- **Code split heavy libraries**: Lazy load map components, chart libraries
- **Remove unused CSS**: Tailwind CSS v4 already does this automatically

### 6.8 Performance Metrics Targets

| Metric | Target | Measurement |
|--------|--------|-------------|
| **FCP** (First Contentful Paint) | < 1.5s | Lighthouse |
| **LCP** (Largest Contentful Paint) | < 2.5s | Lighthouse |
| **TTI** (Time to Interactive) | < 3.5s | Lighthouse |
| **TBT** (Total Blocking Time) | < 300ms | Lighthouse |
| **CLS** (Cumulative Layout Shift) | < 0.1 | Lighthouse |
| **Bundle size** (initial) | < 200KB gzipped | Build output |

---

## 7. Animation Guidelines

### 7.1 Micro-Interactions

#### Button Hover/Active
```css
.button {
  transition: all 0.15s ease-in-out;
}

.button:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(22, 163, 74, 0.2);
}

.button:active {
  transform: translateY(0) scale(0.98);
}
```

#### Card Hover
```css
.card {
  transition: transform 0.2s ease-out, box-shadow 0.2s ease-out;
}

.card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 24px rgba(16, 29, 50, 0.12);
}
```

### 7.2 Page Transitions

```tsx
// Using Framer Motion
import { motion } from 'framer-motion';

function PageTransition({ children }) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, y: -10 }}
      transition={{ duration: 0.2 }}
    >
      {children}
    </motion.div>
  );
}
```

### 7.3 Loading Animations

#### Pulse (Skeleton)
```css
@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}

.skeleton {
  animation: pulse 2s cubic-bezier(0.4, 0, 0.6, 1) infinite;
}
```

#### Shimmer
```css
@keyframes shimmer {
  0% { background-position: -1000px 0; }
  100% { background-position: 1000px 0; }
}

.shimmer {
  background: linear-gradient(
    90deg,
    #f0f0f0 0%,
    #f8f8f8 50%,
    #f0f0f0 100%
  );
  background-size: 1000px 100%;
  animation: shimmer 2s infinite;
}
```

### 7.4 Modal/Dialog Animations

```css
@keyframes modal-fade-in {
  from {
    opacity: 0;
    transform: scale(0.95) translateY(10px);
  }
  to {
    opacity: 1;
    transform: scale(1) translateY(0);
  }
}

dialog[open] {
  animation: modal-fade-in 0.2s ease-out;
}

dialog::backdrop {
  animation: fade-in 0.2s ease-out;
}

@keyframes fade-in {
  from { opacity: 0; }
  to { opacity: 1; }
}
```

### 7.5 Reduced Motion

```css
@media (prefers-reduced-motion: reduce) {
  *,
  *::before,
  *::after {
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0.01ms !important;
  }
}
```

**Always respect user preferences for reduced motion!**


---

## 8. Page-Specific Improvements

### 8.1 RestaurantList (Home Page)

#### Current Issues
- Banner carousel controls could be more accessible
- Cuisine filter scrolls horizontally - hard to discover on desktop
- "Gần tôi" button could have better loading state
- Restaurant cards lack skeleton loading
- Pagination could be replaced with infinite scroll on mobile

#### Proposed Improvements

**Search Bar** ✅ Already good, minor tweaks:
- Add debounce (300ms) to prevent excessive API calls
- Show search suggestions dropdown
- Add recent searches (localStorage)

**Location Button**
```tsx
<button
  onClick={handleNearMe}
  disabled={locating}
  className="flex items-center gap-2 px-4 py-2 rounded-full border border-gray-300
    hover:bg-gray-50 disabled:opacity-50"
>
  {locating ? (
    <><LoadingOutlined className="animate-spin" /> Đang lấy vị trí...</>
  ) : userLocation ? (
    <><CheckCircleFilled className="text-primary-500" /> Gần tôi (đã bật)</>
  ) : (
    <><EnvironmentFilled /> Gần tôi</>
  )}
</button>
```

**Banner Carousel**
- Add play/pause button for auto-advance
- Add aria-live="polite" for screen readers
- Keyboard controls: Left/Right arrows to navigate
- Better mobile swipe gestures

**Cuisine Filter**
- Desktop: Show all in grid layout (no horizontal scroll)
- Mobile: Keep horizontal scroll with scroll snap
- Add "All" with visual distinction when selected
- Persist selected cuisine in URL query param

**Restaurant Grid**
- Skeleton loading state (3-6 cards)
- Empty state when no results
- Infinite scroll on mobile (replace pagination)
- Keep pagination on desktop

**Mockup (Mobile):**
```
┌─────────────────────────────────┐
│ [Search...] [🗺️ Gần tôi]       │ ← Sticky header
├─────────────────────────────────┤
│  < Banner Carousel >            │
│  Dots: ● ○ ○                    │
├─────────────────────────────────┤
│ [Tất cả] [Việt] [Hàn]...       │ ← Horizontal scroll
├─────────────────────────────────┤
│ ┌─────────────────────────────┐ │
│ │ [Quán image]                │ │
│ │ 🏪 Tên Quán                  │ │
│ │ ⭐ 4.5 (120) 🕐 25 phút     │ │
│ │ 📍 Địa chỉ...               │ │
│ │ Tối thiểu 50k        2.5 km │ │
│ └─────────────────────────────┘ │
│                                 │
│ [More restaurants... load more] │
└─────────────────────────────────┘
```

### 8.2 RestaurantDetail (Menu Page)

#### Current Issues
- Menu category tabs scroll horizontally - could be sticky
- Dish modals could have better mobile UX
- No favorites/wishlist feature
- Combo items not visually distinguished from regular dishes

#### Proposed Improvements

**Restaurant Header**
```tsx
<div className="relative">
  {/* Cover Photo */}
  <div className="h-48 md:h-64 bg-gradient-to-br from-primary-100 to-primary-200 relative">
    {coverImage && (
      <img src={coverImage} alt="" className="w-full h-full object-cover" />
    )}
    <button
      className="absolute top-4 left-4 w-10 h-10 bg-white/90 backdrop-blur rounded-full 
        flex items-center justify-center shadow-lg"
      onClick={() => navigate(-1)}
      aria-label="Quay lại"
    >
      <LeftOutlined />
    </button>
  </div>
  
  {/* Restaurant Info Overlay */}
  <div className="bg-white rounded-t-3xl -mt-8 relative z-10 px-4 pt-4 pb-2 shadow-lg">
    <div className="flex items-start gap-3">
      <img src={logoUrl} alt="" className="w-16 h-16 rounded-full border-4 border-white shadow" />
      <div className="flex-1 min-w-0">
        <h1 className="text-2xl font-bold text-gray-900">{name}</h1>
        <p className="text-sm text-gray-600">{cuisineName}</p>
        <div className="flex items-center gap-4 mt-2 text-sm">
          <span className="flex items-center gap-1">
            <StarFilled className="text-amber-500" /> 4.5 (120)
          </span>
          <span>25-35 phút</span>
        </div>
      </div>
      <button
        className="w-10 h-10 rounded-full border-2 border-gray-300 flex items-center justify-center
          hover:border-primary-500 hover:text-primary-500"
        aria-label="Yêu thích"
      >
        <HeartOutlined />
      </button>
    </div>
    
    {/* Badges */}
    <div className="flex items-center gap-2 mt-3">
      <span className="px-3 py-1 bg-primary-50 text-primary-700 text-xs font-semibold rounded-full">
        Miễn phí giao hàng
      </span>
      <span className="px-3 py-1 bg-amber-50 text-amber-700 text-xs font-semibold rounded-full">
        Đối tác chất lượng
      </span>
    </div>
  </div>
</div>
```

**Menu Category Tabs**
- Sticky below header
- Active category highlights as user scrolls
- Click category to smooth scroll to that section

```tsx
<div className="sticky top-16 z-20 bg-white border-b border-gray-200 overflow-x-auto">
  <div className="flex gap-1 px-4 py-2">
    {categories.map((cat) => (
      <button
        key={cat.id}
        onClick={() => scrollToCategory(cat.id)}
        className={cn(
          "px-4 py-2 rounded-full text-sm font-semibold whitespace-nowrap transition-colors",
          activeCategory === cat.id
            ? "bg-primary-500 text-white"
            : "bg-gray-100 text-gray-700 hover:bg-gray-200"
        )}
      >
        {cat.name}
      </button>
    ))}
  </div>
</div>
```

**Dish Cards**
- Add "Combo" badge for combo items
- Show unavailable state clearly
- Quick add button (opens modal on click)
- Image loading skeleton

**Product Detail Modal**
- Smoother animations
- Better mobile layout (full-screen on mobile)
- Show estimated prep time
- "Add to cart" button sticky at bottom

### 8.3 Cart Page

#### Current Issues ✅ Already Pretty Good!
- Minor: Quantity buttons could be larger on mobile
- Empty cart state could have more personality
- No "Save for later" feature

#### Proposed Improvements

**Cart Item**
```tsx
<div className="flex gap-4 p-4 border-b border-gray-200 last:border-0">
  <img src={imageUrl} alt="" className="w-20 h-20 rounded-lg object-cover bg-gray-100" />
  
  <div className="flex-1 min-w-0">
    <h3 className="font-semibold text-gray-900">{name}</h3>
    {options.length > 0 && (
      <p className="text-sm text-gray-600 mt-1">{optionText(options)}</p>
    )}
    {note && (
      <p className="text-sm text-gray-500 italic mt-1">Ghi chú: {note}</p>
    )}
    
    <div className="flex items-center justify-between mt-3">
      {/* Quantity Controls */}
      <div className="flex items-center gap-3">
        <button
          onClick={() => updateQuantity(quantity - 1)}
          disabled={quantity <= 1}
          className="w-8 h-8 rounded-full border-2 border-gray-300 flex items-center justify-center
            hover:border-primary-500 disabled:opacity-30"
        >
          <MinusOutlined />
        </button>
        <span className="font-semibold text-lg w-8 text-center">{quantity}</span>
        <button
          onClick={() => updateQuantity(quantity + 1)}
          disabled={quantity >= 99}
          className="w-8 h-8 rounded-full border-2 border-primary-500 bg-primary-50 text-primary-700
            flex items-center justify-center hover:bg-primary-100"
        >
          <PlusOutlined />
        </button>
      </div>
      
      {/* Price */}
      <p className="font-bold text-lg text-gray-900">{vnd(lineTotal)}</p>
    </div>
  </div>
  
  {/* Remove Button */}
  <button
    onClick={() => removeItem(id)}
    className="self-start w-8 h-8 rounded-full hover:bg-gray-100 flex items-center justify-center"
    aria-label="Xóa khỏi giỏ"
  >
    <DeleteOutlined className="text-gray-500" />
  </button>
</div>
```

**Order Summary**
```tsx
<div className="bg-white rounded-xl border border-gray-200 p-4 space-y-3 sticky top-20">
  <h3 className="font-bold text-lg">Tóm tắt đơn hàng</h3>
  
  <div className="space-y-2 text-sm">
    <div className="flex justify-between">
      <span className="text-gray-600">Tạm tính ({itemCount} phần)</span>
      <span className="font-semibold">{vnd(subtotal)}</span>
    </div>
    <div className="flex justify-between">
      <span className="text-gray-600">Phí giao hàng</span>
      <span className="text-primary-600 font-semibold">Tính ở bước sau</span>
    </div>
  </div>
  
  {missing > 0 && (
    <div className="bg-amber-50 border border-amber-200 rounded-lg p-3">
      <p className="text-sm text-amber-800">
        <InfoCircleOutlined /> Đơn tối thiểu {vnd(minOrderAmount)}, còn thiếu {vnd(missing)}
      </p>
    </div>
  )}
  
  <div className="pt-3 border-t border-gray-200">
    <div className="flex justify-between mb-4">
      <span className="font-semibold">Tổng cộng</span>
      <span className="font-bold text-xl text-gray-900">{vnd(subtotal)}</span>
    </div>
    
    <button
      onClick={() => navigate('/checkout')}
      disabled={!canCheckout}
      className="w-full py-3 bg-primary-500 text-white font-bold rounded-full
        hover:bg-primary-600 disabled:opacity-50 disabled:cursor-not-allowed
        transition-colors"
    >
      Thanh toán
    </button>
  </div>
</div>
```

**Empty Cart State** (Already good, add personality):
```tsx
<div className="py-20 text-center">
  <div className="text-8xl mb-4">🍜</div>
  <h2 className="text-2xl font-bold text-gray-900 mb-2">Giỏ hàng trống</h2>
  <p className="text-gray-600 mb-8 max-w-md mx-auto">
    Có vẻ bạn đang đói! Hãy khám phá các quán ngon và thêm món vào giỏ nhé.
  </p>
  <Link
    to="/restaurants"
    className="inline-flex items-center gap-2 px-6 py-3 bg-primary-500 text-white 
      font-semibold rounded-full hover:bg-primary-600"
  >
    <ShoppingOutlined /> Khám phá quán ngon
  </Link>
</div>
```

### 8.4 Checkout Page

#### Current Issues
- Address selection could be more visual
- Payment method selection needs better UI
- No order summary visible during checkout
- Lacks progress indicator

#### Proposed Improvements

**Progress Stepper**
```tsx
<div className="mb-8">
  <div className="flex items-center justify-between max-w-2xl mx-auto">
    <Step active completed icon={<ShoppingCartOutlined />} label="Giỏ hàng" />
    <Divider active />
    <Step active icon={<EnvironmentOutlined />} label="Giao hàng" />
    <Divider />
    <Step icon={<CreditCardOutlined />} label="Thanh toán" />
  </div>
</div>
```

**Address Selection**
```tsx
<section className="mb-8">
  <h2 className="text-xl font-bold mb-4">Địa chỉ giao hàng</h2>
  
  <div className="grid gap-3 sm:grid-cols-2">
    {addresses.map((addr) => (
      <button
        key={addr.id}
        onClick={() => selectAddress(addr.id)}
        className={cn(
          "text-left p-4 rounded-xl border-2 transition-all",
          selectedAddress === addr.id
            ? "border-primary-500 bg-primary-50"
            : "border-gray-200 hover:border-gray-300"
        )}
      >
        <div className="flex items-start justify-between">
          <div>
            <p className="font-semibold text-gray-900">{addr.label}</p>
            <p className="text-sm text-gray-600 mt-1">{addr.fullAddress}</p>
            <p className="text-sm text-gray-500 mt-1">{addr.phone}</p>
          </div>
          {selectedAddress === addr.id && (
            <CheckCircleFilled className="text-2xl text-primary-500" />
          )}
        </div>
      </button>
    ))}
    
    <button
      onClick={() => setShowAddAddressModal(true)}
      className="p-4 rounded-xl border-2 border-dashed border-gray-300 hover:border-primary-500
        hover:bg-primary-50 transition-colors flex flex-col items-center justify-center gap-2"
    >
      <PlusCircleOutlined className="text-3xl text-gray-400" />
      <span className="font-semibold text-gray-700">Thêm địa chỉ mới</span>
    </button>
  </div>
</section>
```

**Payment Methods**
```tsx
<section className="mb-8">
  <h2 className="text-xl font-bold mb-4">Phương thức thanh toán</h2>
  
  <div className="space-y-3">
    <label className={cn(
      "flex items-center gap-4 p-4 rounded-xl border-2 cursor-pointer transition-all",
      paymentMethod === 'COD'
        ? "border-primary-500 bg-primary-50"
        : "border-gray-200 hover:border-gray-300"
    )}>
      <input
        type="radio"
        name="payment"
        value="COD"
        checked={paymentMethod === 'COD'}
        onChange={() => setPaymentMethod('COD')}
        className="sr-only"
      />
      <div className="w-12 h-12 rounded-full bg-amber-100 flex items-center justify-center">
        <DollarOutlined className="text-2xl text-amber-600" />
      </div>
      <div className="flex-1">
        <p className="font-semibold text-gray-900">Thanh toán khi nhận hàng</p>
        <p className="text-sm text-gray-600">Tiền mặt hoặc quẹt thẻ khi tài xế giao hàng</p>
      </div>
      {paymentMethod === 'COD' && (
        <CheckCircleFilled className="text-2xl text-primary-500" />
      )}
    </label>
    
    <label className={cn(
      "flex items-center gap-4 p-4 rounded-xl border-2 cursor-pointer transition-all",
      paymentMethod === 'VNPAY'
        ? "border-primary-500 bg-primary-50"
        : "border-gray-200 hover:border-gray-300"
    )}>
      <input
        type="radio"
        name="payment"
        value="VNPAY"
        checked={paymentMethod === 'VNPAY'}
        onChange={() => setPaymentMethod('VNPAY')}
        className="sr-only"
      />
      <div className="w-12 h-12 rounded-full bg-blue-100 flex items-center justify-center">
        <CreditCardOutlined className="text-2xl text-blue-600" />
      </div>
      <div className="flex-1">
        <p className="font-semibold text-gray-900">VNPay</p>
        <p className="text-sm text-gray-600">Thanh toán qua thẻ ATM, Visa, MasterCard, QR code</p>
      </div>
      {paymentMethod === 'VNPAY' && (
        <CheckCircleFilled className="text-2xl text-primary-500" />
      )}
    </label>
  </div>
</section>
```

**Sticky Order Summary (Mobile)**
```tsx
<div className="lg:sticky lg:top-20">
  <div className="bg-white rounded-xl border border-gray-200 p-6 space-y-4">
    <h3 className="font-bold text-lg">Đơn hàng</h3>
    
    {/* Item List */}
    <div className="space-y-3 max-h-64 overflow-y-auto">
      {items.map((item) => (
        <div key={item.id} className="flex gap-3">
          <img src={item.imageUrl} alt="" className="w-12 h-12 rounded-lg object-cover" />
          <div className="flex-1 min-w-0">
            <p className="text-sm font-medium text-gray-900 truncate">{item.name}</p>
            <p className="text-xs text-gray-500">SL: {item.quantity}</p>
          </div>
          <p className="text-sm font-semibold">{vnd(item.lineTotal)}</p>
        </div>
      ))}
    </div>
    
    {/* Price Breakdown */}
    <div className="pt-4 border-t border-gray-200 space-y-2 text-sm">
      <div className="flex justify-between">
        <span className="text-gray-600">Tạm tính</span>
        <span className="font-semibold">{vnd(subtotal)}</span>
      </div>
      <div className="flex justify-between">
        <span className="text-gray-600">Phí giao hàng</span>
        <span className="font-semibold">{vnd(deliveryFee)}</span>
      </div>
      {discount > 0 && (
        <div className="flex justify-between text-primary-600">
          <span>Giảm giá</span>
          <span className="font-semibold">-{vnd(discount)}</span>
        </div>
      )}
    </div>
    
    <div className="pt-4 border-t border-gray-200">
      <div className="flex justify-between mb-4">
        <span className="font-semibold text-lg">Tổng cộng</span>
        <span className="font-bold text-2xl text-gray-900">{vnd(total)}</span>
      </div>
      
      <button
        onClick={handlePlaceOrder}
        disabled={!canPlaceOrder}
        className="w-full py-3 bg-primary-500 text-white font-bold rounded-full
          hover:bg-primary-600 disabled:opacity-50 disabled:cursor-not-allowed"
      >
        Đặt hàng
      </button>
    </div>
  </div>
</div>
```

### 8.5 OrderSuccess Page

#### Current Issues
- Lacks visual celebration
- Order details could be more prominent
- Next steps unclear

#### Proposed Improvements

**Success Header**
```tsx
<div className="text-center py-8">
  {/* Animated checkmark */}
  <motion.div
    initial={{ scale: 0 }}
    animate={{ scale: 1 }}
    transition={{ type: "spring", duration: 0.5 }}
    className="inline-block mb-4"
  >
    <div className="w-24 h-24 rounded-full bg-primary-100 flex items-center justify-center">
      <CheckCircleFilled className="text-6xl text-primary-500" />
    </div>
  </motion.div>
  
  <h1 className="text-3xl font-bold text-gray-900 mb-2">Đặt hàng thành công!</h1>
  <p className="text-gray-600 mb-1">Mã đơn hàng: #{orderCode}</p>
  <p className="text-sm text-gray-500">Đơn hàng của bạn đang được xử lý</p>
</div>
```

**Order Timeline**
```tsx
<div className="max-w-2xl mx-auto mb-8">
  <div className="bg-white rounded-xl border border-gray-200 p-6">
    <h2 className="font-bold text-lg mb-6">Trạng thái đơn hàng</h2>
    
    <div className="space-y-4">
      <TimelineStep
        icon={<CheckCircleOutlined />}
        title="Đã đặt hàng"
        time="Vừa xong"
        completed
      />
      <TimelineStep
        icon={<ClockCircleOutlined />}
        title="Đang chờ quán xác nhận"
        time="2-5 phút"
        active
      />
      <TimelineStep
        icon={<FireOutlined />}
        title="Đang chuẩn bị"
        time="15-25 phút"
      />
      <TimelineStep
        icon={<RocketOutlined />}
        title="Đang giao hàng"
        time="10-20 phút"
      />
    </div>
  </div>
</div>
```

**Next Actions**
```tsx
<div className="flex flex-col sm:flex-row gap-4 justify-center">
  <Link
    to={`/orders/${orderId}/tracking`}
    className="inline-flex items-center justify-center gap-2 px-6 py-3 
      bg-primary-500 text-white font-semibold rounded-full hover:bg-primary-600"
  >
    <EnvironmentOutlined /> Theo dõi đơn hàng
  </Link>
  
  <Link
    to="/restaurants"
    className="inline-flex items-center justify-center gap-2 px-6 py-3
      border-2 border-gray-300 text-gray-700 font-semibold rounded-full hover:bg-gray-50"
  >
    <HomeOutlined /> Về trang chủ
  </Link>
</div>
```


### 8.6 MyOrders (Order History)

#### Current Issues
- Needs filter/sort options
- Could benefit from virtualization for long lists
- Status colors need better consistency
- Missing empty state

#### Proposed Improvements

**Filter Bar**
```tsx
<div className="bg-white border-b border-gray-200 px-4 py-3 sticky top-16 z-10">
  <div className="flex items-center gap-2 overflow-x-auto">
    <FilterButton active={filter === 'all'} onClick={() => setFilter('all')}>
      Tất cả
    </FilterButton>
    <FilterButton active={filter === 'pending'} onClick={() => setFilter('pending')}>
      Đang xử lý
    </FilterButton>
    <FilterButton active={filter === 'delivering'} onClick={() => setFilter('delivering')}>
      Đang giao
    </FilterButton>
    <FilterButton active={filter === 'completed'} onClick={() => setFilter('completed')}>
      Hoàn thành
    </FilterButton>
    <FilterButton active={filter === 'cancelled'} onClick={() => setFilter('cancelled')}>
      Đã hủy
    </FilterButton>
  </div>
</div>
```

**Order Card**
```tsx
<Link
  to={`/orders/${order.id}`}
  className="block bg-white rounded-xl border border-gray-200 p-4 hover:shadow-lg transition-shadow"
>
  {/* Header */}
  <div className="flex items-center justify-between mb-3">
    <div className="flex items-center gap-3">
      <img src={restaurant.logoUrl} alt="" className="w-10 h-10 rounded-full" />
      <div>
        <p className="font-semibold text-gray-900">{restaurant.name}</p>
        <p className="text-xs text-gray-500">#{order.code}</p>
      </div>
    </div>
    <StatusBadge status={order.status} />
  </div>
  
  {/* Items Preview */}
  <div className="space-y-2 mb-3">
    {order.items.slice(0, 2).map((item) => (
      <div key={item.id} className="flex justify-between text-sm">
        <span className="text-gray-700">
          {item.quantity}x {item.name}
        </span>
        <span className="text-gray-900 font-medium">{vnd(item.lineTotal)}</span>
      </div>
    ))}
    {order.items.length > 2 && (
      <p className="text-sm text-gray-500">
        +{order.items.length - 2} món khác
      </p>
    )}
  </div>
  
  {/* Footer */}
  <div className="flex items-center justify-between pt-3 border-t border-gray-100">
    <div className="text-sm text-gray-600">
      <ClockCircleOutlined /> {formatDate(order.createdAt)}
    </div>
    <div className="text-right">
      <p className="text-xs text-gray-500">Tổng cộng</p>
      <p className="font-bold text-lg text-gray-900">{vnd(order.total)}</p>
    </div>
  </div>
  
  {/* Quick Actions */}
  {order.status === 'DELIVERING' && (
    <button
      onClick={(e) => { e.preventDefault(); navigate(`/orders/${order.id}/tracking`); }}
      className="w-full mt-3 py-2 bg-primary-50 text-primary-700 font-semibold rounded-lg
        hover:bg-primary-100"
    >
      Theo dõi đơn hàng →
    </button>
  )}
  
  {order.status === 'COMPLETED' && !order.reviewed && (
    <button
      onClick={(e) => { e.preventDefault(); openReviewModal(order.id); }}
      className="w-full mt-3 py-2 bg-amber-50 text-amber-700 font-semibold rounded-lg
        hover:bg-amber-100"
    >
      ⭐ Đánh giá đơn hàng
    </button>
  )}
</Link>
```

**Status Badge Component**
```tsx
function StatusBadge({ status }: { status: OrderStatus }) {
  const config = {
    PENDING: { label: 'Chờ xác nhận', color: 'bg-amber-100 text-amber-700' },
    CONFIRMED: { label: 'Đã xác nhận', color: 'bg-blue-100 text-blue-700' },
    PREPARING: { label: 'Đang chuẩn bị', color: 'bg-purple-100 text-purple-700' },
    DELIVERING: { label: 'Đang giao', color: 'bg-primary-100 text-primary-700' },
    COMPLETED: { label: 'Hoàn thành', color: 'bg-green-100 text-green-700' },
    CANCELLED: { label: 'Đã hủy', color: 'bg-gray-100 text-gray-700' },
  };
  
  const { label, color } = config[status];
  
  return (
    <span className={`px-3 py-1 rounded-full text-xs font-semibold ${color}`}>
      {label}
    </span>
  );
}
```

**Empty State**
```tsx
<div className="py-20 text-center">
  <div className="text-8xl mb-4">📦</div>
  <h2 className="text-2xl font-bold text-gray-900 mb-2">Chưa có đơn hàng nào</h2>
  <p className="text-gray-600 mb-8">Hãy đặt món ngay để thưởng thức đồ ăn ngon!</p>
  <Link
    to="/restaurants"
    className="inline-flex items-center gap-2 px-6 py-3 bg-primary-500 text-white 
      font-semibold rounded-full hover:bg-primary-600"
  >
    <ShoppingOutlined /> Khám phá quán ngon
  </Link>
</div>
```

### 8.7 OrderTracking Page

#### Current Issues
- Real-time map already implemented ✅
- Could add ETA countdown
- Driver info could be more prominent
- Contact buttons need better placement

#### Proposed Improvements

**Status Timeline** (Vertical)
```tsx
<div className="bg-white rounded-xl border border-gray-200 p-6 mb-4">
  <h2 className="font-bold text-lg mb-6">Trạng thái đơn hàng</h2>
  
  <div className="relative">
    {/* Vertical line */}
    <div className="absolute left-4 top-0 bottom-0 w-0.5 bg-gray-200"></div>
    
    <div className="space-y-6">
      <TimelineItem
        icon={<CheckCircleFilled className="text-primary-500" />}
        title="Đã đặt hàng"
        time="14:30"
        completed
      />
      <TimelineItem
        icon={<CheckCircleFilled className="text-primary-500" />}
        title="Quán đã xác nhận"
        time="14:32"
        completed
      />
      <TimelineItem
        icon={<FireFilled className="text-primary-500" />}
        title="Đang chuẩn bị món"
        time="14:35"
        active
        description="Món của bạn đang được chuẩn bị"
      />
      <TimelineItem
        icon={<RocketOutlined className="text-gray-300" />}
        title="Đang giao hàng"
        pending
      />
      <TimelineItem
        icon={<SmileOutlined className="text-gray-300" />}
        title="Hoàn thành"
        pending
      />
    </div>
  </div>
</div>
```

**Map & Driver Info** (Already have from TrackingBanner, expand for full page)
```tsx
<div className="bg-white rounded-xl border border-gray-200 overflow-hidden mb-4">
  {/* Map */}
  <div className="h-96 relative">
    <VietmapGL
      markers={[
        { position: [driverLat, driverLng], icon: '🛵' },
        { position: [customerLat, customerLng], icon: '📍' },
      ]}
      route={route}
    />
    
    {/* ETA Overlay */}
    <div className="absolute top-4 left-4 right-4 bg-white/95 backdrop-blur rounded-xl p-4 shadow-lg">
      <div className="flex items-center gap-4">
        <div className="w-12 h-12 rounded-full bg-primary-100 flex items-center justify-center">
          <ClockCircleOutlined className="text-2xl text-primary-600" />
        </div>
        <div className="flex-1">
          <p className="text-sm text-gray-600">Dự kiến giao hàng</p>
          <p className="text-2xl font-bold text-gray-900">{estimatedTime} phút</p>
        </div>
      </div>
    </div>
  </div>
  
  {/* Driver Info */}
  {driver && (
    <div className="p-4 border-t border-gray-200">
      <div className="flex items-center gap-4">
        <div className="w-14 h-14 rounded-full bg-gradient-to-br from-primary-100 to-primary-200 
          flex items-center justify-center text-2xl font-bold text-primary-700">
          {driver.name.charAt(0)}
        </div>
        <div className="flex-1">
          <p className="font-semibold text-gray-900">{driver.name}</p>
          <p className="text-sm text-gray-600">{driver.phone}</p>
          <div className="flex items-center gap-2 mt-1">
            <span className="text-sm text-gray-500">{driver.vehicleNumber}</span>
            <span className="px-2 py-0.5 bg-primary-100 text-primary-700 text-xs font-semibold rounded">
              ⭐ {driver.rating}
            </span>
          </div>
        </div>
        <div className="flex gap-2">
          <button
            onClick={() => window.open(`tel:${driver.phone}`)}
            className="w-11 h-11 rounded-full bg-primary-500 text-white flex items-center justify-center
              hover:bg-primary-600"
            aria-label="Gọi tài xế"
          >
            <PhoneOutlined />
          </button>
          <button
            onClick={openChatWithDriver}
            className="w-11 h-11 rounded-full bg-gray-100 text-gray-700 flex items-center justify-center
              hover:bg-gray-200"
            aria-label="Nhắn tin"
          >
            <MessageOutlined />
          </button>
        </div>
      </div>
    </div>
  )}
</div>
```

**Order Details**
```tsx
<div className="bg-white rounded-xl border border-gray-200 p-6">
  <h2 className="font-bold text-lg mb-4">Chi tiết đơn hàng</h2>
  
  <div className="space-y-3">
    {order.items.map((item) => (
      <div key={item.id} className="flex gap-3">
        <img src={item.imageUrl} alt="" className="w-16 h-16 rounded-lg object-cover" />
        <div className="flex-1">
          <p className="font-medium text-gray-900">{item.name}</p>
          {item.options.length > 0 && (
            <p className="text-sm text-gray-600">{optionText(item.options)}</p>
          )}
          <p className="text-sm text-gray-500">SL: {item.quantity}</p>
        </div>
        <p className="font-semibold text-gray-900">{vnd(item.lineTotal)}</p>
      </div>
    ))}
  </div>
  
  <div className="mt-4 pt-4 border-t border-gray-200 space-y-2 text-sm">
    <div className="flex justify-between">
      <span className="text-gray-600">Tạm tính</span>
      <span className="font-semibold">{vnd(order.subtotal)}</span>
    </div>
    <div className="flex justify-between">
      <span className="text-gray-600">Phí giao hàng</span>
      <span className="font-semibold">{vnd(order.deliveryFee)}</span>
    </div>
    <div className="flex justify-between pt-2 border-t border-gray-200">
      <span className="font-semibold">Tổng cộng</span>
      <span className="font-bold text-xl text-gray-900">{vnd(order.total)}</span>
    </div>
  </div>
</div>
```

### 8.8 Addresses Page

#### Current Issues
- Needs better add/edit form UX
- Map integration for selecting location
- Set default address feature
- Delete confirmation needed

#### Proposed Improvements

**Address List**
```tsx
<div className="space-y-3">
  {addresses.map((addr) => (
    <div
      key={addr.id}
      className="bg-white rounded-xl border border-gray-200 p-4 relative"
    >
      {addr.isDefault && (
        <span className="absolute top-4 right-4 px-2 py-1 bg-primary-100 text-primary-700 
          text-xs font-semibold rounded">
          Mặc định
        </span>
      )}
      
      <div className="flex items-start gap-3 mb-3">
        <div className="w-10 h-10 rounded-full bg-primary-100 flex items-center justify-center">
          <EnvironmentOutlined className="text-primary-600 text-xl" />
        </div>
        <div className="flex-1 min-w-0">
          <p className="font-semibold text-gray-900">{addr.label}</p>
          <p className="text-sm text-gray-600 mt-1">{addr.fullAddress}</p>
          <p className="text-sm text-gray-500 mt-1">{addr.phone}</p>
          {addr.note && (
            <p className="text-sm text-gray-500 italic mt-1">Ghi chú: {addr.note}</p>
          )}
        </div>
      </div>
      
      <div className="flex items-center gap-2">
        {!addr.isDefault && (
          <button
            onClick={() => setDefaultAddress(addr.id)}
            className="text-sm text-primary-600 hover:text-primary-700 font-medium"
          >
            Đặt làm mặc định
          </button>
        )}
        <button
          onClick={() => openEditModal(addr)}
          className="text-sm text-gray-600 hover:text-gray-700 font-medium"
        >
          Sửa
        </button>
        <button
          onClick={() => confirmDelete(addr.id)}
          className="text-sm text-error-600 hover:text-error-700 font-medium"
        >
          Xóa
        </button>
      </div>
    </div>
  ))}
  
  <button
    onClick={() => setShowAddModal(true)}
    className="w-full p-4 border-2 border-dashed border-gray-300 rounded-xl hover:border-primary-500
      hover:bg-primary-50 transition-colors flex items-center justify-center gap-2 text-gray-700 font-semibold"
  >
    <PlusCircleOutlined /> Thêm địa chỉ mới
  </button>
</div>
```

**Add/Edit Address Modal**
```tsx
<dialog className="backdrop:bg-gray-900/50 w-full max-w-2xl rounded-2xl shadow-2xl">
  <div className="bg-white rounded-2xl max-h-[90vh] overflow-y-auto">
    <div className="sticky top-0 bg-white border-b border-gray-200 px-6 py-4 flex items-center justify-between">
      <h2 className="text-xl font-bold">{isEdit ? 'Sửa địa chỉ' : 'Thêm địa chỉ mới'}</h2>
      <button onClick={onClose} className="w-10 h-10 rounded-full hover:bg-gray-100 flex items-center justify-center">
        <CloseOutlined />
      </button>
    </div>
    
    <form onSubmit={handleSubmit} className="p-6 space-y-4">
      {/* Label */}
      <div>
        <label className="block text-sm font-medium text-gray-700 mb-2">
          Nhãn địa chỉ
        </label>
        <div className="flex gap-2">
          <TagButton active={label === 'Nhà'} onClick={() => setLabel('Nhà')}>
            🏠 Nhà
          </TagButton>
          <TagButton active={label === 'Văn phòng'} onClick={() => setLabel('Văn phòng')}>
            🏢 Văn phòng
          </TagButton>
          <TagButton active={label === 'Khác'} onClick={() => setLabel('Khác')}>
            📍 Khác
          </TagButton>
        </div>
      </div>
      
      {/* Map Picker */}
      <div>
        <label className="block text-sm font-medium text-gray-700 mb-2">
          Vị trí trên bản đồ
        </label>
        <div className="h-64 rounded-lg overflow-hidden border border-gray-300 relative">
          <VietmapGL
            center={[selectedLat, selectedLng]}
            onLocationSelect={(lat, lng) => {
              setSelectedLat(lat);
              setSelectedLng(lng);
            }}
          />
          <div className="absolute inset-0 flex items-center justify-center pointer-events-none">
            <EnvironmentFilled className="text-5xl text-primary-500 drop-shadow-lg" />
          </div>
        </div>
        <button
          type="button"
          onClick={getCurrentLocation}
          className="mt-2 text-sm text-primary-600 hover:text-primary-700 font-medium"
        >
          📍 Sử dụng vị trí hiện tại
        </button>
      </div>
      
      {/* Full Address */}
      <div>
        <label htmlFor="fullAddress" className="block text-sm font-medium text-gray-700 mb-2">
          Địa chỉ đầy đủ
        </label>
        <textarea
          id="fullAddress"
          rows={3}
          value={fullAddress}
          onChange={(e) => setFullAddress(e.target.value)}
          className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:border-primary-500 focus:ring-2 focus:ring-primary-100"
          placeholder="Số nhà, tên đường, phường, quận..."
          required
        />
      </div>
      
      {/* Phone */}
      <div>
        <label htmlFor="phone" className="block text-sm font-medium text-gray-700 mb-2">
          Số điện thoại
        </label>
        <input
          id="phone"
          type="tel"
          value={phone}
          onChange={(e) => setPhone(e.target.value)}
          className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:border-primary-500 focus:ring-2 focus:ring-primary-100"
          placeholder="0901234567"
          required
        />
      </div>
      
      {/* Note */}
      <div>
        <label htmlFor="note" className="block text-sm font-medium text-gray-700 mb-2">
          Ghi chú (không bắt buộc)
        </label>
        <input
          id="note"
          type="text"
          value={note}
          onChange={(e) => setNote(e.target.value)}
          className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:border-primary-500 focus:ring-2 focus:ring-primary-100"
          placeholder="Ví dụ: Gọi chuông tầng 3"
        />
      </div>
      
      {/* Set as default */}
      <label className="flex items-center gap-3 cursor-pointer">
        <input
          type="checkbox"
          checked={isDefault}
          onChange={(e) => setIsDefault(e.target.checked)}
          className="w-5 h-5 rounded border-gray-300 text-primary-500 focus:ring-primary-500"
        />
        <span className="text-sm text-gray-700">Đặt làm địa chỉ mặc định</span>
      </label>
      
      {/* Actions */}
      <div className="flex gap-3 pt-4">
        <button
          type="button"
          onClick={onClose}
          className="flex-1 py-2.5 border border-gray-300 rounded-full font-semibold hover:bg-gray-50"
        >
          Hủy
        </button>
        <button
          type="submit"
          disabled={isSubmitting}
          className="flex-1 py-2.5 bg-primary-500 text-white rounded-full font-semibold hover:bg-primary-600
            disabled:opacity-50"
        >
          {isSubmitting ? 'Đang lưu...' : isEdit ? 'Cập nhật' : 'Thêm địa chỉ'}
        </button>
      </div>
    </form>
  </div>
</dialog>
```

### 8.9 Profile Page

#### Current State ✅ Already Good!
- Form layout is clean
- Password change separated
- Avatar display is nice

#### Minor Improvements

**Add Profile Picture Upload**
```tsx
<div className="text-center">
  <div className="relative inline-block">
    {user.avatarUrl ? (
      <img src={user.avatarUrl} alt="" className="w-24 h-24 rounded-full object-cover border-4 border-white shadow-lg" />
    ) : (
      <div className="w-24 h-24 rounded-full bg-gradient-to-br from-primary-100 to-primary-200 
        flex items-center justify-center text-4xl font-bold text-primary-700 border-4 border-white shadow-lg">
        {user.fullName.charAt(0).toUpperCase()}
      </div>
    )}
    
    <label className="absolute bottom-0 right-0 w-8 h-8 bg-primary-500 rounded-full 
      flex items-center justify-center cursor-pointer shadow-lg hover:bg-primary-600">
      <input type="file" accept="image/*" className="sr-only" onChange={handleAvatarUpload} />
      <CameraOutlined className="text-white" />
    </label>
  </div>
  
  <p className="font-bold text-lg mt-3">{user.fullName}</p>
  <p className="text-sm text-gray-600">Khách hàng</p>
</div>
```

**Add Statistics Card**
```tsx
<div className="grid grid-cols-3 gap-4 mb-6">
  <StatCard
    icon={<ShoppingOutlined />}
    value={stats.totalOrders}
    label="Đơn hàng"
  />
  <StatCard
    icon={<HeartOutlined />}
    value={stats.favoriteRestaurants}
    label="Yêu thích"
  />
  <StatCard
    icon={<StarOutlined />}
    value={stats.loyaltyPoints}
    label="Điểm tích lũy"
  />
</div>
```

### 8.10 Login/Register Pages

#### Current Issues
- Could use more visual appeal
- Social login options missing (future)
- Forgot password flow

#### Proposed Improvements

**Login Page Layout**
```tsx
<div className="min-h-screen bg-gradient-to-br from-primary-50 via-white to-primary-50 flex items-center justify-center p-4">
  <div className="w-full max-w-md">
    {/* Logo */}
    <div className="text-center mb-8">
      <img src="/foodexpress-logo.svg" alt="Food Express" className="h-16 mx-auto mb-4" />
      <h1 className="text-3xl font-bold text-gray-900">Chào mừng trở lại!</h1>
      <p className="text-gray-600 mt-2">Đăng nhập để tiếp tục đặt món</p>
    </div>
    
    {/* Form Card */}
    <div className="bg-white rounded-2xl shadow-xl p-8">
      <form onSubmit={handleLogin} className="space-y-5">
        <div>
          <label htmlFor="phone" className="block text-sm font-medium text-gray-700 mb-2">
            Số điện thoại
          </label>
          <div className="relative">
            <PhoneOutlined className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
            <input
              id="phone"
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              className="w-full pl-10 pr-4 py-3 border border-gray-300 rounded-lg 
                focus:border-primary-500 focus:ring-2 focus:ring-primary-100"
              placeholder="0901234567"
              required
            />
          </div>
        </div>
        
        <div>
          <label htmlFor="password" className="block text-sm font-medium text-gray-700 mb-2">
            Mật khẩu
          </label>
          <div className="relative">
            <LockOutlined className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
            <input
              id="password"
              type={showPassword ? 'text' : 'password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full pl-10 pr-12 py-3 border border-gray-300 rounded-lg 
                focus:border-primary-500 focus:ring-2 focus:ring-primary-100"
              placeholder="••••••••"
              required
            />
            <button
              type="button"
              onClick={() => setShowPassword(!showPassword)}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-600"
            >
              {showPassword ? <EyeInvisibleOutlined /> : <EyeOutlined />}
            </button>
          </div>
        </div>
        
        <div className="flex items-center justify-between text-sm">
          <label className="flex items-center gap-2 cursor-pointer">
            <input type="checkbox" className="w-4 h-4 rounded border-gray-300 text-primary-500" />
            <span className="text-gray-700">Ghi nhớ đăng nhập</span>
          </label>
          <Link to="/forgot-password" className="text-primary-600 hover:text-primary-700 font-medium">
            Quên mật khẩu?
          </Link>
        </div>
        
        {error && (
          <p role="alert" className="text-sm text-error-700 bg-error-50 border border-error-200 rounded-lg p-3">
            {error}
          </p>
        )}
        
        <button
          type="submit"
          disabled={isLoading}
          className="w-full py-3 bg-primary-500 text-white font-bold rounded-full 
            hover:bg-primary-600 disabled:opacity-50 transition-colors"
        >
          {isLoading ? 'Đang đăng nhập...' : 'Đăng nhập'}
        </button>
      </form>
      
      {/* Divider */}
      <div className="relative my-6">
        <div className="absolute inset-0 flex items-center">
          <div className="w-full border-t border-gray-200"></div>
        </div>
        <div className="relative flex justify-center text-sm">
          <span className="px-4 bg-white text-gray-500">Hoặc</span>
        </div>
      </div>
      
      {/* Register Link */}
      <p className="text-center text-sm text-gray-600">
        Chưa có tài khoản?{' '}
        <Link to="/register" className="text-primary-600 hover:text-primary-700 font-semibold">
          Đăng ký ngay
        </Link>
      </p>
    </div>
    
    {/* Footer */}
    <p className="text-center text-xs text-gray-500 mt-8">
      Bằng việc đăng nhập, bạn đồng ý với{' '}
      <Link to="/terms" className="underline">Điều khoản dịch vụ</Link>
      {' '}và{' '}
      <Link to="/privacy" className="underline">Chính sách bảo mật</Link>
    </p>
  </div>
</div>
```

**Register Page** - Similar layout with additional fields (full name, email, confirm password)

### 8.11 TrackingBanner (Already Built ✅)

#### Current State
- Already has expand/collapse functionality
- WebSocket integration working
- Mini map with driver location
- ETA display
- Responsive design

#### Polish Improvements (Minor)

**Add Pulse Animation on Driver Marker**
```css
@keyframes pulse-ring {
  0% {
    transform: scale(1);
    opacity: 1;
  }
  100% {
    transform: scale(1.5);
    opacity: 0;
  }
}

.driver-marker::before {
  content: '';
  position: absolute;
  inset: -4px;
  border-radius: 50%;
  border: 2px solid #16a34a;
  animation: pulse-ring 2s cubic-bezier(0.4, 0, 0.6, 1) infinite;
}
```

**Add Haptic Feedback on Mobile (Optional)**
```tsx
const handleExpand = () => {
  setExpanded(!expanded);
  // Vibrate on mobile devices
  if (navigator.vibrate) {
    navigator.vibrate(10); // 10ms vibration
  }
};
```

**Add "Call Driver" Quick Action**
```tsx
{expanded && driver && (
  <button
    onClick={() => window.open(`tel:${driver.phone}`)}
    className="mt-3 w-full py-2 bg-primary-500 text-white font-semibold rounded-lg 
      hover:bg-primary-600 flex items-center justify-center gap-2"
  >
    <PhoneOutlined /> Gọi tài xế
  </button>
)}
```


---

## 9. Cross-Cutting Improvements

### 9.1 Toast Notification System

Create a global notification system for user feedback.

**Implementation**
```tsx
// components/common/Toast.tsx
import { createContext, useContext, useState, ReactNode } from 'react';
import { CheckCircleFilled, ExclamationCircleFilled, InfoCircleFilled, CloseOutlined } from '@ant-design/icons';

type ToastType = 'success' | 'error' | 'info' | 'warning';

interface Toast {
  id: string;
  type: ToastType;
  title: string;
  message?: string;
  duration?: number;
}

const ToastContext = createContext<{
  showToast: (toast: Omit<Toast, 'id'>) => void;
} | null>(null);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([]);

  const showToast = (toast: Omit<Toast, 'id'>) => {
    const id = crypto.randomUUID();
    const newToast = { ...toast, id };
    setToasts((prev) => [...prev, newToast]);

    const duration = toast.duration ?? 5000;
    setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, duration);
  };

  const removeToast = (id: string) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  };

  return (
    <ToastContext.Provider value={{ showToast }}>
      {children}
      <div className="fixed bottom-4 right-4 z-50 space-y-3 max-w-sm">
        {toasts.map((toast) => (
          <ToastItem key={toast.id} toast={toast} onClose={() => removeToast(toast.id)} />
        ))}
      </div>
    </ToastContext.Provider>
  );
}

function ToastItem({ toast, onClose }: { toast: Toast; onClose: () => void }) {
  const icons = {
    success: <CheckCircleFilled className="text-2xl text-success-500" />,
    error: <ExclamationCircleFilled className="text-2xl text-error-500" />,
    warning: <ExclamationCircleFilled className="text-2xl text-warning-500" />,
    info: <InfoCircleFilled className="text-2xl text-info-500" />,
  };

  return (
    <div
      role="alert"
      className="bg-white rounded-lg shadow-xl border border-gray-200 p-4 
        animate-slide-in-right flex items-start gap-3 min-w-[320px]"
    >
      <div className="flex-shrink-0">{icons[toast.type]}</div>
      <div className="flex-1 min-w-0">
        <p className="font-semibold text-gray-900">{toast.title}</p>
        {toast.message && <p className="text-sm text-gray-600 mt-1">{toast.message}</p>}
      </div>
      <button
        onClick={onClose}
        className="flex-shrink-0 text-gray-400 hover:text-gray-600 w-6 h-6 flex items-center justify-center"
        aria-label="Đóng"
      >
        <CloseOutlined />
      </button>
    </div>
  );
}

export function useToast() {
  const context = useContext(ToastContext);
  if (!context) throw new Error('useToast must be used within ToastProvider');
  return context;
}
```

**Usage**
```tsx
const { showToast } = useToast();

// Success
showToast({
  type: 'success',
  title: 'Đã thêm vào giỏ',
  message: 'Bánh mì thịt nguội',
});

// Error
showToast({
  type: 'error',
  title: 'Không thể thêm vào giỏ',
  message: 'Món này đã hết. Vui lòng chọn món khác.',
  duration: 7000, // 7 seconds
});
```

### 9.2 Confirmation Dialog System

Reusable confirmation dialogs for destructive actions.

```tsx
// components/common/ConfirmDialog.tsx
export function useConfirm() {
  const [dialog, setDialog] = useState<{
    title: string;
    message: string;
    confirmText?: string;
    cancelText?: string;
    onConfirm: () => void;
  } | null>(null);

  const confirm = (options: typeof dialog) => {
    return new Promise<boolean>((resolve) => {
      setDialog({
        ...options,
        onConfirm: () => {
          options?.onConfirm();
          resolve(true);
          setDialog(null);
        },
      });
    });
  };

  const ConfirmDialog = dialog ? (
    <dialog open className="backdrop:bg-gray-900/50 w-full max-w-sm rounded-2xl shadow-2xl p-0">
      <div className="bg-white rounded-2xl p-6">
        <h3 className="text-lg font-bold text-gray-900 mb-2">{dialog.title}</h3>
        <p className="text-gray-600 mb-6">{dialog.message}</p>
        <div className="flex gap-3">
          <button
            onClick={() => setDialog(null)}
            className="flex-1 py-2.5 border border-gray-300 rounded-full font-semibold hover:bg-gray-50"
          >
            {dialog.cancelText ?? 'Hủy'}
          </button>
          <button
            onClick={dialog.onConfirm}
            className="flex-1 py-2.5 bg-error-500 text-white rounded-full font-semibold hover:bg-error-600"
          >
            {dialog.confirmText ?? 'Xác nhận'}
          </button>
        </div>
      </div>
    </dialog>
  ) : null;

  return { confirm, ConfirmDialog };
}
```

**Usage**
```tsx
const { confirm, ConfirmDialog } = useConfirm();

const handleDelete = async () => {
  const confirmed = await confirm({
    title: 'Xóa địa chỉ?',
    message: 'Bạn có chắc chắn muốn xóa địa chỉ này không?',
    confirmText: 'Xóa',
    cancelText: 'Hủy',
    onConfirm: () => deleteAddress(addressId),
  });
  
  if (confirmed) {
    // Address deleted
  }
};

return (
  <>
    <button onClick={handleDelete}>Xóa</button>
    {ConfirmDialog}
  </>
);
```

### 9.3 Form Validation Feedback

Consistent error display across all forms.

```tsx
// components/common/FormField.tsx
interface FormFieldProps {
  label: string;
  name: string;
  type?: string;
  placeholder?: string;
  error?: string;
  helperText?: string;
  required?: boolean;
  icon?: ReactNode;
  [key: string]: any;
}

export function FormField({
  label,
  name,
  type = 'text',
  placeholder,
  error,
  helperText,
  required,
  icon,
  ...props
}: FormFieldProps) {
  return (
    <div className="space-y-1.5">
      <label htmlFor={name} className="block text-sm font-medium text-gray-700">
        {label}
        {required && <span className="text-error-500 ml-1">*</span>}
      </label>
      
      <div className="relative">
        {icon && (
          <div className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400">
            {icon}
          </div>
        )}
        <input
          id={name}
          name={name}
          type={type}
          placeholder={placeholder}
          aria-invalid={!!error}
          aria-describedby={error ? `${name}-error` : helperText ? `${name}-helper` : undefined}
          className={cn(
            "w-full px-3 py-2 border rounded-lg transition-colors",
            icon && "pl-10",
            error
              ? "border-error-500 focus:border-error-500 focus:ring-2 focus:ring-error-100"
              : "border-gray-300 focus:border-primary-500 focus:ring-2 focus:ring-primary-100",
            "disabled:bg-gray-100 disabled:text-gray-500"
          )}
          {...props}
        />
      </div>
      
      {error && (
        <p id={`${name}-error`} role="alert" className="text-sm text-error-700 flex items-center gap-1.5">
          <ExclamationCircleOutlined /> {error}
        </p>
      )}
      
      {!error && helperText && (
        <p id={`${name}-helper`} className="text-xs text-gray-500">
          {helperText}
        </p>
      )}
    </div>
  );
}
```

### 9.4 Image Optimization Strategy

**Implementation Steps:**
1. **Backend**: Implement image resizing on upload
   - Generate thumbnails: 400w, 800w, 1200w
   - Convert to WebP format
   - Store original + optimized versions

2. **Frontend**: Use responsive images
   ```tsx
   <img
     srcSet={`
       ${imageUrl}?w=400&format=webp 400w,
       ${imageUrl}?w=800&format=webp 800w,
       ${imageUrl}?w=1200&format=webp 1200w
     `}
     sizes="(max-width: 640px) 100vw, (max-width: 1024px) 50vw, 400px"
     src={`${imageUrl}?w=800&format=webp`}
     alt={alt}
     loading="lazy"
   />
   ```

3. **Lazy Loading**: Use native lazy loading + Intersection Observer for critical images

4. **Placeholder**: Show blur-up effect while loading
   ```tsx
   const [loaded, setLoaded] = useState(false);
   
   <div className="relative">
     <img
       src={`${imageUrl}?w=20&blur=10`} // Tiny blurred placeholder
       alt=""
       className={cn("absolute inset-0 w-full h-full object-cover", loaded && "opacity-0")}
     />
     <img
       src={imageUrl}
       alt={alt}
       onLoad={() => setLoaded(true)}
       className="w-full h-full object-cover transition-opacity duration-300"
       loading="lazy"
     />
   </div>
   ```

### 9.5 Error Boundary

Catch and display React errors gracefully.

```tsx
// components/common/ErrorBoundary.tsx
import { Component, ReactNode } from 'react';

interface Props {
  children: ReactNode;
  fallback?: ReactNode;
}

interface State {
  hasError: boolean;
  error?: Error;
}

export class ErrorBoundary extends Component<Props, State> {
  constructor(props: Props) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError(error: Error) {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, errorInfo: any) {
    console.error('Error caught by boundary:', error, errorInfo);
    // Send to error tracking service (Sentry, LogRocket, etc.)
  }

  render() {
    if (this.state.hasError) {
      return (
        this.props.fallback ?? (
          <div className="min-h-screen flex items-center justify-center p-4">
            <div className="text-center max-w-md">
              <div className="text-6xl mb-4">😵</div>
              <h2 className="text-2xl font-bold text-gray-900 mb-2">
                Có lỗi xảy ra
              </h2>
              <p className="text-gray-600 mb-6">
                Rất tiếc, đã có lỗi không mong muốn xảy ra. Vui lòng tải lại trang.
              </p>
              <button
                onClick={() => window.location.reload()}
                className="px-6 py-3 bg-primary-500 text-white font-semibold rounded-full hover:bg-primary-600"
              >
                Tải lại trang
              </button>
            </div>
          </div>
        )
      );
    }

    return this.props.children;
  }
}
```

**Usage**
```tsx
<ErrorBoundary>
  <App />
</ErrorBoundary>
```

---

## 10. Technical Architecture

### 10.1 Shared Component Library Structure

```
web/src/components/
├── common/                 # Reusable UI components
│   ├── Button.tsx
│   ├── Card.tsx
│   ├── FormField.tsx
│   ├── Modal.tsx
│   ├── Toast.tsx
│   ├── ConfirmDialog.tsx
│   ├── Skeleton.tsx
│   ├── EmptyState.tsx
│   ├── ErrorBoundary.tsx
│   └── index.ts
├── customer/              # Customer-specific components
│   ├── CustomerHeader.tsx
│   ├── CustomerLayout.tsx
│   └── customer.css       # Customer-specific styles
├── restaurant/            # Restaurant components
│   ├── RestaurantCard.tsx
│   ├── DishCard.tsx
│   ├── CuisineIcon.tsx
│   └── index.ts
├── cart/                  # Cart components
│   ├── CartItem.tsx
│   ├── ProductDetailModal.tsx
│   └── index.ts
├── map/                   # Map components
│   ├── VietmapGL.tsx
│   ├── LocationPicker.tsx
│   └── index.ts
├── TrackingBanner/        # Tracking banner feature
│   ├── TrackingBanner.tsx
│   ├── TrackingBannerMiniMap.tsx
│   └── index.ts
└── ...
```

### 10.2 Theme Configuration

Create a central theme configuration file:

```tsx
// src/styles/theme.ts
export const theme = {
  colors: {
    primary: {
      50: '#f0fdf4',
      100: '#dcfce7',
      200: '#bbf7d0',
      300: '#86efac',
      400: '#4ade80',
      500: '#16a34a',
      600: '#15803d',
      700: '#166534',
      800: '#14532d',
      900: '#052e16',
    },
    gray: {
      50: '#fafafa',
      100: '#f4f5f8',
      200: '#e8e8ee',
      300: '#d9dce3',
      400: '#bbc2d0',
      500: '#9095a3',
      600: '#6b7280',
      700: '#536076',
      800: '#374151',
      900: '#101d32',
    },
    success: { /* ... */ },
    error: { /* ... */ },
    warning: { /* ... */ },
    info: { /* ... */ },
  },
  spacing: {
    0: '0',
    1: '4px',
    2: '8px',
    3: '12px',
    4: '16px',
    5: '20px',
    6: '24px',
    8: '32px',
    10: '40px',
    12: '48px',
    16: '64px',
    20: '80px',
    24: '96px',
    32: '128px',
  },
  borderRadius: {
    sm: '6px',
    md: '10px',
    lg: '16px',
    xl: '20px',
    '2xl': '24px',
    full: '9999px',
  },
  shadows: {
    xs: '0 1px 2px rgba(16, 29, 50, 0.05)',
    sm: '0 1px 3px rgba(23, 42, 71, 0.08), 0 1px 2px rgba(23, 42, 71, 0.06)',
    md: '0 4px 6px rgba(23, 42, 71, 0.07), 0 2px 4px rgba(23, 42, 71, 0.06)',
    lg: '0 10px 15px rgba(23, 42, 71, 0.10), 0 4px 6px rgba(23, 42, 71, 0.05)',
    xl: '0 20px 25px rgba(23, 42, 71, 0.10), 0 10px 10px rgba(23, 42, 71, 0.04)',
    '2xl': '0 25px 50px rgba(23, 42, 71, 0.15)',
  },
  typography: {
    fontFamily: {
      sans: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
      mono: '"SF Mono", Monaco, Consolas, monospace',
    },
    fontSize: {
      '2xs': '10px',
      xs: '12px',
      sm: '14px',
      base: '16px',
      lg: '18px',
      xl: '20px',
      '2xl': '24px',
      '3xl': '30px',
      '4xl': '36px',
      '5xl': '48px',
    },
    fontWeight: {
      light: 300,
      normal: 400,
      medium: 500,
      semibold: 600,
      bold: 700,
      extrabold: 800,
      black: 900,
    },
  },
  animation: {
    duration: {
      fast: '100ms',
      normal: '200ms',
      slow: '300ms',
      slower: '500ms',
    },
    easing: {
      in: 'cubic-bezier(0.4, 0, 1, 1)',
      out: 'cubic-bezier(0, 0, 0.2, 1)',
      inOut: 'cubic-bezier(0.4, 0, 0.2, 1)',
      bounce: 'cubic-bezier(0.68, -0.55, 0.265, 1.55)',
    },
  },
  breakpoints: {
    sm: '640px',
    md: '768px',
    lg: '1024px',
    xl: '1280px',
    '2xl': '1536px',
  },
};
```

Export as CSS variables:

```tsx
// src/styles/globals.css
:root {
  --primary-50: #f0fdf4;
  --primary-500: #16a34a;
  /* ... all theme values as CSS variables */
}
```

### 10.3 CSS Organization Strategy

**Current approach**: Mix of Tailwind utilities + custom CSS classes (`.fe-*`)

**Recommended approach**:
1. **Prefer Tailwind utilities** for one-off styles
2. **Use custom CSS classes** for complex, repeated patterns (e.g., `.fe-restaurant`, `.fe-dish`)
3. **Component-scoped CSS** using CSS modules or styled-components for truly unique component styles
4. **Keep customer.css** for customer-specific global styles

**Migration strategy**:
- Phase 1: Keep existing `.fe-*` classes, gradually refactor
- Phase 2: Extract reusable patterns into React components
- Phase 3: Convert remaining custom CSS to Tailwind utilities where possible

### 10.4 Testing Strategy

#### Visual Regression Testing
```bash
npm install --save-dev @playwright/test
```

```ts
// tests/visual/restaurant-card.spec.ts
import { test, expect } from '@playwright/test';

test('restaurant card renders correctly', async ({ page }) => {
  await page.goto('/restaurants');
  await page.waitForSelector('.fe-restaurant');
  await expect(page).toHaveScreenshot('restaurant-card.png');
});
```

#### Accessibility Testing
```bash
npm install --save-dev @axe-core/playwright
```

```ts
// tests/a11y/pages.spec.ts
import { test, expect } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

test('restaurant list page is accessible', async ({ page }) => {
  await page.goto('/restaurants');
  const results = await new AxeBuilder({ page }).analyze();
  expect(results.violations).toEqual([]);
});
```

#### Component Testing
```bash
npm install --save-dev @testing-library/react @testing-library/jest-dom vitest
```

```tsx
// components/common/Button.test.tsx
import { render, screen } from '@testing-library/react';
import { Button } from './Button';

test('renders button with correct text', () => {
  render(<Button>Click me</Button>);
  expect(screen.getByRole('button')).toHaveTextContent('Click me');
});

test('applies disabled state correctly', () => {
  render(<Button disabled>Disabled</Button>);
  expect(screen.getByRole('button')).toBeDisabled();
});
```

---

## 11. Implementation Phases

### Phase 1: Design System Foundation (1-2 weeks)

**Tasks:**
1. Create `theme.ts` with all design tokens
2. Update `index.css` with CSS variables
3. Document design system in Storybook (optional)
4. Create base component library:
   - Button variants
   - FormField
   - Card
   - Modal
   - Toast system
   - Skeleton loaders
5. Set up ErrorBoundary

**Deliverables:**
- `src/styles/theme.ts`
- `src/components/common/` with 10+ reusable components
- Updated `index.css` with global styles

### Phase 2: Core Component Library (1-2 weeks)

**Tasks:**
1. Refactor RestaurantCard with new design
2. Create DishCard component
3. Build form validation system
4. Implement toast notification system
5. Create ConfirmDialog hook
6. Add image optimization utilities
7. Set up lazy loading for images

**Deliverables:**
- Updated RestaurantCard.tsx
- New DishCard.tsx
- Toast system working app-wide
- Image optimization in place

### Phase 3: Page-by-Page Migration (3-4 weeks)

**Week 1: Search & Browse**
- RestaurantList improvements
- RestaurantDetail improvements
- Cuisine filter enhancements

**Week 2: Cart & Checkout**
- Cart page polish
- Checkout page redesign
- OrderSuccess improvements

**Week 3: Orders & Tracking**
- MyOrders page with filters
- OrderTracking page enhancements
- Tracking banner polish

**Week 4: Profile & Settings**
- Addresses page with map picker
- Profile page improvements
- Login/Register redesign

**Deliverables:**
- All 11 customer pages updated
- Mobile responsive on all pages
- Consistent design language

### Phase 4: Accessibility Audit (1 week)

**Tasks:**
1. Run automated a11y tests (axe-core)
2. Manual keyboard navigation testing
3. Screen reader testing (NVDA, VoiceOver)
4. Color contrast verification
5. Fix all WCAG AA violations
6. Add skip links and ARIA labels where missing
7. Test with real users (if possible)

**Deliverables:**
- Lighthouse Accessibility score >= 95
- WCAG AA compliance report
- Documented accessibility patterns

### Phase 5: Performance Optimization (1 week)

**Tasks:**
1. Implement code splitting by route
2. Add lazy loading for heavy components (maps, charts)
3. Optimize React Query caching strategy
4. Add debouncing to search inputs
5. Implement image lazy loading
6. Bundle size analysis and optimization
7. Lighthouse performance audit

**Deliverables:**
- FCP < 1.5s, LCP < 2.5s, TTI < 3.5s
- Bundle size reduced by 20%+
- Performance report

### Phase 6: Testing & QA (1 week)

**Tasks:**
1. Write visual regression tests
2. Add component unit tests
3. E2E testing for critical flows
4. Cross-browser testing (Chrome, Safari, Firefox)
5. Mobile device testing (iOS, Android)
6. Fix bugs found during testing

**Deliverables:**
- 80%+ test coverage for new components
- All critical flows tested
- Bug-free on major browsers

---

## 12. Success Metrics

### Before Implementation (Baseline)
- Lighthouse Performance: TBD
- Lighthouse Accessibility: TBD
- Lighthouse Best Practices: TBD
- Lighthouse SEO: TBD
- Bundle size: TBD
- Average page load time: TBD
- Bounce rate: TBD
- Conversion rate: TBD

### Target After Implementation
| Metric | Target | Measurement |
|--------|--------|-------------|
| **Lighthouse Performance** | >= 90 | Lighthouse audit |
| **Lighthouse Accessibility** | >= 95 | Lighthouse audit |
| **FCP** | < 1.5s | Chrome DevTools |
| **LCP** | < 2.5s | Chrome DevTools |
| **TTI** | < 3.5s | Chrome DevTools |
| **CLS** | < 0.1 | Chrome DevTools |
| **Bundle size (initial)** | < 200KB gzipped | Build output |
| **Bounce rate** | -15% | Google Analytics |
| **Conversion rate** | +20% | Google Analytics |
| **Mobile performance** | >= 85 | Lighthouse mobile |

### User Feedback Metrics
- User satisfaction score: Target 4.5+/5
- Support tickets related to UX: Target -30%
- Task completion rate: Target 95%+

---

## 13. Maintenance & Future Enhancements

### Ongoing Maintenance
- Monthly Lighthouse audits
- Quarterly accessibility reviews
- Regular design system updates
- Component library documentation updates

### Future Enhancements (Post-MVP)
1. **Dark Mode**: Add dark theme toggle
2. **Animations**: More sophisticated page transitions
3. **Personalization**: Remember user preferences
4. **Social Features**: Share orders, invite friends
5. **Gamification**: Loyalty points, badges, achievements
6. **PWA Features**: Offline support, push notifications
7. **A/B Testing**: Test design variations
8. **Analytics Integration**: Heatmaps, session recordings

---

## 14. Risks & Mitigation

| Risk | Impact | Mitigation |
|------|--------|------------|
| **Breaking existing functionality** | High | Incremental rollout, feature flags, comprehensive testing |
| **Performance regression** | Medium | Performance budgets, automated monitoring |
| **Accessibility gaps** | Medium | Automated + manual testing, expert review |
| **Scope creep** | Medium | Strict phase boundaries, MVP-first approach |
| **Browser compatibility issues** | Low | Cross-browser testing in CI/CD |
| **Mobile device fragmentation** | Medium | Test on most popular devices, responsive design principles |

---

## 15. Conclusion

This comprehensive UI/UX improvement plan will transform the FoodExpress customer app into a modern, accessible, and performant web application. By following a phased approach and focusing on design system consistency, accessibility, and performance, we'll create a delightful user experience that drives engagement and conversions.

**Next Steps:**
1. ✅ Review and approve this design document
2. Create tasks.md with detailed implementation tasks
3. Create requirements.md with user stories and acceptance criteria
4. Begin Phase 1: Design System Foundation

**Estimated Timeline:** 8-10 weeks for full implementation
**Team Required:** 2-3 frontend developers

---

**Document Version:** 1.0  
**Last Updated:** 2025-01-26  
**Status:** Ready for Review

