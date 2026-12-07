package io.github.bugragungoz.solidbridge;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Launcher screen: shows whether the bridge is set up and walks the user through the two steps
 * Android needs (clear the old default, pick the bridge with "Always"). Not involved in the
 * forwarding itself, so it costs nothing when a folder is opened.
 */
public final class SetupActivity extends Activity implements View.OnClickListener {

    private TextView solidStatus;
    private ImageView solidIcon;
    private ImageView defaultIcon;
    private Button solidAction;
    private TextView defaultStatus;
    private TextView defaultHint;
    private Button defaultAction;

    /** Package whose defaults must be cleared before the bridge can become the default. */
    private String blockingPackage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);

        solidStatus = findViewById(R.id.solid_status);
        solidIcon = findViewById(R.id.solid_icon);
        defaultIcon = findViewById(R.id.default_icon);
        solidAction = findViewById(R.id.solid_action);
        defaultStatus = findViewById(R.id.default_status);
        defaultHint = findViewById(R.id.default_hint);
        defaultAction = findViewById(R.id.default_action);

        solidAction.setOnClickListener(this);
        defaultAction.setOnClickListener(this);
        findViewById(R.id.test_action).setOnClickListener(this);

        TextView version = findViewById(R.id.version);
        version.setText(getString(R.string.version_format, versionName(getPackageName())));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh(); // the user may come back from Settings or from the app chooser
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.solid_action) {
            openStorePage(TrampolineActivity.SOLID_PACKAGE);
        } else if (id == R.id.default_action && blockingPackage != null) {
            openAppInfo(blockingPackage);
        } else if (id == R.id.default_action) {
            // Android shows the app chooser; "Always" makes the bridge the default. The setup
            // flag stops the bridge from also opening the folder: testing is up to the user.
            launch(sampleFolderIntent().putExtra(TrampolineActivity.EXTRA_SETUP_ONLY, true));
        } else {
            // End-to-end test through the bridge into Solid Explorer.
            launch(sampleFolderIntent());
        }
    }

    private void refresh() {
        PackageManager pm = getPackageManager();

        String solidVersion = versionName(TrampolineActivity.SOLID_PACKAGE);
        if (solidVersion != null) {
            setStatus(solidStatus, solidIcon, getString(R.string.status_solid_installed, solidVersion),
                    State.OK);
            solidAction.setVisibility(View.GONE);
        } else {
            setStatus(solidStatus, solidIcon, getString(R.string.status_solid_missing), State.ERROR);
            solidAction.setVisibility(View.VISIBLE);
        }

        String defaultPackage = defaultHandler(pm, sampleFolderIntent());
        blockingPackage = null;
        if (getPackageName().equals(defaultPackage)) {
            setStatus(defaultStatus, defaultIcon, getString(R.string.status_default_bridge), State.OK);
            defaultHint.setVisibility(View.GONE);
            defaultAction.setVisibility(View.GONE);
        } else if (defaultPackage == null) {
            setStatus(defaultStatus, defaultIcon, getString(R.string.status_default_none), State.WARNING);
            defaultHint.setText(R.string.hint_set_default);
            defaultHint.setVisibility(View.VISIBLE);
            defaultAction.setText(R.string.action_set_default);
            defaultAction.setVisibility(View.VISIBLE);
        } else {
            blockingPackage = defaultPackage;
            CharSequence label = appLabel(pm, defaultPackage);
            setStatus(defaultStatus, defaultIcon, getString(R.string.status_default_other, label),
                    State.ERROR);
            defaultHint.setText(R.string.hint_clear_defaults);
            defaultHint.setVisibility(View.VISIBLE);
            defaultAction.setText(getString(R.string.action_clear_defaults, label));
            defaultAction.setVisibility(View.VISIBLE);
        }
    }

    private enum State {
        OK(R.drawable.ic_status_ok, R.color.m3_primary),
        WARNING(R.drawable.ic_status_warning, R.color.m3_tertiary),
        ERROR(R.drawable.ic_status_error, R.color.m3_error);

        final int icon;
        final int color;

        State(int icon, int color) {
            this.icon = icon;
            this.color = color;
        }
    }

    private void setStatus(TextView text, ImageView icon, String message, State state) {
        text.setText(message);
        icon.setImageResource(state.icon);
        icon.setImageTintList(ColorStateList.valueOf(getColor(state.color)));
    }

    /** A folder that exists on every device, addressed the way other apps address folders. */
    private static Intent sampleFolderIntent() {
        Uri uri = DocumentsContract.buildDocumentUri(PathResolver.AUTHORITY_EXTERNAL_STORAGE,
                "primary:" + Environment.DIRECTORY_DOWNLOADS);
        return new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR);
    }

    /**
     * Returns the package that opens {@code intent} without asking, or {@code null} if Android
     * would show the app chooser. resolveActivity() returns the system chooser itself in that
     * case, which is never among the real candidates.
     */
    private static String defaultHandler(PackageManager pm, Intent intent) {
        ResolveInfo best = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (best == null || best.activityInfo == null) {
            return null;
        }
        ActivityInfo chosen = best.activityInfo;
        for (ResolveInfo candidate : pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)) {
            ActivityInfo info = candidate.activityInfo;
            if (info != null && info.packageName.equals(chosen.packageName)
                    && info.name.equals(chosen.name)) {
                return chosen.packageName;
            }
        }
        return null;
    }

    private String versionName(String packageName) {
        try {
            String name = getPackageManager().getPackageInfo(packageName, 0).versionName;
            return name != null ? name : "?";
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static CharSequence appLabel(PackageManager pm, String packageName) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0));
        } catch (PackageManager.NameNotFoundException e) {
            return packageName;
        }
    }

    /**
     * App info is the one settings page every vendor has; the "Open by default" / "Set as
     * default" entry with the "Clear defaults" button lives there.
     */
    private void openAppInfo(String packageName) {
        launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)));
    }

    private void openStorePage(String packageName) {
        Intent market = new Intent(Intent.ACTION_VIEW,
                Uri.parse("market://details?id=" + packageName));
        if (!launch(market, false)) {
            launch(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=" + packageName)));
        }
    }

    private boolean launch(Intent intent) {
        return launch(intent, true);
    }

    private boolean launch(Intent intent, boolean reportFailure) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            if (reportFailure) {
                Toast.makeText(this, R.string.error_no_app, Toast.LENGTH_SHORT).show();
            }
            return false;
        }
    }
}
