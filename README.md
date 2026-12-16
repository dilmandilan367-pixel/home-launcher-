# Liquid Glass Launcher

An Android home-screen launcher prototype with an iOS-inspired Liquid Glass aesthetic.

## Features
- Set it as your Android Home app.
- Automatically lists installed launchable apps and uses their real app icons.
- Dark translucent island-style notification pill with tap-to-expand message preview.
- Simple app dock, clock/date and app search.
- Long-press an app icon to open its Android App info page.
- Native Android app launching with lightweight fade transitions.

## Build
Open this repository in Android Studio (Giraffe or newer), allow Gradle sync, then run the **app** configuration on an Android device or emulator.

Requirements: JDK 17, Android SDK 35, Android Gradle Plugin 8.7.3.

## Enable notifications
After installing, open Android Settings → Apps → Special app access → Device & app notifications (wording varies by Android version) and enable **Liquid Glass notifications**. Android requires the user to grant notification-listener access manually.

## Set as default launcher
Press Home and choose **Liquid Glass**. To switch back, go to Settings → Apps → Default apps → Home app.

## Compatibility and performance
Minimum Android version is Android 8.0 (API 26). The UI is built with platform views and no heavy UI framework dependency. Android controls background process scheduling; this launcher does not claim to overclock the phone, free system RAM continuously, or speed up other apps.

## Current prototype limits
- Notification content is forwarded only after notification-listener access is granted.
- The island preview is visible while this launcher is on screen; Android does not allow a normal launcher to replace system notifications everywhere.
- Wallpaper blur, deep icon theming, gesture navigation customization and per-app animation profiles are planned follow-ups.
