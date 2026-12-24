package com.goldenfalcon.goldenfox;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Runs in its own process so the message survives the browser process dying. */
public class CrashActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String detail = getIntent() == null ? "" : String.valueOf(getIntent().getStringExtra("detail"));
        int pad = (int) (24 * getResources().getDisplayMetrics().density + 0.5f);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0B1F3A"));
        box.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("جولدن فوكس وقف");
        title.setTextColor(Color.parseColor("#D4A017"));
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, pad, 0, pad);

        TextView msg = new TextView(this);
        msg.setText("التطبيق حصل فيه خطأ ومقدرش يكمل. النص ده هو سبب الوقفة — ابعتهولي وأنا أصلحه.");
        msg.setTextColor(Color.WHITE);
        msg.setTextSize(16);
        msg.setGravity(Gravity.CENTER);

        TextView d = new TextView(this);
        d.setText(detail);
        d.setTextColor(Color.parseColor("#9FB0CC"));
        d.setTextSize(12);
        d.setPadding(0, pad, 0, pad);
        ScrollView sv = new ScrollView(this);
        sv.addView(d);

        TextView again = new TextView(this);
        again.setText("افتح المتصفح تاني");
        again.setTextColor(Color.parseColor("#0B1F3A"));
        again.setTextSize(17);
        again.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#E8C260"));
        bg.setCornerRadius(pad);
        again.setBackground(bg);
        again.setPadding(pad, pad / 2, pad, pad / 2);
        again.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });

        TextView copy = new TextView(this);
        copy.setText("انسخ نص الخطأ");
        copy.setTextColor(Color.parseColor("#E8C260"));
        copy.setTextSize(15);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(0, pad, 0, 0);
        copy.setOnClickListener(v -> {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("goldenfox-crash", detail));
                Toast.makeText(this, "تم النسخ", Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {}
        });

        box.addView(title);
        box.addView(msg);
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        box.addView(again, new LinearLayout.LayoutParams(-1, -2));
        box.addView(copy, new LinearLayout.LayoutParams(-1, -2));
        setContentView(box);
    }
}
