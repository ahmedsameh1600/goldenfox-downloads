package com.goldenfalcon.goldenfox;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;

/**
 * The Firefox engine, in the ":gecko" process. If it dies natively the browser process survives,
 * the "gecko_running" flag stays set, and MainActivity shows the trace on the way back.
 */
public class GeckoActivity extends Activity {
    private GeckoRuntime runtime;
    private GeckoSession session;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        new Store(this).putBool("gecko_running", true);
        Trace.reset(this);
        Trace.w(this, "start abi=" + android.os.Build.SUPPORTED_ABIS[0] + " sdk=" + android.os.Build.VERSION.SDK_INT);

        TextView loading = new TextView(this);
        loading.setText("بيفتح محرك فايرفوكس…");
        loading.setTextColor(Color.parseColor("#E8C260"));
        loading.setGravity(Gravity.CENTER);
        setContentView(loading);

        try {
            Trace.w(this, "runtime.create");
            runtime = GeckoRuntime.create(getApplicationContext());
            Trace.w(this, "runtime ok");
            session = new GeckoSession();
            Trace.w(this, "session.open");
            session.open(runtime);
            Trace.w(this, "session ok");
            session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
                @Override public void onPageStart(GeckoSession s, String url) { Trace.w(GeckoActivity.this, "page start " + url); }
                @Override public void onPageStop(GeckoSession s, boolean success) { Trace.w(GeckoActivity.this, "page stop ok=" + success); }
            });
            GeckoView view = new GeckoView(this);
            view.setSession(session);
            setContentView(view);
            Trace.w(this, "loadUri");
            session.loadUri("resource://android/assets/home.html");
            Trace.w(this, "loadUri sent");
        } catch (Throwable t) {
            Trace.w(this, "EXCEPTION " + t.getClass().getName() + ": " + t.getMessage());
            TextView err = new TextView(this);
            err.setText("محرك فايرفوكس مش قادر يشتغل على الجهاز ده.\n\n"
                    + t.getClass().getSimpleName() + ": " + t.getMessage());
            err.setTextColor(Color.WHITE);
            err.setGravity(Gravity.CENTER);
            err.setPadding(40, 60, 40, 60);
            setContentView(err);
        }
    }

    @Override protected void onDestroy() {
        // Reached only on a clean exit; a native death skips it, which is what leaves the flag set.
        try { new Store(this).putBool("gecko_running", false); } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
