import { useState } from 'react';
import type { InputHTMLAttributes, TextareaHTMLAttributes, ReactNode } from 'react';
import { ExclamationCircleOutlined, EyeOutlined, EyeInvisibleOutlined } from '@ant-design/icons';

interface BaseProps {
  label: string;
  name: string;
  error?: string;
  helperText?: string;
  required?: boolean;
  icon?: ReactNode;
}

type InputProps = BaseProps & InputHTMLAttributes<HTMLInputElement> & { as?: 'input' };
type TextareaProps = BaseProps & TextareaHTMLAttributes<HTMLTextAreaElement> & { as: 'textarea' };

type FormFieldProps = InputProps | TextareaProps;

export function FormField(props: FormFieldProps) {
  const {
    label,
    name,
    error,
    helperText,
    required,
    icon,
    as = 'input',
    className = '',
    ...restProps
  } = props;
  
  const [showPassword, setShowPassword] = useState(false);
  
  // Type guard to check if it's an input
  const type = as === 'input' && 'type' in restProps ? restProps.type : 'text';
  const isPassword = type === 'password';
  const actualType = isPassword && showPassword ? 'text' : type;

  const inputClasses = `
    w-full px-3 py-2 border rounded-lg transition-colors
    ${icon ? 'pl-10' : ''}
    ${error 
      ? 'border-error-500 focus:border-error-500 focus:ring-2 focus:ring-error-100' 
      : 'border-gray-300 focus:border-primary-500 focus:ring-2 focus:ring-primary-100'
    }
    disabled:bg-gray-100 disabled:text-gray-500
    ${className}
  `;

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
        
        {as === 'textarea' ? (
          <textarea
            id={name}
            name={name}
            aria-invalid={!!error}
            aria-describedby={error ? `${name}-error` : helperText ? `${name}-helper` : undefined}
            className={inputClasses}
            {...(restProps as TextareaHTMLAttributes<HTMLTextAreaElement>)}
          />
        ) : (
          <input
            id={name}
            name={name}
            type={actualType}
            aria-invalid={!!error}
            aria-describedby={error ? `${name}-error` : helperText ? `${name}-helper` : undefined}
            className={inputClasses}
            {...(restProps as InputHTMLAttributes<HTMLInputElement>)}
          />
        )}
        
        {isPassword && (
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-500 hover:text-gray-700"
            aria-label={showPassword ? 'Hide password' : 'Show password'}
          >
            {showPassword ? <EyeInvisibleOutlined /> : <EyeOutlined />}
          </button>
        )}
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
