import { type ClassValue, clsx } from 'clsx';
import { extendTailwindMerge } from 'tailwind-merge';

// Our token font sizes (text-body, text-amount…) must be known as sizes, otherwise
// tailwind-merge treats them as colours and silently drops text-on-ledger and similar.
const twMerge = extendTailwindMerge({
  extend: { theme: { text: ['amount', 'title', 'upi', 'body', 'small'] } },
});

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

export function formatBytes(bytes: number): string {
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}
