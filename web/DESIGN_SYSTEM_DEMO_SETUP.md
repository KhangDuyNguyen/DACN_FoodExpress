# Design System Demo - Quick Setup Guide

## Files Created

1. `src/styles/theme.ts` - Theme configuration with design tokens
2. `src/components/common/Button.tsx` - Button component with variants
3. `src/pages/customer/DesignSystemDemo.tsx` - Demo page

## To View the Demo

### Add Route to App.tsx

1. Open `src/App.tsx`

2. Add lazy import (around line 24):
```typescript
const DesignSystemDemo = lazy(() => import('./pages/customer/DesignSystemDemo'))
```

3. Add route (around line 80):
```typescript
<Route path="design-system-demo" element={<DesignSystemDemo />} />
```

4. Start dev server and visit: http://localhost:5173/design-system-demo

## What's Included

- Color palette (primary, gray, semantic)
- Button component (4 variants, 3 sizes, all states)
- Typography scale
- Spacing system (4px grid)
- Shadow levels
- Border radius values

## Usage Example

```tsx
import { Button } from '../../components/common/Button';

<Button variant="primary" onClick={handleClick}>
  Đặt hàng
</Button>
```

**Status:** Ready for Testing
