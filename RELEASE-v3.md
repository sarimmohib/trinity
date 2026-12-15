# Trinity 3.0 experimental

A full interface redesign. Every main screen is rebuilt on the same warm-paper surface with a single green accent, larger touch targets and monospaced metadata.

## Screens

- **Dialer** — favourites carousel, large number field, one-handed keypad anchored to the bottom, live T9 matching across names and numbers.
- **Recents** — filter pills for all, missed, spam/blocked and outgoing calls; grouped by day; call back or open the full entry.
- **Contacts** — real contact count, starred favourites, flat A–Z list with a scrub rail, search, call action and contact detail.
- **Messages** — All / Unread / Scheduled / Quarantined filters, compose action and the real quarantine state.
- **Thread** — day separators, inbound/outbound bubbles, scheduled and held message cards, composer.
- **Trinity Shield** — live blocked totals, rule counts, working toggles, held texts and the local-only notice.
- **In-call** — full-screen surface with mute, audio route, keypad, hold, add call and message actions.
- **Settings** — matching cards for roles, blocking, screening, messaging, backup, appearance and startup.

## Data

No seeded rows, fake contacts, sample messages or placeholder counters. Every list, number and label is read from the device's contacts, call log, SMS provider and the app's own rule store.

## Install

Requires Android 8.0 (API 26) or newer. This build is signed with the development key, so uninstall any previous Trinity build before installing if the signature differs.

## Tested

- 39/39 UI regression checks passed across three cold-start rounds on Android 13 (x86_64): dialer, T9 match, backspace, recents, contacts, messages and Shield.
- Release APK verified with `apksigner`; version `3.0.0-experimental` (17).
- Telephony and SMS paths could not be exercised on the test image because it has no SIM or SMS provider; those screens read the real providers and need a SIM-equipped phone for final verification.
