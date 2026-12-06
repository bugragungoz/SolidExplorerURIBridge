# Solid Folder Bridge

[![CI](https://github.com/bugragungoz/SolidExplorerURIBridge/actions/workflows/ci.yml/badge.svg)](https://github.com/bugragungoz/SolidExplorerURIBridge/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/bugragungoz/SolidExplorerURIBridge)](https://github.com/bugragungoz/SolidExplorerURIBridge/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

A ~20 KB Android app with no permissions that makes the "Open folder" buttons of other apps
open the right folder in [Solid Explorer](https://play.google.com/store/apps/details?id=pl.solidexplorer2).

[Türkçe](README.tr.md)

## The problem

Apps such as LocalSend open a folder by sending Android a Storage Access Framework (SAF) URI:

```
content://com.android.externalstorage.documents/tree/primary%3ADownload%2FLocalSend
MIME type: vnd.android.document/directory
```

Solid Explorer accepts this intent but does not navigate to the folder. It does open a plain
path sent as `file:///storage/emulated/0/Download/LocalSend` with the `resource/folder` MIME type.

## How it works

```mermaid
flowchart LR
    A["Any app<br/>“Open folder”"] -- "content://…/tree/primary%3ADownload<br/>vnd.android.document/directory" --> B["Solid Folder Bridge<br/>invisible, finishes at once"]
    B -- "file:///storage/emulated/0/Download<br/>resource/folder" --> C["Solid Explorer"]
```

The bridge is an activity with no window (`Theme.NoDisplay`). It turns the URI into a path with
plain string handling: no disk access, no database, no extra call to Android services. It starts
Solid Explorer and finishes inside `onCreate`, before anything is drawn.

| Incoming URI | Opens |
| --- | --- |
| `…externalstorage.documents/tree/primary%3ADownload` | `/storage/emulated/0/Download` |
| `…/tree/primary%3ADownload/document/primary%3ADownload%2FSub` | `/storage/emulated/0/Download/Sub` |
| `…/document/1A2B-3C4D%3ADCIM` (SD card, USB drive) | `/storage/1A2B-3C4D/DCIM` |
| `…/document/home%3AWork` | `/storage/emulated/0/Documents/Work` |
| `…/root/primary` | `/storage/emulated/0` |
| `…downloads.documents/document/raw%3A%2Fstorage%2F…` | the raw path |
| `file:///storage/emulated/0/Download/` | `/storage/emulated/0/Download` |

It also handles URIs whose slashes are not encoded, and uses the storage of the current user,
so it works in work profiles and for secondary users too.

If a URI is not a local folder (a cloud provider, for example), it is passed to Solid Explorer
unchanged, with the read/write permission the bridge received and nothing more. If Solid Explorer
is not installed, the bridge says so and shows the "Open with" list instead of failing silently.

## Install

1. Download the APK from [Releases](https://github.com/bugragungoz/SolidExplorerURIBridge/releases/latest).
   `SHA256SUMS.txt` next to it lets you check the download.
2. **Coming from version 1.0?** Uninstall it first. Its package name was `com.local.solidbridge`,
   and every 1.0 build was signed with a new random key, so it cannot be updated in place.
3. Open **Solid Folder Bridge** and follow the three steps on screen.

### Setup

The app shows what is set up and what is left to do:

1. **Solid Explorer** must be installed.
2. **Default app for opening folders.** If Solid Explorer (or another app) is the default, the
   bridge never sees the intent. The button opens that app's App info: under **Open by default**
   (Samsung: **Set as default**), clear the defaults. Then tap **Set as default**, choose
   **Solid Folder Bridge** and tap **Always**.
3. **Test** opens your Download folder the same way other apps do. It should appear in
   Solid Explorer.

To undo: *Settings → Apps → Solid Folder Bridge → Open by default → clear defaults*, or
uninstall the app.

## Build

You need JDK 17 or newer and the Android SDK with these packages:

```bash
sdkmanager "build-tools;36.0.0" "platforms;android-36"
```

```bash
./build.sh test
```

```bash
ANDROID_HOME=/path/to/android-sdk ./build.sh
```

The APK is written to `build/SolidFolderBridge-<version>.apk`. A build takes a few seconds.

There is no Gradle: `build.sh` calls the SDK tools directly (`aapt2` → `javac` → `d8` →
`zipalign` → `apksigner`), so the app has no dependencies and every build step is visible in one
short script. `./build.sh test` needs only a JDK.

| Variable | Default | Purpose |
| --- | --- | --- |
| `ANDROID_HOME` / `ANDROID_SDK_ROOT` | none | Android SDK location |
| `BUILD_TOOLS_VERSION` | `36.0.0` | build-tools to use |
| `COMPILE_SDK` | `36` | platform to compile against |
| `KEYSTORE` | none | release keystore. Without it, the standard debug key `~/.android/debug.keystore` is used (created if missing) |
| `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | none, `solidbridge`, store password | for `KEYSTORE` |

## Releases and signing

Android only installs an update if it is signed with the same key as the installed app, so
releases must always use the same key.

**One-time setup.** Create a key and keep a backup of it outside the repository. If it is lost,
users have to uninstall the app to get updates.

```bash
keytool -genkeypair -keystore solidbridge-release.jks -alias solidbridge -keyalg RSA -keysize 4096 -validity 10000
```

Add these repository secrets under *Settings → Secrets and variables → Actions*:

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | output of `base64 -w0 solidbridge-release.jks` (macOS: `base64 -i solidbridge-release.jks`) |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | `solidbridge` |
| `SIGNING_KEY_PASSWORD` | key password (usually the same) |

**Each release.** Raise `versionCode` and `versionName` in `AndroidManifest.xml`, add an entry to
[CHANGELOG.md](CHANGELOG.md), commit, then push a matching tag:

```bash
git tag v2.0.0
```

```bash
git push origin v2.0.0
```

CI checks that the tag matches `versionName`, runs the tests, builds and signs the APK and
publishes a GitHub release with checksums. Without the signing secrets the APK is still built but not
published; upload it to a release by hand instead. Pushes and pull requests are built and tested too; their APKs are available as
workflow artifacts.

## Troubleshooting

- **The folder opens at Solid Explorer's start screen, or at the wrong place.** Open the bridge
  app and check step 2: another app is probably still the default.
- **See what the bridge does.** With USB debugging on:

  ```bash
  adb shell setprop log.tag.SolidBridge DEBUG
  ```

  ```bash
  adb logcat -s SolidBridge
  ```

  Each forwarded folder logs one line: the incoming URI, its MIME type and the resulting path.
  Please include it in [bug reports](https://github.com/bugragungoz/SolidExplorerURIBridge/issues/new/choose).

## Project layout

```
AndroidManifest.xml
build.sh                  build, test and sign without Gradle
src/…/TrampolineActivity  the bridge: receives the intent, forwards it, finishes
src/…/PathResolver        URI → path; plain Java, unit tested on the JVM
src/…/SetupActivity       the screen shown from the launcher
test/…/PathResolverTest   unit tests (./build.sh test)
res/                      layout, strings (English, Turkish), theme, icon
```

## Privacy

The app requests no permissions, has no network access and stores nothing. It only reads the
folder URI it is given and passes it on.

---

Solid Explorer is a product of its respective owner. This project is not affiliated with or
endorsed by its developers.
