import { CardTopupIntentView, SavedCard } from '../../core/models/wallet.models';
import {
  CardTopupIntentEntity,
  SavedCardEntity,
} from '../../domain/entities/card/card-topup.entity';

export function toSavedCardEntity(dto: SavedCard): SavedCardEntity {
  return {
    id: dto.id,
    userId: dto.userId,
    cardToken: dto.cardToken,
    brand: dto.brand,
    last4: dto.last4,
    expMonth: dto.expMonth,
    expYear: dto.expYear,
    holderName: dto.holderName,
    nickname: dto.nickname,
    createdAt: dto.createdAt,
  };
}

export function toCardTopupIntentEntity(dto: CardTopupIntentView): CardTopupIntentEntity {
  return {
    intentId: dto.intentId,
    status: dto.status,
    amount: dto.amount,
    cardBrand: dto.cardBrand,
    cardLast4: dto.cardLast4,
    expMonth: dto.expMonth,
    expYear: dto.expYear,
    holderName: dto.holderName,
    otpReference: dto.otpReference,
    maskedEmail: dto.maskedEmail,
    expiresAt: dto.expiresAt,
    providerEventId: dto.providerEventId,
    failureReason: dto.failureReason,
    topupId: dto.topupId,
    balanceAfter: dto.balanceAfter,
  };
}
