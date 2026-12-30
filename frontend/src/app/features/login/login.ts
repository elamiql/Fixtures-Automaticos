import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ThemeService } from '../../core/theme/theme.service';

@Component({
  selector: 'app-login',
  standalone: true,
  template: `
    <main class="auth-page">
      <button
        class="btn btn-icon theme-float"
        type="button"
        (click)="themeService.toggle()"
        [attr.aria-label]="themeService.theme() === 'dark' ? 'Cambiar a modo claro' : 'Cambiar a modo oscuro'"
        [title]="themeService.theme() === 'dark' ? 'Cambiar a modo claro' : 'Cambiar a modo oscuro'"
      >
        @if (themeService.theme() === 'dark') {
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="4" />
            <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41" />
          </svg>
        } @else {
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z" />
          </svg>
        }
      </button>

      <section class="auth-shell">
        <div class="brand-mark">CS</div>
        <h1>Calendar Sync</h1>
        <p class="auth-subtitle">
          Conecta tus competiciones deportivas con tu Google Calendar en un clic. Cada calendario
          se mantiene aislado y actualizado en tu propia cuenta.
        </p>

        @if (errorMessage()) {
          <div class="inline-alert inline-alert-error">{{ errorMessage() }}</div>
        }

        <button class="btn btn-primary btn-lg btn-google" type="button" (click)="login()">
          <svg class="google-icon" viewBox="0 0 24 24" aria-hidden="true">
            <path fill="currentColor" d="M21.35 11.1h-9.18v2.98h5.27c-.23 1.48-1.71 4.35-5.27 4.35-3.17 0-5.76-2.63-5.76-5.88s2.59-5.88 5.76-5.88c1.81 0 3.02.77 3.71 1.43l2.53-2.44C16.79 4.15 14.69 3.2 12.17 3.2 7.11 3.2 3 7.31 3 12.55s4.11 9.35 9.17 9.35c5.29 0 8.8-3.72 8.8-8.95 0-.6-.06-1.22-.16-1.85z" />
          </svg>
          Continuar con Google
        </button>

        <p class="auth-footnote">Solo crea calendarios propios de la aplicación. Nunca lee tus eventos privados.</p>
      </section>
    </main>
  `,
})
export class LoginPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  protected readonly themeService = inject(ThemeService);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    const error = this.route.snapshot.queryParamMap.get('error');
    if (error) {
      this.errorMessage.set(error);
    }
  }

  login(): void {
    this.auth.loginWithGoogle();
  }
}
