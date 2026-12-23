import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { FixtureSummary, SyncReport, SyncService } from '../../core/api/sync.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="container">
      <header class="topbar">
        <div>
          <h1>Calendar Sync</h1>
          <p class="muted">Prueba de sincronización con fixturedownload.com → Google Calendar</p>
        </div>

        @if (user(); as u) {
          <div class="user-box">
            @if (u.avatarUrl) {
              <img [src]="u.avatarUrl" [alt]="u.name" class="avatar" />
            }
            <div>
              <strong>{{ u.name }}</strong>
              <div class="muted small">{{ u.email }}</div>
            </div>
            <button class="btn btn-ghost" type="button" (click)="logout()">Salir</button>
          </div>
        }
      </header>

      @if (errorMessage()) {
        <div class="alert alert-error">{{ errorMessage() }}</div>
      }

      <section class="card">
        <div class="card-header">
          <div>
            <h2>Fixtures disponibles</h2>
            <p class="muted small">
              Si dejas el Calendar ID vacío, se usa el calendario configurado por defecto para cada
              torneo (o <code>primary</code>).
            </p>
          </div>
          <button
            class="btn btn-primary"
            type="button"
            [disabled]="syncingKey() !== null"
            (click)="syncAll()"
          >
            {{ syncingKey() === 'all' ? 'Sincronizando todos…' : 'Sincronizar todos' }}
          </button>
        </div>

        <label class="field">
          <span>Calendar ID personalizado (opcional)</span>
          <input
            type="text"
            [(ngModel)]="calendarIdOverride"
            placeholder="Dejar vacío para usar el calendario configurado en .env, o escribir 'primary'"
          />
        </label>

        <div class="fixture-list">
          @for (fixture of fixtures(); track fixture.key) {
            <div class="fixture-row">
              <div>
                <strong>{{ fixture.name }} {{ fixture.seasonLabel }}</strong>
                <div class="muted small">
                  Clave: <code>{{ fixture.key }}</code> · Calendario por defecto:
                  <code>{{ fixture.defaultCalendarId }}</code>
                </div>
              </div>
              <button
                class="btn btn-secondary"
                type="button"
                [disabled]="syncingKey() !== null"
                (click)="syncOne(fixture.key)"
              >
                {{
                  syncingKey() === fixture.key
                    ? 'Sincronizando…'
                    : 'Actualizar partidos'
                }}
              </button>
            </div>
          }
        </div>
      </section>

      @if (reports().length > 0) {
        <section class="card">
          <h2>Resultado de sincronización</h2>
          @for (report of reports(); track report.fixtureKey) {
            <div class="report-card">
              <div class="report-header">
                <strong>{{ report.fixtureName }}</strong>
                <span class="muted small">Calendario: <code>{{ report.calendarId }}</code></span>
              </div>
              <div class="stats">
                <span class="stat">Total: <strong>{{ report.totalMatches }}</strong></span>
                <span class="stat stat-created">Creados: <strong>{{ report.created }}</strong></span>
                <span class="stat stat-updated">Actualizados: <strong>{{ report.updated }}</strong></span>
                <span class="stat stat-failed">Errores: <strong>{{ report.failed }}</strong></span>
              </div>
              @if (report.errors.length > 0) {
                <ul class="error-list">
                  @for (err of report.errors; track err) {
                    <li>{{ err }}</li>
                  }
                </ul>
              }
            </div>
          }
        </section>
      }
    </div>
  `,
})
export class DashboardPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly syncService = inject(SyncService);
  private readonly router = inject(Router);

  readonly user = this.auth.currentUser;
  readonly fixtures = signal<FixtureSummary[]>([]);
  readonly reports = signal<SyncReport[]>([]);
  readonly syncingKey = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);

  calendarIdOverride = '';

  ngOnInit(): void {
    if (!this.user()) {
      this.auth.loadMe().subscribe({
        error: () => {
          this.router.navigateByUrl('/login');
        },
      });
    }

    this.syncService.getFixtures().subscribe({
      next: (list) => this.fixtures.set(list),
      error: (err) => this.errorMessage.set(err?.error?.error ?? 'No se pudieron cargar los fixtures.'),
    });
  }

  syncOne(fixtureKey: string): void {
    this.errorMessage.set(null);
    this.syncingKey.set(fixtureKey);
    this.syncService.syncFixture(fixtureKey, this.calendarIdOverride).subscribe({
      next: (report) => {
        this.reports.set([report]);
        this.syncingKey.set(null);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.error ?? 'Error al sincronizar el fixture.');
        this.syncingKey.set(null);
      },
    });
  }

  syncAll(): void {
    this.errorMessage.set(null);
    this.syncingKey.set('all');
    this.syncService.syncAll(this.calendarIdOverride).subscribe({
      next: (list) => {
        this.reports.set(list);
        this.syncingKey.set(null);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.error ?? 'Error al sincronizar todos los fixtures.');
        this.syncingKey.set(null);
      },
    });
  }

  logout(): void {
    this.auth.logout().subscribe({
      next: () => this.router.navigateByUrl('/login'),
      error: () => this.router.navigateByUrl('/login'),
    });
  }
}
