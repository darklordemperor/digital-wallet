import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard, userOnlyGuard } from './core/guards/auth.guard';
import { AppShellComponent } from './core/layout/app-shell.component';

export const routes: Routes = [
  {
    path: 'auth',
    canActivate: [guestGuard],
    children: [
      {
        path: 'login',
        loadComponent: () =>
          import('./features/auth/login.component').then((m) => m.LoginComponent),
      },
      {
        path: 'register',
        loadComponent: () =>
          import('./features/auth/register.component').then((m) => m.RegisterComponent),
      },
      { path: '', pathMatch: 'full', redirectTo: 'login' },
    ],
  },
  {
    path: '',
    component: AppShellComponent,
    canActivate: [authGuard],
    children: [
      {
        path: 'dashboard',
        canActivate: [userOnlyGuard],
        loadComponent: () =>
          import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'transfer',
        canActivate: [userOnlyGuard],
        loadComponent: () =>
          import('./features/transfer/transfer.component').then((m) => m.TransferComponent),
      },
      {
        path: 'history',
        canActivate: [userOnlyGuard],
        loadComponent: () =>
          import('./features/history/history.component').then((m) => m.HistoryComponent),
      },
      {
        path: 'transfer/receipt/:id',
        canActivate: [userOnlyGuard],
        loadComponent: () =>
          import('./features/receipt/receipt.component').then((m) => m.ReceiptComponent),
      },
      {
        path: 'mailbox',
        canActivate: [userOnlyGuard],
        loadComponent: () =>
          import('./features/mailbox/mailbox.component').then((m) => m.MailboxComponent),
      },
      {
        path: 'account',
        loadComponent: () =>
          import('./features/account/account.component').then((m) => m.AccountComponent),
      },
      {
        path: 'admin',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/admin/admin.component').then((m) => m.AdminComponent),
      },
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
    ],
  },
  { path: '**', redirectTo: 'dashboard' },
];
