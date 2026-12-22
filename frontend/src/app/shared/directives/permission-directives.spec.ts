import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { BrowserCapabilityService } from '../../core/permissions/browser-capability.service';
import {
  AppPermissionState,
  BrowserPermissionService,
} from '../../core/permissions/browser-permission.service';
import { BrowserCapabilityDirective } from './browser-capability.directive';
import { PermissionStateDirective } from './permission-state.directive';

@Component({
  imports: [BrowserCapabilityDirective, PermissionStateDirective],
  template: `
    <button id="share" *appBrowserCapability="'share'; else noShare">Share</button>
    <ng-template #noShare><span id="fallback">Download instead</span></ng-template>
    <button id="notify" [appPermissionState]="'notifications'">Enable</button>
  `,
})
class HostComponent {}

describe('browser capability and permission directives', () => {
  const state = signal<AppPermissionState>('prompt');

  function render(shareSupported: boolean) {
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        { provide: BrowserCapabilityService, useValue: { supports: () => shareSupported } },
        { provide: BrowserPermissionService, useValue: { state: () => state } },
      ],
    });
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  it('renders the feature or its fallback', () => {
    expect(render(true).root.querySelector('#share')).not.toBeNull();
    TestBed.resetTestingModule();
    const { root } = render(false);
    expect(root.querySelector('#share')).toBeNull();
    expect(root.querySelector('#fallback')).not.toBeNull();
  });

  it('reflects the permission state and disables the control when blocked', () => {
    state.set('prompt');
    const { fixture, root } = render(true);
    const button = root.querySelector('#notify') as HTMLButtonElement;
    expect(button.dataset['permissionState']).toBe('prompt');
    expect(button.disabled).toBe(false);

    state.set('denied');
    fixture.detectChanges();
    expect(button.dataset['permissionState']).toBe('denied');
    expect(button.disabled).toBe(true);
  });
});
