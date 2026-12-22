import {
  FavoriteTransfer,
  TransferOtpRequest,
  TransferReceipt,
  TransferResponse,
} from '../../core/models/wallet.models';
import {
  FavoriteTransferEntity,
  TransferOtpEntity,
  TransferReceiptEntity,
  TransferResultEntity,
} from '../../domain/entities/transfer/transfer.entity';

export function toTransferOtpEntity(dto: TransferOtpRequest): TransferOtpEntity {
  return {
    method: dto.method,
    challengeId: dto.challengeId,
    maskedEmail: dto.maskedEmail,
    reference: dto.reference,
    expiresIn: dto.expiresIn,
  };
}

export function toTransferResultEntity(dto: TransferResponse): TransferResultEntity {
  return {
    transferId: dto.transferId,
    fromWalletId: dto.fromWalletId,
    toWalletId: dto.toWalletId,
    recipientEmail: dto.recipientEmail,
    recipientName: dto.recipientName,
    recipientDisplay: dto.recipientDisplay,
    amount: dto.amount,
    balanceAfter: dto.balanceAfter,
    note: dto.note,
    status: dto.status,
    createdAt: dto.createdAt,
  };
}

export function toTransferReceiptEntity(dto: TransferReceipt): TransferReceiptEntity {
  return {
    transferId: dto.transferId,
    reference: dto.reference,
    status: dto.status,
    viewerRole: dto.viewerRole,
    amount: dto.amount,
    fee: dto.fee,
    note: dto.note,
    createdAt: dto.createdAt,
    senderName: dto.senderName,
    recipientName: dto.recipientName,
    recipientDisplay: dto.recipientDisplay,
    recipientType: dto.recipientType,
    recipientBankCode: dto.recipientBankCode,
    balanceAfter: dto.balanceAfter,
  };
}

export function toFavoriteTransferEntity(dto: FavoriteTransfer): FavoriteTransferEntity {
  return {
    id: dto.id,
    nickname: dto.nickname,
    recipientType: dto.recipientType,
    bankCode: dto.bankCode,
    recipientValue: dto.recipientValue,
    recipientDisplay: dto.recipientDisplay,
    recipientName: dto.recipientName,
    amount: dto.amount,
    note: dto.note,
    createdAt: dto.createdAt,
  };
}
