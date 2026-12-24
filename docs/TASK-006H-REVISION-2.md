# Task 006H Revision 2 — Login/Auth Marker in Any Path Segment

Baseline: `58d1fe32b0cd959993fdf0af5fe1f04a1d8757ee` (main, verified head before push).

## Audit finding

`BookmarkRules.sanitizedUrl()` only checked the first normalized path
segment for login/auth markers, so paths such as `/foo/login`,
`/chat/auth`, `/account/oauth/callback`, and `/chat/%6cogin` could pass.

## Fix

- `sanitizedUrl()` now checks **every** normalized path segment.
- A segment equal to `login`, `signin`, `sign-in`, `auth`, or `oauth`
  (including `marker-…` / `marker_…` variants, case-insensitive, after
  the Revision 1 normalization that decodes percent-encoding) is
  rejected wherever it appears.
- Ordinary chat URLs such as `/chat/abc` remain accepted.

## Tests

- New unit test `markerLoginAuthDiSegmenManaPunDitolak` covers the four
  audit examples plus signin/sign-in/encoded-auth/oauth variants and
  confirms `/chat/abc` (and `/chat/author`) still pass.
- assembleDebug, lintDebug, compileDebugUnitTestKotlin, and the full
  unit suite run before push; results in the handoff report.

No feature, database, encryption, UI, or user-flow changes. Task 007
not started; no APK distributed.
