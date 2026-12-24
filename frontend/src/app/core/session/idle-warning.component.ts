import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  effect,
  inject,
  viewChild,
} from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { IdleSessionService } from './idle-session.service';

/** Asks whether somebody is still there, in the last minute before the automatic sign-out. */
@Component({
  selector: 'app-idle-warning',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (idle.warning()) {
      <dialog
        #dialog
        role="alertdialog"
        aria-labelledby="idle-title"
        aria-describedby="idle-text"
        (cancel)="idle.stay()"
        class="m-auto w-full max-w-sm rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl backdrop:bg-slate-900/50"
      >
        <h2
          id="idle-title"
          class="text-lg font-bold text-slate-900"
          i18n="@@idle.are-you-still-there"
        >
          Are you still there?
        </h2>
        <p id="idle-text" class="mt-2 text-sm text-slate-600" i18n="@@idle.signed-out-in">
          For your security you will be signed out in {{ idle.secondsLeft() }} seconds.
        </p>
        <div class="mt-5 flex justify-end gap-3">
          <button
            type="button"
            (click)="auth.logout()"
            class="min-h-11 cursor-pointer rounded-xl px-4 text-sm font-medium text-slate-700 hover:bg-slate-100"
            i18n="@@idle.sign-out-now"
          >
            Sign out now
          </button>
          <button
            type="button"
            autofocus
            (click)="idle.stay()"
            class="btn-wallet-primary min-h-11 cursor-pointer rounded-xl px-4 text-sm font-semibold"
            i18n="@@idle.stay-signed-in"
          >
            Stay signed in
          </button>
        </div>
      </dialog>
    }
  `,
})
export class IdleWarningComponent {
  protected readonly idle = inject(IdleSessionService);
  protected readonly auth = inject(AuthService);
  private readonly dialog = viewChild<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    // A modal dialog is above every other one and keeps the focus inside.
    effect(() => this.dialog()?.nativeElement.showModal());
  }
}
