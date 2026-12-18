# Paper & Ink — Android

Native Android writing notebook with a tactile paper/typewriter-inspired interface.

## Included in this starter release
- Kotlin native Android application (Android 8.0+ / API 26+).
- Paper canvas with Ivory, Sky, Sage and Night palettes.
- Arabic RTL and English typing.
- Local note autosave, note list, create and delete current note.
- Typewriter rail and capsule color presets.
- Lamp effect toggle, subtle key-click feedback and character counter.
- Share note text using Android's share sheet.
- GitHub Actions builds a debug APK and publishes the stable `android-latest` release asset.

## Build
GitHub Actions uses JDK 17, Gradle 8.9 and Android Gradle Plugin 8.7.3.
With Gradle installed locally, run:
```bash
gradle assembleDebug
```
APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Download
https://github.com/sofbflt-cloud/my-app/releases/tag/android-latest

## Important
This is an independent implementation, not a port of Apple's binary or proprietary source/assets. Notes are stored locally on the device. This starter release does not include iCloud, cloud sync, paid in-app purchases, PDF export, or the complete proprietary customization catalog. Export important writing through Share before uninstalling.
