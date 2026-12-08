import * as React from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

// shadcn/ui Button, restyled with SwadeshPay tokens. Heights meet the 56/48 target rule.
const buttonVariants = cva(
  'inline-flex max-w-full items-center justify-center gap-2.5 rounded-control text-center font-semibold ' +
    'transition-[background-color,box-shadow,transform] duration-150 ease-ledger ' +
    'active:translate-y-px disabled:cursor-not-allowed disabled:opacity-60 [&_svg]:size-5 [&_svg]:shrink-0',
  {
    variants: {
      variant: {
        primary: 'bg-ledger text-on-ledger hover:shadow-[inset_0_-3px_0_rgb(0_0_0/0.25)]',
        outline: 'border-2 border-rule bg-card text-ink hover:border-ink',
        ghost: 'text-ink hover:bg-card',
      },
      size: {
        lg: 'min-h-14 px-6 py-3 text-body',
        md: 'min-h-12 px-5 py-2 text-small',
      },
    },
    defaultVariants: { variant: 'primary', size: 'lg' },
  },
);

export interface ButtonProps
  extends React.ButtonHTMLAttributes<HTMLButtonElement>,
    VariantProps<typeof buttonVariants> {
  asChild?: boolean;
}

export const Button = React.forwardRef<HTMLButtonElement, ButtonProps>(
  ({ className, variant, size, asChild = false, ...props }, ref) => {
    const Comp = asChild ? Slot : 'button';
    return <Comp className={cn(buttonVariants({ variant, size, className }))} ref={ref} {...props} />;
  },
);
Button.displayName = 'Button';
