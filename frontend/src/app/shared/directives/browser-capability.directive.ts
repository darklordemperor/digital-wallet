import { Directive, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';
import {
  BrowserCapability,
  BrowserCapabilityService,
} from '../../core/permissions/browser-capability.service';

/**
 * `<button *appBrowserCapability="'share'; else noShare">` renders only when the API exists, otherwise
 * the optional else template. Feature detection only, never a permission prompt.
 */
@Directive({ selector: '[appBrowserCapability]' })
export class BrowserCapabilityDirective {
  readonly appBrowserCapability = input.required<BrowserCapability>();
  readonly appBrowserCapabilityElse = input<TemplateRef<unknown> | null>(null);

  private readonly capabilities = inject(BrowserCapabilityService);
  private readonly template = inject(TemplateRef<unknown>);
  private readonly container = inject(ViewContainerRef);

  constructor() {
    effect(() => {
      const supported = this.capabilities.supports(this.appBrowserCapability());
      const fallback = this.appBrowserCapabilityElse();
      this.container.clear();
      if (supported) {
        this.container.createEmbeddedView(this.template);
      } else if (fallback) {
        this.container.createEmbeddedView(fallback);
      }
    });
  }
}
