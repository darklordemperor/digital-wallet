import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { TransactionFilter } from '../../../domain/entities/wallet/transaction.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { DownloadMonthlyStatementUseCase } from '../../../domain/usecases/history/download-monthly-statement.use-case';
import { ExportTransactionsCsvUseCase } from '../../../domain/usecases/history/export-transactions-csv.use-case';

/**
 * Adapter for the history page's file downloads (AIS `*Adapter`): calls the use cases and unwraps the
 * Either; a failure arrives as the Observable error (a FailureEntity).
 */
@Injectable({ providedIn: 'root' })
export class HistoryFilesFacade {
  private readonly exportCsv = inject(ExportTransactionsCsvUseCase);
  private readonly downloadStatement = inject(DownloadMonthlyStatementUseCase);

  exportTransactionsCsv(filter: TransactionFilter = {}): Observable<Blob> {
    return this.exportCsv.execute({ filter }).pipe(foldOrThrow());
  }

  downloadStatementPdf(month?: string): Observable<Blob> {
    return this.downloadStatement.execute({ month }).pipe(foldOrThrow());
  }
}
