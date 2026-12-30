import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { FixtureSummary, SyncReport, SyncService } from '../../core/api/sync.service';
import { ThemeService } from '../../core/theme/theme.service';
import { ConfirmModal } from '../../shared/confirm-modal/confirm-modal';
import { SyncProgressRing } from '../../shared/sync-progress-ring/sync-progress-ring';

interface PendingAction {
  type: 'sync' | 'sync-all' | 'delete';
  fixture?: FixtureSummary;
  title: string;
  message: string;
  confirmLabel: string;
  variant: 'primary' | 'danger';
}

interface CardProgressState {
  processed: number;
  total: number;
  completed: boolean;
}

interface ToastItem {
  id: number;
  message: string;
  variant: 'success' | 'error';
}

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [ConfirmModal, SyncProgressRing],
  template: `
    <div class="app-shell">
      <header class="navbar">
        <div class="navbar-inner">
          <div class="brand">
            <div class="brand-mark brand-mark-sm">CS</div>
            <div>
              <span class="brand-name">Calendar Sync</span>
              <span class="brand-tag">Google Calendar</span>
            </div>
          </div>

          <div class="navbar-right">
            <button
              class="btn btn-icon"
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

            @if (user(); as u) {
              <div class="user-pill">
                @if (u.avatarUrl) {
                  <img [src]="u.avatarUrl" [alt]="u.name" class="avatar" />
                }
                <div class="user-meta">
                  <span class="user-name">{{ u.name }}</span>
                  <span class="user-email">{{ u.email }}</span>
                </div>
                <button class="btn btn-ghost btn-xs" type="button" (click)="logout()">Salir</button>
              </div>
            }
          </div>
        </div>
      </header>

      <main class="main-content">
        <section class="hero-bar">
          <div>
            <h1>Catálogo deportivo</h1>
            <p class="hero-subtitle">
              Elige los calendarios que quieres mantener sincronizados automáticamente en tu Google
              Calendar.
            </p>
          </div>
          <div class="hero-actions">
            <div class="filter-tabs" role="tablist">
              <button
                class="filter-tab"
                [class.is-active]="filterMode() === 'all'"
                type="button"
                (click)="filterMode.set('all')"
              >
                Todos <span class="tab-count">{{ fixtures().length }}</span>
              </button>
              <button
                class="filter-tab"
                [class.is-active]="filterMode() === 'synced'"
                type="button"
                (click)="filterMode.set('synced')"
              >
                Conectados <span class="tab-count">{{ syncedCount() }}</span>
              </button>
            </div>

            <button
              class="btn btn-primary"
              type="button"
              [disabled]="isAnyBusy()"
              (click)="askSyncAll()"
            >
              <svg class="btn-svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M21 12a9 9 0 1 1-2.64-6.36" />
                <polyline points="21 3 21 9 15 9" />
              </svg>
              {{ syncingAll() ? 'Sincronizando…' : 'Sincronizar todos' }}
            </button>
          </div>
        </section>

        @if (filteredFixtures().length === 0) {
          <div class="empty-state">
            <p>Todavía no tienes calendarios conectados en esta vista.</p>
            @if (filterMode() === 'synced') {
              <button class="btn btn-secondary" type="button" (click)="filterMode.set('all')">
                Ver catálogo completo
              </button>
            }
          </div>
        } @else {
          <section class="catalog-grid">
            @for (fixture of filteredFixtures(); track fixture.key) {
              @let progress = progressByKey()[fixture.key];
              @let report = lastReportByKey()[fixture.key];
              @let isDeleting = deletingKey() === fixture.key;

              <article
                class="catalog-card"
                [class.is-synced]="fixture.synced"
                [style.--accent]="fixture.colorHex"
              >
                <div class="card-top">
                  <div class="card-identity">
                    <div class="emblem" [style.background]="fixture.colorHex">
                      {{ initialsFor(fixture) }}
                    </div>
                    <div class="card-headings">
                      <span class="card-kicker">{{ kickerFor(fixture) }}</span>
                      <h2 class="card-title">{{ primaryTitleFor(fixture) }}</h2>
                      @if (subtitleFor(fixture); as sub) {
                        <span class="card-subtitle">{{ sub }}</span>
                      }
                    </div>
                  </div>

                  @if (progress) {
                    <app-sync-progress-ring
                      [processed]="progress.processed"
                      [total]="progress.total"
                      [completed]="progress.completed"
                    />
                  } @else {
                    <span class="status-pill" [class.status-connected]="fixture.synced">
                      <span class="status-dot"></span>
                      {{ fixture.synced ? 'Conectado' : 'Disponible' }}
                    </span>
                  }
                </div>

                @if (report) {
                  <div class="card-summary">
                    <span><strong>{{ report.totalMatches }}</strong> eventos</span>
                    @if (report.created > 0) {
                      <span class="summary-sep">·</span>
                      <span class="summary-pos">{{ report.created }} creados</span>
                    }
                    @if (report.updated > 0) {
                      <span class="summary-sep">·</span>
                      <span class="summary-info">{{ report.updated }} actualizados</span>
                    }
                    @if (report.skipped > 0) {
                      <span class="summary-sep">·</span>
                      <span>{{ report.skipped }} sin cambios</span>
                    }
                    @if (report.failed > 0) {
                      <span class="summary-sep">·</span>
                      <button
                        class="link-error"
                        type="button"
                        (click)="toggleErrors(fixture.key)"
                      >
                        {{ report.failed }} errores
                      </button>
                    }
                  </div>

                  @if (report.errors.length > 0 && expandedErrorsKey() === fixture.key) {
                    <ul class="card-error-list">
                      @for (err of report.errors; track err) {
                        <li>{{ err }}</li>
                      }
                    </ul>
                  }
                }

                <div class="card-footer">
                  <button
                    class="btn"
                    [class.btn-primary]="!fixture.synced"
                    [class.btn-secondary]="fixture.synced"
                    type="button"
                    [disabled]="isAnyBusy()"
                    (click)="askSyncOne(fixture)"
                  >
                    <svg
                      class="btn-svg"
                      [class.spin]="progress && !progress.completed"
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="currentColor"
                      stroke-width="2"
                    >
                      <path d="M21 12a9 9 0 1 1-2.64-6.36" />
                      <polyline points="21 3 21 9 15 9" />
                    </svg>
                    @if (progress && !progress.completed) {
                      Sincronizando…
                    } @else if (fixture.synced) {
                      Actualizar partidos
                    } @else {
                      Agregar a Google Calendar
                    }
                  </button>

                  @if (fixture.synced) {
                    <button
                      class="btn btn-danger-soft"
                      type="button"
                      [disabled]="isAnyBusy()"
                      (click)="askDeleteOne(fixture)"
                      aria-label="Borrar calendario"
                    >
                      {{ isDeleting ? 'Borrando…' : 'Borrar' }}
                    </button>
                  }
                </div>
              </article>
            }
          </section>
        }
      </main>
    </div>

    <div class="toast-stack" aria-live="polite">
      @for (toast of toasts(); track toast.id) {
        <div class="toast" [class.toast-error]="toast.variant === 'error'">
          <span>{{ toast.message }}</span>
          <button class="toast-close" type="button" (click)="dismissToast(toast.id)">×</button>
        </div>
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
  protected readonly themeService = inject(ThemeService);

  readonly user = this.auth.currentUser;
  readonly fixtures = signal<FixtureSummary[]>([]);
  readonly filterMode = signal<'all' | 'synced'>('all');
  readonly progressByKey = signal<Record<string, CardProgressState>>({});
  readonly lastReportByKey = signal<Record<string, SyncReport>>({});
  readonly expandedErrorsKey = signal<string | null>(null);
  readonly deletingKey = signal<string | null>(null);
  readonly syncingAll = signal(false);
  readonly pendingAction = signal<PendingAction | null>(null);
  readonly toasts = signal<ToastItem[]>([]);

  private toastSeq = 0;

  readonly syncedCount = computed(() => this.fixtures().filter((f) => f.synced).length);

  readonly filteredFixtures = computed(() => {
    const all = this.fixtures();
    return this.filterMode() === 'synced' ? all.filter((f) => f.synced) : all;
  });

  readonly isAnyBusy = computed(() => {
    if (this.syncingAll() || this.deletingKey() !== null) {
      return true;
    }
    return Object.values(this.progressByKey()).some((p) => !p.completed);
  });

  ngOnInit(): void {
    if (!this.user()) {
      this.auth.loadMe().subscribe({
        error: () => this.router.navigateByUrl('/login'),
      });
    }
    this.loadFixtures();
  }

  kickerFor(f: FixtureSummary): string {
    if (f.team) {
      return `${f.name} · ${f.seasonLabel}`.toUpperCase();
    }
    return `${f.category} · ${f.seasonLabel}`.toUpperCase();
  }

  primaryTitleFor(f: FixtureSummary): string {
    if (f.team) {
      return f.team;
    }
    const idx = f.displayName.indexOf('(');
    return idx > 0 ? f.displayName.slice(0, idx).trim() : f.displayName;
  }

  subtitleFor(f: FixtureSummary): string | null {
    if (f.team) {
      return `Temporada ${f.seasonLabel}`;
    }
    const match = f.displayName.match(/\(([^)]+)\)/);
    return match ? match[1] : null;
  }

  initialsFor(f: FixtureSummary): string {
    const source = f.team ?? f.name;
    const words = source.trim().split(/\s+/).filter(Boolean);
    if (words.length >= 2) {
      return (words[0][0] + words[1][0]).toUpperCase();
    }
    return source.slice(0, 2).toUpperCase();
  }

  toggleErrors(key: string): void {
    this.expandedErrorsKey.update((current) => (current === key ? null : key));
  }

  askSyncOne(fixture: FixtureSummary): void {
    if (fixture.synced) {
      this.runStreamSync(fixture);
      return;
    }
    this.pendingAction.set({
      type: 'sync',
      fixture,
      title: `Agregar ${this.primaryTitleFor(fixture)}`,
      message: `Se creará un calendario secundario propio en tu Google Calendar para ${fixture.displayName}.`,
      confirmLabel: 'Agregar y sincronizar',
      variant: 'primary',
    });
  }

  askSyncAll(): void {
    this.pendingAction.set({
      type: 'sync-all',
      title: 'Sincronizar todos los catálogos',
      message: 'Se crearán o actualizarán uno por uno todos los calendarios del catálogo en tu cuenta de Google.',
      confirmLabel: 'Sincronizar todos',
      variant: 'primary',
    });
  }

  askDeleteOne(fixture: FixtureSummary): void {
    this.pendingAction.set({
      type: 'delete',
      fixture,
      title: `Borrar ${this.primaryTitleFor(fixture)}`,
      message: `Se eliminará el calendario "${fixture.displayName}" de tu Google Calendar y se cancelará tu suscripción.`,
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
      this.runStreamSync(action.fixture);
    } else if (action.type === 'sync-all') {
      this.runSyncAllSequential();
    } else if (action.type === 'delete' && action.fixture) {
      this.executeDeleteOne(action.fixture);
    }
  }

  cancelPendingAction(): void {
    this.pendingAction.set(null);
  }

  dismissToast(id: number): void {
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  logout(): void {
    this.auth.logout().subscribe({
      next: () => this.router.navigateByUrl('/login'),
      error: () => this.router.navigateByUrl('/login'),
    });
  }

  private loadFixtures(): void {
    this.syncService.getFixtures().subscribe({
      next: (list) => this.fixtures.set(list),
      error: (err) => this.pushToast(err?.error?.error ?? 'No se pudieron cargar los catálogos.', 'error'),
    });
  }

  private runStreamSync(fixture: FixtureSummary, onDone?: () => void): void {
    this.setCardProgress(fixture.key, { processed: 0, total: 0, completed: false });

    this.syncService.syncFixtureStream(fixture.key).subscribe({
      next: (event) => {
        if (event.type === 'progress') {
          this.setCardProgress(fixture.key, {
            processed: event.data.processed,
            total: event.data.total,
            completed: false,
          });
        } else if (event.type === 'complete') {
          const report = event.data;
          this.setCardProgress(fixture.key, {
            processed: report.totalMatches,
            total: report.totalMatches,
            completed: true,
          });
          this.lastReportByKey.update((map) => ({ ...map, [fixture.key]: report }));
          this.pushToast(
            `${this.primaryTitleFor(fixture)} listo: ${report.totalMatches} eventos (${report.created} creados, ${report.updated} actualizados).`,
            'success',
          );
          this.loadFixtures();
          setTimeout(() => this.clearCardProgress(fixture.key), 2600);
          onDone?.();
        }
      },
      error: (err: Error) => {
        this.clearCardProgress(fixture.key);
        this.pushToast(err.message || 'Error al sincronizar el catálogo.', 'error');
        onDone?.();
      },
    });
  }

  private runSyncAllSequential(): void {
    const queue = [...this.fixtures()];
    if (queue.length === 0) {
      return;
    }
    this.syncingAll.set(true);
    const next = (idx: number) => {
      if (idx >= queue.length) {
        this.syncingAll.set(false);
        return;
      }
      this.runStreamSync(queue[idx], () => next(idx + 1));
    };
    next(0);
  }

  private executeDeleteOne(fixture: FixtureSummary): void {
    this.deletingKey.set(fixture.key);
    this.syncService.deleteCalendar(fixture.key).subscribe({
      next: (res) => {
        this.deletingKey.set(null);
        this.clearCardProgress(fixture.key);
        this.lastReportByKey.update((map) => {
          const copy = { ...map };
          delete copy[fixture.key];
          return copy;
        });
        this.pushToast(
          res.deleted
            ? `Calendario "${this.primaryTitleFor(fixture)}" eliminado de tu Google Calendar.`
            : `El calendario "${this.primaryTitleFor(fixture)}" no estaba conectado.`,
          'success',
        );
        this.loadFixtures();
      },
      error: (err) => {
        this.deletingKey.set(null);
        this.pushToast(err?.error?.error ?? 'No se pudo eliminar el calendario.', 'error');
      },
    });
  }

  private setCardProgress(key: string, state: CardProgressState): void {
    this.progressByKey.update((map) => ({ ...map, [key]: state }));
  }

  private clearCardProgress(key: string): void {
    this.progressByKey.update((map) => {
      const copy = { ...map };
      delete copy[key];
      return copy;
    });
  }

  private pushToast(message: string, variant: 'success' | 'error'): void {
    const id = ++this.toastSeq;
    this.toasts.update((list) => [...list, { id, message, variant }]);
    setTimeout(() => this.dismissToast(id), 5000);
  }
}
