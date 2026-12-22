import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AppLanguage, LocaleService } from './locale.service';

/** Each language is shown in its own language, so it needs no translation. */
@Component({
  selector: 'app-language-switcher',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="flex rounded-lg bg-slate-100 p-0.5 text-xs font-medium"
      role="group"
      i18n-aria-label="@@lang.label"
      aria-label="Language"
    >
      @for (option of options; track option.code) {
        <button
          type="button"
          [attr.lang]="option.code"
          [attr.aria-pressed]="locale.current === option.code"
          (click)="choose(option.code)"
          [class.bg-white]="locale.current === option.code"
          [class.shadow-sm]="locale.current === option.code"
          class="rounded-md px-1.5 sm:px-2 py-1 text-slate-700 cursor-pointer"
        >
          {{ option.label }}
        </button>
      }
    </div>
  `,
})
export class LanguageSwitcherComponent {
  protected readonly locale = inject(LocaleService);
  protected readonly options: { code: AppLanguage; label: string }[] = [
    { code: 'en', label: 'EN' },
    { code: 'th', label: 'ไทย' },
  ];

  protected choose(code: AppLanguage): void {
    this.locale.switchTo(code);
  }
}
