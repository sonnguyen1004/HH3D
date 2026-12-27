# Google Account Picker Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Pick a device Google account and open the source's Google sign-in with the email prefilled; make sign-out complete.

**Architecture:** A pure function rewrites Google's authorization URL; a small object owns WebView login cookies; the sign-in sheet launches the system picker.

**Tech Stack:** Kotlin, Compose activity results, `AccountManager.newChooseAccountIntent`, `CookieManager`, Robolectric. No new dependency.

**Spec:** docs/superpowers/specs/2026-12-28-google-account-picker-design.md

## Global Constraints
- minSdk 24; no new permission; the email is never logged, stored or sent to the source.

## Review Focus
- Lookalike host (`accounts.google.com.evil.com`) or the source itself: email never added.
- Email containing `+`: percent-encoded.
- URL that already has `login_hint`, or a later Google page: unchanged.
- Picking account B while account A's source cookie remains: A's cookie is gone, the anti-bot cookie stays.
- Picker cancelled: sheet stays; Activity recreated behind the picker: sheet comes back.

### Task 1: Account hint
**Files:** Create `app/src/main/java/com/example/data/web/GoogleAccountHint.kt`; Test `app/src/test/java/com/example/data/GoogleAccountHintTest.kt`
**Interfaces:** Produces `GoogleAccountHint.apply(url: String, email: String): String?` (null = leave the URL alone)
- [x] Failing test, implement, pass

### Task 2: Login cookies
**Files:** Create `app/src/main/java/com/example/data/web/WebLoginCookies.kt`; Modify `MainAppViewModel.logoutWebAccount`; Test `app/src/test/java/com/example/data/WebLoginCookiesTest.kt`
**Interfaces:** Produces `WebLoginCookies.clearAll()` and `WebLoginCookies.expireSourceLogin(origin: String)`
- [x] Failing test, implement, pass

### Task 3: Picker in the sign-in sheet
**Files:** Modify `ui/components/Hh3dWebAuthSheet.kt`, `MainActivity.kt`
**Interfaces:** Consumes tasks 1 and 2; `WebGoogleOAuthDialog` gains `accountEmail: String?`
- [x] Implement; build release with R8; run every unit test; check picker, cancel and prefilled email on the Redmi
