import {
  Bank,
  PaymentAlias,
  RecipientPreview,
  SavedRecipient,
} from '../../core/models/wallet.models';
import {
  BankEntity,
  PaymentAliasEntity,
  RecipientPreviewEntity,
  SavedRecipientEntity,
} from '../../domain/entities/recipient/recipient.entity';

export function toBankEntity(dto: Bank): BankEntity {
  return {
    code: dto.code,
    shortName: dto.shortName,
    nameTh: dto.nameTh,
    nameEn: dto.nameEn,
    color: dto.color,
    accountLengths: [...dto.accountLengths],
  };
}

export function toRecipientPreviewEntity(dto: RecipientPreview): RecipientPreviewEntity {
  return {
    type: dto.type,
    bankCode: dto.bankCode,
    maskedValue: dto.maskedValue,
    maskedName: dto.maskedName,
    avatarUrl: dto.avatarUrl ?? null,
  };
}

export function toSavedRecipientEntity(dto: SavedRecipient): SavedRecipientEntity {
  return {
    id: dto.id,
    nickname: dto.nickname,
    type: dto.type,
    bankCode: dto.bankCode,
    value: dto.value,
    display: dto.display,
    createdAt: dto.createdAt,
  };
}

export function toPaymentAliasEntity(dto: PaymentAlias): PaymentAliasEntity {
  return {
    id: dto.id,
    type: dto.type,
    bankCode: dto.bankCode,
    value: dto.value,
    display: dto.display,
    createdAt: dto.createdAt,
  };
}
