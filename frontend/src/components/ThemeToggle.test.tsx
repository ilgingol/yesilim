import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeToggle } from './ThemeToggle';

describe('ThemeToggle', () => {
  it('temayı değiştirir ve seçimi hatırlar', async () => {
    localStorage.setItem('yesilim.theme', 'light');
    render(<ThemeToggle />);

    await userEvent.click(screen.getByTestId('theme-toggle'));
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(localStorage.getItem('yesilim.theme')).toBe('dark');
    expect(screen.getByLabelText('Açık temaya geç')).toBeInTheDocument();

    await userEvent.click(screen.getByTestId('theme-toggle'));
    expect(document.documentElement.dataset.theme).toBe('light');
  });
});
