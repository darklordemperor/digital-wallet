import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  BankEntity,
  PaymentAliasEntity,
  RecipientInput,
} from '../../../domain/entities/recipient/recipient.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { LinkPaymentAliasUseCase } from '../../../domain/usecases/recipient/link-payment-alias.use-case';
import { ListBanksUseCase } from '../../../domain/usecases/recipient/list-banks.use-case';
import { ListPaymentAliasesUseCase } from '../../../domain/usecases/recipient/list-payment-aliases.use-case';
import { UnlinkPaymentAliasUseCase } from '../../../domain/usecases/recipient/unlink-payment-alias.use-case';

/** Adapter of "Receive money": the caller's own bank account / PromptPay aliases. */
@Injectable({ providedIn: 'root' })
export class LinkedAccountsFacade {
  private readonly listBanks = inject(ListBanksUseCase);
  private readonly listPaymentAliases = inject(ListPaymentAliasesUseCase);
  private readonly linkPaymentAlias = inject(LinkPaymentAliasUseCase);
  private readonly unlinkPaymentAlias = inject(UnlinkPaymentAliasUseCase);

  banks(): Observable<readonly BankEntity[]> {
    return this.listBanks.execute().pipe(foldOrThrow());
  }

  listAliases(): Observable<readonly PaymentAliasEntity[]> {
    return this.listPaymentAliases.execute().pipe(foldOrThrow());
  }

  linkAlias(recipient: RecipientInput): Observable<PaymentAliasEntity> {
    return this.linkPaymentAlias.execute({ recipient }).pipe(foldOrThrow());
  }

  unlinkAlias(id: string): Observable<void> {
    return this.unlinkPaymentAlias.execute({ id }).pipe(foldOrThrow());
  }
}
