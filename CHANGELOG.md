# Changelog

## 2.6.1 — 2026-10-21 — scroll, recovery and sync fixes
- Preserve tab scroll/search state and independent subsection positions; make long editors scrollable and account for keyboard and status-bar insets.
- Preserve the edited record and unsaved fields across saved-state restoration; apply hide-amounts preference changes immediately.
- Keep encrypted database files, sidecars and wrapped keys intact when secure storage is unavailable; show a retry screen instead of starting with an empty database.
- Neutralize spreadsheet formulas in CSV exports; validate HTTPS endpoints, disable automatic redirects for API-key requests and preserve worker cancellation.
- Server 1.5.2: reject malformed/non-ASCII credentials without HTTP 500; no API or database schema change.
- Add UI/data/security regression coverage and an illustrated Persian QA report. versionCode 28; database remains v9.
- Add an optional pinned Graphify setup and usage guide; keep generated graphs and caches out of version control, with no mandatory agent rules or hooks.

## 2.6.0 — transfers you choose, clearer reports, calmer UI
- Transfers: a card-to-card or Paya transfer is no longer forced into "انتقال". The review sheet asks whether it went to the user's own account ("انتقال به حساب خودم", left out of income and expense; income twin "انتقال از حساب خودم") or paid for something (any expense category, splits allowed). The personal model learns the answer per destination and user rules can set it. Rows confirmed as "انتقال" earlier keep their old behaviour.
- Reports: spending-pace chart (this month's running total against last month, tap or drag to read a day), category share bar with a labelled legend, top payees. The six-month chart drew its columns in the opposite order to its RTL month labels; fixed, with square baselines. The seven-day chart was removed.
- Settings: a short grouped list; SMS and notifications, sync and backup each open their own page. Home: the quick-action row that repeated the bottom tabs is gone.
- Bottom sheets (review, goals, budgets, filters…) open at full height instead of half.
- Save/undo messages: one short message at a time; they no longer queue up and keep announcing saves after the sheet closed.

## 2.5.0 — tag report, synced plan lengths, duplicate fixes, Android 37
- Reports: spending per tag (total, time span, biggest categories); tapping a tag opens its transactions.
- Instalment plan lengths sync across devices (stored as INSTALLMENT_PLAN learning rules; old device-only values migrate once).
- Server 1.5.1: a duplicate merged on push becomes a tombstone instead of being deleted, so other devices drop their copy.
- Transactions: after an inbox import, a banner shows how many messages were merged as duplicates.
- compileSdk 37 (targetSdk stays 36) and SQLCipher 4.19; CI installs platforms;android-37.0.
- SMS centre wording in Persian and clearer stats; wealth, goals and SMS centre UI files split into smaller files.

## 2.4.0 — split transactions, tags, lock cover
- Split a transaction across several categories; the transaction's own category keeps the remainder. Category totals, budgets and history use the split parts.
- Tags on transactions (e.g. a trip), searchable with or without '#', shown on rows, suggested from earlier tags.
- Database v9 (two nullable columns, simple migration). Backups include tags and splits; v8 backups still restore. CSV export has a tags column.
- Server 1.5.0 stores tags and splits; an older server's echo no longer wipes them locally.
- Privacy: an opaque cover hides the app until the lock gate is passed (the first frames used to show data).

## 2.3.0 — instalment reminders and debt, rule shortcuts
- Remaining instalment debt (plans with a known length) counts as a liability in net worth and the breakdown.
- Daily reminder: two days before a plan's due date, on the day, and once when overdue; sent once per due date, amounts hidden under app lock or hide-amounts, generic text on the lock screen. On/off switch in the instalments summary.
- Review sheet: "create a rule for this merchant" opens the rule dialog prefilled. User rules can be edited.

## 2.2.0 — instalments, user rules, likely categories
- Instalment tracker: payments categorised as instalments (plus bank loan repayments and confident pending suggestions) are grouped by payee and amount into plans, with the interval, next due date and overdue state. The user can enter a plan's total length to see remaining instalments and debt (kept on the device). New اقساط section in Wealth and a card on Home.
- User rules: "merchant contains X, amount between A and B → category". Stored as learning rules (USER_RULE) so they sync; they win over every automatic suggestion and refresh pending suggestions when saved or deleted.
- Review sheet: when similar past transactions point to more than one category, the top candidates appear as one-tap chips with their share.

## 2.1.0 — whole-inbox parsing and learned categories
Measured on a real 439-message inbox (kept out of the repository).
- Mehr Iran balance SMS were never recorded: the bank wraps the account number in bidi control characters (U+202A..U+202C). Text normalization now strips them, recovering every Mehr Iran transaction.
- Loan repayment ("پرداخت بدهی ش.ق") and loan deposit ("تسهیلات … واریز شد") notices now label the matching withdrawal or deposit instead of creating a second transaction. Loan deposits no longer count as income or inflate safe-to-spend. Loan approval notices are ignored.
- Mellat service payments ("پرداخت … رمز پویا", e.g. traffic fines) carry their merchant.
- Category rules: Snapp Pay is instalments (was transport); Digipay and Torob Pay are low-confidence instalments; word-aware matching; more merchants (internet, telecom, pharmacy, insurance, fines). An unknown merchant gets no guess instead of "خرید". New category اقساط و بدهی; income categories یارانه and دریافت وام; the subsidy SMS is recognised from its text.
- Personal model: each confirmed transaction that resembles a new one votes for its category, weighted by payee, amount, same-day-of-month recurrence and recency. The same merchant can mean different things (a fixed monthly Snapp payment versus rides). Withdrawals without a merchant SMS match a fixed monthly amount on the same account. Pending suggestions are refreshed after each confirmation and at launch.
- Results on the real inbox: 190 → 238 transactions, 74 → 106 paired with a merchant, 2 → 0 double-counted loan messages.
- Opt-in `SmsCorpusReportTest` (`-PsmsCorpus=path`) measures a private SMS export through the real ingest path.

## 2.0.0 — navy & gold redesign, security and sync fixes
- New Material 3 design system: navy/gold color scheme (light + dark) generated with Material Color Utilities, Vazirmatn font, new typography and shapes.
- New flat gold-wallet launcher icon with themed (monochrome) and notification variants; Material Symbols bottom-bar icons.
- Home redesigned: navy hero with monthly net and "safe to spend per day", review banner, account balances from SMS, quick actions, top budgets, upcoming recurring payments.
- Transactions redesigned: whole screen scrolls, compact summary, filled search, one-tap confirm with suggestion confidence.
- Review notification: confirm the suggested category in the background; lock-screen public version hides amounts.
- Bidi-safe signed amounts (RLM) and Persian thousands separator everywhere.
- Settings layout fixed (cards were above the title and edge to edge); goals use the gold accent; status-bar inset on home.
- Security: privacy settings are behind the app lock (launcher shortcut bypass), disabling the lock requires authentication.
- Sync: pulls keep the device-only raw SMS/sender; profile push is incremental and batched (fixes permanent failure above 500 rows).
- Server 1.4.0: list limits aligned to 500, rate limiting keyed by IP unless the API key is valid, lifespan startup.
- CI: emulator migration job only on manual runs, with KVM, timeouts; Dependabot groups for Kotlin/KSP/Compose compiler.
- Opt-in Robolectric/Roborazzi screenshot test; repository cleanup (stray patch files and old docs archived).
- versionCode 21 so it installs over both 1.9.0 (19) and 1.10.0 (20).
- Lock gate and privacy settings rebuilt in Compose; "hide amounts" preference is honoured on launch.
- Monthly spending calendar (heat map) in reports.
- Balance-gap alert on home when a bank's reported balance does not match the recorded transactions (likely missed SMS).
- Home-screen widget: today's safe-to-spend and pending reviews; amounts masked while app lock or hide-amounts is on.
- Database encrypted with SQLCipher 4.17 (Keystore-wrapped random key); existing plaintext databases are migrated in place with verification and a safe fallback.
- CI: a single manual workflow, "Android Build & Release (server)", runs on the self-hosted runner. It provisions JDK, Python and the SDK itself, routes Google hosts through the runner proxy, and publishes the GitHub Release. The push-triggered GitHub-hosted workflow was removed.

## 1.9.0 — release readiness, encrypted backup and migration gates
- Added a manual-only Ubuntu x64 self-hosted workflow for verified Debug APK or signed Release APK/AAB artifacts.
- Added idempotent Ubuntu toolchain setup and CI preflight scripts, including optional KVM emulator support.
- Replaced the non-standard Gradle wrapper with the official Gradle 9.7.1 wrapper and pinned both distribution and wrapper checksums.
- Updated Android Gradle Plugin to 9.3.2 and fixed Kotlin/Compose compilation regressions exposed by a clean production build.
- Enforced privacy settings during sync so sender and raw SMS fields are redacted or omitted before serialization.
- Committed the Room v8 schema and added clean-build protection for persistent self-hosted workspaces.
- Added password-protected AES-256-GCM backups with PBKDF2-HMAC-SHA256 key derivation and atomic restore.
- Excluded raw SMS text and server API keys from user backups; restored transactions are queued for safe re-sync.
- Added UTF-8 CSV transaction export through Android Storage Access Framework without broad storage permissions.
- Added an Android instrumentation test that creates a real database v1 and validates the full migration chain through v8.
- Added a dedicated CI emulator job for database migration testing and uploaded generated Room schema snapshots as artifacts.
- Signed Release now requires a committed Room v8 schema and verifies that compilation does not change it.
- Updated GitHub Actions release gates, artifact naming and v1.9.0 release documentation.
- Fixed server sanitization so downstream FastAPI/Pydantic handlers receive the sanitized request body, and aligned pagination smoke tests with the 500-item security batch limit.
- Enabled Gradle build caching/parallel execution and increased CI/local Gradle heap for the larger Compose project.

## 1.7.0 — reviewed UI/UX, SMS diagnostics and learning
- Added a dedicated SMS diagnostics and learning center with Inbox quality metrics, masked samples, outcome filters and actionable rejection reasons.
- Replaced silent parser `null` results with a shared inspection model used by live ingest, history import, diagnostics and pattern testing.
- Added pattern drafts generated from real SMS samples, editable test sender/body, detailed mismatch reasons and save gating until a real sample passes.
- Prevented custom transaction patterns from overriding OTP and non-transactional bank-message safety classifications.
- Added rich import counters for duplicates, context messages, ignored/security messages, unknown financial candidates and rejection reasons.
- Added edit/restore flows for SMS patterns and learning rules with Snackbar Undo while preserving existing transaction history.
- Kept diagnostic SMS samples in transient screen state only, masked sensitive numbers by default and required explicit action to reveal full text.
- Extended default masking to grouped Persian/English amounts and reduced false-positive financial reports for personal-card and similar non-banking notices.
- Added JVM coverage for diagnostic reasons, secure OTP precedence, generated pattern drafts, filtering and sensitive-number masking.
- Rebuilt Reports into focused Overview, Budgets and Smart-analysis workspaces while preserving one shared privacy state across the app.
- Added exact Persian-month current/previous comparisons, same-elapsed-day spending pace, savings-rate deltas and a six-month income/expense trend.
- Added category drill-down with share, average transaction, month-over-month change, related budget health and direct access to source transactions.
- Upgraded budgets from static progress bars to actual-versus-projected month-end planning with on-track, watch and likely-overrun states.
- Added data-driven budget suggestions from the current pace and three completed Persian months, with reusable editor flows and Room-backed Snackbar Undo.
- Expanded forecasting with confidence, probable low/high ranges, expected remaining spend, recurring-payment impact and projected budget overrun.
- Added actionable recurring-payment and anomaly views, including severity, baseline explanations and direct opening of the flagged transaction.
- Ensured hidden-money mode masks report cards, charts, forecasts, budget suggestions, category details, monetary insight text and accessibility descriptions.
- Added JVM coverage for Persian-month comparison, category deltas, budget projection/suggestions, anomaly severity, recurring detection and forecast safety.
- Rebuilt Wealth into separate overview, assets/liabilities and goals workspaces with shared privacy controls and responsive cards.
- Corrected net-worth analysis so negative bank balances are counted as overdraft liabilities instead of disappearing from both sides of the balance sheet.
- Added explicit filters and totals for assets, receivables, liabilities and items excluded from net worth.
- Added financial-health indicators, debt ratios, account summaries, wealth composition and a clearer next-goal view.
- Reworked goal analytics with deadline states, overdue/due-soon filters, monthly saving guidance, net contribution pace and projected completion.
- Added goal detail and movement flows with quick amounts, withdrawal limits, pause/resume, full history and safe deletion dialogs.
- Added Room-backed Snackbar Undo for wealth items, goals, goal status changes and goal movements, including restoration of a deleted goal with all its movements.
- Made goal completion derive from actual movement balance and recalculated status transactionally after movement edits, deletes and restores.
- Added JVM coverage for overdrafts, excluded wealth items, negative net worth, goal timelines, withdrawals, filters and repository restore behavior.
- Rebuilt Transactions with normalized Persian search, composable filters, Persian-calendar ranges, amount sorting, responsive summaries and sticky daily groups.
- Added a dedicated review queue with safe quick confirmation, confidence gating, automatic next-item flow and a richer edit sheet for type, category, amount unit and notes.
- Added swipe actions for confirm/edit and soft delete, plus sync-aware Snackbar Undo that restores the exact local transaction snapshot.
- Prevented an in-flight sync from marking a newer edit or Undo as synced by acknowledging only the exact pushed `updatedAt` version.
- Kept low-confidence suggestions in manual review instead of exposing them to one-gesture confirmation.
- Added pure JVM coverage for search normalization, Persian date boundaries, transfer-safe totals, unknown units, sort/filter composition and quick-confirm safety.
- Added the first dashboard-focused UI/UX milestone with shared spacing, sizing, tone, card, icon-tile and status-pill components.
- Rebuilt Home around a clearer financial hierarchy: balance hero, cash-flow progress, responsive income/expense cards, action center, attention center and grouped recent transactions.
- Added a Home privacy toggle that masks monetary values across the hero, metrics, goals, alerts and recent transactions while remaining stable across tab changes.
- Added compact server-sync health on Home with disabled, error, pending, ready and last-synced states linked to Settings.
- Improved the next-goal card with saved/remaining amounts, monthly recommendation and safer compact-screen wrapping.
- Added pure JVM checks for balance-source selection, expense-to-income progress and sync-state priority.
- Fixed monthly income, expense, budgets, forecasts and account summaries to use exact Persian-calendar month boundaries instead of Gregorian months with Persian labels.
- Prevented empty custom SMS matchers from matching every message and added reusable pattern validation plus deletion controls.
- Expanded generic OTP/security-code filtering so financial-looking one-time-password messages are not imported as transactions.
- Made goal movements atomic with Room transactions, prevented concurrent over-withdrawal and kept goal completion state in sync after deposits or deletions.
- Moved analytics work off the main thread and made money formatting thread-safe.
- Separated `READ_SMS` from `RECEIVE_SMS`, added Inbox import progress/error feedback and preserved coroutine cancellation.
- Added an explicit option to disconnect the sync server and remove its encrypted API key and local sync cursor.
- Improved compact-screen layouts across Home, Forecast, Wealth and transaction cards; long amounts and labels now wrap or truncate safely.
- Reworked quick actions into a mobile-friendly 2×2 layout, clarified the Wealth tab label and made recent Home transactions open directly.
- Added contextual header icons, accessible chart/transaction descriptions, clearer empty states and a branded notification icon.
- Added/expanded JVM safety tests for Persian month boundaries, SMS pattern validation and OTP rejection.
- Removed unused bundled Vazir font binaries; the app continues to use the system Persian-capable sans-serif family.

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
