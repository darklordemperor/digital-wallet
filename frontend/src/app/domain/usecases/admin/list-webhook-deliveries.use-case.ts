import { Observable } from 'rxjs';
import { WebhookDeliveryEntity } from '../../entities/admin/admin.entity';
import { PageEntity } from '../../shared/page.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Payment gateway webhook deliveries. */
export class ListWebhookDeliveriesUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(
    request: { page?: number; size?: number } = {},
  ): Observable<Either<FailureEntity, PageEntity<WebhookDeliveryEntity>>> {
    return this.repository.listWebhooks(request.page, request.size);
  }
}
