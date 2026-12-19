# Premium redesign: progress

The shared look lives in `app/src/main/java/com/example/core/ui/PremiumComponents.kt`
(cards, grouped rows, accent tiles, switch, sheet, buttons, chips, entrance motion).
Every redesigned screen is built from it.

None of this has been compiled by the assistant that wrote it (no Android build was available).
Build it in Android Studio or GitHub Actions and fix anything the compiler reports.

## Done
| Stage | Screens | Files |
|---|---|---|
| Analytics | Analytics tab (daily trend, thin-ring donut, weekday pattern, insights, merchants) | `feature/analytics/*` |
| Release system | Preflight, release workflow, updater hardening, release docs | `.github/**`, `RELEASING.md`, `RELEASE_CHECKLIST.md`, `core/update/AppUpdateManager.kt` |
| 1 | Shared components, Settings main, currency / budgets / name sheets | `core/ui/PremiumComponents.kt`, `feature/settings/SettingsScreen.kt`, `SettingsSheets.kt` |
| 2 | Appearance, Customize Home (drag to reorder) | `feature/settings/AppearanceScreen.kt`, `feature/home/HomeCustomizeScreen.kt`, `HomeCustomizeViewModel.kt` |
| 3a | Accounts, Budgets & Limits, Financial Goals (plus shared forms, menu, confirm sheet, chips) | `feature/accounts/AccountsScreen.kt`, `feature/budgets/BudgetScreen.kt`, `feature/goals/GoalsScreen.kt`, `core/ui/PremiumComponents.kt` |
| 3b | Subscriptions & Bills, Financial Calendar, Expense Books (list layout), Split with Friends | `feature/recurring/RecurringScreen.kt`, `feature/calendar/CalendarScreen.kt`, `feature/books/ExpenseBooksScreen.kt`, `feature/split/SplitScreen.kt` |
| 4 | Analyse: Smart Insights + full-screen story, Net Worth, Cash Flow (smooth area chart), Global Search | `feature/insights/*`, `feature/networth/NetWorthScreen.kt`, `feature/cashflow/CashFlowForecastScreen.kt`, `feature/search/SearchScreen.kt`, `core/ui/PremiumCharts.kt` |
| 5 | Debt and Data: Credit Cards (card visuals), Loans, Loan detail, Backup & Restore, Export (side-by-side tiles) | `feature/creditcards/CreditCardsScreen.kt`, `feature/loans/LoansScreen.kt`, `feature/loans/LoanDetailScreen.kt`, `feature/backup/BackupRestoreScreen.kt`, `feature/export/ExportScreen.kt`, `core/ui/PremiumDebt.kt` |
| 6 | Privacy and About: lock screen, App updates sheet, Recovery (calm focus) | `feature/security/AppLockScreen.kt`, `feature/update/UpdateUi.kt`, `feature/update/RecoveryScreen.kt` |
| 7 | Transactions / History tab (approved preview): totals under a compact title, search with filter button inside, All / Expenses / Income / account chips, presets, day label over one rounded card of icon rows, sheets for detail / filters / preset / delete | `feature/transactions/TransactionsScreen.kt` |
| 8 | Add / Edit Transaction (approved preview) + bottom navigation bar (option B: solid floating pill, labels on every tab, accent capsule on the current tab, solid accent Add button) | `feature/add_transaction/AddTransactionScreen.kt`, `navigation/FlowlyNavigation.kt` (FlowlyBottomBar, BottomNavTab) |
| 9 | Home (approved preview): thin spending ring that goes green / amber / red, Recent and Upcoming as rounded groups, quiet insight card, Accounts section removed | `feature/home/HomeScreen.kt`, `feature/home/HomeViewModel.kt`, `feature/home/HomeCustomizeViewModel.kt` |
| 10 | App-wide type scale audit | `ui/theme/Type.kt` plus font sizes in the screens |

## Still to do
Nothing from the original stage list. All six stages are now written; the whole redesign still needs a full build and a device check.

