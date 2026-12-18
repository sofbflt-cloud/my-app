# Paper & Ink for Android

A native Android writing studio inspired by the Platen iPhone writing experience. This is an independent Android implementation with original drawing, typewriter audio, paper effects and export tools.

## Android version 1.3.19

### Writing screen
- Sparse back / character-count / share header.
- Folded glass quick-tool button which expands into the writing palette.
- Warm paper desk with textured page, curved top edge, ink colours and optional lines.
- Typewriter rail with cursor following, moving hammer strike animation and three generated key-sound profiles.
- Night lamp with adjustable warmth, intensity and beam width.
- Per-character ink variation, correction marks and optional haptic feedback.
- Arabic RTL and Latin writing, with an 8,000-character Studio editor.

### Studio collections
- Paper surfaces and page layout presets.
- Capsule colour collection, metal rail finishes and 19 selectable charms.
- Nine paper marks, four margin gardens and movable photo stamps.
- Searchable settings panel.
- Box with search, monthly grouping, named dividers and Recently Deleted.
- Local autosave and multiple notes.

### Export
- Share the letter as text.
- Share clean paper-only PNG pages, split and numbered when the letter spans multiple pages.
- Print-ready multi-page PDF with page numbers (A4, US Letter and A5).
- Full JSON backup and restore.

## Build

- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Minimum Android: API 26

```bash
gradle --no-daemon assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Download

[Latest Android APK](https://github.com/sofbflt-cloud/my-app/releases/download/android-latest/app-debug.apk)

## Notes

- Notes and preferences are stored locally on the device.
- JSON backup / restore is available to move writing between devices.
- iCloud is an Apple-only service and is not used on Android. This version does not claim automatic cloud sync.
- The original Platen source code, paid asset packs and proprietary recordings are not included. Visuals and typewriter sounds in this Android implementation are created independently.
- The Android system keyboard is used; emoji layout and keycaps are controlled by the keyboard installed on the device.
