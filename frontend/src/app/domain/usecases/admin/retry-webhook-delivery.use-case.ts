import { Observable } from 'rxjs';
import { WebhookDeliveryEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Replays a webhook delivery (idempotent on the backend). */
export class RetryWebhookDeliveryUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: {
    deliveryId: string;
  }): Observable<Either<FailureEntity, WebhookDeliveryEntity>> {
    return this.repository.retryWebhook(request.deliveryId);
  }
}
