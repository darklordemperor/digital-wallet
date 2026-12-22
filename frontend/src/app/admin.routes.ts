import { Routes } from '@angular/router';
import { provideAdminDomain } from './injection.admin';

/** Lazy admin area: its domain providers come with the route (loaded only for administrators). */
export default [
  {
    path: '',
    providers: provideAdminDomain(),
    loadComponent: () => import('./features/admin/admin.component').then((m) => m.AdminComponent),
  },
] satisfies Routes;
