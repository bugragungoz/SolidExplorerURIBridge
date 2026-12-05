package com.local.solidbridge;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.StrictMode;
import android.provider.DocumentsContract;
import android.widget.Toast;

import java.io.File;

public class TrampolineActivity extends Activity {

    private static final String SOLID_PACKAGE = "pl.solidexplorer2";
    private static final String EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent incoming = getIntent();
        Uri incomingUri = (incoming != null) ? incoming.getData() : null;
        if (incomingUri == null) {
            finish();
            return;
        }

        String resolvedPath = resolvePath(incomingUri);
        if (resolvedPath != null) {
            forwardAsFilePath(resolvedPath);
        } else {
            forwardAsDocumentUri(incomingUri);
        }

        finish();
    }

    private String resolvePath(Uri uri) {
        if ("file".equalsIgnoreCase(uri.getScheme())) {
            return uri.getPath();
        }

        if (!EXTERNAL_STORAGE_AUTHORITY.equals(uri.getAuthority())) {
            return null;
        }

        String docId = null;
        try {
            if (DocumentsContract.isDocumentUri(this, uri)) {
                docId = DocumentsContract.getDocumentId(uri);
            } else if (DocumentsContract.isTreeUri(uri)) {
                docId = DocumentsContract.getTreeDocumentId(uri);
            } else {
                docId = uri.getLastPathSegment();
            }
        } catch (Exception ignored) {
            docId = uri.getLastPathSegment();
        }

        if (docId == null || docId.isEmpty()) {
            return null;
        }

        String[] parts = docId.split(":", 2);
        String volume = parts[0];
        String relPath = (parts.length > 1) ? parts[1] : "";
        while (relPath.startsWith("/")) {
            relPath = relPath.substring(1);
        }

        String baseDir = "primary".equalsIgnoreCase(volume)
                ? "/storage/emulated/0"
                : "/storage/" + volume;

        return relPath.isEmpty() ? baseDir : (baseDir + "/" + relPath);
    }

    private void forwardAsFilePath(String path) {
        StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().build());

        Intent target = new Intent(Intent.ACTION_VIEW);
        target.setDataAndType(Uri.fromFile(new File(path)), "resource/folder");
        target.setPackage(SOLID_PACKAGE);
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        launchTarget(target);
    }

    private void forwardAsDocumentUri(Uri uri) {
        Uri forwardUri = uri;
        try {
            if (DocumentsContract.isTreeUri(uri) && !DocumentsContract.isDocumentUri(this, uri)) {
                String docId = DocumentsContract.getTreeDocumentId(uri);
                forwardUri = DocumentsContract.buildDocumentUriUsingTree(uri, docId);
            }
        } catch (Exception ignored) {
            forwardUri = uri;
        }

        Intent target = new Intent(Intent.ACTION_VIEW);
        target.setDataAndType(forwardUri, "vnd.android.document/directory");
        target.setPackage(SOLID_PACKAGE);
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);

        launchTarget(target);
    }

    private void launchTarget(Intent target) {
        try {
            startActivity(target);
        } catch (Exception e) {
            Toast.makeText(this, "Solid Explorer launch failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
