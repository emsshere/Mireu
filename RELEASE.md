# Mireu B-1.0.8 — Stability & Customization Update

Android version 1.0.8 (89). This public release includes the improvements from private builds through 1.0.7 (88), plus a version increment for testing in-app updates.

## New features and interface

- Customizable small Discord activity badges for Nuvio, Stremio, Mihon, YouTube and Roblox. YouTube badges appear during confirmed playback.
- Tap artwork, the small badge or custom buttons directly in the Presence editor to edit them.
- Compact activity-type selector and improved presence editor spacing.
- Choose Nuvio Standard or Enhanced by tapping Nuvio in the Apps tab while sharing is off.

## Mihon

- Improved browsing, manga detail and reader detection, including optional Shizuku-assisted browsing detection.
- Improved manga title recognition so synopsis text is not mistaken for a title.
- More responsive page updates and recovery during temporary accessibility gaps.
- Improved cover matching, retries and chapter-list artwork and badges, including GieGie publisher covers.
- Existing Hide NSFW controls remain in place.

## YouTube

- Faster thumbnail matching when switching videos, with lookup starting during playback confirmation.
- Reduced missing-ID cache time from four seconds to 300 milliseconds.
- Improved background autoplay scheduling and reuse of verified video matches.
- Added thumbnail timing diagnostics in the activity view. Discord controls final image display time.

## Roblox

- Fixed the missing default small badge during detected gameplay.
- Shizuku-assisted automatic experience detection continues to support game names, artwork and links.

## Installation and permissions

- Android 9+ on ARM64. Download **Mireu.apk** from this release.
- Existing official installations can update in place using the same signing certificate. Open Settings → Check for updates.
- Start [Shizuku](https://shizuku.rikka.app/guide/setup/) and authorize Mireu for automatic Roblox experience detection and improved Mihon detection. Standard Mihon detection can operate without Shizuku.
- Grant notification, usage and accessibility access as requested by the selected app.

Mireu remains beta software. Some activity or artwork may be unavailable depending on the supported app and network. Report issues with your device, Android version and reproduction steps.
