package io.github.bugragungoz.solidbridge;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Dependency-free tests for {@link PathResolver}; run with {@code ./build.sh test}.
 */
public final class PathResolverTest {

    private static final String ROOT = "/storage/emulated/0";
    private static final String EXT = "content://com.android.externalstorage.documents";
    private static final String DL = "content://com.android.providers.downloads.documents";

    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) {
        // Tree URIs, as sent by LocalSend's "Open folder"
        check(ROOT + "/Download", EXT + "/tree/primary%3ADownload");
        check(ROOT + "/Download/LocalSend", EXT + "/tree/primary%3ADownload%2FLocalSend");
        check(ROOT + "/Download/LocalSend",
                EXT + "/tree/primary%3ADownload/document/primary%3ADownload%2FLocalSend");

        // Document and root URIs
        check(ROOT, EXT + "/document/primary%3A");
        check(ROOT, EXT + "/root/primary");
        check(ROOT + "/DCIM/Camera", EXT + "/document/primary%3ADCIM%2FCamera");
        check(ROOT + "/Download", EXT + "/document/PRIMARY%3ADownload%2F");
        check(ROOT + "/My Files/ü ş", EXT + "/document/primary%3AMy%20Files%2F%C3%BC%20%C5%9F");

        // SD card / USB drive, and the "home" (Documents) root
        check("/storage/1A2B-3C4D/DCIM", EXT + "/document/1A2B-3C4D%3ADCIM");
        check("/storage/1A2B-3C4D", EXT + "/tree/1A2B-3C4D%3A");
        check(ROOT + "/Documents/Work", EXT + "/document/home%3AWork");

        // Apps that forget to encode '/' inside the document id
        check(ROOT + "/Download/LocalSend", EXT + "/tree/primary:Download/LocalSend");
        check(ROOT + "/Download/LocalSend",
                EXT + "/tree/primary:Download/document/primary:Download/LocalSend");
        check(ROOT + "/Download/document/x", EXT + "/tree/primary:Download/document/x");

        // Downloads provider
        check(ROOT + "/Download/Sub", DL + "/document/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2FSub");
        check(ROOT + "/Download", DL + "/root/downloads");
        check(ROOT + "/Download", DL + "/document/downloads");
        check(null, DL + "/document/msf%3A1234");
        check(null, DL + "/document/42");

        // file:// URIs are only normalized
        check(ROOT + "/Download", "file:///storage/emulated/0/Download/");
        check(ROOT + "/A/C", "file:///storage/emulated/0//A/./B/../C");
        check(null, "file:///..");

        // Work profile / secondary user
        checkValue("/storage/emulated/10/Download",
                PathResolver.resolve("content", PathResolver.AUTHORITY_EXTERNAL_STORAGE, null,
                        segments("/tree/primary%3ADownload"), "/storage/emulated/10"));

        // Not mappable: left for Solid Explorer / the chooser
        check(null, EXT + "/document/primary%3A..%2F..%2Fdata");
        check(null, EXT + "/document/%3ADownload");
        check(null, EXT + "/tree");
        check(null, EXT + "/children/primary%3ADownload");
        check(null, "content://com.example.provider/tree/primary%3ADownload");
        check(null, "https://example.com/tree/primary%3ADownload");

        System.out.println(passed + " passed, " + failures.size() + " failed");
        for (String failure : failures) {
            System.out.println("  FAIL " + failure);
        }
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static void check(String expected, String uri) {
        String actual;
        try {
            actual = resolve(uri);
        } catch (RuntimeException e) {
            actual = "threw " + e;
        }
        record(expected, actual, uri);
    }

    private static void checkValue(String expected, String actual) {
        record(expected, actual, "(direct call)");
    }

    private static void record(String expected, String actual, String input) {
        if (Objects.equals(expected, actual)) {
            passed++;
        } else {
            failures.add(input + "\n       expected " + expected + "\n       actual   " + actual);
        }
    }

    /** Mirrors android.net.Uri: getPath() and getPathSegments() are percent-decoded. */
    private static String resolve(String uri) {
        URI parsed = URI.create(uri);
        String rawPath = parsed.getRawPath();
        return PathResolver.resolve(parsed.getScheme(), parsed.getRawAuthority(),
                decode(rawPath), segments(rawPath), ROOT);
    }

    /** Like Uri.getPathSegments(): split the encoded path, drop empty parts, decode each. */
    private static List<String> segments(String rawPath) {
        List<String> out = new ArrayList<>();
        for (String part : rawPath.split("/")) {
            if (!part.isEmpty()) {
                out.add(decode(part));
            }
        }
        return out;
    }

    /** Percent-decoding as Uri.decode() does it ('+' stays '+', unlike URLDecoder). */
    private static String decode(String s) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                bytes.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                i += 2;
            } else {
                byte[] encoded = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                bytes.write(encoded, 0, encoded.length);
            }
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }
}
