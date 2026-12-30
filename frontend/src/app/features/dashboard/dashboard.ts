import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { FixtureSummary, SyncReport, SyncService } from '../../core/api/sync.service';
import { ConfirmModal } from '../../shared/confirm-modal/confirm-modal';

interface PendingAction {
  type: 'sync' | 'sync-all' | 'delete';
  fixture?: FixtureSummary;
  title: string;
  message: string;
  confirmLabel: string;
  variant: 'primary' | 'danger';
}

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [ConfirmModal],
  template: `
    <div class="container">
      <header class="topbar">
        <div>
          <h1>Calendar Sync</h1>
          <p class="muted">Sincronización automática de calendarios en tu cuenta de Google</p>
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

      @if (infoMessage()) {
        <div class="alert alert-success">{{ infoMessage() }}</div>
      }

      <section class="card">
        <div class="card-header">
          <div>
            <h2>Catálogos disponibles</h2>
            <p class="muted small">
              Cada catálogo se crea como un calendario secundario propio en tu Google Calendar, sin
              modificar tu calendario personal.
            </p>
          </div>
          <button
            class="btn btn-primary"
            type="button"
            [disabled]="busyKey() !== null"
            (click)="askSyncAll()"
          >
            {{ busyKey() === 'all' ? 'Sincronizando todos…' : 'Sincronizar todos' }}
          </button>
        </div>

        <div class="fixture-list">
          @for (fixture of fixtures(); track fixture.key) {
            <div class="fixture-row">
              <div>
                <div class="fixture-title">
                  <strong>{{ fixture.name }} {{ fixture.seasonLabel }}</strong>
                  @if (fixture.synced) {
                    <span class="badge badge-success">Sincronizado</span>
                  }
                </div>
                <div class="muted small">
                  Clave: <code>{{ fixture.key }}</code> · Proveedor: <code>{{ fixture.provider }}</code>
                </div>
              </div>
              <div class="actions">
                <button
                  class="btn btn-secondary"
                  type="button"
                  [disabled]="busyKey() !== null"
                  (click)="askSyncOne(fixture)"
                >
                  @if (busyKey() === 'sync:' + fixture.key) {
                    Sincronizando…
                  } @else if (fixture.synced) {
                    Actualizar partidos
                  } @else {
                    Sincronizar
                  }
                </button>
                @if (fixture.synced) {
                  <button
                    class="btn btn-danger"
                    type="button"
                    [disabled]="busyKey() !== null"
                    (click)="askDeleteOne(fixture)"
                  >
                    {{ busyKey() === 'delete:' + fixture.key ? 'Borrando…' : 'Borrar calendario' }}
                  </button>
                }
              </div>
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

    <app-confirm-modal
      [open]="pendingAction() !== null"
      [title]="pendingAction()?.title ?? ''"
      [message]="pendingAction()?.message ?? ''"
      [confirmLabel]="pendingAction()?.confirmLabel ?? 'Confirmar'"
      [variant]="pendingAction()?.variant ?? 'primary'"
      (confirmed)="confirmPendingAction()"
      (cancelled)="cancelPendingAction()"
    />
  `,
})
export class DashboardPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly syncService = inject(SyncService);
  private readonly router = inject(Router);

  readonly user = this.auth.currentUser;
  readonly fixtures = signal<FixtureSummary[]>([]);
  readonly reports = signal<SyncReport[]>([]);
  readonly busyKey = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly infoMessage = signal<string | null>(null);
  readonly pendingAction = signal<PendingAction | null>(null);

  ngOnInit(): void {
    if (!this.user()) {
      this.auth.loadMe().subscribe({
        error: () => {
          this.router.navigateByUrl('/login');
        },
      });
    }
    this.loadFixtures();
  }

  private loadFixtures(): void {
    this.syncService.getFixtures().subscribe({
      next: (list) => this.fixtures.set(list),
      error: (err) => this.errorMessage.set(err?.error?.error ?? 'No se pudieron cargar los catálogos.'),
    });
  }

  askSyncOne(fixture: FixtureSummary): void {
    if (fixture.synced) {
      this.executeSyncOne(fixture.key);
      return;
    }
    this.pendingAction.set({
      type: 'sync',
      fixture,
      title: `Agregar ${fixture.name} ${fixture.seasonLabel}`,
      message: `Se creará un calendario secundario nuevo en tu Google Calendar con todos los partidos de ${fixture.name} ${fixture.seasonLabel}.`,
      confirmLabel: 'Agregar y sincronizar',
      variant: 'primary',
    });
  }

  askSyncAll(): void {
    this.pendingAction.set({
      type: 'sync-all',
      title: 'Sincronizar todos los catálogos',
      message: 'Se crearán o actualizarán en tu Google Calendar todos los catálogos disponibles.',
      confirmLabel: 'Sincronizar todos',
      variant: 'primary',
    });
  }

  askDeleteOne(fixture: FixtureSummary): void {
    this.pendingAction.set({
      type: 'delete',
      fixture,
      title: `Borrar ${fixture.name} ${fixture.seasonLabel}`,
      message: `Se eliminará el calendario secundario "${fixture.name} ${fixture.seasonLabel}" de tu Google Calendar y se quitará tu suscripción.`,
      confirmLabel: 'Sí, borrar calendario',
      variant: 'danger',
    });
  }

  confirmPendingAction(): void {
    const action = this.pendingAction();
    this.pendingAction.set(null);
    if (!action) {
      return;
    }
    if (action.type === 'sync' && action.fixture) {
      this.executeSyncOne(action.fixture.key);
    } else if (action.type === 'sync-all') {
      this.executeSyncAll();
    } else if (action.type === 'delete' && action.fixture) {
      this.executeDeleteOne(action.fixture);
    }
  }

  cancelPendingAction(): void {
    this.pendingAction.set(null);
  }

  private executeSyncOne(fixtureKey: string): void {
    this.errorMessage.set(null);
    this.infoMessage.set(null);
    this.busyKey.set('sync:' + fixtureKey);
    this.syncService.syncFixture(fixtureKey).subscribe({
      next: (report) => {
        this.reports.set([report]);
        this.busyKey.set(null);
        this.loadFixtures();
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.error ?? 'Error al sincronizar el catálogo.');
        this.busyKey.set(null);
      },
    });
  }

  private executeSyncAll(): void {
    this.errorMessage.set(null);
    this.infoMessage.set(null);
    this.busyKey.set('all');
    this.syncService.syncAll().subscribe({
      next: (list) => {
        this.reports.set(list);
        this.busyKey.set(null);
        this.loadFixtures();
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.error ?? 'Error al sincronizar todos los catálogos.');
        this.busyKey.set(null);
      },
    });
  }

  private executeDeleteOne(fixture: FixtureSummary): void {
    this.errorMessage.set(null);
    this.infoMessage.set(null);
    this.busyKey.set('delete:' + fixture.key);
    this.syncService.deleteCalendar(fixture.key).subscribe({
      next: (res) => {
        this.busyKey.set(null);
        this.reports.set([]);
        this.infoMessage.set(
          res.deleted
            ? `Se eliminó el calendario "${res.fixtureName}" de tu cuenta de Google.`
            : `El calendario "${res.fixtureName}" no estaba sincronizado.`,
        );
        this.loadFixtures();
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.error ?? 'No se pudo eliminar el calendario.');
        this.busyKey.set(null);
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
