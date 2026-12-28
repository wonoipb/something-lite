package com.somethinglite.launcher;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Drives the real launcher by touch, inside its own window only. Java and framework classes only, so it also runs
 * against the shrunk release build. The user's own layout and settings are put back at the end.
 * Run: adb shell am instrument -w com.somethinglite.launcher.test/com.somethinglite.launcher.Gestures
 */
public class Gestures extends Instrumentation {
    private Activity a;
    private final StringBuilder log = new StringBuilder("\n");
    private int bad = 0;

    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }

    private View root() { return a.getWindow().getDecorView(); }
    private void sleep(long ms) { SystemClock.sleep(ms); waitForIdleSync(); }
    private void check(String what, boolean ok) { log.append(ok ? "OK    " : "GAGAL ").append(what).append('\n'); if (!ok) bad++; }

    private void all(View v, List<View> out) { if (v.getVisibility() != View.VISIBLE) return; out.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) all(((ViewGroup) v).getChildAt(i), out); }
    private List<View> seen() { final List<View> l = new ArrayList<>(); runOnMainSync(() -> all(root(), l)); return l; }
    private View named(String s) { for (View v : seen()) { CharSequence d = v.getContentDescription(); if (d != null && d.toString().equals(s) || v instanceof TextView && !(v instanceof EditText) && s.contentEquals(((TextView) v).getText())) return v; } return null; }
    private <T> T kind(Class<T> c) { for (View v : seen()) if (c.isInstance(v)) return c.cast(v); return null; }
    private float[] mid(View v) { int[] p = new int[2]; v.getLocationOnScreen(p); return new float[]{p[0] + v.getWidth() / 2f, p[1] + v.getHeight() / 2f}; }

    private void send(long down, int act, float x, float y) { MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), act, x, y, 0); e.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN); sendPointerSync(e); e.recycle(); }
    private void drag(float x1, float y1, float x2, float y2, long hold) {
        long d = SystemClock.uptimeMillis(); send(d, MotionEvent.ACTION_DOWN, x1, y1); if (hold > 0) SystemClock.sleep(hold);
        for (int i = 1; i <= 14; i++) { send(d, MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * i / 14, y1 + (y2 - y1) * i / 14); SystemClock.sleep(12); }
        send(d, MotionEvent.ACTION_UP, x2, y2); sleep(600);
    }
    private void touch(View v, long hold) { float[] m = mid(v); long d = SystemClock.uptimeMillis(); send(d, MotionEvent.ACTION_DOWN, m[0], m[1]); SystemClock.sleep(hold); send(d, MotionEvent.ACTION_UP, m[0], m[1]); sleep(500); }
    private void back() { sendKeyDownUpSync(KeyEvent.KEYCODE_BACK); sleep(600); }

    private void shot(String name) {
        try { final View v = root(); final Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); runOnMainSync(() -> v.draw(new Canvas(b)));
            try (FileOutputStream o = new FileOutputStream(new File(getTargetContext().getExternalFilesDir(null), name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } } catch (Exception e) { log.append("tangkapan ").append(name).append(": ").append(e).append('\n'); }
    }

    @SuppressWarnings("unchecked")
    private static void restore(SharedPreferences p, Map<String, ?> old) {
        SharedPreferences.Editor e = p.edit().clear();
        for (Map.Entry<String, ?> x : old.entrySet()) { Object v = x.getValue(); if (v instanceof Integer) e.putInt(x.getKey(), (Integer) v); else if (v instanceof Boolean) e.putBoolean(x.getKey(), (Boolean) v); else if (v instanceof Set) e.putStringSet(x.getKey(), (Set<String>) v); else e.putString(x.getKey(), (String) v); }
        e.commit();
    }

    @Override public void onStart() {
        SharedPreferences prefs = getTargetContext().getSharedPreferences("lite", 0); Map<String, ?> old = new java.util.HashMap<>(prefs.getAll());
        try { run(); } catch (Throwable t) { bad++; log.append("BERHENTI ").append(android.util.Log.getStackTraceString(t)); }
        restore(prefs, old); Bundle r = new Bundle(); r.putString(REPORT_KEY_STREAMRESULT, log + (bad == 0 ? "SEMUA LULUS\n" : bad + " MASALAH\n")); finish(bad == 0 ? Activity.RESULT_OK : 1, r);
    }

    private void run() {
        a = startActivitySync(new Intent(Intent.ACTION_MAIN).setClassName(getTargetContext(), "com.somethinglite.launcher.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); sleep(2500);
        float w = root().getWidth(), h = root().getHeight();
        check("ikon tampil di layar utama", named("Chrome") != null);

        drag(w / 2, h * .7f, w / 2, h * .25f, 0); GridView g = kind(GridView.class);
        check("usap ke atas membuka semua aplikasi (" + (g == null ? 0 : g.getCount()) + ")", g != null && g.getCount() > 20); shot("daftar");
        drag(w / 2, h * .75f, w / 2, h * .3f, 0); check("daftar bisa digulir dan tetap terbuka", kind(GridView.class) != null);
        final EditText q = kind(EditText.class); final GridView gg = g;
        runOnMainSync(() -> gg.setSelection(0)); sleep(300);
        runOnMainSync(() -> q.setText("cam")); sleep(400); check("pencarian 'cam' (" + g.getCount() + ")", g.getCount() >= 1 && g.getCount() < 6);
        runOnMainSync(() -> q.setText("zzqq")); sleep(400); check("tanpa hasil menawarkan web", kind(GridView.class) == null); shot("kosong");
        back(); check("kembali mengosongkan pencarian", q.getText().length() == 0 && kind(GridView.class) != null);
        View row = g.getChildAt(0); touch(row, 700); check("tekan lama di daftar membuka menu", named("App info") != null || named("Info aplikasi") != null); shot("menu-daftar");
        back(); check("kembali menutup menu, daftar tetap ada", named("App info") == null && kind(GridView.class) != null);
        drag(w / 2, h * .35f, w / 2, h * .85f, 0); check("usap ke bawah menutup daftar", kind(GridView.class) == null && named("Chrome") != null);

        View y = named("YouTube"); touch(y, 700); check("tekan lama ikon membuka menu", named("Remove from Home") != null || named("Lepas dari layar utama") != null); shot("menu");
        back();
        View s = named("Settings"); float[] from = mid(s); float cell = s.getWidth(); drag(from[0], from[1], from[0] + cell * 2, from[1], 700); View s2 = named("Settings");
        check("geser ikon ke petak kosong", s2 != null && Math.abs(mid(s2)[0] - from[0] - cell * 2) < cell / 2);
        View m = named("Maps"), t = named("TikTok"); float[] pm = mid(m), pt = mid(t); drag(pm[0], pm[1], pt[0], pt[1], 700);
        check("geser ke ikon lain bertukar tempat", Math.abs(mid(named("Maps"))[1] - pt[1]) < cell / 2 && Math.abs(mid(named("TikTok"))[1] - pm[1]) < cell / 2);

        long d = SystemClock.uptimeMillis(); send(d, MotionEvent.ACTION_DOWN, w * .7f, h * .3f); SystemClock.sleep(700); send(d, MotionEvent.ACTION_UP, w * .7f, h * .3f); sleep(500);
        View one = named("One colour"); check("tekan lama layar kosong membuka setelan", one != null); shot("setelan");
        if (one != null) { touch(one, 60); sleep(1500); back(); shot("satu-warna"); }
        View look = named("Use light look"); if (look == null) look = named("Use dark look"); String was = String.valueOf(look.getContentDescription()); touch(look, 60); sleep(1500);
        check("tombol matahari/bulan mengganti tampilan", named(was) == null); shot("tampilan-lain");

        drag(w / 2, h * .3f, w / 2, h * .6f, 0); sleep(800); final boolean[] f = {true}; runOnMainSync(() -> f[0] = root().hasWindowFocus()); check("usap ke bawah membuka notifikasi", !f[0]);
    }
}
