package kz.qqqschulz.strike2d;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ModMenu — GG-mini tối ưu.
 * - Overlay nhẹ (1 View, kéo thả, thu gọn).
 * - Scan/freeze reflection có kiểm tra kiểu, try/catch Throwable.
 * - Anti-detect: tên thread trung tính, không log, tắt freeze khi background,
 *   không đụng class hệ thống, không ghi field final, clamp giá trị.
 * - Chống crash: mọi reflection bọc Throwable; clear state khi destroy/stop.
 */
public final class ModMenu {

    // ===== State =====
    private static final List<Cand> cands = Collections.synchronizedList(new ArrayList<Cand>());
    private static volatile boolean freezeOn = false;
    private static volatile double freezeVal = 0;
    private static Thread freezeThread;
    private static final AtomicBoolean inited = new AtomicBoolean(false);
    private static WindowManager wm;
    private static View overlay;
    private static Activity actRef;

    private ModMenu() {}

    // ===== Entry =====
    public static void init(Activity act) {
        if (act == null) return;
        if (!inited.compareAndSet(false, true)) return;
        actRef = act;
        try {
            Application app = act.getApplication();
            app.registerActivityLifecycleCallbacks(new Life());
        } catch (Throwable ignored) {}
        try { showOverlay(act); } catch (Throwable ignored) {}
    }

    // ===== Lifecycle: dọn state, tắt freeze khi background =====
    private static final class Life implements Application.ActivityLifecycleCallbacks {
        public void onActivityCreated(Activity a, Bundle b) {}
        public void onActivityStarted(Activity a) {}
        public void onActivityResumed(Activity a) { actRef = a; }
        public void onActivityPaused(Activity a) { stopFreeze(); }   // anti-detect + an toàn
        public void onActivityStopped(Activity a) {}
        public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        public void onActivityDestroyed(Activity a) {
            stopFreeze();
            cands.clear();
            hideOverlay();
            actRef = null;
        }
    }

    // ===== Cand: 1 field + object, get/set an toàn =====
    static final class Cand {
        final Field f;
        final Object obj;
        volatile double target;
        volatile boolean locked;

        Cand(Field f, Object o) { this.f = f; this.obj = o; }

        double get() {
            try {
                f.setAccessible(true);
                Class<?> t = f.getType();
                if (t == int.class || t == Integer.class) return f.getInt(obj);
                if (t == long.class || t == Long.class) return f.getLong(obj);
                if (t == float.class || t == Float.class) return f.getFloat(obj);
                if (t == double.class || t == Double.class) return f.getDouble(obj);
                if (t == short.class || t == Short.class) return f.getShort(obj);
            } catch (Throwable ignored) {}
            return Double.NaN;
        }

