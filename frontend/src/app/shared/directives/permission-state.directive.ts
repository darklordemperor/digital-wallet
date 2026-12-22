import { Directive, computed, inject, input } from '@angular/core';
import {
  AppPermission,
  BrowserPermissionService,
} from '../../core/permissions/browser-permission.service';

/**
 * `<button [appPermissionState]="'notifications'">` exposes the state as `data-permission-state` (for
 * styling and tests) and disables the control while the permission is denied or unsupported. Creating
 * the directive never asks for the permission.
 */
@Directive({
  selector: '[appPermissionState]',
  exportAs: 'permissionState',
  host: {
    '[attr.data-permission-state]': 'state()',
    '[attr.disabled]': 'blocked() ? "" : null',
    '[attr.aria-disabled]': 'blocked() ? "true" : null',
  },
})
export class PermissionStateDirective {
  readonly appPermissionState = input.required<AppPermission>();

  private readonly permissions = inject(BrowserPermissionService);
  readonly state = computed(() => this.permissions.state(this.appPermissionState())());
  readonly blocked = computed(() => this.state() === 'denied' || this.state() === 'unsupported');
}
