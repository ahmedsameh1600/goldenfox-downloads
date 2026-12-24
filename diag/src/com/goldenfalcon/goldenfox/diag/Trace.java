package com.goldenfalcon.goldenfox.diag;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Appends one timestamped line per step to files/diag.txt, fsynced so a native crash cannot lose it. */
final class Trace {
    static final String FILE = "diag.txt";

    static void w(Context c, String s) {
        try {
            File f = new File(c.getFilesDir(), FILE);
            FileOutputStream o = new FileOutputStream(f, true);
            String line = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date())
                    + " [" + android.os.Process.myPid() + "] " + s + "\n";
            o.write(line.getBytes("UTF-8"));
            o.flush();
            o.getFD().sync();
            o.close();
        } catch (Throwable ignored) {
        }
    }
}
