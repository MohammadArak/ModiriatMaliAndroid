# Changelog

## 1.6.0
- Production release build type now enables R8 optimization and resource shrinking.
- Release signing can be supplied safely through environment variables, Gradle properties or ignored local `keystore.properties`.
- GitHub Releases now build and attach signed Release APK + AAB instead of publishing a Debug APK.
- Manual GitHub Actions runs still provide an installable Debug APK for testing.
- Release assets include SHA-256 checksums and signature verification in CI.
- Cleartext networking is denied by both manifest and Network Security Config.
- Android cloud backup/device transfer are explicitly excluded for financial app data.
- Signing files, APK/AAB outputs and private key formats are excluded from Git.
- Dependabot configuration added for Gradle, GitHub Actions and Python dependencies.
- Added Persian release/security documentation and Google Play SMS-permission warning.
- Bundled font binaries removed; the UI uses the Android system sans-serif family for Persian text.


## 1.5.0
- Edge-to-edge inset handling corrected so status/navigation bars are not padded twice on modern devices.
- Transaction filters now represent independent status/type filters correctly and can be cleared in one action.
- Review sheet is IME-safe and category selection uses real selected FilterChips.
- Budget and custom SMS-pattern selectors now show explicit selected state.
- API-key input is no longer stored in saved-instance state while being edited.
- Typography normalized around the app theme, removing one-off 11/12sp overrides from active screens.
- Subtle outline borders added to key cards/transaction rows for crisper light and dark mode separation.
- Goal editor is scrollable for small screens and large font scaling.
- Adaptive launcher artwork moved fully inside the icon safe zone.
- Native Android 12+ splash screen now uses the approved wallet/growth identity.

## 1.4.0
- Full UI refresh based on the approved Persian finance-app visual direction.
- New emerald/mint design system, refined typography, softer cards and improved dark mode.
- Rebuilt Home hierarchy with a balance hero, monthly income/expense cards and four quick actions.
- Transactions now use category-aware icon tiles, clearer money colors, search/filter polish and transfer-safe summaries.
- Reports prioritize category share and recent trends, with refreshed budget and insight cards.
- Goals and Wallet flow reorganized around goals, bank accounts and net worth.
- Settings cards now use clearer visual grouping for permissions, sync and SMS intelligence.
- New adaptive launcher icon with wallet + growth mark, including Android 13 themed-icon support.
- Bottom navigation reordered to Home, Transactions, Reports, Goals and Settings.

## 1.3.0
- Stable transaction keyset pagination with `(updated_at, id)` cursors; no skipped rows on identical timestamps.
- Server-side transaction dedupe using `dedupe_key`, including legacy random-ID reconciliation.
- Learning-rule conflict reconciliation across devices instead of HTTP 500.
- Full batched Android sync queue draining and transaction tombstone support.
- Authenticated server connection test and Android Keystore-protected API key storage.
- Separate admin credential and retention for server backups.
- Safer SMS fallback parser, unknown-currency handling, and pipe-separated custom patterns.
- Goal data-integrity improvements: FK-backed movements, over-withdrawal prevention, exact target-date preservation.
- Redesigned Home hierarchy and Transactions search/filter/date grouping, including Persian date labels and visible income/expense summaries.
- New light/dark semantic design tokens, improved typography, corrected Persian text and chart legends.
- Contextual SMS/notification permissions and fixed Home SMS-import action.
- CI now runs Android lint and names release assets from `versionName`.
- Room migration 7 -> 8.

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
