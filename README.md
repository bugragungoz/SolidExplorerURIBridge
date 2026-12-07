# Solid Folder Bridge

Solid Explorer does not open the Storage Access Framework folder URIs that some apps send
(for example LocalSend's "Open folder": `content://com.android.externalstorage.documents/tree/...`).

This tiny Android app, which needs no permissions, receives that intent, turns the URI into a real
path (`/storage/emulated/0/...`) and forwards it to Solid Explorer as `file://` with the
`resource/folder` MIME type.

Supports internal storage, SD cards and USB drives. Android 8.0+.

## Setup

1. Download the APK from [Releases](../../releases/latest) and install it. Coming from 1.0? Uninstall it first.
2. Open the app. It shows whether Solid Explorer is installed and which app currently opens folders.
3. If another app (Solid Explorer included) is the default, the button opens its App info; clear its defaults there.
4. Tap **Set as default**, choose **Solid Folder Bridge**, then **Always**. Nothing opens at this point.
5. Tap **Test** to check that your Download folder opens in Solid Explorer.

To undo: Settings > Apps > Solid Folder Bridge > Open by default > clear defaults.

Solid Explorer is a product of its owner; this project is not affiliated with it.
