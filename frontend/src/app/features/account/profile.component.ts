import { problemOf } from '../../core/errors/http-error';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { AccountFacade } from './data-access/account.facade';
import { ToastService } from '../../core/errors/toast.service';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

@Component({
  selector: 'app-profile',
  imports: [ReactiveFormsModule, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-5">
      <div>
        <h2 class="text-lg font-bold text-slate-900" i18n="@@profile.profile">Profile</h2>
        <p class="text-sm text-slate-600" i18n="@@profile.update-your-name-nickname-and-profile">
          Update your name, nickname, and profile picture.
        </p>
      </div>

      @if (error(); as message) {
        <div
          role="alert"
          class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
        >
          {{ message }}
        </div>
      }
      @if (saved()) {
        <div
          role="status"
          class="rounded-xl bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-800"
          i18n="@@profile.profile-saved"
        >
          Profile saved.
        </div>
      }

      @if (emailUnverified()) {
        <div
          class="rounded-xl bg-amber-50 border border-amber-200 px-4 py-3 text-sm text-amber-900"
          data-testid="email-unverified"
        >
          @if (verificationSent()) {
            <p role="status" i18n="@@profile.verification-sent">
              We sent you a link. Open it to confirm your email address.
            </p>
          } @else {
            <p i18n="@@profile.email-not-confirmed">Your email address is not confirmed yet.</p>
            <button
              type="button"
              (click)="sendVerification()"
              class="mt-1 font-semibold underline cursor-pointer"
              i18n="@@profile.send-verification"
            >
              Send the link again
            </button>
          }
        </div>
      }

      @if (loading()) {
        <app-skeleton variant="form" [rows]="3" />
      } @else {
        <div class="flex flex-wrap items-center gap-4">
          @if (avatarUrl(); as src) {
            <img
              [src]="src"
              alt="Profile picture"
              class="h-18 w-18 rounded-full object-cover border-2 border-slate-200 shadow-xs shrink-0"
            />
          } @else {
            <div
              class="h-18 w-18 rounded-full bg-wallet-hero text-white font-bold text-xl flex items-center justify-center shadow-xs shrink-0"
              aria-hidden="true"
            >
              {{ initials() }}
            </div>
          }

          <div class="space-y-2">
            <div class="flex flex-wrap items-center gap-2">
              <label
                class="inline-flex items-center justify-center px-3.5 py-2 rounded-xl border border-slate-300 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50 transition-colors cursor-pointer"
              >
                <span>
                  @if (avatarUrl()) {
                    <ng-container i18n="@@profile.change-photo">Change photo</ng-container>
                  } @else {
                    <ng-container i18n="@@profile.upload-photo">Upload photo</ng-container>
                  }
                </span>
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  (change)="onFileSelected($event)"
                  class="sr-only"
                />
              </label>
              @if (avatarUrl()) {
                <button
                  type="button"
                  (click)="removePhoto()"
                  class="px-3 py-2 rounded-xl text-xs font-medium text-rose-600 hover:bg-rose-50 transition-colors cursor-pointer"
                  i18n="@@profile.remove"
                >
                  Remove
                </button>
              }
            </div>
            <p
              class="text-xs text-slate-500"
              i18n="@@profile.png-jpeg-or-webp-automatically-resized"
            >
              PNG, JPEG, or WebP. Automatically resized to 256×256.
            </p>
          </div>
        </div>

        <form [formGroup]="form" (ngSubmit)="save()" class="space-y-4" novalidate>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                for="profile-first-name"
                class="block text-sm font-medium text-slate-700 mb-1"
                i18n="@@profile.first-name"
              >
                First name
              </label>
              <input
                id="profile-first-name"
                type="text"
                maxlength="80"
                formControlName="firstName"
                placeholder="e.g. Alice"
                i18n-placeholder="@@profile.e-g-alice"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
            <div>
              <label
                for="profile-last-name"
                class="block text-sm font-medium text-slate-700 mb-1"
                i18n="@@profile.last-name"
              >
                Last name
              </label>
              <input
                id="profile-last-name"
                type="text"
                maxlength="80"
                formControlName="lastName"
                placeholder="e.g. Somchai"
                i18n-placeholder="@@profile.e-g-somchai"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
          </div>

          <div>
            <label
              for="profile-nickname"
              class="block text-sm font-medium text-slate-700 mb-1"
              i18n="@@profile.nickname-optional"
            >
              Nickname (optional)
            </label>
            <input
              id="profile-nickname"
              type="text"
              maxlength="60"
              formControlName="nickname"
              placeholder="e.g. Ali"
              i18n-placeholder="@@profile.e-g-ali"
              class="w-full sm:max-w-xs rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>

          <button
            type="submit"
            [disabled]="saving() || loading()"
            class="btn-wallet-primary rounded-xl px-5 py-2.5 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-50"
          >
            @if (saving()) {
              <ng-container i18n="@@profile.saving">Saving…</ng-container>
            } @else {
              <ng-container i18n="@@profile.save-profile">Save profile</ng-container>
            }
          </button>
        </form>
      }
    </section>
  `,
})
export class ProfileComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly data = inject(AccountFacade);
  private readonly toasts = inject(ToastService);
  private readonly auth = inject(AuthService);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly emailUnverified = signal(false);
  protected readonly verificationSent = signal(false);
  protected readonly avatarUrl = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    firstName: ['', [Validators.required, Validators.maxLength(80)]],
    lastName: ['', [Validators.maxLength(80)]],
    nickname: ['', [Validators.maxLength(60)]],
  });

  protected readonly initials = computed(() => {
    const first = this.form.controls.firstName.value.trim();
    const last = this.form.controls.lastName.value.trim();
    const fallback = this.auth.user()?.fullName ?? 'U';
    const a = (first || fallback).charAt(0);
    const b = last ? last.charAt(0) : '';
    return (a + b).toUpperCase() || 'U';
  });

  ngOnInit(): void {
    this.data.getProfile().subscribe({
      next: (profile) => {
        this.form.patchValue({
          firstName: profile.firstName ?? '',
          lastName: profile.lastName ?? '',
          nickname: profile.nickname ?? '',
        });
        this.avatarUrl.set(profile.avatarUrl);
        this.emailUnverified.set(!profile.emailVerified);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not load your profile.');
      },
    });
  }

  protected sendVerification(): void {
    this.data.sendEmailVerification().subscribe({
      next: () => this.verificationSent.set(true),
      error: (err: unknown) => this.toasts.reportUnlessGlobal(err, 'Could not send the link.'),
    });
  }

  protected async onFileSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    if (!['image/png', 'image/jpeg', 'image/webp'].includes(file.type)) {
      this.error.set('Please select a PNG, JPEG, or WebP image.');
      return;
    }
    this.error.set(null);
    this.saved.set(false);
    try {
      const resized = await resizeAvatar(file);
      this.avatarUrl.set(resized);
    } catch {
      this.error.set('Could not process that image. Please try another file.');
    }
  }

  protected removePhoto(): void {
    this.avatarUrl.set(null);
    this.saved.set(false);
  }

  protected save(): void {
    const firstName = this.form.controls.firstName.value.trim();
    if (!firstName) {
      this.error.set('First name is required.');
      return;
    }
    const lastName = this.form.controls.lastName.value.trim() || null;
    const nickname = this.form.controls.nickname.value.trim() || null;
    this.saving.set(true);
    this.error.set(null);
    this.saved.set(false);
    this.data
      .updateProfile({ firstName, lastName, nickname, avatarUrl: this.avatarUrl() })
      .subscribe({
        next: (updated) => {
          this.saving.set(false);
          this.saved.set(true);
          this.avatarUrl.set(updated.avatarUrl);
          this.auth.updateUserFullName(updated.fullName);
        },
        error: (err: unknown) => {
          this.saving.set(false);
          const detail = problemOf(err)?.detail ?? null;
          this.error.set(detail ?? 'Could not save profile. Please try again.');
        },
      });
  }
}

function resizeAvatar(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('read failed'));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error('decode failed'));
      img.onload = () => {
        const size = 256;
        const canvas = document.createElement('canvas');
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          reject(new Error('canvas unavailable'));
          return;
        }
        const side = Math.min(img.width, img.height);
        const sx = (img.width - side) / 2;
        const sy = (img.height - side) / 2;
        ctx.drawImage(img, sx, sy, side, side, 0, 0, size, size);
        resolve(canvas.toDataURL('image/jpeg', 0.85));
      };
      img.src = String(reader.result);
    };
    reader.readAsDataURL(file);
  });
}