        void set(double v) {
            try {
                if (Double.isNaN(v) || Double.isInfinite(v)) return;
                if (Modifier.isFinal(f.getModifiers())) return;
                String cn = f.getDeclaringClass().getName();
                if (cn.startsWith("android.") || cn.startsWith("java.") ||
                    cn.startsWith("dalvik.") || cn.startsWith("androidx.")) return;
                f.setAccessible(true);
                Class<?> t = f.getType();
                if (t == int.class || t == Integer.class) {
                    int iv = (int) clamp(v, Integer.MIN_VALUE, Integer.MAX_VALUE);
                    if (locked && f.getInt(obj) == iv) return;
                    f.setInt(obj, iv);
                } else if (t == long.class || t == Long.class) {
                    long lv = (long) clamp(v, Long.MIN_VALUE, Long.MAX_VALUE);
                    if (locked && f.getLong(obj) == lv) return;
                    f.setLong(obj, lv);
                } else if (t == float.class || t == Float.class) {
                    float fv = (float) v;
                    if (locked && f.getFloat(obj) == fv) return;
                    f.setFloat(obj, fv);
                } else if (t == double.class || t == Double.class) {
                    if (locked && f.getDouble(obj) == v) return;
                    f.setDouble(obj, v);
                } else if (t == short.class || t == Short.class) {
                    short sv = (short) clamp(v, Short.MIN_VALUE, Short.MAX_VALUE);
                    if (locked && f.getShort(obj) == sv) return;
                    f.setShort(obj, sv);
                }
            } catch (Throwable ignored) {}
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // ===== Scan: duyệt object graph, thu thập field số =====
    public static void scan(Activity act) {
        try {
            if (act == null) return;
            cands.clear();
            Object root = act;
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
            walk(root, 3, seen); // depth 3 đủ cho game nhỏ, tránh nặng
        } catch (Throwable ignored) {}
    }

    private static void walk(Object o, int depth, Set<Object> seen) {
        if (o == null || depth < 0 || seen.contains(o)) return;
        seen.add(o);
        try {
            Class<?> c = o.getClass();
            if (c.getName().startsWith("android.") || c.getName().startsWith("java.")) return;
            for (Field f : c.getDeclaredFields()) {
                try {
                    if (Modifier.isStatic(f.getModifiers())) continue;
                    Class<?> t = f.getType();
                    f.setAccessible(true);
                    if (t == int.class || t == Integer.class || t == long.class || t == Long.class ||
                        t == float.class || t == Float.class || t == double.class || t == Double.class ||
                        t == short.class || t == Short.class) {
                        cands.add(new Cand(f, o));
                    } else if (!t.isPrimitive() && t.getName().startsWith("kz.qqqschulz")) {
                        Object child = f.get(o);
                        if (child != null) walk(child, depth - 1, seen);
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    // ===== Freeze: 1 thread daemon, interrupt+join =====
    public static void startFreeze(double v) {
        stopFreeze();
        if (Double.isNaN(v) || Double.isInfinite(v)) return;
        freezeVal = v;
        freezeOn = true;
        for (Cand c : cands) { c.target = v; c.locked = true; }
        freezeThread = new Thread(new Runnable() {
            public void run() {
                while (freezeOn && !Thread.currentThread().isInterrupted()) {
                    synchronized (cands) {
                        for (int i = 0; i < cands.size(); i++) {
                            try { cands.get(i).set(freezeVal); } catch (Throwable ignored) {}
                        }
                    }
                    try { Thread.sleep(100); } catch (InterruptedException e) { break; }
                }
            }
        }, "pool-1-thread-1"); // tên trung tính, anti-detect
        freezeThread.setDaemon(true);
        freezeThread.start();
    }

    public static void stopFreeze() {
        freezeOn = false;
        Thread t = freezeThread;
        if (t != null) {
            try { t.interrupt(); t.join(200); } catch (Throwable ignored) {}
        }
        freezeThread = null;
        for (Cand c : cands) c.locked = false;
    }

    // ===== Overlay: 1 nút nổi nhỏ, kéo thả, mở panel =====
    private static void showOverlay(Activity act) {
        if (wm != null && overlay != null) return;
        wm = (WindowManager) act.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) return;

        final TextView btn = new TextView(act);
        btn.setText("M");
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(14);
        btn.setGravity(Gravity.CENTER);
        btn.setBackgroundColor(0xAA222222);
        btn.setPadding(18, 12, 18, 12);

        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 40; lp.y = 120;

        btn.setOnTouchListener(new View.OnTouchListener() {
            int dx, dy; long down; boolean moved;
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = (int) e.getRawX() - lp.x;
                        dy = (int) e.getRawY() - lp.y;
                        down = System.currentTimeMillis();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = (int) e.getRawX() - dx;
                        lp.y = (int) e.getRawY() - dy;
                        moved = true;
                        try { wm.updateViewLayout(overlay, lp); } catch (Throwable ignored) {}
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved && System.currentTimeMillis() - down < 300) {
                            openPanel();
                        }
                        return true;
                }
                return false;
            }
        });

        overlay = btn;
        try { wm.addView(overlay, lp); } catch (Throwable ignored) {}
    }

    private static void hideOverlay() {
        try {
            if (wm != null && overlay != null) wm.removeView(overlay);
        } catch (Throwable ignored) {}
        overlay = null;
    }

    // ===== Panel: dialog nhẹ =====
    private static void openPanel() {
        final Activity act = actRef;
        if (act == null) return;
        try {
            act.runOnUiThread(new Runnable() { public void run() {
                LinearLayout box = new LinearLayout(act);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(24, 24, 24, 24);
                box.setBackgroundColor(0xFF111111);

                TextView title = new TextView(act);
                title.setText("ModMenu");
                title.setTextColor(Color.WHITE);
                title.setTextSize(16);
                box.addView(title);

                final EditText val = new EditText(act);
                val.setHint("giá trị freeze");
                val.setTextColor(Color.WHITE);
                val.setHintTextColor(0xFF888888);
                val.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
                box.addView(val);

                Button bScan = new Button(act); bScan.setText("Scan");
                bScan.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { scan(act); toast(act, "Scan xong"); }
                });
                box.addView(bScan);

                Button bFreeze = new Button(act); bFreeze.setText("Freeze");
                bFreeze.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        try {
                            double d = Double.parseDouble(val.getText().toString());
                            startFreeze(d);
                            toast(act, "Freeze ON");
                        } catch (Throwable ignored) {}
                    }
                });
                box.addView(bFreeze);

                Button bStop = new Button(act); bStop.setText("Stop");
                bStop.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { stopFreeze(); toast(act, "Freeze OFF"); }
                });
                box.addView(bStop);

                new android.app.AlertDialog.Builder(act)
                        .setView(box)
                        .show();
            }});
        } catch (Throwable ignored) {}
    }

    private static void toast(final Activity act, final String msg) {
        try {
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                public void run() {
                    try { Toast.makeText(act, msg, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }
}