# Shadowplay-roleplay-new-update-

**Shadowplay Launcher** — a complete Android launcher app built from source,
signed with the **Shadowplay Studio** signature.

- Shows all installed apps in a searchable grid (tap to launch)
- Can be set as the Android **Home** launcher (HOME / LAUNCHER intent)
- **⬇ Get Shadowplay Pack** button extracts the **full pack bundled inside
  the APK** (~115 MB, works offline — no download) on-device to
  `Android/data/com.shadowplay.roleplay.launcher/files/shadowplay_pack/extracted/`.
  The pack is the extracted contents of `Shadowplay_fixed by mitchel.zip`
  (92,393,469 bytes on Google Drive); CI embeds it into
  `assets/shadowplay_pack/` at build time. That is why the release APK is
  ~115 MB, not ~2 MB (a bare launcher build without the pack is ~2 MB).

## ⬇ Direct download (signed release APK)

Every push builds the signed release APK in GitHub Actions and publishes it
as a GitHub Release asset — this link always gives the latest build file
directly (no zip, no login):

**https://github.com/shayaangamer9/Shadowplay-roleplay-new-update-/releases/download/v1/app-release.apk**

Install: download the APK → allow *"Install unknown apps"* for your browser →
open it → Install. Then open **Shadowplay Launcher** and tap
**⬇ Get Shadowplay Pack**.

## Build it yourself (mandatory order)

```bash
./build_native.sh          # mandatory: native build + marker (Gradle blocks without it)
./gradlew assembleRelease  # signed APK → app/build/outputs/apk/release/app-release.apk
```

`build_native.sh` stamps the `.native-built` marker; the root `build.gradle`
refuses to run *any* Gradle task until that marker exists. Run the script
first, every time you clean the project.

Requirements: JDK 17, Android SDK 34. If `gradle/wrapper/gradle-wrapper.jar`
is missing, run `gradle wrapper --gradle-version 8.2` once (after
`./build_native.sh`).

> **Note:** a plain local `./gradlew assembleRelease` produces the ~2 MB
> launcher-only APK (the app then downloads the pack from Drive on first
> tap). The ~115 MB full APK comes from GitHub Actions, which downloads the
> Drive zip, verifies its MD5 (`c0e948b80c19217181c9eacac10352d6`), and
> embeds the extracted pack as assets before building. To reproduce locally:
> unzip the pack into `app/src/main/assets/shadowplay_pack/` first.

## Shadowplay Studio signature

Release builds are signed with a PKCS12 keystore whose certificate is
`CN=Shadowplay Studio, OU=Shadowplay Studio, O=Shadowplay Studio,
L=Bengaluru, ST=Karnataka, C=IN` (`app/build.gradle`, alias
`shadowplay-studio`).

- The keystore is **never committed** to this public repo (`.gitignore`
  blocks `*.keystore`).
- In CI, if the `SHADOWPLAY_KEYSTORE_BASE64` secret exists it is restored to
  `shadowplay-studio.keystore` and used — giving the **same signature on
  every build**. Without the secret, the workflow generates a fresh
  Shadowplay Studio keystore for that run (still a properly signed,
  installable release APK; you may need to uninstall a previous build first
  because the fingerprint differs).
- To make the signature stable, generate your own keystore once and add it
  as Actions secrets (Settings → Secrets and variables → Actions):

  ```bash
  keytool -genkeypair -v -keystore shadowplay-studio.keystore \
    -alias shadowplay-studio -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass shadowplay -keypass shadowplay -storetype PKCS12 \
    -dname "CN=Shadowplay Studio, OU=Shadowplay Studio, O=Shadowplay Studio, L=Bengaluru, ST=Karnataka, C=IN"
  gh secret set SHADOWPLAY_KEYSTORE_BASE64 < <(base64 -w0 shadowplay-studio.keystore)
  gh secret set SHADOWPLAY_KEYSTORE_PASSWORD --body shadowplay
  gh secret set SHADOWPLAY_KEY_PASSWORD     --body shadowplay
  gh secret set SHADOWPLAY_KEY_ALIAS        --body shadowplay-studio
  ```

  Keep the generated `shadowplay-studio.keystore` file safe — anyone holding
  it can sign apps with the Shadowplay Studio signature.

## Project layout

```
build_native.sh                               # mandatory native build + marker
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
