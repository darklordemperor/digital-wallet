import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SkeletonComponent } from './skeleton.component';

@Component({
  imports: [SkeletonComponent],
  template: `<app-skeleton variant="list" [rows]="2">Loading custom…</app-skeleton>`,
})
class ProjectedSkeletonHostComponent {}

describe('SkeletonComponent', () => {
  it('renders status role, aria-busy and default sr-only label', () => {
    const fixture = TestBed.createComponent(SkeletonComponent);
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const status = el.querySelector('[role="status"]');
    expect(status?.getAttribute('aria-busy')).toBe('true');
    expect(status?.getAttribute('data-skeleton')).toBe('list');
    expect(el.querySelector('.sr-only')?.textContent?.trim()).toBe('Loading…');
  });

  it('projects custom accessible loading text when provided', () => {
    const fixture = TestBed.createComponent(ProjectedSkeletonHostComponent);
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.sr-only')?.textContent?.trim()).toBe('Loading custom…');
  });

  it('renders the requested variant and row count', () => {
    const fixture = TestBed.createComponent(SkeletonComponent);
    fixture.componentRef.setInput('variant', 'cards');
    fixture.componentRef.setInput('rows', 4);
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[data-skeleton="cards"]')).not.toBeNull();
    expect(el.querySelectorAll('.rounded-xl').length).toBe(4);
  });

  it('supports table, receipt, form, strip, balance, and inline variants', () => {
    const fixture = TestBed.createComponent(SkeletonComponent);
    for (const variant of ['table', 'receipt', 'form', 'strip', 'balance', 'inline'] as const) {
      fixture.componentRef.setInput('variant', variant);
      fixture.detectChanges();
      const el = fixture.nativeElement as HTMLElement;
      expect(el.querySelector(`[data-skeleton="${variant}"]`)).not.toBeNull();
    }
  });
});
