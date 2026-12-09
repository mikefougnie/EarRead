# EarRead

An Android app prototype that reads incoming message notifications aloud through connected Bluetooth or wired headphones.

## Current prototype
- Detects connected Bluetooth and wired audio output devices.
- Reads text exposed in supported app notifications using Android TextToSpeech.
- Requests transient audio focus so music apps can duck during speech.
- Attempts to stop speech when a headset media play/pause or hook button event is delivered to EarRead.
- Requires the user to enable Android Notification Access.

## Build
Pushes to `main` and manual workflow dispatches build a debug APK with GitHub Actions. Download the `EarRead-debug-apk` artifact from the workflow run.

## Important limitations
- Notification access can expose message content from apps the user has allowed. EarRead processes notification text locally and does not upload it.
- Notification formats vary by messaging app; some apps hide message previews or group multiple messages.
- Android and individual earbuds decide where media-button events are routed. Some earbuds may send play/pause to the music app instead of EarRead, so the stop-button behavior needs device testing.
- The current build is a prototype. Contact selection, duplicate-notification handling, call suppression, robust playback cleanup, and a release-signed APK still need implementation and testing.
