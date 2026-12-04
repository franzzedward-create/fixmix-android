# Fix&Mix for Android

Your Fix&Mix editor packaged as an Android app for personal install (not for the Play Store).
Everything runs on the phone, offline. Exports are saved to **Pictures/FixMix**.

## Option A: build it on GitHub (no installs, about 5 minutes)

1. Create a new **private** repository on github.com (any name, e.g. `fixmix-android`).
2. Upload everything in this folder to it (on the repo page: Add file > Upload files, drag the whole folder content in, including the `.github` folder).
3. Open the **Actions** tab. The "Build Fix&Mix APK" run starts by itself (or press "Run workflow").
4. When it shows a green check, open the run and download **FixMix-apk** at the bottom. Unzip it to get `app-debug.apk`.

## Option B: Android Studio

1. Install Android Studio, then File > Open and pick this folder.
2. Let it finish syncing (it downloads Gradle and the SDK the first time).
3. Build > Build App Bundle(s) / APK(s) > Build APK(s).
4. The APK is in `app/build/outputs/apk/debug/app-debug.apk`.

## Install on your phone

1. Copy `app-debug.apk` to the phone (Google Drive, USB, Telegram to yourself, anything).
2. Tap it. Android asks to allow installs from that app (Files, Drive, etc.): allow it.
3. Play Protect may warn that the app is from an unknown developer. That is normal for apps you build yourself: choose "Install anyway".

Needs Android 7.0 or newer. To update later, build again and install over the old one.

## What's inside

- `app/src/main/assets/index.html` the editor (same as the web version)
- `app/src/main/assets/tf.min.js`, `esrgan-x2.js` the AI Enhance engine and model, bundled so it works offline
- `app/src/main/java/.../MainActivity.java` full screen WebView, photo picker, and saving exports to your gallery
