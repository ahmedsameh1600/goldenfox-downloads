package com.goldenfalcon.goldenfox;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** One fsynced line per engine step, so a native death cannot lose the reason. */
final class Trace {
    static final String FILE = "engine.txt";

    private Trace() {}

    static void reset(Context c) {
        try { new File(c.getFilesDir(), FILE).delete(); } catch (Throwable ignored) {}
    }

    static void w(Context c, String s) {
        try {
            FileOutputStream o = new FileOutputStream(new File(c.getFilesDir(), FILE), true);
            String line = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date())
                    + " [" + android.os.Process.myPid() + "] " + s + "\n";
            o.write(line.getBytes("UTF-8"));
            o.flush();
            o.getFD().sync();
            o.close();
        } catch (Throwable ignored) {}
    }

    static String tail(Context c, int lines) {
        try {
            File f = new File(c.getFilesDir(), FILE);
            if (!f.exists()) return "(لا يوجد سجل)";
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            String[] all = bo.toString("UTF-8").split("\n");
            StringBuilder sb = new StringBuilder();
            for (int i = Math.max(0, all.length - lines); i < all.length; i++) sb.append(all[i]).append('\n');
            return sb.toString();
        } catch (Throwable t) {
            return "(تعذّر قراءة السجل)";
        }
    }
}
