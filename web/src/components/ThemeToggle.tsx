import { Moon, Sun } from 'lucide-react';
import { Button } from '@/components/ui/button';

/**
 * Rendered at build time and hidden; src/enhance.ts shows it and wires it up.
 * With JavaScript off the page simply follows the phone's light/dark setting.
 */
export function ThemeToggle() {
  return (
    <Button variant="ghost" size="md" data-theme-toggle="" hidden className="[&[hidden]]:hidden">
      <Moon aria-hidden="true" data-when="light" />
      <Sun aria-hidden="true" data-when="dark" />
      <span data-label="">Dark theme</span>
    </Button>
  );
}
