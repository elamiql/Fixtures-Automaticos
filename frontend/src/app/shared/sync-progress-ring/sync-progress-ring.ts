import { Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-sync-progress-ring',
  standalone: true,
  template: `
    <div
      class="progress-ring-wrap"
      [class.is-done]="completed()"
      [attr.aria-label]="completed() ? 'Sincronización completada' : percent() + '% completado'"
    >
      <svg class="progress-ring-svg" viewBox="0 0 64 64">
        <circle class="progress-ring-fill" cx="32" cy="32" r="26" />
        <circle class="progress-ring-track" cx="32" cy="32" r="26" />
        <circle
          class="progress-ring-arc"
          [class.is-indeterminate]="!completed() && total() === 0"
          cx="32"
          cy="32"
          r="26"
          [attr.stroke-dasharray]="circumference"
          [attr.stroke-dashoffset]="dashOffset()"
        />
      </svg>

      <div class="progress-ring-center">
        @if (completed()) {
          <svg class="progress-tick" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <path
              d="M5 13l4 4L19 7"
              stroke="#09090b"
              stroke-width="3"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
          </svg>
        } @else {
          <span class="progress-label">
            @if (total() > 0) {
              {{ percent() }}%
            } @else {
              …
            }
          </span>
        }
      </div>
    </div>
  `,
})
export class SyncProgressRing {
  readonly processed = input(0);
  readonly total = input(0);
  readonly completed = input(false);

  protected readonly circumference = 2 * Math.PI * 26;

  protected readonly percent = computed(() => {
    if (this.completed()) {
      return 100;
    }
    const tot = this.total();
    if (tot <= 0) {
      return 0;
    }
    return Math.min(100, Math.max(0, Math.round((this.processed() / tot) * 100)));
  });

  protected readonly dashOffset = computed(() => {
    if (this.completed()) {
      return 0;
    }
    const tot = this.total();
    if (tot <= 0) {
      return this.circumference * 0.72;
    }
    const ratio = Math.min(1, Math.max(0, this.processed() / tot));
    return this.circumference * (1 - ratio);
  });
}
