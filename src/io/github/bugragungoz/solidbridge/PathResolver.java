package io.github.bugragungoz.solidbridge;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Maps a folder URI to an absolute file system path.
 *
 * <p>Pure string handling with no {@code android.*} dependency: it costs no binder calls on the
 * launch path and runs in plain JVM unit tests.
 *
 * <p>Supported inputs:
 * <ul>
 *   <li>{@code file:///storage/emulated/0/Download}</li>
 *   <li>{@code content://com.android.externalstorage.documents/tree/primary%3ADownload}</li>
 *   <li>{@code content://com.android.externalstorage.documents/tree/<id>/document/<id>}</li>
 *   <li>{@code content://com.android.externalstorage.documents/document/1A2B-3C4D%3ADCIM}</li>
 *   <li>{@code content://com.android.externalstorage.documents/root/primary}</li>
 *   <li>{@code content://com.android.providers.downloads.documents/document/raw%3A%2Fstorage%2F...}</li>
 * </ul>
 */
final class PathResolver {

    static final String AUTHORITY_EXTERNAL_STORAGE = "com.android.externalstorage.documents";
    static final String AUTHORITY_DOWNLOADS = "com.android.providers.downloads.documents";

    private static final String KIND_TREE = "tree";
    private static final String KIND_DOCUMENT = "document";
    private static final String KIND_ROOT = "root";

    private PathResolver() {
    }

    /**
     * @param scheme      URI scheme, e.g. {@code content} or {@code file}
     * @param authority   URI authority (may be null)
     * @param path        decoded URI path, only used for {@code file} URIs
     * @param segments    decoded path segments, as returned by {@code Uri.getPathSegments()}
     * @param primaryRoot primary shared storage of the current user, e.g. {@code /storage/emulated/0}
     * @return a normalized absolute path without trailing slash, or {@code null} if the URI cannot
     *         be mapped to a path
     */
    static String resolve(String scheme, String authority, String path, List<String> segments,
            String primaryRoot) {
        if ("file".equalsIgnoreCase(scheme)) {
            return normalize(path);
        }
        if (!"content".equalsIgnoreCase(scheme) || segments == null || segments.size() < 2) {
            return null;
        }

        String kind = segments.get(0);
        if (AUTHORITY_EXTERNAL_STORAGE.equals(authority)) {
            if (KIND_ROOT.equals(kind)) {
                return volumeRoot(segments.get(1), primaryRoot);
            }
            String docId = documentId(segments);
            return docId == null ? null : fromExternalStorageId(docId, primaryRoot);
        }
        if (AUTHORITY_DOWNLOADS.equals(authority)) {
            String docId = KIND_ROOT.equals(kind) ? segments.get(1) : documentId(segments);
            return docId == null ? null : fromDownloadsId(docId, primaryRoot);
        }
        return null;
    }

    /**
     * Extracts the most specific document id from {@code tree/<id>}, {@code document/<id>} or
     * {@code tree/<id>/document/<id>}. Segments after the id are joined with '/', which repairs
     * URIs built by apps that forgot to encode the slashes inside the id.
     */
    static String documentId(List<String> segments) {
        int n = segments.size();
        String kind = segments.get(0);
        String id;
        if (KIND_TREE.equals(kind)) {
            id = join(segments, 1);
            if (n >= 4 && KIND_DOCUMENT.equals(segments.get(2))) {
                // tree/<tree id>/document/<doc id>: the document is the folder actually meant.
                // Without a "volume:path" id, "document" is just a folder name inside an
                // unencoded tree id.
                String child = join(segments, 3);
                if (child.indexOf(':') >= 0) {
                    id = child;
                }
            }
        } else if (KIND_DOCUMENT.equals(kind)) {
            id = join(segments, 1);
        } else {
            return null;
        }
        return id.isEmpty() ? null : id;
    }

    /** {@code primary:Download/Sub} becomes {@code <primaryRoot>/Download/Sub}. */
    static String fromExternalStorageId(String docId, String primaryRoot) {
        int colon = docId.indexOf(':');
        String volume = colon < 0 ? docId : docId.substring(0, colon);
        String relative = colon < 0 ? "" : docId.substring(colon + 1);
        String base = volumeRoot(volume, primaryRoot);
        return base == null ? null : append(base, relative);
    }

    /** Download provider ids: {@code downloads} (its root) or {@code raw:/absolute/path}. */
    static String fromDownloadsId(String docId, String primaryRoot) {
        if ("downloads".equals(docId)) {
            return normalize(primaryRoot + "/Download");
        }
        if (docId.startsWith("raw:")) {
            return normalize(docId.substring(4));
        }
        return null; // numeric or "msf:" ids point at MediaStore files, not at folders
    }

    /** Maps an ExternalStorageProvider root id to its mount point. */
    static String volumeRoot(String volume, String primaryRoot) {
        if (volume == null || volume.isEmpty()) {
            return null;
        }
        if ("primary".equalsIgnoreCase(volume)) {
            return normalize(primaryRoot);
        }
        if ("home".equalsIgnoreCase(volume)) {
            // ExternalStorageProvider's "home" root is the Documents folder of primary storage.
            return normalize(primaryRoot + "/Documents");
        }
        if (volume.indexOf('/') >= 0 || volume.startsWith(".")) {
            return null;
        }
        return "/storage/" + volume; // SD card or USB drive, e.g. /storage/1A2B-3C4D
    }

    /** Appends a provider-relative path; ".." is never part of a real document id, so reject it. */
    private static String append(String base, String relative) {
        for (String part : relative.split("/")) {
            if ("..".equals(part)) {
                return null;
            }
        }
        return normalize(base + "/" + relative);
    }

    /**
     * Collapses duplicate slashes, "." and ".." and drops the trailing slash.
     *
     * @return the normalized absolute path, or {@code null} if the input is not absolute or
     *         escapes the file system root
     */
    static String normalize(String path) {
        if (path == null || !path.startsWith("/") || path.indexOf('\0') >= 0) {
            return null;
        }
        Deque<String> parts = new ArrayDeque<>();
        for (String part : path.split("/")) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                if (parts.pollLast() == null) {
                    return null;
                }
            } else {
                parts.addLast(part);
            }
        }
        if (parts.isEmpty()) {
            return "/";
        }
        StringBuilder out = new StringBuilder(path.length());
        for (String part : parts) {
            out.append('/').append(part);
        }
        return out.toString();
    }

    private static String join(List<String> segments, int from) {
        StringBuilder out = new StringBuilder();
        for (int i = from; i < segments.size(); i++) {
            if (i > from) {
                out.append('/');
            }
            out.append(segments.get(i));
        }
        return out.toString();
    }
}
