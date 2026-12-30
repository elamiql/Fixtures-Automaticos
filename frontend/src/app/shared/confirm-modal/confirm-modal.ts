import { Component, HostListener, input, output } from '@angular/core';

@Component({
  selector: 'app-confirm-modal',
  standalone: true,
  template: `
    @if (open()) {
      <div class="modal-backdrop" (click)="cancelled.emit()">
        <div
          class="modal-card"
          role="dialog"
          aria-modal="true"
          (click)="$event.stopPropagation()"
        >
          <h3>{{ title() }}</h3>
          <p class="muted">{{ message() }}</p>
          <div class="modal-actions">
            <button class="btn btn-ghost" type="button" (click)="cancelled.emit()">
              {{ cancelLabel() }}
            </button>
            <button
              class="btn"
              [class.btn-danger]="variant() === 'danger'"
              [class.btn-primary]="variant() !== 'danger'"
              type="button"
              (click)="confirmed.emit()"
            >
              {{ confirmLabel() }}
            </button>
          </div>
        </div>
      </div>
    }
  `,
})
export class ConfirmModal {
  readonly open = input(false);
  readonly title = input('');
  readonly message = input('');
  readonly confirmLabel = input('Confirmar');
  readonly cancelLabel = input('Cancelar');
  readonly variant = input<'primary' | 'danger'>('primary');

  readonly confirmed = output<void>();
  readonly cancelled = output<void>();

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.open()) {
      this.cancelled.emit();
    }
  }
}