## Notes
* Stage 4 was built without the locked design files (they were not in the project); it follows the stage 1-3 look and the brief in this list. If a locked design differs, say which screen and it will be adjusted.
* Stage 4 behaviour changes: the story banner only shows when this month has at least one transaction; Global Search focuses the field on arrival; Net Worth and Cash Flow now navigate to Accounts / Cards / Loans / Recurring (those callbacks existed but were not wired); the story and share text follow Hide Amounts.
* Stage 5 behaviour changes: Loan progress bars and "% repaid" now read `Loan.progressPercentage` as the 0..1 fraction it is (they were dividing by 100 / not multiplying, so always looked empty). Backup screen no longer says backups are "encrypted": they are plain JSON, and it now says so. Add/edit/pay dialogs became bottom sheets; delete confirms are confirm sheets. `PremiumField` has a new optional `containerModifier` (used to put two fields side by side).
* Stage 6: no behaviour changes. The update pop-up and Recovery confirm are now bottom sheets (a required update still cannot be dismissed); the lock screen keeps its auto-prompt and its no-device-lock fallback. Recovery uses only components that do not touch the database.
* Transactions redesign (approved preview): title stays "Transactions" (the tab label is "History"). Totals follow the active filters. Account chips are added to the quick chips (All also clears an account filter). Day cards are one item per day, so a very long single day is not lazily loaded. The old sticky day headers and the summary card are gone. 'Custom' date option hidden unless already active (it had no date picker); 'This week' is labelled 'Last 7 days' (what it filters). TransactionsViewModel is unchanged.
* Add Transaction redesign: ViewModel untouched; all test tags kept. Added `category_search_toggle` (search icon) and `add_subcategory_chip`. The category search field opens from the search icon. Pay-from chips show names only (no balances). Custom category creation is a bottom sheet; tapping "+ Add" in the Subcategory card opens it with that main category preselected. Save button label follows the type ("Save expense / income / transfer", "Update transaction" when editing). Bottom bar: shadow removed, Add is a solid accent button (never selected), every tab keeps its label.
* TYPE SCALE (final, in sp). Theme: displayMedium 26 (screen titles), displaySmall 24, titleLarge 20, titleMedium 16, titleSmall 14.5 (row titles), bodyLarge 15.5, bodyMedium 14.5, bodySmall 12.5 (row subtitles, section labels), labelLarge 14.5, labelMedium 12.5, labelSmall 11.5, headlineSmall 18. Before: titleSmall 13, bodyMedium 14, bodySmall 12, labelMedium 12, labelSmall 11, titleMedium 15, titleLarge 18, displayMedium 30. All hard-coded sizes between 10.5 and 15 were moved up one step: 10.5>11, 11>11.5, 11.5>12.5, 12>12.5, 12.5>13, 13>14, 13.5>14.5, 14>14.5, 15>15.5. Add Transaction: header 18, amount 32. History title 26. Home name 24 (displaySmall). To retune the whole app, change Type.kt only.
* Home: Accounts removed (also from Customize Home). Header icons are Search, Privacy and a menu (Customize Home, Settings). Ring colours: green under 50% of the daily budget, amber 50-85%, red above 85% or over budget.
* Home ring size: default is back to the original 224dp (stroke 14dp at that size; stroke and centre figure scale with the size). Customize Home has a new "Spending ring" card with a slider (150 to 280dp), a live miniature and Reset. Stored in a small preferences file (`HomeRingPrefs`, `flowly_home_prefs`), so no database change.
* Home Accounts: optional again. Customize Home lists "Accounts" (id `account_cards`), switched off by default; turn it on to show small balance cards with Manage. The old `accounts` id stays ignored.
* `PremiumAreaChart` (core/ui/PremiumCharts.kt): monotone-spline area chart with touch and horizontal-drag readout, shared by Net Worth and Cash Flow. Reduced motion draws it instantly.
* The Home layout screen no longer has up/down arrows (drag handles replace them); each row also offers
  "Move up" / "Move down" to screen readers. The tags `move_up_*` / `move_down_*` no longer exist.
* Expense Books: only the list screen was redesigned; the book detail screen is unchanged (no design was agreed for it).
* Subscriptions: pause / resume moved from a switch into the row's menu.
* Delete confirmations are now bottom sheets (`PremiumConfirmSheet`); the ViewModels are unchanged.
* Account tiles use the calm accent colour, not the per-type colours stored in the data.
* The Appearance preview card uses neutral shapes, not sample figures, so the app shows no demo data.
