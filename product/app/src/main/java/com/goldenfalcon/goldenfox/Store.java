package com.goldenfalcon.goldenfox;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

/** Tiny persistent lists (bookmarks, history, downloads) in SharedPreferences. */
final class Store {
    static final class Item { String title, url; long t; }
    private final SharedPreferences sp;
    Store(Context c) { sp = c.getSharedPreferences("gf", Context.MODE_PRIVATE); }

    ArrayList<Item> load(String key) {
        ArrayList<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Item it = new Item(); it.title = o.optString("t"); it.url = o.optString("u"); it.t = o.optLong("d");
                out.add(it);
            }
        } catch (Exception ignored) {}
        return out;
    }
    void save(String key, ArrayList<Item> l) {
        JSONArray a = new JSONArray();
        try {
            for (Item it : l) { JSONObject o = new JSONObject(); o.put("t", it.title); o.put("u", it.url); o.put("d", it.t); a.put(o); }
        } catch (Exception ignored) {}
        sp.edit().putString(key, a.toString()).apply();
    }
    void addFront(String key, String title, String url, int max, boolean dedupe) {
        ArrayList<Item> l = load(key);
        if (dedupe) for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).url.equals(url)) l.remove(i);
        Item it = new Item(); it.title = (title == null || title.isEmpty()) ? url : title; it.url = url; it.t = System.currentTimeMillis();
        l.add(0, it);
        while (l.size() > max) l.remove(l.size() - 1);
        save(key, l);
    }
    boolean hasUrl(String key, String url) { for (Item i : load(key)) if (i.url.equals(url)) return true; return false; }
    void removeUrl(String key, String url) { ArrayList<Item> l = load(key); for (int i = l.size()-1; i>=0; i--) if (l.get(i).url.equals(url)) l.remove(i); save(key, l); }
    int getInt(String k, int d) { return sp.getInt(k, d); }
    void putInt(String k, int v) { sp.edit().putInt(k, v).apply(); }
    boolean getBool(String k, boolean d) { return sp.getBoolean(k, d); }
    void putBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
}


