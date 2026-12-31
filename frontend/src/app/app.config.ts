import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  ErrorHandler,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideEffects } from '@ngrx/effects';
import { provideState, provideStore } from '@ngrx/store';
import { provideStoreDevtools } from '@ngrx/store-devtools';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { errorInterceptor } from './core/errors/error.interceptor';
import { GlobalErrorHandler } from './core/errors/global-error-handler';
import { resilienceInterceptor } from './core/errors/resilience.interceptor';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { routes } from './app.routes';
import { provideDomain } from './injection';
import { LocaleService } from './core/i18n/locale.service';
import { sessionEffects } from './core/session';
import { IdleSessionService } from './core/session/idle-session.service';
import { FrontendTelemetryService } from './core/observability/frontend-telemetry.service';
import { walletEffects, walletFeature } from './core/state/wallet';
import { maskWalletAction, maskWalletState } from './core/state/wallet/devtools-sanitizers';
import { historyEffects, historyFeature } from './features/history/data-access';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // Reopen the language build the user picked last time (English at /, Thai at /th/).
    provideAppInitializer(() => inject(LocaleService).restorePreference()),
    provideAppInitializer(() => inject(IdleSessionService).start()),
    provideAppInitializer(() => inject(FrontendTelemetryService).start()),
    provideRouter(routes, withComponentInputBinding()),
    // Order matters (outermost first): resilienceInterceptor retries each attempt with the current token,
    // authInterceptor refreshes a 401, and errorInterceptor only reports what is left.
    provideHttpClient(withInterceptors([errorInterceptor, authInterceptor, resilienceInterceptor])),
    { provide: ErrorHandler, useClass: GlobalErrorHandler },
    // Domain repositories and use cases (see injection.ts, the AIS-style composition root).
    provideDomain(),
    // NgRx: wallet balance state shared by Dashboard and Transfer (UI state stays in signals, forms in
    // Reactive Forms, the session in AuthService).
    provideStore(),
    provideState(walletFeature),
    provideState(historyFeature),
    provideEffects(sessionEffects, walletEffects, historyEffects),
    // DevTools only in development, with personal data masked. The production build replaces ngDevMode with
    // false, so it also leaves the DevTools code out of the bundle; isDevMode() would keep it.
    ngDevMode
      ? provideStoreDevtools({
          maxAge: 25,
          connectInZone: true,
          stateSanitizer: maskWalletState,
          actionSanitizer: maskWalletAction,
        })
      : [],
  ],
};
