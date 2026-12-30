import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { LoadingOutlined } from '@ant-design/icons';

type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger';
type ButtonSize = 'small' | 'medium' | 'large';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  loading?: boolean;
  children: ReactNode;
}

const variantClasses: Record<ButtonVariant, string> = {
  primary: 'bg-primary-500 hover:bg-primary-600 active:bg-primary-700 text-white shadow-sm hover:shadow-md',
  secondary: 'bg-white hover:bg-gray-50 active:bg-gray-100 text-gray-900 border border-gray-300 hover:border-gray-400',
  ghost: 'bg-transparent hover:bg-gray-100 active:bg-gray-200 text-gray-700',
  danger: 'bg-error-500 hover:bg-error-600 active:bg-error-700 text-white',
};

const sizeClasses: Record<ButtonSize, string> = {
  small: 'px-3 py-1.5 text-xs min-h-[32px]',
  medium: 'px-5 py-2.5 text-sm min-h-[40px]',
  large: 'px-6 py-3 text-base min-h-[48px]',
};

export function Button({
  variant = 'primary',
  size = 'medium',
  loading = false,
  disabled,
  className = '',
  children,
  ...props
}: ButtonProps) {
  const isDisabled = disabled || loading;

  return (
    <button
      className={`
        inline-flex items-center justify-center gap-2
        rounded-full font-semibold
        transition-all duration-200
        disabled:opacity-50 disabled:cursor-not-allowed
        focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-500
        ${variantClasses[variant]}
        ${sizeClasses[size]}
        ${className}
      `}
      disabled={isDisabled}
      {...props}
    >
      {loading && <LoadingOutlined className="animate-spin" />}
      {children}
    </button>
  );
}
