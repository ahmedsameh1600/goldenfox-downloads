package com.goldenfalcon.goldenfox;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Offline ad and tracker blocker.
 *
 * The host list ships inside the APK as assets/hosts.txt (sorted, one lowercase domain per line,
 * '#' comments skipped). A domain entry also covers every subdomain, so a lookup walks the labels
 * of the request host from the full name down to the last two: binary search per step, no regex,
 * no allocation, no network.
 */
final class AdBlock {
    private static volatile String[] HOSTS;
    private static volatile boolean loaded;
    private static volatile boolean enabled = true;

    /** Requests blocked since the app started. Incremented from WebView worker threads. */
    static final AtomicInteger blocked = new AtomicInteger();

    private AdBlock() {}

    static void load(Context c) {
        if (loaded) return;
        synchronized (AdBlock.class) {
            if (loaded) return;
            String[] arr = new String[0];
            InputStream in = null;
            try {
                in = c.getAssets().open("hosts.txt");
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"), 1 << 16);
                ArrayList<String> list = new ArrayList<>(49152);
                String line;
                while ((line = r.readLine()) != null) {
                    int n = line.length();
                    if (n == 0 || line.charAt(0) == '#') continue;
                    list.add(line);
                }
                arr = list.toArray(new String[0]);
            } catch (Exception ignored) {
                // A missing or unreadable list leaves the browser running without blocking.
            } finally {
                try { if (in != null) in.close(); } catch (Exception ignored) {}
            }
            HOSTS = arr;
            loaded = true;
        }
    }

    static boolean isLoaded() { return loaded; }
    static int size() { String[] h = HOSTS; return h == null ? 0 : h.length; }

    static void setEnabled(boolean on) { enabled = on; }
    static boolean isEnabled() { return enabled; }

    static boolean isBlocked(String host) {
        if (!enabled || host == null) return false;
        String[] hosts = HOSTS;
        if (hosts == null || hosts.length == 0) return false;
        String h = host.toLowerCase(java.util.Locale.US);
        int len = h.length();
        int start = 0;
        while (start < len) {
            if (find(hosts, h, start, len - start) >= 0) {
                blocked.incrementAndGet();
                return true;
            }
            int dot = h.indexOf('.', start);
            if (dot < 0) return false;
            start = dot + 1;
            if (h.indexOf('.', start) < 0) return false; // never test a bare TLD
        }
        return false;
    }

    /** Binary search for the substring h[off, off+len) in the sorted array, without allocating it. */
    private static int find(String[] a, String h, int off, int len) {
        int lo = 0, hi = a.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int c = compare(a[mid], h, off, len);
            if (c < 0) lo = mid + 1;
            else if (c > 0) hi = mid - 1;
            else return mid;
        }
        return -1;
    }

    private static int compare(String s, String h, int off, int len) {
        int sl = s.length();
        int n = sl < len ? sl : len;
        for (int i = 0; i < n; i++) {
            char x = s.charAt(i), y = h.charAt(off + i);
            if (x != y) return x < y ? -1 : 1;
        }
        return sl == len ? 0 : (sl < len ? -1 : 1);
    }
}

