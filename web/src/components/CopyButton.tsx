import { Copy } from 'lucide-react';
import { Button } from '@/components/ui/button';

/** Rendered at build time and hidden; src/enhance.ts shows it when the clipboard is available. */
export function CopyButton({ value, label }: { value: string; label: string }) {
  return (
    <>
      <Button variant="outline" size="md" data-copy={value} hidden className="[&[hidden]]:hidden">
        <Copy aria-hidden="true" />
        <span data-label="">{label}</span>
      </Button>
      <span className="sr-only" aria-live="polite" data-copy-status="" />
    </>
  );
}
