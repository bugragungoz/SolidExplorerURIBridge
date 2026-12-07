package io.github.bugragungoz.solidbridge;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.StrictMode;
import android.provider.DocumentsContract;
import android.util.Log;
import android.widget.Toast;

import java.io.File;

/**
 * Invisible activity that receives "open folder" intents and forwards them to Solid Explorer.
 *
 * <p>Solid Explorer does not open Storage Access Framework folder URIs such as
 * {@code content://com.android.externalstorage.documents/tree/primary%3ADownload} correctly, but
 * it does open {@code file://} paths sent with the {@code resource/folder} MIME type. This
 * activity translates the former into the latter and finishes before it is ever drawn.
 *
 * <p>To see what it does: {@code adb shell setprop log.tag.SolidBridge DEBUG}, then
 * {@code adb logcat -s SolidBridge}.
 */
public final class TrampolineActivity extends Activity {

    static final String TAG = "SolidBridge";
    static final String SOLID_PACKAGE = "pl.solidexplorer2";
    static final String MIME_RESOURCE_FOLDER = "resource/folder";

    /**
     * Set by the setup screen on the intent that makes Android show its app chooser. Picking
     * the bridge there only stores the default: nothing must be opened, the user checks it
     * with the test button.
     */
    static final String EXTRA_SETUP_ONLY = "io.github.bugragungoz.solidbridge.SETUP_ONLY";

    private static final int GRANT_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION
            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            forward(getIntent());
        } finally {
            // Theme.NoDisplay requires finishing before onResume(), whatever happened above.
            finish();
        }
    }

    private void forward(Intent incoming) {
        Uri uri = incoming == null ? null : incoming.getData();
        if (uri == null || incoming.getBooleanExtra(EXTRA_SETUP_ONLY, false)) {
            return;
        }

        String path = PathResolver.resolve(uri.getScheme(), uri.getAuthority(), uri.getPath(),
                uri.getPathSegments(), primaryStorageRoot());
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, uri + " (" + incoming.getType() + ") -> " + path);
        }

        // 1. The fix: hand Solid Explorer a real path it understands.
        if (path != null && start(solidIntent(Uri.fromFile(new File(path)), MIME_RESOURCE_FOLDER, 0))) {
            return;
        }

        // 2. Not a local folder (another provider): pass the URI through unchanged. Only re-grant
        //    the permissions we were given; asking for more would throw a SecurityException.
        String type = incoming.getType() != null
                ? incoming.getType() : DocumentsContract.Document.MIME_TYPE_DIR;
        int grants = incoming.getFlags() & GRANT_FLAGS;
        if (start(solidIntent(uri, type, grants))) {
            return;
        }

        // 3. Solid Explorer missing or refusing: let the user pick another app rather than
        //    failing silently. Exclude ourselves so the chooser cannot loop back here.
        boolean solidInstalled = isInstalled(SOLID_PACKAGE);
        Toast.makeText(getApplicationContext(),
                solidInstalled ? R.string.error_launch_failed : R.string.error_solid_missing,
                Toast.LENGTH_LONG).show();
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(grants);
        Intent chooser = Intent.createChooser(view, getText(R.string.chooser_title))
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
                        new ComponentName[] {new ComponentName(this, TrampolineActivity.class)})
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        start(chooser);
    }

    private static Intent solidIntent(Uri data, String type, int extraFlags) {
        return new Intent(Intent.ACTION_VIEW)
                .setDataAndType(data, type)
                .setPackage(SOLID_PACKAGE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | extraFlags);
    }

    /** Starts {@code target}; returns false instead of throwing if nothing could handle it. */
    private boolean start(Intent target) {
        // Since Android 7, passing a file:// URI to another app throws FileUriExposedException
        // through StrictMode. Relax the VM policy for this one call only, then restore it.
        StrictMode.VmPolicy saved = StrictMode.getVmPolicy();
        StrictMode.setVmPolicy(StrictMode.VmPolicy.LAX);
        try {
            startActivity(target);
            return true;
        } catch (RuntimeException e) { // ActivityNotFoundException, SecurityException, ...
            Log.w(TAG, "Could not start " + target, e);
            return false;
        } finally {
            StrictMode.setVmPolicy(saved);
        }
    }

    private boolean isInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** {@code /storage/emulated/<user>}: correct for secondary users and work profiles too. */
    @SuppressWarnings("deprecation")
    private static String primaryStorageRoot() {
        return Environment.getExternalStorageDirectory().getAbsolutePath();
    }
}
