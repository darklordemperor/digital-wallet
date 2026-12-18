import { DatePipe, DecimalPipe, JsonPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  AdminTransaction,
  AdminWallet,
  AuditLogEntry,
  ProblemDetail,
  ReconciliationReport,
  RiskAlert,
  WalletStatus,
  WebhookDelivery,
} from '../../core/models/wallet.models';
import { AdminApiService } from '../../core/services/admin-api.service';

interface PendingStatusChange {
  wallet: AdminWallet;
  target: WalletStatus;
}

@Component({
  selector: 'app-admin',
  imports: [FormsModule, DecimalPipe, DatePipe, JsonPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Admin Console</h1>
        <p class="text-sm text-slate-600">
          Monitor customer wallets, inspect all transaction flows, and review the audit trail.
        </p>
      </div>

      <!-- Ledger reconciliation -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm p-4 sm:p-5 flex flex-wrap items-center gap-4 justify-between"
        aria-labelledby="recon-title"
      >
        <div>
          <h2 id="recon-title" class="text-base font-semibold text-slate-900">
            Ledger reconciliation
          </h2>
          @if (reconciliation(); as r) {
            @if (r.mismatchCount === 0) {
              <p class="text-sm text-emerald-700" data-testid="recon-result">
                All {{ r.walletsChecked }} wallets match their ledger ({{
                  r.checkedAt | date: 'medium'
                }}).
              </p>
            } @else {
              <p class="text-sm text-rose-700" data-testid="recon-result">
                {{ r.mismatchCount }} of {{ r.walletsChecked }} wallets are out of balance.
              </p>
              <ul class="mt-1 text-xs text-rose-700 font-mono">
                @for (m of r.mismatches.slice(0, 5); track m.walletId) {
                  <li>
                    {{ m.walletId }}: wallet {{ m.walletBalance | number: '1.2-2' }} vs ledger
                    {{ m.ledgerBalance | number: '1.2-2' }}
                  </li>
                }
              </ul>
            }
          } @else {
            <p class="text-sm text-slate-600">
              Compares every wallet balance with its ledger. Also runs every 15 minutes.
            </p>
          }
        </div>
        <button
          type="button"
          (click)="runReconciliation()"
          [disabled]="reconciling()"
          class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer disabled:opacity-40"
        >
          {{ reconciling() ? 'Checking…' : 'Run check' }}
        </button>
      </section>

      <!-- Wallets -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
        aria-labelledby="wallets-heading"
      >
        <div class="p-4 sm:p-5 border-b border-slate-200 space-y-3">
          <h2 id="wallets-heading" class="text-lg font-semibold text-slate-900">Wallets</h2>
          <form class="flex flex-col sm:flex-row gap-2" (ngSubmit)="loadWallets(0)">
            <label for="wallet-email" class="sr-only">Search by email</label>
            <input
              id="wallet-email"
              name="email"
              type="search"
              placeholder="Search by email"
              [ngModel]="emailQuery()"
              (ngModelChange)="emailQuery.set($event)"
              class="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
            />
            <label for="wallet-status" class="sr-only">Filter by status</label>
            <select
              id="wallet-status"
              name="status"
              [ngModel]="statusFilter()"
              (ngModelChange)="statusFilter.set($event); loadWallets(0)"
              class="rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
            >
              <option value="">All statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="FROZEN">Frozen</option>
            </select>
            <button
              type="submit"
              class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer"
            >
              Search
            </button>
          </form>
        </div>

        @if (pending(); as change) {
          <form
            class="p-4 sm:p-5 bg-amber-50 border-b border-amber-200 space-y-3"
            (ngSubmit)="confirmStatusChange()"
            aria-label="Confirm wallet status change"
          >
            <p class="text-sm text-slate-900">
              {{ change.target === 'FROZEN' ? 'Freeze' : 'Unfreeze' }} wallet of
              <span class="font-semibold">{{ change.wallet.email }}</span>?
              @if (change.target === 'FROZEN') {
                Top-ups and transfers in or out will be rejected.
              }
            </p>
            <label for="status-reason" class="block text-xs font-medium text-slate-700"
              >Reason (required, kept in the audit log)</label
            >
            <input
              id="status-reason"
              name="reason"
              maxlength="255"
              required
              [ngModel]="reason()"
              (ngModelChange)="reason.set($event)"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
            />
            @if (actionError()) {
              <p class="text-sm text-rose-600" role="alert">{{ actionError() }}</p>
            }
            <div class="flex gap-2">
              <button
                type="submit"
                [disabled]="!reason().trim() || saving()"
                class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
              >
                {{ saving() ? 'Saving…' : 'Confirm' }}
              </button>
              <button
                type="button"
                (click)="cancelStatusChange()"
                class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
              >
                Cancel
              </button>
            </div>
          </form>
        }

        @if (pendingLimit(); as target) {
          <form
            class="p-4 sm:p-5 bg-sky-50 border-b border-sky-200 space-y-3"
            (ngSubmit)="confirmLimitChange()"
            aria-label="Change daily transfer limit"
          >
            <p class="text-sm text-slate-900">
              Daily transfer limit for <span class="font-semibold">{{ target.email }}</span>
              (leave empty to use the default)
            </p>
            <div class="grid gap-3 sm:grid-cols-2">
              <div>
                <label for="limit-amount" class="block text-xs font-medium text-slate-700"
                  >Limit (THB)</label
                >
                <input
                  id="limit-amount"
                  name="limitAmount"
                  type="number"
                  min="0.01"
                  step="0.01"
                  [ngModel]="limitAmount()"
                  (ngModelChange)="limitAmount.set($event)"
                  class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
                />
              </div>
              <div>
                <label for="limit-reason" class="block text-xs font-medium text-slate-700"
                  >Reason (required)</label
                >
                <input
                  id="limit-reason"
                  name="limitReason"
                  maxlength="255"
                  required
                  [ngModel]="limitReason()"
                  (ngModelChange)="limitReason.set($event)"
                  class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
                />
              </div>
            </div>
            @if (actionError()) {
              <p class="text-sm text-rose-600" role="alert">{{ actionError() }}</p>
            }
            <div class="flex gap-2">
              <button
                type="submit"
                [disabled]="!limitReason().trim() || saving()"
                class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
              >
                {{ saving() ? 'Saving…' : 'Save limit' }}
              </button>
              <button
                type="button"
                (click)="pendingLimit.set(null)"
                class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
              >
                Cancel
              </button>
            </div>
          </form>
        }

        @if (walletsLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading wallets…</p>
        } @else if (wallets().length === 0) {
          <p class="p-6 text-sm text-slate-500">No wallets match your search.</p>
        } @else {
          <div class="overflow-x-auto">
            <table class="w-full text-sm">
              <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th scope="col" class="px-4 py-3">Owner</th>
                  <th scope="col" class="px-4 py-3 text-right">Balance</th>
                  <th scope="col" class="px-4 py-3">Status</th>
                  <th scope="col" class="px-4 py-3 text-right">Daily limit</th>
                  <th scope="col" class="px-4 py-3"><span class="sr-only">Action</span></th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (w of wallets(); track w.walletId) {
                  <tr>
                    <td class="px-4 py-3">
                      <p class="font-medium text-slate-900">{{ w.fullName }}</p>
                      <p class="text-xs text-slate-500">
                        {{ w.email }}
                        @if (w.role === 'ADMIN') {
                          <span class="ml-1 text-blue-700 font-semibold">ADMIN</span>
                        }
                      </p>
                    </td>
                    <td class="px-4 py-3 text-right font-money">
                      {{ w.balance | number: '1.2-2' }} {{ w.currency }}
                    </td>
                    <td class="px-4 py-3">
                      <span
                        [class]="
                          w.status === 'FROZEN'
                            ? 'bg-rose-50 text-rose-700 border-rose-200'
                            : 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        "
                        class="inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold"
                        >{{ w.status }}</span
                      >
                    </td>
                    <td class="px-4 py-3 text-right font-money">
                      @if (w.dailyTransferLimit !== null) {
                        {{ w.dailyTransferLimit | number: '1.2-2' }}
                      } @else {
                        <span class="text-xs text-slate-500">Default</span>
                      }
                    </td>
                    <td class="px-4 py-3 text-right whitespace-nowrap">
                      <button
                        type="button"
                        (click)="startLimitChange(w)"
                        class="mr-2 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                      >
                        Limit
                      </button>
                      <button
                        type="button"
                        (click)="startStatusChange(w)"
                        class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                      >
                        {{ w.status === 'FROZEN' ? 'Unfreeze' : 'Freeze' }}
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ walletsTotal() }} wallets</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadWallets(walletsPage() - 1)"
              [disabled]="walletsPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadWallets(walletsPage() + 1)"
              [disabled]="walletsPage() + 1 >= walletsPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>

      <!-- All Customer Transactions Monitor -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div
          class="p-4 sm:p-5 border-b border-slate-200 flex flex-col sm:flex-row gap-3 sm:items-end"
        >
          <div class="flex-1">
            <label for="admin-tx-email" class="block text-xs font-medium text-slate-700 mb-1">
              Monitor user transactions (email)
            </label>
            <input
              id="admin-tx-email"
              type="search"
              placeholder="alice@wallet.demo"
              [ngModel]="txEmailQuery()"
              (ngModelChange)="txEmailQuery.set($event)"
              (keyup.enter)="loadTransactions(0)"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label for="admin-tx-type" class="block text-xs font-medium text-slate-700 mb-1">
              Type
            </label>
            <select
              id="admin-tx-type"
              [ngModel]="txTypeFilter()"
              (ngModelChange)="txTypeFilter.set($event); loadTransactions(0)"
              class="rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="">All types</option>
              <option value="TOPUP">Top Up</option>
              <option value="TRANSFER_OUT">Transfer Out</option>
              <option value="TRANSFER_IN">Transfer In</option>
              <option value="REVERSAL_IN">Reversal In</option>
              <option value="REVERSAL_OUT">Reversal Out</option>
            </select>
          </div>
          <button
            type="button"
            (click)="loadTransactions(0)"
            class="btn-wallet-primary rounded-xl px-4 py-2 text-sm font-semibold cursor-pointer"
          >
            Search
          </button>
        </div>

        @if (txLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading transactions…</p>
        } @else if (transactions().length === 0) {
          <p class="p-6 text-sm text-slate-500">No transactions match your filter.</p>
        } @else {
          <div class="overflow-x-auto">
            <table class="w-full text-sm">
              <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th scope="col" class="px-4 py-3">Time</th>
                  <th scope="col" class="px-4 py-3">User / Counterparty</th>
                  <th scope="col" class="px-4 py-3">Type</th>
                  <th scope="col" class="px-4 py-3 text-right">Amount</th>
                  <th scope="col" class="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (tx of transactions(); track tx.entryId) {
                  <tr>
                    <td class="px-4 py-3 text-xs text-slate-500 whitespace-nowrap">
                      {{ tx.createdAt | date: 'short' }}
                    </td>
                    <td class="px-4 py-3">
                      <p class="font-medium text-slate-900">{{ tx.userEmail }}</p>
                      @if (tx.counterpartyEmail) {
                        <p class="text-xs text-slate-500">
                          {{ tx.direction === 'DEBIT' ? '→' : '←' }} {{ tx.counterpartyEmail }}
                        </p>
                      }
                      @if (tx.note) {
                        <p class="text-xs text-slate-400 truncate max-w-xs">{{ tx.note }}</p>
                      }
                    </td>
                    <td class="px-4 py-3 whitespace-nowrap">
                      <span
                        class="inline-block rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 text-xs font-medium text-slate-700"
                      >
                        {{ tx.entryType }}
                      </span>
                      @if (tx.transferStatus === 'REVERSED') {
                        <span class="ml-1 text-xs font-semibold text-amber-700">REVERSED</span>
                      }
                    </td>
                    <td
                      [class]="tx.direction === 'CREDIT' ? 'text-emerald-600' : 'text-rose-600'"
                      class="px-4 py-3 text-right font-money font-semibold whitespace-nowrap"
                    >
                      {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | number: '1.2-2' }}
                    </td>
                    <td class="px-4 py-3 text-right whitespace-nowrap">
                      @if (tx.entryType === 'TRANSFER_OUT' && tx.transferStatus === 'COMPLETED') {
                        <button
                          type="button"
                          (click)="startReversal(tx.referenceId)"
                          class="rounded-lg border border-amber-300 bg-amber-50 px-2.5 py-1 text-xs font-medium text-amber-800 hover:bg-amber-100 cursor-pointer"
                        >
                          Reverse
                        </button>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }

        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ txTotal() }} transactions</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadTransactions(txPage() - 1)"
              [disabled]="txPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadTransactions(txPage() + 1)"
              [disabled]="txPage() + 1 >= txPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>

      <!-- Risk & Fraud Alerts Queue -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
        aria-labelledby="risk-alerts-heading"
      >
        <div
          class="p-4 sm:p-5 border-b border-slate-200 flex flex-wrap items-center justify-between gap-3"
        >
          <div>
            <h2 id="risk-alerts-heading" class="text-lg font-semibold text-slate-900">
              Risk &amp; Fraud Alerts
            </h2>
            <p class="text-xs text-slate-500">
              High-amount (&ge;80% daily limit) and velocity burst (&ge;3 transfers / 60s)
              detections.
            </p>
          </div>
          <div class="flex items-center gap-2">
            <label for="risk-status" class="sr-only">Filter alerts by status</label>
            <select
              id="risk-status"
              [ngModel]="riskStatusFilter()"
              (ngModelChange)="riskStatusFilter.set($event); loadRiskAlerts(0)"
              class="rounded-xl border border-slate-300 px-3 py-1.5 text-sm bg-white"
            >
              <option value="OPEN">Open only</option>
              <option value="">All alerts</option>
              <option value="ACTIONED">Actioned</option>
              <option value="DISMISSED">Dismissed</option>
            </select>
            <button
              type="button"
              (click)="loadRiskAlerts(riskPage())"
              class="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Refresh
            </button>
          </div>
        </div>

        @if (riskLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading risk alerts…</p>
        } @else if (riskAlerts().length === 0) {
          <p class="p-6 text-sm text-slate-500">No risk alerts match this filter.</p>
        } @else {
          <ul class="divide-y divide-slate-100">
            @for (alert of riskAlerts(); track alert.id) {
              <li
                class="px-4 py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
              >
                <div class="space-y-1">
                  <div class="flex flex-wrap items-center gap-2">
                    <span
                      [class]="
                        alert.severity === 'HIGH'
                          ? 'bg-rose-50 text-rose-700 border-rose-200'
                          : 'bg-amber-50 text-amber-800 border-amber-200'
                      "
                      class="inline-block rounded-full border px-2 py-0.5 text-xs font-semibold"
                    >
                      {{ alert.severity }} · {{ alert.ruleCode }}
                    </span>
                    <span
                      [class]="
                        alert.status === 'OPEN'
                          ? 'bg-sky-50 text-sky-700 border-sky-200'
                          : 'bg-slate-50 text-slate-600 border-slate-200'
                      "
                      class="inline-block rounded-full border px-2 py-0.5 text-xs font-medium"
                    >
                      {{ alert.status }}
                    </span>
                    <span class="text-xs text-slate-500">{{
                      alert.createdAt | date: 'short'
                    }}</span>
                  </div>
                  <p class="text-sm font-medium text-slate-900">{{ alert.userEmail }}</p>
                  <p class="text-xs text-slate-600">{{ alert.summary }}</p>
                </div>
                @if (alert.status === 'OPEN') {
                  <div class="flex items-center gap-2 shrink-0">
                    <button
                      type="button"
                      (click)="freezeFromAlert(alert.id)"
                      [disabled]="saving()"
                      class="rounded-lg bg-rose-600 text-white px-3 py-1.5 text-xs font-semibold hover:bg-rose-700 cursor-pointer disabled:opacity-40"
                    >
                      Freeze wallet
                    </button>
                    <button
                      type="button"
                      (click)="dismissAlert(alert.id)"
                      [disabled]="saving()"
                      class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer disabled:opacity-40"
                    >
                      Dismiss
                    </button>
                  </div>
                }
              </li>
            }
          </ul>
        }
        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ riskTotal() }} alerts</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadRiskAlerts(riskPage() - 1)"
              [disabled]="riskPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadRiskAlerts(riskPage() + 1)"
              [disabled]="riskPage() + 1 >= riskPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>

      <!-- Payment Webhook Deliveries -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
        aria-labelledby="webhooks-heading"
      >
        <div
          class="p-4 sm:p-5 border-b border-slate-200 flex flex-wrap items-center justify-between gap-3"
        >
          <div>
            <h2 id="webhooks-heading" class="text-lg font-semibold text-slate-900">
              Payment Webhook Deliveries
            </h2>
            <p class="text-xs text-slate-500">
              Signed HMAC-SHA256 gateway callbacks for 3DS card top-ups with idempotent replay.
            </p>
          </div>
          <button
            type="button"
            (click)="loadWebhooks(webhookPage())"
            class="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
          >
            Refresh
          </button>
        </div>

        @if (webhooksLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading webhook deliveries…</p>
        } @else if (webhooks().length === 0) {
          <p class="p-6 text-sm text-slate-500">No webhook deliveries recorded yet.</p>
        } @else {
          <div class="overflow-x-auto">
            <table class="w-full text-sm">
              <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th scope="col" class="px-4 py-3">Time</th>
                  <th scope="col" class="px-4 py-3">Event</th>
                  <th scope="col" class="px-4 py-3">Status</th>
                  <th scope="col" class="px-4 py-3 text-right">Attempts</th>
                  <th scope="col" class="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (wh of webhooks(); track wh.id) {
                  <tr>
                    <td class="px-4 py-3 text-xs text-slate-500 whitespace-nowrap">
                      {{ wh.updatedAt | date: 'short' }}
                    </td>
                    <td class="px-4 py-3">
                      <p class="font-medium text-slate-900">{{ wh.eventType }}</p>
                      <p class="text-xs font-mono text-slate-500">{{ wh.eventId }}</p>
                      @if (wh.errorMessage) {
                        <p class="text-xs text-rose-600">{{ wh.errorMessage }}</p>
                      }
                    </td>
                    <td class="px-4 py-3 whitespace-nowrap">
                      <span
                        [class]="
                          wh.deliveryStatus === 'DELIVERED'
                            ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                            : 'bg-rose-50 text-rose-700 border-rose-200'
                        "
                        class="inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold"
                      >
                        {{ wh.deliveryStatus }} ({{ wh.httpStatus }})
                      </span>
                    </td>
                    <td class="px-4 py-3 text-right font-mono text-xs text-slate-700">
                      {{ wh.attemptCount }}
                    </td>
                    <td class="px-4 py-3 text-right whitespace-nowrap">
                      <button
                        type="button"
                        (click)="retryWebhook(wh.id)"
                        [disabled]="retryingWebhookId() === wh.id"
                        class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer disabled:opacity-40"
                      >
                        {{ retryingWebhookId() === wh.id ? 'Replaying…' : 'Retry' }}
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ webhookTotal() }} deliveries</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadWebhooks(webhookPage() - 1)"
              [disabled]="webhookPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadWebhooks(webhookPage() + 1)"
              [disabled]="webhookPage() + 1 >= webhookPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>

      <!-- Audit log -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
        aria-labelledby="audit-heading"
      >
        <div
          class="p-4 sm:p-5 border-b border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
        >
          <h2 id="audit-heading" class="text-lg font-semibold text-slate-900">Audit Log</h2>
          <label for="audit-action" class="sr-only">Filter by action</label>
          <select
            id="audit-action"
            [ngModel]="actionFilter()"
            (ngModelChange)="actionFilter.set($event); loadAuditLogs(0)"
            class="rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
          >
            <option value="">All actions</option>
            @for (a of auditActions; track a) {
              <option [value]="a">{{ a }}</option>
            }
          </select>
        </div>
        @if (auditLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading audit log…</p>
        } @else if (auditLogs().length === 0) {
          <p class="p-6 text-sm text-slate-500">No audit entries.</p>
        } @else {
          <ul class="divide-y divide-slate-100">
            @for (log of auditLogs(); track log.id) {
              <li class="px-4 py-3 text-sm">
                <div class="flex flex-wrap items-baseline justify-between gap-2">
                  <span class="font-semibold text-slate-900">{{ log.action }}</span>
                  <time class="text-xs text-slate-500" [attr.datetime]="log.createdAt">{{
                    log.createdAt | date: 'medium'
                  }}</time>
                </div>
                <p class="text-xs text-slate-600">
                  by {{ log.actorEmail ?? 'system' }} · {{ log.entityType }}
                  <span class="font-mono">{{ log.entityId }}</span>
                </p>
                @if (hasMetadata(log)) {
                  <pre
                    class="mt-1 text-xs bg-slate-50 rounded-lg p-2 overflow-x-auto whitespace-pre-wrap break-all"
                    >{{ log.metadata | json }}</pre>
                }
                @if (log.action === 'TRANSFER_COMPLETED' && log.entityId) {
                  @if (reversalTarget() === log.entityId) {
                    <form
                      class="mt-2 flex flex-wrap items-end gap-2"
                      (ngSubmit)="confirmReversal()"
                      aria-label="Reverse transfer"
                    >
                      <div class="flex-1 min-w-48">
                        <label
                          for="reversal-reason"
                          class="block text-xs font-medium text-slate-700"
                          >Reason (required)</label
                        >
                        <input
                          id="reversal-reason"
                          name="reversalReason"
                          maxlength="255"
                          required
                          [ngModel]="reversalReason()"
                          (ngModelChange)="reversalReason.set($event)"
                          class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
                        />
                      </div>
                      <button
                        type="submit"
                        [disabled]="!reversalReason().trim() || saving()"
                        class="rounded-xl bg-rose-600 text-white py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
                      >
                        {{ saving() ? 'Reversing…' : 'Confirm reversal' }}
                      </button>
                      <button
                        type="button"
                        (click)="reversalTarget.set(null)"
                        class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
                      >
                        Cancel
                      </button>
                      @if (reversalError(); as error) {
                        <p class="w-full text-sm text-rose-600" role="alert">{{ error }}</p>
                      }
                    </form>
                  } @else {
                    <button
                      type="button"
                      (click)="startReversal(log.entityId)"
                      class="mt-2 rounded-lg border border-rose-300 bg-white px-3 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-50 cursor-pointer"
                    >
                      Reverse transfer
                    </button>
                  }
                }
              </li>
            }
          </ul>
        }
        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ auditTotal() }} entries</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadAuditLogs(auditPage() - 1)"
              [disabled]="auditPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadAuditLogs(auditPage() + 1)"
              [disabled]="auditPage() + 1 >= auditPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>
    </div>
  `,
})
export class AdminComponent implements OnInit {
  private readonly api = inject(AdminApiService);

  protected readonly auditActions = [
    'WALLET_FROZEN',
    'WALLET_UNFROZEN',
    'TRANSFER_COMPLETED',
    'TOPUP_COMPLETED',
    'USER_REGISTERED',
    'USER_LOGGED_OUT',
    'REFRESH_TOKEN_REUSE_DETECTED',
    'WALLET_DAILY_LIMIT_CHANGED',
    'LOGIN_FAILED',
    'ACCOUNT_LOCKED',
    'PASSWORD_CHANGED',
    'TRANSFER_REVERSED',
    'PAYMENT_ALIAS_LINKED',
  ];

  protected readonly emailQuery = signal('');
  protected readonly statusFilter = signal<WalletStatus | ''>('');
  protected readonly wallets = signal<AdminWallet[]>([]);
  protected readonly walletsPage = signal(0);
  protected readonly walletsPages = signal(0);
  protected readonly walletsTotal = signal(0);
  protected readonly walletsLoading = signal(true);

  protected readonly pending = signal<PendingStatusChange | null>(null);
  protected readonly reason = signal('');
  protected readonly saving = signal(false);
  protected readonly actionError = signal<string | null>(null);

  protected readonly reversalTarget = signal<string | null>(null);
  protected readonly reversalReason = signal('');

  protected readonly txEmailQuery = signal('');
  protected readonly txTypeFilter = signal('');
  protected readonly transactions = signal<AdminTransaction[]>([]);
  protected readonly txPage = signal(0);
  protected readonly txPages = signal(0);
  protected readonly txTotal = signal(0);
  protected readonly txLoading = signal(false);
  protected readonly reversalError = signal<string | null>(null);
  private reversalKey = '';

  protected readonly reconciliation = signal<ReconciliationReport | null>(null);
  protected readonly reconciling = signal(false);

  protected readonly pendingLimit = signal<AdminWallet | null>(null);
  protected readonly limitAmount = signal<number | string | null>(null);
  protected readonly limitReason = signal('');

  protected readonly actionFilter = signal('');
  protected readonly auditLogs = signal<AuditLogEntry[]>([]);
  protected readonly auditPage = signal(0);
  protected readonly auditPages = signal(0);
  protected readonly auditTotal = signal(0);
  protected readonly auditLoading = signal(true);

  protected readonly riskStatusFilter = signal('OPEN');
  protected readonly riskAlerts = signal<RiskAlert[]>([]);
  protected readonly riskPage = signal(0);
  protected readonly riskPages = signal(0);
  protected readonly riskTotal = signal(0);
  protected readonly riskLoading = signal(false);

  protected readonly webhooks = signal<WebhookDelivery[]>([]);
  protected readonly webhookPage = signal(0);
  protected readonly webhookPages = signal(0);
  protected readonly webhookTotal = signal(0);
  protected readonly webhooksLoading = signal(false);
  protected readonly retryingWebhookId = signal<string | null>(null);

  private readonly pageSize = 10;

  ngOnInit(): void {
    this.loadWallets(0);
    this.loadTransactions(0);
    this.loadRiskAlerts(0);
    this.loadWebhooks(0);
    this.loadAuditLogs(0);
  }

  protected loadRiskAlerts(page: number): void {
    if (page < 0 || !this.api.listRiskAlerts) {
      return;
    }
    this.riskLoading.set(true);
    this.api
      .listRiskAlerts({ status: this.riskStatusFilter(), page, size: this.pageSize })
      .subscribe({
        next: (res) => {
          this.riskAlerts.set(res.items);
          this.riskPage.set(res.page);
          this.riskPages.set(res.totalPages);
          this.riskTotal.set(res.totalElements);
          this.riskLoading.set(false);
        },
        error: () => this.riskLoading.set(false),
      });
  }

  protected dismissAlert(alertId: string): void {
    if (!this.api.dismissRiskAlert) {
      return;
    }
    this.saving.set(true);
    this.api.dismissRiskAlert(alertId).subscribe({
      next: () => {
        this.saving.set(false);
        this.loadRiskAlerts(this.riskPage());
        this.loadAuditLogs(0);
      },
      error: () => this.saving.set(false),
    });
  }

  protected freezeFromAlert(alertId: string): void {
    if (!this.api.freezeFromRiskAlert) {
      return;
    }
    this.saving.set(true);
    this.api.freezeFromRiskAlert(alertId).subscribe({
      next: () => {
        this.saving.set(false);
        this.loadRiskAlerts(this.riskPage());
        this.loadWallets(this.walletsPage());
        this.loadAuditLogs(0);
      },
      error: () => this.saving.set(false),
    });
  }

  protected loadWebhooks(page: number): void {
    if (page < 0 || !this.api.listWebhooks) {
      return;
    }
    this.webhooksLoading.set(true);
    this.api.listWebhooks(page, this.pageSize).subscribe({
      next: (res) => {
        this.webhooks.set(res.items);
        this.webhookPage.set(res.page);
        this.webhookPages.set(res.totalPages);
        this.webhookTotal.set(res.totalElements);
        this.webhooksLoading.set(false);
      },
      error: () => this.webhooksLoading.set(false),
    });
  }

  protected retryWebhook(deliveryId: string): void {
    if (!this.api.retryWebhook) {
      return;
    }
    this.retryingWebhookId.set(deliveryId);
    this.api.retryWebhook(deliveryId).subscribe({
      next: (updated) => {
        this.webhooks.update((list) => list.map((w) => (w.id === updated.id ? updated : w)));
        this.retryingWebhookId.set(null);
      },
      error: () => this.retryingWebhookId.set(null),
    });
  }

  protected loadTransactions(page: number): void {
    if (page < 0 || !this.api.listTransactions) {
      return;
    }
    this.txLoading.set(true);
    this.api
      .listTransactions({
        email: this.txEmailQuery(),
        type: this.txTypeFilter(),
        page,
        size: this.pageSize,
      })
      .subscribe({
        next: (res) => {
          this.transactions.set(res.items);
          this.txPage.set(res.page);
          this.txPages.set(res.totalPages);
          this.txTotal.set(res.totalElements);
          this.txLoading.set(false);
        },
        error: () => this.txLoading.set(false),
      });
  }

  protected loadWallets(page: number): void {
    if (page < 0) {
      return;
    }
    this.walletsLoading.set(true);
    this.api
      .listWallets({
        email: this.emailQuery(),
        status: this.statusFilter(),
        page,
        size: this.pageSize,
      })
      .subscribe({
        next: (res) => {
          this.wallets.set(res.items);
          this.walletsPage.set(res.page);
          this.walletsPages.set(res.totalPages);
          this.walletsTotal.set(res.totalElements);
          this.walletsLoading.set(false);
        },
        error: () => this.walletsLoading.set(false),
      });
  }

  protected loadAuditLogs(page: number): void {
    if (page < 0) {
      return;
    }
    this.auditLoading.set(true);
    this.api.listAuditLogs({ action: this.actionFilter(), page, size: this.pageSize }).subscribe({
      next: (res) => {
        this.auditLogs.set(res.items);
        this.auditPage.set(res.page);
        this.auditPages.set(res.totalPages);
        this.auditTotal.set(res.totalElements);
        this.auditLoading.set(false);
      },
      error: () => this.auditLoading.set(false),
    });
  }

  protected startStatusChange(wallet: AdminWallet): void {
    this.pendingLimit.set(null);
    this.pending.set({ wallet, target: wallet.status === 'FROZEN' ? 'ACTIVE' : 'FROZEN' });
    this.reason.set('');
    this.actionError.set(null);
  }

  protected cancelStatusChange(): void {
    this.pending.set(null);
  }

  protected confirmStatusChange(): void {
    const change = this.pending();
    if (!change || !this.reason().trim()) {
      return;
    }
    this.saving.set(true);
    this.api.changeWalletStatus(change.wallet.walletId, change.target, this.reason()).subscribe({
      next: (res) => {
        this.wallets.update((list) =>
          list.map((w) => (w.walletId === res.walletId ? { ...w, status: res.status } : w)),
        );
        this.pending.set(null);
        this.saving.set(false);
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        const problem =
          err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null) : null;
        this.actionError.set(problem?.detail ?? 'Could not change the wallet status.');
        this.saving.set(false);
      },
    });
  }

  protected startReversal(transferId: string): void {
    this.reversalTarget.set(transferId);
    this.reversalReason.set('');
    this.reversalError.set(null);
    // One key per reversal attempt, reused on retry, so a double submit cannot reverse twice.
    this.reversalKey = `rev-${crypto.randomUUID()}`;
  }

  protected confirmReversal(): void {
    const transferId = this.reversalTarget();
    if (!transferId || !this.reversalReason().trim()) {
      return;
    }
    this.saving.set(true);
    this.reversalError.set(null);
    this.api.reverseTransfer(transferId, this.reversalReason(), this.reversalKey).subscribe({
      next: () => {
        this.saving.set(false);
        this.reversalTarget.set(null);
        this.loadAuditLogs(0);
        this.loadWallets(this.walletsPage());
      },
      error: (err: unknown) => {
        const problem =
          err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null) : null;
        this.reversalError.set(problem?.detail ?? 'Could not reverse the transfer.');
        this.saving.set(false);
      },
    });
  }

  protected runReconciliation(): void {
    this.reconciling.set(true);
    this.api.runReconciliation().subscribe({
      next: (report) => {
        this.reconciliation.set(report);
        this.reconciling.set(false);
      },
      error: () => this.reconciling.set(false),
    });
  }

  protected startLimitChange(wallet: AdminWallet): void {
    this.pending.set(null);
    this.pendingLimit.set(wallet);
    this.limitAmount.set(wallet.dailyTransferLimit);
    this.limitReason.set('');
    this.actionError.set(null);
  }

  protected confirmLimitChange(): void {
    const wallet = this.pendingLimit();
    if (!wallet || !this.limitReason().trim()) {
      return;
    }
    const raw = this.limitAmount();
    const limit = raw === null || raw === '' ? null : Number(raw);
    if (limit !== null && (!Number.isFinite(limit) || limit <= 0)) {
      this.actionError.set('Enter a positive amount or leave it empty.');
      return;
    }
    this.saving.set(true);
    this.api.changeDailyLimit(wallet.walletId, limit, this.limitReason()).subscribe({
      next: (res) => {
        const stored = res.customLimit ? res.dailyLimit : null;
        this.wallets.update((list) =>
          list.map((w) =>
            w.walletId === wallet.walletId ? { ...w, dailyTransferLimit: stored } : w,
          ),
        );
        this.pendingLimit.set(null);
        this.saving.set(false);
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        const problem =
          err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null) : null;
        this.actionError.set(problem?.detail ?? 'Could not change the daily limit.');
        this.saving.set(false);
      },
    });
  }

  protected hasMetadata(log: AuditLogEntry): boolean {
    return !!log.metadata && Object.keys(log.metadata).length > 0;
  }
}
