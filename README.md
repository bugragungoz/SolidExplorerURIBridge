# Solid Folder Bridge

Minimal zero-dependency Android trampoline app that intercepts external SAF directory intents (`vnd.android.document/directory`, `resource/folder`), converts `com.android.externalstorage.documents` Tree/Document URIs to real `/storage/...` paths, and forwards them to Solid Explorer (`pl.solidexplorer2`) as `file://` + `resource/folder`.

## Build via GitHub Actions (No Local Android Studio Required)

1. Create a new repository on GitHub (private or public).
2. Push the contents of this archive to the repository.
3. Open the **Actions** tab on GitHub and wait ~20 seconds for **Build SolidFolderBridge APK** to finish.
4. Download `SolidFolderBridge-APK` from the workflow artifacts and install `SolidFolderBridge.apk` on the device.

## Setup on Device

1. If Solid Explorer is currently set as default for folder intents, clear its defaults in **Settings > Apps > Solid Explorer > Set as default > Clear defaults**.
2. Trigger **Open folder** from LocalSend (or another app).
3. Select **Solid Folder Bridge** and choose **Always**.
