# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

## [2.0.0] - 2026-12-06

### Changed

- **Package name is now `io.github.bugragungoz.solidbridge`.** Uninstall 1.0 before installing.
- Releases are signed with one stable key, so future versions install as updates. Every 1.0 build
  was signed with a new random key.
- Targets Android 16 (API 36). Still runs on Android 8.0 and newer.

### Added

- Setup screen in the launcher (Material 3 look, wallpaper colors on Android 12+): shows whether Solid Explorer is installed and which app opens
  folders, links to the right settings page and has a one-tap test.
- Turkish translation.
- App icon (adaptive, with an Android 13+ themed icon).
- More folder URIs: SD cards and USB drives, the Documents ("home") root, `root/` URIs, the
  Downloads provider (`raw:` ids) and URIs whose slashes are not encoded.
- `inode/directory` MIME type.
- If Solid Explorer is missing, a message and the "Open with" list instead of failing silently.
- Opt-in debug logging (`adb shell setprop log.tag.SolidBridge DEBUG`).
- Unit tests, run in CI with every push and pull request.

### Fixed

- `tree/…/document/…` URIs could open the top folder instead of the requested subfolder. The
  check relied on a PackageManager query that Android 11+ package visibility can hide.
- Work profiles and secondary users were sent to user 0's storage (`/storage/emulated/0`).
- URIs from other providers were forwarded with a read permission the bridge might not hold,
  which throws a `SecurityException`, so nothing opened. Only the permissions actually received
  are passed on now.
- When called with `FLAG_ACTIVITY_NEW_TASK`, the bridge no longer brings its own task (the setup
  screen) to the front.
- CI built against whatever platform the runner had, including betas
  (`android-37.2-beta3`). Build tools and platform are now pinned.

### Performance

- No PackageManager call on the launch path: the URI is turned into a path with string handling
  only (`DocumentsContract.isDocumentUri` queried all content providers on every launch).
- StrictMode is relaxed only for the one `startActivity` call and restored afterwards, instead of
  being switched off for the whole process.
- `d8 --release` (no debug info), unused `R` classes left out of the dex, no v1 (JAR) signature.

## [1.0] - 2026-12-05

- First version: forwards `com.android.externalstorage.documents` folder URIs to Solid Explorer
  as `file://` paths.

[2.0.0]: https://github.com/bugragungoz/SolidExplorerURIBridge/compare/v1.0...v2.0.0
[1.0]: https://github.com/bugragungoz/SolidExplorerURIBridge/releases/tag/v1.0
