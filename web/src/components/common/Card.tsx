import type { ReactNode, HTMLAttributes } from 'react';
import { Link } from 'react-router-dom';

interface BaseCardProps {
  children: ReactNode;
  className?: string;
  hover?: boolean;
}

type CardProps = BaseCardProps & (
  | { as?: 'div'; to?: never } & HTMLAttributes<HTMLDivElement>
  | { as: 'link'; to: string }
);

export function Card({ 
  children, 
  className = '', 
  hover = true,
  as = 'div',
  to,
  ...props 
}: CardProps) {
  const baseClasses = `
    bg-white rounded-xl border border-gray-200 shadow-sm
    ${hover ? 'transition-all duration-200 hover:-translate-y-1 hover:shadow-lg' : ''}
    ${className}
  `;

  if (as === 'link' && to) {
    return (
      <Link 
        to={to} 
        className={`${baseClasses} block focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary-500`}
      >
        {children}
      </Link>
    );
  }

  return (
    <div className={baseClasses} {...props}>
      {children}
    </div>
  );
}
