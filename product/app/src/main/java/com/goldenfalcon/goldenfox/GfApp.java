package com.goldenfalcon.goldenfox;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Process;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Last-resort handler: a Java failure in the browser never closes the app silently.
 * Writes the stack trace to files/last-crash.txt, shows a readable screen from a separate
 * process (so it survives this one dying), then ends the broken process.
 */
public class GfApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            String detail = "";
            try { detail = logCrash(GfApp.this, e); } catch (Throwable ignored) {}
            try {
                if (!inCrashProcess()) {
                    Intent i = new Intent(GfApp.this, CrashActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
                            | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
                    i.putExtra("detail", detail);
                    startActivity(i);
                    Thread.sleep(300);
                }
            } catch (Throwable ignored) {}
            Process.killProcess(Process.myPid());
            System.exit(10);
        });
    }

    /** True when this process is the crash screen's own process, so a failure there cannot loop. */
    private boolean inCrashProcess() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 28) return ":crash".equals(getProcessName());
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/proc/self/cmdline"));
            String line = r.readLine();
            r.close();
            return line != null && line.contains(":crash");
        } catch (Throwable t) {
            return false;
        }
    }

    static String logCrash(Context c, Throwable e) {
        StringWriter sw = new StringWriter();
        try { e.printStackTrace(new PrintWriter(sw)); } catch (Throwable ignored) {}
        String trace = sw.toString();
        try {
            File f = new File(c.getFilesDir(), "last-crash.txt");
            FileOutputStream o = new FileOutputStream(f);
            o.write((new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())
                    + "\n" + trace).getBytes("UTF-8"));
            o.close();
        } catch (Throwable ignored) {}
        String line = e.getClass().getName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        return line.length() > 600 ? line.substring(0, 600) : line;
    }
}
