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

## Still to do (designs are locked)
4. Analyse: Smart Insights + full-screen story, Net Worth, Cash Flow (smooth area), Global Search
5. Debt and Data: Credit Cards (card visuals), Loans, Loan detail, Backup & Restore, Export (side-by-side tiles)
6. Privacy and About: lock screen, App updates sheet, Recovery (calm focus)

## Notes
* The Home layout screen no longer has up/down arrows (drag handles replace them); each row also offers
  "Move up" / "Move down" to screen readers. The tags `move_up_*` / `move_down_*` no longer exist.
* Expense Books: only the list screen was redesigned; the book detail screen is unchanged (no design was agreed for it).
* Subscriptions: pause / resume moved from a switch into the row's menu.
* Delete confirmations are now bottom sheets (`PremiumConfirmSheet`); the ViewModels are unchanged.
* Account tiles use the calm accent colour, not the per-type colours stored in the data.
* The Appearance preview card uses neutral shapes, not sample figures, so the app shows no demo data.
