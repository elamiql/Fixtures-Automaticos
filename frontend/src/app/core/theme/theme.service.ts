import { Injectable, signal } from '@angular/core';

export type ThemeMode = 'light' | 'dark';

const STORAGE_KEY = 'calendar_sync_theme';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly theme = signal<ThemeMode>('dark');

  constructor() {
    const saved = localStorage.getItem(STORAGE_KEY) as ThemeMode | null;
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');

    if (saved === 'light' || saved === 'dark') {
      this.applyTheme(saved, false);
    } else {
      this.applyTheme(mediaQuery.matches ? 'dark' : 'light', false);
    }

    mediaQuery.addEventListener('change', (event) => {
      if (!localStorage.getItem(STORAGE_KEY)) {
        this.applyTheme(event.matches ? 'dark' : 'light', false);
      }
    });
  }

  toggle(): void {
    const next: ThemeMode = this.theme() === 'dark' ? 'light' : 'dark';
    this.applyTheme(next, true);
  }

  private applyTheme(mode: ThemeMode, persist: boolean): void {
    this.theme.set(mode);
    document.documentElement.setAttribute('data-theme', mode);
    if (persist) {
      localStorage.setItem(STORAGE_KEY, mode);
    }
  }
}
