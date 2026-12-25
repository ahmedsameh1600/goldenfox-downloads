package com.goldenfalcon.goldenfox;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;

public class MainActivity extends Activity {
    static final int NAVY = Color.parseColor("#0B1F3A"), NAVY2 = Color.parseColor("#16233f"), GOLD = Color.parseColor("#E8C260");
    static final String HOME = "file:///android_asset/home.html";
    static final int MAX_TABS = 12;

    class Tab { WebView wv; boolean incognito, popup; String title = "جولدن فوكس", url = HOME; }

    private final ArrayList<Tab> tabs = new ArrayList<>();
    private Tab cur;
    private Store store;
    private FrameLayout root, content;
    private EditText address;
    private ProgressBar progress;
    private TextView tabBtn, modeBadge;
    private WebView splash;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private ValueCallback<Uri[]> fileCb;
    private String mobileUA, desktopUA;
    private boolean desktop;
    private int textZoom;
    private final Handler h = new Handler(Looper.getMainLooper());

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            if (Build.VERSION.SDK_INT >= 26 && WebView.getCurrentWebViewPackage() == null) {
                showFatal("محرك العرض (WebView) مش متاح على الجهاز", null);
                return;
            }
            onCreateInner(b);
        } catch (Throwable t) {
            try { GfApp.logCrash(this, t); } catch (Throwable ignored) {}
            showFatal("تعذّر تشغيل المتصفح", t);
        }
    }

    /** Everything the browser needs at startup. Guarded by onCreate so a failure shows a screen. */
    protected void onCreateInner(Bundle b) {
        store = new Store(this);
        textZoom = store.getInt("zoom", 110);
        desktop = store.getBool("desktop", false);
        AdBlock.setEnabled(store.getBool("adblock", true));
        final Context appCtx = getApplicationContext();
        new Thread(() -> AdBlock.load(appCtx), "adblock-load").start();
        getWindow().setStatusBarColor(NAVY);
        getWindow().setNavigationBarColor(NAVY);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        root = new FrameLayout(this);
        root.setBackgroundColor(NAVY);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // top bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(NAVY);
        top.setPadding(dp(8), dp(6), dp(8), dp(6));
        ImageView home = iconBtn(R.drawable.ic_home, 11, "الرئيسية"); home.setOnClickListener(v -> load(HOME));
        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(17);
        address.setTextColor(Color.parseColor("#111111"));
        address.setHintTextColor(Color.parseColor("#777777"));
        address.setHint("ابحث أو اكتب عنوان");
        address.setSelectAllOnFocus(true);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        GradientDrawable ab = new GradientDrawable(); ab.setColor(Color.WHITE); ab.setCornerRadius(dp(24));
        address.setBackground(ab);
        address.setPadding(dp(16), dp(8), dp(16), dp(8));
        address.setOnEditorActionListener((v, a, e) -> { go(address.getText().toString()); return true; });
        ImageView reload = iconBtn(R.drawable.ic_reload, 11, "إعادة التحميل"); reload.setOnClickListener(v -> { if (cur != null) { if (progress.getVisibility() == View.VISIBLE) cur.wv.stopLoading(); else cur.wv.reload(); } });
        ImageView menu = iconBtn(R.drawable.ic_menu, 11, "القائمة"); menu.setOnClickListener(v -> showMenu());
        top.addView(home, new LinearLayout.LayoutParams(dp(44), dp(44)));
        top.addView(address, new LinearLayout.LayoutParams(0, dp(46), 1));
        top.addView(reload, new LinearLayout.LayoutParams(dp(44), dp(44)));
        top.addView(menu, new LinearLayout.LayoutParams(dp(40), dp(44)));
        col.addView(top, new LinearLayout.LayoutParams(-1, -2));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.getProgressDrawable().setColorFilter(GOLD, android.graphics.PorterDuff.Mode.SRC_IN);
        progress.setVisibility(View.GONE);
        col.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        content = new FrameLayout(this);
        content.setBackgroundColor(NAVY);
        col.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        // bottom bar
        LinearLayout bot = new LinearLayout(this);
        bot.setOrientation(LinearLayout.HORIZONTAL);
        bot.setBackgroundColor(NAVY2);
        bot.setPadding(0, dp(2), 0, dp(2));
        ImageView back = iconBtn(R.drawable.ic_back, 13, "رجوع"), fwd = iconBtn(R.drawable.ic_forward, 13, "تقدّم"), star = iconBtn(R.drawable.ic_star, 13, "علامة مرجعية");
        tabBtn = barBtn("1", 18);
        GradientDrawable tb = new GradientDrawable(); tb.setStroke(dp(2), GOLD); tb.setCornerRadius(dp(7));
        tabBtn.setBackground(tb);
        ImageView quit = iconBtn(R.drawable.ic_power, 13, "خروج");
        back.setOnClickListener(v -> goBack());
        fwd.setOnClickListener(v -> { if (cur != null && cur.wv.canGoForward()) cur.wv.goForward(); });
        star.setOnClickListener(v -> toggleBookmark());
        tabBtn.setOnClickListener(v -> showTabs());
        quit.setOnClickListener(v -> confirmQuit());
        View[] bs = {back, fwd, star, tabBtn, quit};
        for (View v : bs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
            if (v == tabBtn) { lp.setMargins(dp(14), dp(6), dp(14), dp(6)); }
            bot.addView(v, lp);
        }
        col.addView(bot, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);

        CookieManager.getInstance().setAcceptCookie(true);
        newTab(false, HOME);
        Uri d = getIntent() == null ? null : getIntent().getData();
        if (d != null) load(d.toString());
        // Deep link straight into the Firefox engine: adb shell am start ... --ez open_engine true
        if (getIntent() != null && getIntent().getBooleanExtra("open_engine", false)) openFirefoxEngine();
        // 1.0.2: no splash overlay - the browser opens straight away.
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (i != null && i.getData() != null) newTab(false, i.getData().toString());
        // A warm launch with --ez open_engine true must still open the engine, not just the browser.
        if (i != null && i.getBooleanExtra("open_engine", false)) openFirefoxEngine();
    }

    TextView barBtn(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(GOLD); t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    ImageView iconBtn(int res, int pad, String desc) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        v.setContentDescription(desc);
        return v;
    }
    ImageView iconRow(int res, String desc) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setPadding(dp(14), dp(12), dp(14), dp(12));
        v.setContentDescription(desc);
        return v;
    }

    // ---------- splash ----------
    class Bridge {
        @JavascriptInterface public void onIntroDone() { h.post(() -> hideSplash()); }
    }
    void showSplash() {
        splash = new WebView(this);
        splash.setBackgroundColor(NAVY);
        WebSettings s = splash.getSettings();
        s.setJavaScriptEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        splash.addJavascriptInterface(new Bridge(), "Android");
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        splash.loadUrl("file:///android_asset/splash.html");
        h.postDelayed(this::hideSplash, 7700); // safety net
    }
    void hideSplash() {
        if (splash == null) return;
        final WebView s = splash; splash = null;
        s.animate().alpha(0f).setDuration(250).withEndAction(() -> { root.removeView(s); s.loadUrl("about:blank"); s.destroy(); }).start();
    }

    // ---------- tabs ----------
    Tab newTab(boolean incognito, String url) {
        if (tabs.size() >= MAX_TABS) { Toast.makeText(this, "وصلت للحد الأقصى من التبويبات", Toast.LENGTH_SHORT).show(); return cur; }
        final Tab t = new Tab();
        t.incognito = incognito;
        t.wv = makeWebView(t);
        tabs.add(t);
        select(t);
        load(url);
        return t;
    }
    void select(Tab t) {
        if (cur != null && cur != t) cur.wv.onPause();
        cur = t;
        content.removeAllViews();
        content.addView(t.wv, new FrameLayout.LayoutParams(-1, -1));
        t.wv.onResume();
        applyChrome();
        updateAddress();
    }
    void closeTab(Tab t) {
        int i = tabs.indexOf(t);
        tabs.remove(t);
        if (t == cur) content.removeAllViews();
        t.wv.stopLoading(); t.wv.destroy();
        if (tabs.isEmpty()) { cur = null; newTab(false, HOME); return; }
        if (t == cur) { cur = null; select(tabs.get(Math.min(i, tabs.size() - 1))); } else applyChrome();
    }
    void applyChrome() {
        tabBtn.setText(String.valueOf(tabs.size()));
        boolean inc = cur != null && cur.incognito;
        int c = inc ? Color.parseColor("#2B2B33") : NAVY;
        ((View) address.getParent()).setBackgroundColor(c);
        getWindow().setStatusBarColor(c);
        progress.setVisibility(View.GONE);
    }
    void updateAddress() {
        if (cur == null) return;
        address.setText(cur.url.startsWith("file:///android_asset") ? "" : cur.url);
    }

    WebView makeWebView(final Tab t) {
        WebView w = new WebView(this);
        w.setBackgroundColor(NAVY);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(!t.incognito);
        s.setDatabaseEnabled(!t.incognito);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setSaveFormData(false);
        s.setGeolocationEnabled(false);
        s.setCacheMode(t.incognito ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);
        applyViewMode(w);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, false);
        w.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (AdBlock.isBlocked(r.getUrl().getHost()))
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (AdBlock.isBlocked(r.getUrl().getHost())) {
                    if (t.popup && t != cur) h.post(() -> { if (tabs.contains(t)) closeTab(t); });
                    return true;
                }
                if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("file:///android_asset/") || u.startsWith("about:") || u.startsWith("data:")) return false;
                if (r.hasGesture()) openExternal(u);
                return true;
            }
            @Override public void onPageStarted(WebView v, String u, Bitmap f) {
                t.url = u;
                if (t.popup && t != cur && AdBlock.isBlocked(Uri.parse(u).getHost())) { h.post(() -> { if (tabs.contains(t)) closeTab(t); }); return; }
                if (t == cur) { updateAddress(); progress.setProgress(5); progress.setVisibility(View.VISIBLE); }
            }
            @Override public void onPageCommitVisible(WebView v, String u) { injectCosmetic(v); }
            @Override public void onPageFinished(WebView v, String u) {
                t.url = u; t.title = v.getTitle() == null ? u : v.getTitle();
                if (t == cur) { updateAddress(); progress.setVisibility(View.GONE); }
                if (!t.incognito && u.startsWith("http")) store.addFront("history", t.title, u, 300, true);
                injectCosmetic(v);
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                if (r.isForMainFrame()) {
                    String html = "<html dir='rtl'><body style='background:#0b0d14;color:#f4f6ff;font:20px sans-serif;text-align:center;padding:60px 20px'><h2 style='color:#e8c260'>تعذّر فتح الصفحة</h2><p>تأكد من الاتصال بالإنترنت وحاول مرة أخرى.</p><p style='color:#888;font-size:14px'>" + e.getDescription() + "</p></body></html>";
                    v.loadDataWithBaseURL(r.getUrl().toString(), html, "text/html", "utf-8", r.getUrl().toString());
                }
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { if (t == cur) progress.setProgress(p); }
            @Override public void onReceivedTitle(WebView v, String title) { t.title = title; }
            @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean userGesture, android.os.Message msg) {
                if (!userGesture) { Toast.makeText(MainActivity.this, "تم حظر نافذة منبثقة", Toast.LENGTH_SHORT).show(); return false; }
                Tab nt = newTab(t.incognito, "about:blank");
                nt.popup = true;
                WebView.WebViewTransport tr = (WebView.WebViewTransport) msg.obj;
                tr.setWebView(nt.wv); msg.sendToTarget();
                return true;
            }
            @Override public void onCloseWindow(WebView v) { if (tabs.size() > 1) closeTab(t); }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(p.createIntent(), 77); } catch (Exception e) { fileCb = null; return false; }
                return true;
            }
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                customView = view; customCb = cb;
                root.addView(view, new FrameLayout.LayoutParams(-1, -1));
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
            @Override public void onHideCustomView() { exitFullscreen(); }
        });
        w.setDownloadListener((url, ua, cd, mime, len) -> download(url, ua, cd, mime));
        return w;
    }
    void exitFullscreen() {
        if (customView == null) return;
        root.removeView(customView); customView = null;
        if (customCb != null) customCb.onCustomViewHidden();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    }
    @Override protected void onActivityResult(int rq, int rs, Intent d) {
        if (rq == 77 && fileCb != null) { fileCb.onReceiveValue(android.webkit.WebChromeClient.FileChooserParams.parseResult(rs, d)); fileCb = null; }
    }

    void injectCosmetic(WebView v) {
        if (!AdBlock.isEnabled()) return;
        v.evaluateJavascript(COSMETIC_JS, null);
    }
    static String jsString(String s) { return "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'"; }
    static final String COSMETIC_CSS =
        "ins.adsbygoogle,[id^='google_ads'],[id^='div-gpt-ad'],[data-ad-slot],[data-ad-client],"
        + ".adsbygoogle,.ad-slot,.ad-container,.ad-wrapper,.ad-banner,.ad-unit,.adsbox,.ad-placeholder,"
        + ".ad-sticky,.sticky-ad,.ad-overlay,.popup-ad,.interstitial-ad,.advertisement,"
        + "[aria-label='advertisement'],[class*='ad-banner-'],[id*='banner-ad'],"
        + "iframe[src*='doubleclick.net'],iframe[src*='googlesyndication.com'],iframe[src*='adnxs.com'],"
        + "iframe[src*='taboola.com'],iframe[src*='outbrain.com'],iframe[src*='mgid.com']"
        + "{display:none!important;visibility:hidden!important;height:0!important;width:0!important;overflow:hidden!important}";
    static final String COSMETIC_JS =
        "(function(){if(window.__gfAds)return;window.__gfAds=1;"
        + "var st=document.createElement('style');st.appendChild(document.createTextNode(" + jsString(COSMETIC_CSS) + "));"
        + "(document.head||document.documentElement).appendChild(st);"
        + "function kill(){try{var w=innerWidth,h=innerHeight,b=document.body?document.body.children:[];"
        + "for(var i=0;i<b.length;i++){var e=b[i];if(!e||e.nodeType!==1)continue;var c=getComputedStyle(e);"
        + "if(c.position!=='fixed')continue;var r=e.getBoundingClientRect();"
        + "if(r.width<w*0.85||r.height<h*0.85)continue;"
        + "var op=parseFloat(c.opacity||'1'),bg=c.backgroundColor||'';"
        + "if(!(op<0.06||bg==='rgba(0, 0, 0, 0)'||bg==='transparent'))continue;"
        + "if((e.textContent||'').trim().length>0)continue;"
        + "if(e.querySelector('a,img,video,iframe,button,input'))continue;"
        + "e.style.setProperty('pointer-events','none','important');"
        + "e.style.setProperty('display','none','important');}}catch(x){}}"
        + "kill();addEventListener('load',kill);setTimeout(kill,1200);setTimeout(kill,3500);})();";

    void applyViewMode(WebView w) {
        WebSettings s = w.getSettings();
        if (mobileUA == null) {
            String ua = s.getUserAgentString();
            mobileUA = ua.replace("; wv", "").replace("Version/4.0 ", "");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Chrome/[0-9.]+").matcher(ua);
            String chrome = m.find() ? m.group() : "Chrome/120.0.0.0";
            desktopUA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " + chrome + " Safari/537.36";
        }
        s.setUserAgentString(desktop ? desktopUA : mobileUA);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(desktop);
        s.setTextZoom(textZoom);
    }

    // ---------- navigation ----------
    void load(String url) { if (cur != null) { cur.url = url; cur.wv.loadUrl(url); updateAddress(); } }
    void go(String in) {
        in = in.trim();
        if (in.isEmpty()) return;
        String u;
        if (in.matches("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")) u = in;
        else if (!in.contains(" ") && in.contains(".") && !in.endsWith(".")) u = "https://" + in;
        else if (in.matches("^localhost(:\\d+)?(/.*)?$")) u = "http://" + in;
        else u = "https://www.google.com/search?hl=ar&q=" + Uri.encode(in);
        load(u);
        address.clearFocus();
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        im.hideSoftInputFromWindow(address.getWindowToken(), 0);
        cur.wv.requestFocus();
    }
    void goBack() {
        if (customView != null) { exitFullscreen(); return; }
        if (cur != null && cur.wv.canGoBack()) { cur.wv.goBack(); return; }
        if (cur != null && tabs.size() > 1) { closeTab(cur); return; }
        confirmQuit();
    }
    @Override public void onBackPressed() { goBack(); }
    void openExternal(String u) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(this, "لا يوجد تطبيق لفتح هذا الرابط", Toast.LENGTH_SHORT).show(); }
    }
    void confirmQuit() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle("الخروج").setMessage("هل تريد الخروج من جولدن فوكس؟")
            .setPositiveButton("نعم", (d, i) -> { for (Tab t : tabs) if (t.incognito) { /* nothing persisted */ } finishAndRemoveTask(); })
            .setNegativeButton("لا", null).show();
    }

    // ---------- bookmarks ----------
    void toggleBookmark() {
        if (cur == null || !cur.url.startsWith("http")) { Toast.makeText(this, "افتح موقعًا أولًا", Toast.LENGTH_SHORT).show(); return; }
        if (store.hasUrl("bookmarks", cur.url)) { store.removeUrl("bookmarks", cur.url); Toast.makeText(this, "تم حذف العلامة", Toast.LENGTH_SHORT).show(); }
        else { store.addFront("bookmarks", cur.title, cur.url, 500, true); Toast.makeText(this, "تمت إضافة العلامة", Toast.LENGTH_SHORT).show(); }
    }

    // ---------- downloads ----------
    void download(String url, String ua, String cd, String mime) {
        try {
            String name = URLUtil.guessFileName(url, cd, mime);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(mime);
            r.addRequestHeader("User-Agent", ua);
            String ck = CookieManager.getInstance().getCookie(url);
            if (ck != null) r.addRequestHeader("Cookie", ck);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            long id = dm.enqueue(r);
            if (cur == null || !cur.incognito) store.addFront("downloads", name, String.valueOf(id), 200, false);
            else store.addFront("downloads", name, String.valueOf(id), 200, false);
            Toast.makeText(this, "بدأ التنزيل: " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) { Toast.makeText(this, "تعذّر التنزيل", Toast.LENGTH_SHORT).show(); }
    }
    void openDownload(Store.Item it) {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            long id = Long.parseLong(it.url);
            Uri u = dm.getUriForDownloadedFile(id);
            String mime = dm.getMimeTypeForDownloadedFile(id);
            if (u == null) { Toast.makeText(this, "التنزيل لم يكتمل أو الملف محذوف", Toast.LENGTH_SHORT).show(); return; }
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (Exception e) { Toast.makeText(this, "لا يوجد تطبيق لفتح الملف. افتحه من تطبيق الملفات > Downloads", Toast.LENGTH_LONG).show(); }
    }

    // ---------- dialogs ----------
    TextView row(String text, int sp) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(sp); t.setTextColor(Color.WHITE);
        t.setPadding(dp(18), dp(14), dp(18), dp(14));
        return t;
    }
    AlertDialog.Builder dlg(String title) {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle(title);
    }
    String adBlockSummary() {
        String n = String.valueOf(AdBlock.blocked.get());
        return AdBlock.isEnabled() ? "مفعّل · حجب " + n + " طلب في هذه الجلسة" : "متوقّف · حجب " + n + " طلب في هذه الجلسة";
    }
    View menuHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(10));
        TextView title = new TextView(this);
        title.setText("جولدن فوكس");
        title.setTextSize(20);
        title.setTextColor(GOLD);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(14), 0, dp(2));
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText("مانع الإعلانات");
        name.setTextSize(17);
        name.setTextColor(Color.WHITE);
        final TextView count = new TextView(this);
        count.setText(adBlockSummary());
        count.setTextSize(13);
        count.setTextColor(Color.parseColor("#9FB0CC"));
        labels.addView(name);
        labels.addView(count);
        line.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        final Switch sw = new Switch(this);
        sw.setChecked(AdBlock.isEnabled());
        sw.setOnCheckedChangeListener((v, on) -> {
            AdBlock.setEnabled(on);
            store.putBool("adblock", on);
            count.setText(adBlockSummary());
            if (cur != null) cur.wv.reload();
        });
        line.addView(sw, new LinearLayout.LayoutParams(-2, -2));
        box.addView(line);
        return box;
    }
    void showMenu() {
        final String[] items = {
            "تبويب جديد", "تبويب خفي (Incognito)", "العلامات المرجعية", "السجل", "التنزيلات",
            "محرك فايرفوكس (تجريبي)",
            "نسخة سطح المكتب" + (desktop ? " (مفعّل)" : ""), "حجم الخط (" + textZoom + "%)",
            "مشاركة الصفحة", "خروج"};
        AlertDialog.Builder b = new AlertDialog.Builder(this, R.style.GfDialogTheme);
        b.setCustomTitle(menuHeader());
        b.setItems(items, (d, i) -> {
            switch (i) {
                case 0: newTab(false, HOME); break;
                case 1: newTab(true, HOME); break;
                case 2: showList("العلامات المرجعية", "bookmarks", false); break;
                case 3: showList("السجل", "history", true); break;
                case 4: showDownloads(); break;
                case 5: openFirefoxEngine(); break;
                case 6: desktop = !desktop; store.putBool("desktop", desktop); for (Tab t : tabs) { applyViewMode(t.wv); } if (cur != null) cur.wv.reload(); break;
                case 7: showZoom(); break;
                case 8: if (cur != null && cur.url.startsWith("http")) startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, cur.url), "مشاركة")); break;
                case 9: confirmQuit(); break;
            }
        });
        b.show();
    }
    void showZoom() {
        final int[] v = {80, 100, 120, 150, 180, 210};
        final String[] n = {"صغير جدًا 80%", "صغير 100%", "عادي 120%", "كبير 150%", "كبير جدًا 180%", "ضخم 210%"};
        dlg("حجم الخط").setItems(n, (d, i) -> { textZoom = v[i]; store.putInt("zoom", textZoom); for (Tab t : tabs) t.wv.getSettings().setTextZoom(textZoom); }).show();
    }
    void showList(final String title, final String key, final boolean clearable) {
        final ArrayList<Store.Item> l = store.load(key);
        if (l.isEmpty()) { Toast.makeText(this, "لا يوجد شيء هنا بعد", Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = l.get(i).title + "\n" + l.get(i).url;
        AlertDialog.Builder b = dlg(title + (clearable ? "" : "  (اضغط مطولًا للحذف)"));
        b.setItems(names, (d, i) -> load(l.get(i).url));
        if (clearable) b.setNeutralButton("مسح الكل", (d, i) -> store.save(key, new ArrayList<>()));
        final AlertDialog ad = b.create();
        ad.getListView().setOnItemLongClickListener((p, v, pos, id) -> { store.removeUrl(key, l.get(pos).url); ad.dismiss(); showListIfAny(title, key, clearable); return true; });
        ad.show();
    }
    void showListIfAny(String t, String k, boolean c) { if (!store.load(k).isEmpty()) showList(t, k, c); }
    void showDownloads() {
        final ArrayList<Store.Item> l = store.load("downloads");
        if (l.isEmpty()) { Toast.makeText(this, "لا توجد تنزيلات", Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = l.get(i).title;
        dlg("التنزيلات  (الملفات في مجلد Downloads)").setItems(names, (d, i) -> openDownload(l.get(i)))
            .setNeutralButton("مسح القائمة", (d, i) -> store.save("downloads", new ArrayList<>())).show();
    }
    void showTabs() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final AlertDialog.Builder b = dlg("التبويبات (" + tabs.size() + ")");
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        b.setView(sv);
        b.setPositiveButton("+ تبويب", null).setNegativeButton("+ خفي", null);
        final AlertDialog ad = b.create();
        for (final Tab t : new ArrayList<>(tabs)) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = row((t.incognito ? "خفي · " : "") + (t.title == null || t.title.isEmpty() ? t.url : t.title), 17);
            name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (t == cur) name.setTextColor(GOLD);
            name.setOnClickListener(v -> { select(t); ad.dismiss(); });
            ImageView x = iconRow(R.drawable.ic_close, "إغلاق التبويب");
            x.setOnClickListener(v -> { ad.dismiss(); closeTab(t); if (tabs.size() > 1 || true) showTabs(); });
            r.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(x, new LinearLayout.LayoutParams(-2, -2));
            box.addView(r);
        }
        ad.show();
        ad.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { ad.dismiss(); newTab(false, HOME); });
        ad.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> { ad.dismiss(); newTab(true, HOME); });
    }

    @Override protected void onPause() { super.onPause(); if (cur != null) cur.wv.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onResume() {
        super.onResume();
        if (cur != null) cur.wv.onResume();
        reportEngineIfItDied();
    }

    // ---------- the Firefox engine, in its own process ----------
    void openFirefoxEngine() {
        try {
            startActivity(new Intent(this, GeckoActivity.class));
        } catch (Throwable t) {
            Toast.makeText(this, "تعذّر فتح محرك فايرفوكس", Toast.LENGTH_SHORT).show();
        }
    }

    /** GeckoActivity clears the flag on a clean exit, so a flag still set here means the engine died. */
    void reportEngineIfItDied() {
        try {
            if (!store.getBool("gecko_running", false)) return;
            store.putBool("gecko_running", false);
            final String tail = Trace.tail(this, 10);
            new AlertDialog.Builder(this, R.style.GfDialogTheme)
                .setTitle("محرك فايرفوكس وقف")
                .setMessage("المحرك ده وقف على التليفون. آخر الخطوات اللي وصلها:\n\n" + tail)
                .setPositiveButton("انسخ التفاصيل", (d, i) -> {
                    try {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("goldenfox-engine", tail));
                        Toast.makeText(this, "تم النسخ", Toast.LENGTH_SHORT).show();
                    } catch (Throwable ignored) {}
                })
                .setNegativeButton("تمام", null)
                .show();
        } catch (Throwable ignored) {}
    }
    @Override protected void onDestroy() {
        for (Tab t : tabs) t.wv.destroy();
        super.onDestroy();
    }

    // ---------- readable failure instead of vanishing ----------
    void showFatal(String msg, Throwable t) {
        try {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(NAVY);
            box.setGravity(Gravity.CENTER);
            box.setPadding(dp(28), dp(40), dp(28), dp(40));
            TextView title = new TextView(this);
            title.setText("جولدن فوكس");
            title.setTextColor(GOLD); title.setTextSize(22); title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setGravity(Gravity.CENTER);
            TextView m = new TextView(this);
            m.setText(msg); m.setTextColor(Color.WHITE); m.setTextSize(17); m.setGravity(Gravity.CENTER);
            m.setPadding(0, dp(16), 0, dp(10));
            TextView d = new TextView(this);
            String detail = t == null ? "" : (t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage()));
            d.setText(detail); d.setTextColor(Color.parseColor("#9FB0CC")); d.setTextSize(12); d.setGravity(Gravity.CENTER);
            TextView again = new TextView(this);
            again.setText("إعادة المحاولة");
            again.setTextColor(NAVY); again.setTextSize(17); again.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(GOLD); bg.setCornerRadius(dp(24));
            again.setBackground(bg); again.setPadding(dp(30), dp(12), dp(30), dp(12));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2); alp.topMargin = dp(24);
            again.setOnClickListener(v -> recreate());
            box.addView(title); box.addView(m); box.addView(d); box.addView(again, alp);
            setContentView(box);
        } catch (Throwable ignored) { finish(); }
    }
}
