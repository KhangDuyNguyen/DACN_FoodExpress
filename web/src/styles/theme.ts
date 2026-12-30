/**
 * FoodExpress Design System Theme
 * 
 * Central configuration for all design tokens including colors, typography,
 * spacing, shadows, and animations. Used across the application for consistency.
 */

export const theme = {
  colors: {
    primary: {
      50: '#f0fdf4',
      100: '#dcfce7',
      200: '#bbf7d0',
      300: '#86efac',
      400: '#4ade80',
      500: '#16a34a', // Main brand color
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
      900: '#101d32', // Main text color
    },
    success: {
      50: '#f0fdf4',
      500: '#16a34a',
      700: '#15803d',
    },
    error: {
      50: '#fef2f2',
      500: '#ef4444',
      700: '#b91c1c',
    },
    warning: {
      50: '#fffbeb',
      500: '#f59e0b',
      700: '#b45309',
    },
    info: {
      50: '#eff6ff',
      500: '#3b82f6',
      700: '#1d4ed8',
    },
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
} as const;

export type Theme = typeof theme;
