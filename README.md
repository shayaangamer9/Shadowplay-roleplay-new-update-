# Shadowplay-roleplay-new-update-

**Shadowplay Launcher** — a complete Android launcher app built from source.

- Shows all installed apps in a searchable grid (tap to launch)
- Can be set as the Android **Home** launcher (HOME / LAUNCHER intent)
- **⬇ Get Shadowplay Pack** button downloads `Shadowplay_fixed by mitchel.zip`
  from Google Drive and extracts it on-device to
  `Android/data/com.shadowplay.roleplay.launcher/files/shadowplay_pack/extracted/`

## Get the APK (easiest — GitHub Actions builds it for you)

1. Push this repo (or open the **Actions** tab on GitHub).
2. Run / wait for the **Build APK** workflow (`build-apk.yml`) — it compiles
   the app on a GitHub runner with JDK 17 + Android SDK 34.
3. Open the workflow run → **Artifacts** → download
   `Shadowplay-Launcher-APK` → unzip → install `Shadowplay-Launcher.apk`
   on your phone (allow "Install unknown apps" for your browser/files app).

The APK is signed with the debug key, so it installs directly. For Play
Store publishing, replace it with your own release keystore in
`app/build.gradle`.

## Build locally

Requirements: JDK 17, Android SDK 34.

```bash
gradle wrapper --gradle-version 8.2   # if gradle/wrapper/gradle-wrapper.jar is missing
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk  (signed, installs directly)
```

Or just open the project in Android Studio and press **Run**.

## Project layout

```
app/src/main/
├── AndroidManifest.xml                       # HOME/LAUNCHER launcher activity
└── java/com/shadowplay/roleplay/launcher/
    ├── MainActivity.java                     # app grid, search, pack download button
    ├── AppModel.java                         # one installed app (label/icon/intent)
    ├── AppListAdapter.java                   # RecyclerView adapter for the grid
    └── PackDownloader.java                   # Drive download + zip extraction
```

The pack URL lives in `MainActivity.PACK_URL` — change it there to point at
a different file.
