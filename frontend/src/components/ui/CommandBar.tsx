import type { ReactNode } from 'react';

export interface CommandBarProps {
  children: ReactNode;
  className?: string;
}

export function CommandBar({ children, className = '' }: CommandBarProps) {
  return (
    <div
      className={`flex min-h-10 flex-wrap items-center gap-1.5 border-b border-slate-200 bg-white px-2 py-1.5 ${className}`.trim()}
    >
      {children}
    </div>
  );
}
