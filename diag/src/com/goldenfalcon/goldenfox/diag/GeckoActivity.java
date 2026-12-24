package com.goldenfalcon.goldenfox.diag;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.TextView;

import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;

/**
 * Runs in the ":gecko" process. Every step is written to files/diag.txt before it is attempted,
 * so if the process dies natively the last line names the step that killed it.
 */
public class GeckoActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Trace.w(this, "GECKO onCreate abi=" + android.os.Build.SUPPORTED_ABIS[0]
                + " sdk=" + android.os.Build.VERSION.SDK_INT);
        TextView tv = new TextView(this);
        tv.setText("engine process running");
        tv.setGravity(Gravity.CENTER);
        setContentView(tv);
        heartbeat();
        init();
    }

    private void heartbeat() {
        Thread t = new Thread(() -> {
            while (true) {
                Trace.w(GeckoActivity.this, "hb");
                SystemClock.sleep(2000);
            }
        }, "hb");
        t.setDaemon(true);
        t.start();
    }

    private void init() {
        try {
            Trace.w(this, "step1 before GeckoRuntime.create");
            GeckoRuntime rt = GeckoRuntime.create(getApplicationContext());
            Trace.w(this, "step2 GeckoRuntime.create OK");
            final GeckoSession s = new GeckoSession();
            Trace.w(this, "step3 before GeckoSession.open");
            s.open(rt);
            Trace.w(this, "step4 GeckoSession.open OK");
            s.setProgressDelegate(new GeckoSession.ProgressDelegate() {
                @Override public void onPageStart(GeckoSession session, String url) {
                    Trace.w(GeckoActivity.this, "page start " + url);
                }
                @Override public void onPageStop(GeckoSession session, boolean success) {
                    Trace.w(GeckoActivity.this, "page stop success=" + success);
                }
            });
            GeckoView v = new GeckoView(this);
            v.setSession(s);
            setContentView(v);
            Trace.w(this, "step5 before loadUri");
            s.loadUri("https://example.com/");
            Trace.w(this, "step6 loadUri returned");
        } catch (Throwable t) {
            Trace.w(this, "EXCEPTION " + t.getClass().getName() + ": " + t.getMessage());
        }
    }
}
