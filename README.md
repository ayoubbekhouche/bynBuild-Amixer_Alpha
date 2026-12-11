# Amixer
Volume control app powered by Shizuku. Arabic / English, dark mode, Android 17 style volume panel, per-app volume.

- The panel shows the real audio output (phone speaker or the connected headphones) and remembers per-app levels separately for each.
- Per-app volume only touches media players (music/video/games). Calls, alarms, ringtones and notification sounds are never changed.
- Calls, alarms and notifications cannot be dragged to silence; ring goes to vibrate instead, and Notification is disabled while ring is muted.
- Android's safe-volume protection for headphones is never bypassed.

Build: push to GitHub and run the "Build Amixer APK" workflow (or `gradle assembleDebug`).
The APK is signed with signing/debug.keystore so every new build installs over the previous one.

Setup: install Shizuku, start it, open Amixer > Permissions > "Grant all permissions".
