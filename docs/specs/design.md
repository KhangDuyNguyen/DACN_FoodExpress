# Design Document

## Overview

Thay đổi toàn bộ màu cam (orange) sang màu xanh lá (green) trong FoodExpress Web App để đồng bộ với branding mới.

## Architecture

### Phạm vi thay đổi

```
web/src/
├── pages/
│   ├── customer/          # Login, Register, Orders, Tracking, etc.
│   └── merchant/          # BranchSelector, Reviews, Revenue, etc.
├── components/
│   └── chat/              # CustomerChatWidget
└── auth/                  # AuthProvider, Forbidden
```

### Strategy

**Approach:** Find & Replace với validation

1. Tìm tất cả Tailwind classes có `orange-*`
2. Map sang `green-*` tương ứng
3. Giữ nguyên gradients đặc biệt (vd: `from-orange-600 to-amber-500` → `from-green-600 to-emerald-500`)
4. Test từng page sau khi sửa

## Implementation Plan

### Phase 1: Authentication & Core Pages

**Files:**
- `/web/src/pages/customer/Login.tsx` ✅ (đã sửa)
- `/web/src/pages/customer/Register.tsx` ✅ (đã sửa)
- `/web/src/auth/AuthProvider.tsx`
- `/web/src/auth/Forbidden.tsx`

**Changes:**
```typescript
// OLD
className="text-orange-700"
className="bg-orange-600 hover:bg-orange-700"

// NEW
className="text-green-700"
className="bg-green-600 hover:bg-green-700"
```

### Phase 2: Customer Pages

**Files:**
- `/web/src/pages/customer/Addresses.tsx`
- `/web/src/pages/customer/MyOrders.tsx`
- `/web/src/pages/customer/PaymentReturn.tsx`
- `/web/src/pages/customer/orderStatusStyle.ts`
- `/web/src/components/chat/CustomerChatWidget.tsx`

**Special cases:**
- Order status badges: `PLACED: 'bg-orange-100 text-orange-700'` → `'bg-green-100 text-green-700'`
- Chat gradient: `from-orange-600 to-amber-500` → `from-green-600 to-emerald-500`

### Phase 3: Merchant Pages

**Files:**
- `/web/src/pages/merchant/BranchSelector.tsx`
- `/web/src/pages/merchant/MerchantReviewsPage.tsx`
- `/web/src/pages/merchant/MerchantOverviewPage.tsx`
- `/web/src/pages/merchant/MerchantOptions.tsx`

**Changes:**
- Buttons: `bg-orange-500/600` → `bg-green-600`
- Hover: `hover:bg-orange-600/700` → `hover:bg-green-700`
- Borders: `border-orange-*` → `border-green-*`

## Color Mapping Reference

| Old (Orange) | New (Green) | Usage |
|--------------|-------------|-------|
| `orange-50` | `green-50` | Light backgrounds |
| `orange-100` | `green-100` | Badges, pills |
| `orange-200` | `green-200` | Borders (light) |
| `orange-300` | `green-300` | Borders |
| `orange-400` | `green-400` | Focus rings |
| `orange-500` | `green-600` | Buttons (normalize to 600) |
| `orange-600` | `green-600` | Primary buttons |
| `orange-700` | `green-700` | Hover states, text |
| `orange-800` | `green-800` | Active states |
| `orange-900` | `green-900` | Dark text |

**Note:** `orange-500` được map sang `green-600` để match với theme config (`colorPrimary: '#16a34a'` = green-600).

## Testing Strategy

### Manual Testing Checklist

**Authentication:**
- [ ] Login page - button màu xanh lá
- [ ] Register page - button màu xanh lá
- [ ] Focus states hoạt động (xanh lá)

**Customer:**
- [ ] My Orders - badges màu xanh lá
- [ ] Addresses - buttons và form focus màu xanh lá
- [ ] Payment Return - buttons màu xanh lá
- [ ] Chat widget - header gradient xanh lá

**Merchant:**
- [ ] Branch Selector - buttons và borders màu xanh lá
- [ ] Reviews page - reply buttons màu xanh lá
- [ ] Overview - action buttons màu xanh lá

### Automated Validation

```bash
# No orange classes should remain
grep -r "orange-[0-9]" web/src --include="*.tsx" --include="*.ts" --exclude-dir=node_modules

# Should return empty (or only comments)
```

## Rollback Plan

Nếu có vấn đề, có thể rollback bằng Git:

```bash
git checkout HEAD -- web/src/pages/customer/
git checkout HEAD -- web/src/pages/merchant/
# etc.
```

## Security & Performance

- **No security impact:** Chỉ thay đổi CSS classes
- **No performance impact:** Tailwind classes được compile tại build time
- **No breaking changes:** Không thay đổi logic, API calls, hoặc data flow

## Acceptance Criteria

✅ Không còn class `orange-*` nào trong `/web/src` (trừ comments)
✅ Tất cả buttons, links, borders hiển thị màu xanh lá
✅ Hover và focus states hoạt động bình thường
✅ `npm run build` thành công
✅ Visual consistency trên tất cả pages
