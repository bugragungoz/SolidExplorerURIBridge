# Solid Folder Bridge

Solid Explorer does not open the Storage Access Framework folder URIs that some apps send
(for example LocalSend's "Open folder": `content://com.android.externalstorage.documents/tree/...`).

This tiny Android app, which needs no permissions, receives that intent, turns the URI into a real
path (`/storage/emulated/0/...`) and forwards it to Solid Explorer as `file://` with the
`resource/folder` MIME type.

Supports internal storage, SD cards and USB drives. Android 8.0+.

Download the APK from [Releases](../../releases/latest).

Solid Explorer is a product of its owner; this project is not affiliated with it.
