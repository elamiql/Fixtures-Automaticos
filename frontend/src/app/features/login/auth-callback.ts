import { Component, OnInit, inject } from '@angular/core';
import { Router } from '@angular/router';

@Component({
  selector: 'app-auth-callback',
  standalone: true,
  template: `
    <main class="auth-page">
      <section class="card auth-card">
        <h2>Completando inicio de sesión…</h2>
        <p class="muted">Redirigiendo al panel de sincronización.</p>
      </section>
    </main>
  `,
})
export class AuthCallbackPage implements OnInit {
  private readonly router = inject(Router);

  ngOnInit(): void {
    this.router.navigateByUrl('/dashboard');
  }
}
