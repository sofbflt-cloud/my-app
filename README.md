# Paper & Ink for Android

An independent native Android writing studio inspired by tactile paper, vintage typewriters and quiet letter-writing tools.

## Version 1.1.0
- Paper desk with textured fibres, soft edge shading, curved-paper treatment, ruled mode and embossed mark.
- Typewriter rail with metallic finish options, detailed capsule styling, charm and a warm lamp beam.
- Arabic RTL and English writing.
- Persistent paper, ink, font-size, margin, capsule, rail, lamp and sound preferences.
- Note Box with search, monthly grouping, named dividers, filing, and Recently Deleted restore/permanent-delete actions.
- Automatic local saving.
- Studio controls for paper, imperfect ink character and darkness, capsule, rail, warmth/intensity of lamp, key sounds, marks and charms.
- Export a full JSON backup, restore a backup, export TXT and create print-ready PDF pages.
- GitHub Actions automatically builds APK and replaces the `android-latest` release asset on each main-branch push.

## Build
JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3.
```bash
gradle assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

## Download
[Latest APK](https://github.com/sofbflt-cloud/my-app/releases/download/android-latest/app-debug.apk)

## Data and compatibility
Minimum Android API: 26 (Android 8.0). Notes and preferences are stored locally on the device. Use Studio → Backup & restore to move writing between devices. Cloud sync is not included in this release; iCloud is an Apple service and is not available on Android.

## Brand and assets
This is an independent implementation. It does not reuse Platen's source code, private assets, or paid content.
