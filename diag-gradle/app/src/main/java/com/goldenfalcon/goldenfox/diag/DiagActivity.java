package com.goldenfalcon.goldenfox.diag;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;

/** Main process. Starts the engine in ":gecko" and shows its trace, so a dead engine is readable. */
public class DiagActivity extends Activity {
    private TextView tv;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1F3A"));
        TextView title = new TextView(this);
        title.setText("Golden Fox - GeckoView diagnosis");
        title.setTextColor(Color.parseColor("#D4A017"));
        title.setTextSize(18);
        title.setGravity(Gravity.CENTER);
        tv = new TextView(this);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        box.addView(title);
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(box);
        h.postDelayed(() -> {
            Trace.w(this, "MAIN starting GeckoActivity");
            try {
                startActivity(new Intent(this, GeckoActivity.class));
            } catch (Throwable t) {
                Trace.w(this, "MAIN could not start GeckoActivity: " + t);
            }
        }, 1500);
        poll();
    }

    private void poll() {
        h.postDelayed(() -> {
            tv.setText(read());
            poll();
        }, 1500);
    }

    private String read() {
        StringBuilder sb = new StringBuilder();
        try {
            File f = new File(getFilesDir(), Trace.FILE);
            if (!f.exists()) return "(no trace yet)";
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            String s = bo.toString("UTF-8");
            if (s.length() > 6000) s = "..." + s.substring(s.length() - 6000);
            sb.append(s);
        } catch (Throwable t) {
            sb.append("read error ").append(t);
        }
        return sb.toString();
    }
}
