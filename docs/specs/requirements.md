# Requirements Document

## Introduction

### Purpose
Thay đổi toàn bộ màu cam (orange) còn sót lại trong FoodExpress Web App thành màu xanh lá (green) để thống nhất với branding mới.

### Background
Theme chính của ứng dụng đã được cập nhật sang màu xanh lá trong `/web/src/main.tsx` với `colorPrimary: '#16a34a'`. Tuy nhiên, nhiều components vẫn hardcode màu cam trực tiếp trong Tailwind classes, gây ra sự không thống nhất về branding.

### Scope
Tất cả các file `.tsx`, `.ts`, `.css` trong thư mục `/web/src` có sử dụng màu cam (orange Tailwind classes).

## Requirements

### Functional Requirements

#### FR-1: Thay đổi màu trong Authentication Pages
**Priority:** High  
**Description:** Thay tất cả màu cam thành xanh lá trong các trang đăng nhập, đăng ký và authorization.

**Files:**
- `/web/src/pages/customer/Login.tsx`
- `/web/src/pages/customer/Register.tsx` (nếu có)
- `/web/src/auth/AuthProvider.tsx`
- `/web/src/auth/Forbidden.tsx`

**Changes:**
- Nút "Đăng nhập": `bg-orange-600 hover:bg-orange-700` → `bg-green-600 hover:bg-green-700`
- Link "Đăng ký": `text-orange-600` → `text-green-600`
- Focus borders: `focus:border-orange-500` → `focus:border-green-500`

#### FR-2: Thay đổi màu trong Merchant Pages
**Priority:** High  
**Description:** Thay tất cả màu cam thành xanh lá trong các trang merchant.

**Files:**
- `/web/src/pages/merchant/BranchSelector.tsx`
- `/web/src/pages/merchant/MerchantReviewsPage.tsx`
- `/web/src/pages/merchant/MerchantOverviewPage.tsx`

**Changes:**
- Buttons: `bg-orange-500 hover:bg-orange-600` → `bg-green-600 hover:bg-green-700`
- Borders: `border-orange-200/300/400` → `border-green-200/300/400`
- Backgrounds: `bg-orange-50/100` → `bg-green-50/100`
- Text: `text-orange-600/700` → `text-green-600/700`

#### FR-3: Thay đổi màu trong Customer Components
**Priority:** High  
**Description:** Thay tất cả màu cam thành xanh lá trong các components của customer.

**Files:**
- `/web/src/components/chat/CustomerChatWidget.tsx`
- Các customer pages khác có sử dụng màu cam

**Changes:**
- Chat header gradient: `from-orange-600 to-amber-500` → `from-green-600 to-emerald-500`
- Message bubbles: `bg-orange-600` → `bg-green-600`
- Hover states: `hover:border-orange-300` → `hover:border-green-300`

#### FR-4: Giữ nguyên các màu khác
**Priority:** High  
**Description:** KHÔNG thay đổi các màu sau:

- **Red:** Error messages, validation errors
- **Yellow/Amber:** Warnings, stars (⭐), ratings
- **Blue:** Info messages, secondary links
- **Gray/Slate:** Neutral UI elements

### Non-Functional Requirements

#### NFR-1: Consistency
**Priority:** High  
**Description:** Tất cả màu xanh lá phải thống nhất với theme config trong `/web/src/main.tsx`.

**Mapping:**
| Tailwind Class | Hex Code | Usage |
|----------------|----------|-------|
| `green-600` | `#16a34a` | Primary default |
| `green-700` | `#15803d` | Hover states |
| `green-900` | `#14532d` | Active states |
| `green-50` | `#f0fdf4` | Light backgrounds |

#### NFR-2: No Behavior Changes
**Priority:** High  
**Description:** Chỉ thay đổi màu sắc. Layout, spacing, behavior, logic phải giữ nguyên 100%.

#### NFR-3: Build Success
**Priority:** High  
**Description:** Sau khi thay đổi:
- `npm run dev` chạy không lỗi
- `npm run build` build thành công
- Không có TypeScript errors
- Không có ESLint warnings về màu

## Acceptance Criteria

### AC-1: No Orange Classes Remaining
✅ Grep search `orange-[0-9]` trong `/web/src/**/*.{tsx,ts,css}` không trả về kết quả (trừ comments)

### AC-2: Visual Consistency
✅ Mở browser và kiểm tra:
- Trang Login: Nút và link màu xanh lá
- Merchant pages: Buttons và borders màu xanh lá
- Customer chat: Header và message bubbles màu xanh lá
- Hover effects hoạt động mượt mà

### AC-3: Build Success
✅ `npm run build` thành công
✅ `npm run dev` chạy không có warnings về màu

### AC-4: Functionality Intact
✅ Đăng nhập/đăng xuất hoạt động bình thường
✅ Navigation hoạt động bình thường
✅ Forms submit bình thường
✅ Chat widget open/close bình thường

## Glossary

**Tailwind CSS:** Utility-first CSS framework được sử dụng trong project.

**Theme config:** Cấu hình màu sắc global trong `/web/src/main.tsx` sử dụng Ant Design theme tokens.

**Hardcoded colors:** Màu được định nghĩa trực tiếp trong JSX classes thay vì sử dụng theme tokens.

**Green palette:** Bảng màu xanh lá Tailwind: green-50 đến green-900 hoặc emerald-50 đến emerald-900.

**Primary color:** Màu chính của brand = `#16a34a` (green-600).
