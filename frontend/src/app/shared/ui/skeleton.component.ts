import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type SkeletonVariant =
  'list' | 'cards' | 'table' | 'receipt' | 'form' | 'strip' | 'balance' | 'inline';

/**
 * Reusable accessible skeleton placeholder for async loading states across screens.
 * Project localized loading copy inside the tag to preserve existing i18n keys for screen readers.
 */
@Component({
  selector: 'app-skeleton',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      role="status"
      aria-busy="true"
      data-testid="skeleton"
      [attr.data-skeleton]="variant()"
      [class]="containerClass()"
    >
      <span class="sr-only"
        ><ng-content>{{ label() }}</ng-content></span
      >

      @switch (variant()) {
        @case ('balance') {
          <div aria-hidden="true" class="h-10 w-48 rounded-lg bg-white/20 animate-pulse mt-1"></div>
        }

        @case ('strip') {
          <div
            aria-hidden="true"
            class="bg-wallet-hero rounded-2xl px-6 py-4 flex items-center justify-between shadow-sm"
          >
            <div class="h-3.5 w-28 rounded bg-white/25 animate-pulse"></div>
            <div class="h-6 w-32 rounded-lg bg-white/25 animate-pulse"></div>
          </div>
        }

        @case ('inline') {
          <div aria-hidden="true" class="flex items-center gap-3 animate-pulse">
            <div class="h-6 w-16 rounded-full bg-slate-200"></div>
            <div class="h-9 w-36 rounded-xl bg-slate-100"></div>
          </div>
        }

        @case ('cards') {
          <div aria-hidden="true" class="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 animate-pulse">
            @for (i of rowIndices(); track i) {
              <div
                class="flex items-center gap-3 rounded-xl border border-slate-100 bg-slate-50/70 p-3"
              >
                <div class="h-6 w-6 rounded-full bg-slate-200 shrink-0"></div>
                <div class="flex-1 min-w-0 space-y-1.5">
                  <div class="h-3.5 w-24 rounded bg-slate-200"></div>
                  <div class="h-3 w-20 rounded bg-slate-100"></div>
                </div>
                <div class="h-4 w-14 rounded bg-slate-200 shrink-0"></div>
              </div>
            }
          </div>
        }

        @case ('table') {
          <div aria-hidden="true" class="p-4 sm:p-5 space-y-3 animate-pulse">
            <div
              class="hidden sm:grid gap-3 pb-2 border-b border-slate-100"
              [style.grid-template-columns]="gridTemplate()"
            >
              @for (c of colIndices(); track c) {
                <div class="h-3 w-20 rounded bg-slate-200"></div>
              }
            </div>
            @for (r of rowIndices(); track r) {
              <div
                class="grid gap-3 py-2.5 border-b border-slate-100 last:border-b-0 items-center"
                [style.grid-template-columns]="gridTemplate()"
              >
                @for (c of colIndices(); track c) {
                  <div
                    class="h-4 rounded bg-slate-100"
                    [class.w-3/4]="c % 2 === 0"
                    [class.w-1/2]="c % 2 === 1"
                  ></div>
                }
              </div>
            }
          </div>
        }

        @case ('receipt') {
          <div
            aria-hidden="true"
            class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-5 animate-pulse"
          >
            <div class="flex flex-col items-center gap-3 py-2">
              <div class="h-12 w-12 rounded-full bg-slate-200"></div>
              <div class="h-5 w-40 rounded bg-slate-200"></div>
              <div class="h-8 w-44 rounded-lg bg-slate-200"></div>
              <div class="h-3.5 w-32 rounded bg-slate-100"></div>
            </div>
            <div class="border-t border-slate-100 pt-4 space-y-3">
              @for (i of rowIndices(); track i) {
                <div class="flex items-center justify-between gap-4">
                  <div class="h-3.5 w-24 rounded bg-slate-100"></div>
                  <div class="h-4 w-36 rounded bg-slate-200"></div>
                </div>
              }
            </div>
            <div class="flex gap-2 pt-2">
              <div class="h-10 flex-1 rounded-xl bg-slate-100"></div>
              <div class="h-10 flex-1 rounded-xl bg-slate-100"></div>
            </div>
          </div>
        }

        @case ('form') {
          <div aria-hidden="true" class="space-y-5 animate-pulse">
            <div class="flex items-center gap-4">
              <div class="h-18 w-18 rounded-full bg-slate-200 shrink-0"></div>
              <div class="space-y-2">
                <div class="h-8 w-28 rounded-xl bg-slate-200"></div>
                <div class="h-3 w-44 rounded bg-slate-100"></div>
              </div>
            </div>
            <div class="grid sm:grid-cols-2 gap-4">
              @for (i of rowIndices(); track i) {
                <div class="space-y-1.5">
                  <div class="h-3.5 w-24 rounded bg-slate-200"></div>
                  <div class="h-10 w-full rounded-xl bg-slate-100"></div>
                </div>
              }
            </div>
            <div class="h-10 w-32 rounded-xl bg-slate-200"></div>
          </div>
        }

        @default {
          <div aria-hidden="true" class="space-y-3 animate-pulse">
            @for (i of rowIndices(); track i) {
              <div
                class="flex items-center justify-between gap-3 rounded-xl border border-slate-100 bg-slate-50/70 p-3.5"
              >
                <div class="flex items-center gap-3 min-w-0 flex-1">
                  <div class="h-9 w-9 rounded-full bg-slate-200 shrink-0"></div>
                  <div class="space-y-1.5 flex-1 min-w-0">
                    <div class="h-4 w-2/5 max-w-48 rounded bg-slate-200"></div>
                    <div class="h-3 w-3/5 max-w-64 rounded bg-slate-100"></div>
                  </div>
                </div>
                <div class="h-4 w-20 rounded bg-slate-200 shrink-0"></div>
              </div>
            }
          </div>
        }
      }
    </div>
  `,
})
export class SkeletonComponent {
  readonly variant = input<SkeletonVariant>('list');
  readonly rows = input<number>(3);
  readonly columns = input<number>(4);
  readonly label = input<string>($localize`:@@skeleton.loading:Loading…`);
  readonly padded = input<boolean>(false);

  protected readonly rowIndices = computed(() =>
    Array.from({ length: Math.max(1, this.rows()) }, (_, i) => i),
  );

  protected readonly colIndices = computed(() =>
    Array.from({ length: Math.max(1, this.columns()) }, (_, i) => i),
  );

  protected readonly gridTemplate = computed(
    () => `repeat(${Math.max(1, this.columns())}, minmax(0, 1fr))`,
  );

  protected readonly containerClass = computed(() => (this.padded() ? 'p-4 sm:p-5' : ''));
}
