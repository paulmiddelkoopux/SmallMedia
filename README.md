# Yoti

An offline, toddler-proof Android player. Tap an NFC card to hear a story or song, or to look through a photo album. The build plan lives in the project's "Yoti build plan" doc.

## Status

Phases 1 and 2 of the plan: the data model, folder indexer, playback service, card input, and the Child Mode screens. Parent Admin and pairing (Phase 4) and kiosk lockdown (Phase 5) come later. The device check (Phase 3) runs when the phone and cards arrive.

## Build

Requires Android Studio (or JDK 17 plus the Android SDK, platform 35).

```bash
./gradlew testDebugUnitTest assembleDebug
```

Every push and pull request is built and tested on GitHub Actions. The debug APK is attached to each run as `yoti-debug-apk`.

## Trying it without cards

1. Put a few folders on the phone or emulator, for example in `Download/ToddlerMedia/`:
   ```
   ToddlerMedia/
     Nijntje_Verhaaltjes/   01.mp3, 02.mp3, cover.jpg
     Familie_Album/         01_Mama.jpg, 01_Mama.txt, 02_Opa.jpg
     Dieren_Geluiden/       01_Koe.jpg, 01_Koe.mp3, 01_Koe.txt
   ```
   On the emulator, drag files onto the window or use `adb push`.
2. Install the debug build and open Yoti. You'll see the warm pulsing Ready screen.
3. Hold the bottom-right corner for 2 seconds to open the test panel (debug builds only).
4. Tap **Choose folder** and pick `ToddlerMedia`. Yoti indexes every subfolder.
5. Tap **Tap as card** on a folder. It goes through the same path as a real card: debounce, chime, playback.
6. With a real phone and card: tap an unknown card, open the test panel, and use **Link card** on a folder.

## Folder rules

- A folder with any photo (`jpg`, `jpeg`, `png`, `webp`, `heic`, `heif`) is a photo album. A photo's same-name `.txt` is its caption and its same-name audio is its sound. Other audio in the folder plays in the background.
- Otherwise a folder with audio (`mp3`, `m4a`, `ogg`, `opus`, `wav`) is an audio folder.
- `cover.jpg` or `folder.jpg` is cover art, never a photo.
- Hidden files, `Thumbs.db` and `desktop.ini` are skipped; subfolders are ignored.
- Names are cleaned for display: `01_Mama.jpg` shows as "Mama".
- In an audio folder the screen shows the name of the song that is playing, and changes with each track: `03_Hoor Wind Waait Door de Bomen.mp3` shows as "Hoor Wind Waait Door de Bomen".
- In a photo album the screen shows the photo's caption, or its cleaned name when it has none.
- Under that name, in smaller softer text, the screen shows the folder name and the position ("Sinterklaas Liedjes · 3 / 12"). When a file name is only a number (`01.mp3`, `02.jpg`), the folder name becomes the main title instead.

## Privacy and safety

- No `INTERNET` permission. The build fails if a library adds it.
- Media files, signing keys and keystores are ignored by git.
