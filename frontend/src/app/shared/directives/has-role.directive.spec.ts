import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../../core/auth/auth.service';
import { UserRole } from '../../core/models/wallet.models';
import { HasRoleDirective } from './has-role.directive';

@Component({
  imports: [HasRoleDirective],
  template: `
    <span id="admin" *appHasRole="'ADMIN'">admin</span>
    <span id="user" *appHasRole="'USER'">user</span>
    <span id="any" *appHasRole="['USER', 'ADMIN']">any</span>
  `,
})
class HostComponent {}

describe('HasRoleDirective', () => {
  const role = signal<UserRole | null>(null);

  function render() {
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [{ provide: AuthService, useValue: { role } }],
    });
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const visible = () => Array.from(root.querySelectorAll('span')).map((s) => s.id);
    return { fixture, root, visible };
  }

  it('shows nothing to a guest', () => {
    role.set(null);
    expect(render().visible()).toEqual([]);
  });

  it('follows login, logout and an account switch without duplicating views', () => {
    role.set('USER');
    const { fixture, root, visible } = render();
    expect(visible()).toEqual(['user', 'any']);
    const userSpan = root.querySelector('#user');

    role.set('USER');
    fixture.detectChanges();
    expect(root.querySelector('#user')).toBe(userSpan);

    role.set(null);
    fixture.detectChanges();
    expect(visible()).toEqual([]);

    role.set('ADMIN');
    fixture.detectChanges();
    expect(visible()).toEqual(['admin', 'any']);
  });
});
