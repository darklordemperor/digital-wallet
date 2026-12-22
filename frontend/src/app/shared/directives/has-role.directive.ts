import { Directive, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { UserRole } from '../../domain/entities/admin/admin.entity';

/**
 * Structural directive: `<a *appHasRole="'ADMIN'">` or `*appHasRole="['USER', 'ADMIN']"` renders its
 * template only while the signed-in user has one of the roles, and follows login / logout / account switch
 * through the AuthService signal. The view is created once and kept (no re-render while the role stays).
 *
 * UI only: routes keep their guards and the backend authorizes every call (hidden != protected).
 */
@Directive({ selector: '[appHasRole]' })
export class HasRoleDirective {
  readonly appHasRole = input.required<UserRole | readonly UserRole[]>();

  private readonly auth = inject(AuthService);
  private readonly template = inject(TemplateRef<unknown>);
  private readonly container = inject(ViewContainerRef);
  private rendered = false;

  constructor() {
    effect(() => {
      const wanted = this.appHasRole();
      const allowed: readonly UserRole[] = Array.isArray(wanted) ? wanted : [wanted as UserRole];
      const role = this.auth.role();
      const show = role !== null && allowed.includes(role);
      if (show && !this.rendered) {
        this.container.createEmbeddedView(this.template);
        this.rendered = true;
      } else if (!show && this.rendered) {
        this.container.clear();
        this.rendered = false;
      }
    });
  }
}
