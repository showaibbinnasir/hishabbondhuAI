# HisabBondhu AI — bug-fix release (after v1.0.1 review)

## Critical
- **"Forgot PIN" no longer bypasses the lock.** Resetting now erases all business data
  (as the dialog says) before removing the PIN (`HisabViewModel.resetSecurityAndWipeData`).
- **5/6-digit PINs work.** The lock screen checks the PIN at its real saved length and has a
  ✓ key; PINs from older versions (length unknown) are entered with ✓ and upgraded on first unlock.
- **Deleting a transaction now reverses it**: stock and customer/supplier totals/dues go back
  exactly (`HisabRepository.applyLedgerEffect(reverse = true)`), inside one DB transaction.

## High
- **Voice/text parser rewritten** (`BanglaVoiceParser`): whole-word matching ("দিলাম" ≠ "দিল"),
  rent/salary "…টাকা দিলাম" are expenses, supplier payments detected, credit sales
  ("বাকিতে দিলাম"), "নগদে" = cash (not Nagad wallet), spoken numbers
  ("পাঁচ হাজার পাঁচশ", "সাড়ে তিন হাজার"), unit price × qty ("৫০০ টাকা করে"),
  partial payment, shop's own product/customer names, real confidence score,
  Unicode-safe (precomposed য়/ড়). Draft card is now editable (type, amount, paid, name).
- **Auto-lock timeout works** (Immediate/30s/1m/5m) via onStart/onStop; screen content is hidden
  from Recents/screenshots while the lock is on (FLAG_SECURE).

## Medium
- English mode now covers all screens (`t(bn, en)` in `ui/components/Localization.kt`).
- Manual entry: validation messages, Bangla digits (৫০০) accepted, credit (বাকি) defaults to
  paid = 0, paid field for purchases (credit purchases were impossible), supplier-payment type,
  name suggestions from the ledger, stock warning.
- Save buttons can't double-submit; ledger warnings (unknown customer, oversold stock) shown as toasts.
- Removed `fallbackToDestructiveMigration()` — schema changes can no longer silently wipe data.
- Reports "last 7 days" chart showed hard-coded fake bars — now real daily sales with real weekdays.
- Product form: Bangla digits, duplicate-name check, two-tap delete.
- PIN: digits only, masked input, 120k PBKDF2 iterations (old PINs upgraded), escalating lockout
  that survives clock changes, constant-time compare, verification off the main thread.

## Low
- Report typo "সাপ্লায়্র" fixed; misleading "sync status" removed; "PDF export" button renamed
  to "Share report (text)"; audit log now records customer/supplier/product changes.

## Tests
- `app/src/test/java/com/example/VoiceParserRegressionTest.kt` — 29 real sentences + edge cases.
- Run: `./gradlew :app:testDebugUnitTest`

## Not changed (needs your decision)
- Firebase / biometric Gradle dependencies are unused by the code but left in place
  (tied to the AI Studio build setup).
- The shared text report and AI-assistant answers remain Bangla-only by design.

---

# UI redesign — "লাল খাতা" (Lal Khata)

A design language based on the red cloth-bound ledger used in Bangladeshi shops:
warm ruled paper, blue-black ink, red ink for money out, a crimson cover with gold foil, stamp labels.

- **Theme** (`ui/theme`): new light "paper" and dark "lantern" palettes, `Khata.colors` for extra
  tokens (income/expense/due/info/cover/foil), crisp small-radius shapes, bundled fonts in `res/font`
  (Hind Siliguri for all Bangla & text, IBM Plex Mono for money — both OFL).
  Old colour names were replaced by theme-aware `BrandInk / IncomeInk / ExpenseInk / DueInk / InfoInk / GoldInk`.
- **Components** (`ui/components/KhataComponents.kt`): `KhataCover`, `LedgerCard`, `LedgerTabs`, `InkStamp`,
  `SealButton`, `MonogramSeal`, `ReceiptShape`, `ReceiptLine`, `AmountText` (auto-shrinks), `DashedRule`,
  Bangla calendar date (`bongabdoOf`, 2019 revised calendar) and Bangla digits.
- **Shell**: custom header (page title + বঙ্গাব্দ date), bottom bar with wax-seal voice button and bookmark ribbon.
- **Screens**: Home (cover hero + জমা|খরচ ledger sheet), Entries grouped by day, Reports as a receipt with
  hand-inked chart, Ledger with index cards, Lock screen as the khata cover, animated voice seal.
- All test tags, view-model calls and business logic are unchanged.

---

# iOS support (Kotlin Multiplatform)

- New `shared/` module holds all screens, the ViewModel, voice parser, Room database and PIN lock;
  `app/` keeps only `MainActivity`. Android behaviour, database file (`hisabbondhu_database`),
  migrations and saved settings/PIN files are unchanged.
- Platform layer (`shared/.../platform`): dates, UUID, NFC, crypto, key-value storage, toast, share.
  Android implementations call the same Java/Android APIs as before.
- iOS: `iosApp/` (SwiftUI shell, Apple Speech bridge, icon, XcodeGen spec) and
  `.github/workflows/build-ios.yml` (cloud Mac build → unsigned .ipa + simulator app).
- Verified here: voice-parser regression tests pass and parser output is byte-identical before/after;
  iOS PBKDF2/SHA-256, number grouping and Base64 match Java exactly.
- See IOS_BUILD.md.
