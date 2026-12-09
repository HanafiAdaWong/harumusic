    # HaruMusic Android

This is the native Android application module. It is separate from the existing Discord bot and Node.js dashboard.

## Current working scope

- Import audio using Android's document picker; access is granted only to files the user selects.
- Read available title, artist, album, duration, and embedded cover metadata.
- Persist the local library and favorites on-device.
- Play an ordered local queue with previous/next, seek, shuffle, repeat, and background MediaSession notification controls.
- Search the local library; open online searches in the official Spotify or YouTube Music app when available.

Spotify and YouTube playback stays in their official apps. HaruMusic does not stream or download their catalog. In-app online playback, accounts, and remote playlists are not enabled; a separate licensed provider and its API terms are required for those features.

## Build a debug APK

Install JDK 17 and Android SDK Platform 35, then run in PowerShell:

```powershell
cd android
.\gradlew.bat assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it on a connected device with Android platform tools (`adb install -r app/build/outputs/apk/debug/app-debug.apk`) or copy the APK to the phone.
