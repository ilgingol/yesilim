import { useState } from 'react';
import { Moon, Sun } from 'lucide-react';
import { currentTheme, saveTheme, type Theme } from '../lib/theme';

/** Açık / karanlık tema düğmesi; seçim tarayıcıda hatırlanır. */
export function ThemeToggle() {
  const [theme, setTheme] = useState<Theme>(currentTheme);
  const next: Theme = theme === 'dark' ? 'light' : 'dark';

  function toggle() {
    saveTheme(next);
    setTheme(next);
  }

  return (
    <button type="button" className="icon-button" onClick={toggle} data-testid="theme-toggle"
            aria-label={next === 'dark' ? 'Karanlık temaya geç' : 'Açık temaya geç'}
            title={next === 'dark' ? 'Karanlık tema' : 'Açık tema'}>
      {theme === 'dark' ? <Sun size={18} /> : <Moon size={18} />}
    </button>
  );
}
