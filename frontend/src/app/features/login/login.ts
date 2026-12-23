import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  template: `
    <main class="auth-page">
      <section class="card auth-card">
        <span class="badge">Calendar Sync · MVP</span>
        <h1>Sincroniza tus fixtures con Google Calendar</h1>
        <p class="muted">
          Inicia sesión con tu cuenta de Google para probar la actualización automática de partidos
          en tu calendario.
        </p>
        @if (errorMessage()) {
          <div class="alert alert-error">{{ errorMessage() }}</div>
        }
        <button class="btn btn-primary btn-lg" type="button" (click)="login()">
          Continuar con Google
        </button>
      </section>
    </main>
  `,
})
export class LoginPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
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
