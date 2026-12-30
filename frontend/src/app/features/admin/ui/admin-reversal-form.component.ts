import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';

/** Asks for the reason of a reversal. Shown next to the transfer it was opened from. */
@Component({
  selector: 'app-admin-reversal-form',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form
      class="flex flex-wrap items-end gap-2"
      (ngSubmit)="confirmed.emit()"
      aria-label="Reverse transfer"
      i18n-aria-label="@@admin.reverse-transfer"
    >
      <div class="flex-1 min-w-48">
        <label
          for="reversal-reason"
          class="block text-xs font-medium text-slate-700"
          i18n="@@admin.reason-required"
          >Reason (required)</label
        >
        <input
          id="reversal-reason"
          name="reversalReason"
          maxlength="255"
          required
          [ngModel]="reason()"
          (ngModelChange)="reason.set($event)"
          class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
        />
      </div>
      <button
        type="submit"
        [disabled]="!reason().trim() || saving()"
        class="rounded-xl bg-rose-600 text-white py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
      >
        @if (saving()) {
          <ng-container i18n="@@admin.reversing">Reversing…</ng-container>
        } @else {
          <ng-container i18n="@@admin.confirm-reversal">Confirm reversal</ng-container>
        }
      </button>
      <button
        type="button"
        (click)="cancelled.emit()"
        class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
        i18n="@@admin.cancel"
      >
        Cancel
      </button>
      @if (error(); as message) {
        <p class="w-full text-sm text-rose-600" role="alert">{{ message }}</p>
      }
    </form>
  `,
})
export class AdminReversalFormComponent {
  readonly saving = input(false);
  readonly error = input<string | null>(null);

  readonly reason = model('');

  readonly confirmed = output<void>();
  readonly cancelled = output<void>();
}
