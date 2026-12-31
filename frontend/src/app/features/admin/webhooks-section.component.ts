import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ToastService } from '../../core/errors/toast.service';
import { WebhookDeliveryEntity } from '../../domain/entities/admin/admin.entity';
import { AdminFacade } from './data-access/admin.facade';
import { PagedList } from './data-access/paged-list';
import { AdminWebhooksComponent } from './ui/admin-webhooks.component';

/** Admin: webhook deliveries of the payment gateway, and their replay. */
@Component({
  selector: 'app-webhooks-section',
  imports: [AdminWebhooksComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-admin-webhooks
      [webhooks]="list.items()"
      [loading]="list.loading()"
      [total]="list.total()"
      [page]="list.page()"
      [pages]="list.pages()"
      [retryingId]="retryingId()"
      (pageRequested)="list.load($event)"
      (retry)="retry($event)"
    />
  `,
})
export class WebhooksSectionComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);

  protected readonly list = new PagedList<WebhookDeliveryEntity>(
    (page, size) => this.data.listWebhooks(page, size),
    (err) => this.toasts.reportUnlessGlobal(err, 'Could not load webhook deliveries.'),
  );
  protected readonly retryingId = signal<string | null>(null);

  ngOnInit(): void {
    this.list.load(0);
  }

  protected retry(deliveryId: string): void {
    this.retryingId.set(deliveryId);
    this.data.retryWebhook(deliveryId).subscribe({
      next: (updated) => {
        this.list.updateItems((w) => (w.id === updated.id ? updated : w));
        this.retryingId.set(null);
      },
      error: (err: unknown) => {
        this.retryingId.set(null);
        this.toasts.reportUnlessGlobal(err, 'Could not replay the webhook.');
      },
    });
  }
}
