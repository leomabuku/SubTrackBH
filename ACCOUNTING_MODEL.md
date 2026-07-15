# Accounting Model

SubTrack BH now has an accounting foundation layered on top of the existing subscription ledger.

## Chart Of Accounts

Default accounts are seeded into Room:

- Assets: Cash, Mobile Money, Bank, Accounts Receivable, Equipment.
- Income: Subscription Revenue, Installation Revenue, Device Fee Revenue, Other Revenue.
- Expenses: Starlink Subscription Expense, Router/Mesh Equipment Expense, Transport Expense, Maintenance Expense, Power/Backup Expense, Marketing Expense, Airtime/Communication Expense, Payment Processing Fees.
- Adjustments: Discounts Allowed, Downtime Credits, Bad Debts Written Off, Refunds, Owner Contribution, Owner Withdrawal.

## Journal Rules

The accounting journal is immutable. Corrections are represented as reversal transactions.

| Event | Debit | Credit |
| --- | --- | --- |
| Subscriber invoice | Accounts Receivable | Subscription Revenue |
| Subscriber payment | Cash/Mobile Money/Bank | Accounts Receivable |
| Expense paid | Expense account | Cash/Mobile Money/Bank |
| Discount | Discounts Allowed | Accounts Receivable |
| Downtime credit | Downtime Credits | Accounts Receivable |
| Owner contribution | Cash/Mobile Money/Bank | Owner Contribution |
| Owner withdrawal | Owner Withdrawal | Cash/Mobile Money/Bank |

## Invoice Vs Receipt

An invoice is money requested from a subscriber for a billing period. It can be draft, issued, partial, paid, overdue, or cancelled.

A receipt is proof of a confirmed payment. Receipt numbers are sequential and must not be reused. Receipts are linked to payment records and may also link to invoices.

## Credit Notes

Credit notes reduce what a subscriber owes. They can represent downtime, discounts, billing corrections, goodwill, or other credits. Credit notes create accounting journal entries and update invoice balances where linked.

## Numbering

Document counters are stored in Room, not memory. Number formats:

- `INV-YYYY-000001`
- `RCT-YYYY-000001`
- `EXP-YYYY-000001`
- `CRN-YYYY-000001`
- `TXN-YYYY-000001`
- `REV-YYYY-000001`

## Closing And Reconciliation

Daily closing summarizes opening cash, cash/mobile/bank receipts, expenses paid, expected balance, actual balance, and difference.

Monthly closing summarizes billed amount, collections, expenses, profit, outstanding balances, discounts, downtime credits, subscriber additions, and subscriber losses.

After a day/month is closed, corrections should be handled through reversal or adjustment entries rather than editing the original financial event.
