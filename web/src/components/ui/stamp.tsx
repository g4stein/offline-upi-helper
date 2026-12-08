import type { ReactNode } from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

// A ledger "stamp" (shadcn Badge pattern). Always icon + word + colour, never colour alone.
const stampVariants = cva(
  'inline-flex max-w-full items-center gap-1.5 rounded-full border-2 px-3 py-0.5 text-small font-semibold [&_svg]:size-4',
  {
    variants: {
      tone: {
        neutral: 'border-rule text-ink-soft',
        ok: 'border-ok text-ok',
        warn: 'border-warn bg-warn-paper text-warn',
        brand: 'border-ledger text-ledger',
      },
    },
    defaultVariants: { tone: 'neutral' },
  },
);

export function Stamp({
  icon,
  children,
  tone,
  className,
}: { icon: ReactNode; children: ReactNode; className?: string } & VariantProps<typeof stampVariants>) {
  return (
    <span className={cn(stampVariants({ tone }), className)}>
      <span aria-hidden="true" className="contents">{icon}</span>
      {children}
    </span>
  );
}
