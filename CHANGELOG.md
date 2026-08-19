# Changelog

## 1.2.0
- Financial goals and savings funds
- Goal contributions and withdrawals
- Monthly saving recommendation based on target horizon
- Goal progress on Home and Wealth screens
- SQLite server sync and backup for goals/movements
- Room migration 6 -> 7


## 1.1.0
- Net Worth dashboard and wealth management.
- Manual assets, receivables, and liabilities.
- Automatic bank liquidity included from SMS account balances.
- Wealth composition analysis and debt-to-assets insights.
- Room migration 5 -> 6 with `wealth_items`.
- FastAPI + SQLite profile sync for wealth items with soft-delete tombstones.
- More robust SQLite boolean decoding on Android sync.

## 1.0.0
- Automatic bank account snapshots from SMS balances.
- Internal transfer detection between owned accounts.
- Transfer fees separated from transferred amount.
- Pending transactions included in real cash-flow totals.
