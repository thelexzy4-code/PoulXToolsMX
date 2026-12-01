package com.poulxtools.mx;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    /** Satu aplikasi yang bisa dibuka. */
    private static class AppItem {
        String pkg;
        String name;
        Drawable icon;
        long size;
        boolean game;
    }

    private static final int[][] ACCENTS = {
            {0xFF6D28D9, 0xFF4C1D95},
            {0xFF5B21B6, 0xFF3B0F8C},
            {0xFF7E22CE, 0xFF581C87},
            {0xFF4C1D95, 0xFF2E1065}
    };
    private static final int[] PAGES = {
            R.id.pageHome, R.id.pageLauncher, R.id.pageBoost, R.id.pageInfo, R.id.pageSetting
    };
    private static final int[] NAVS = {R.id.nav0, R.id.nav1, R.id.nav2, R.id.nav3, R.id.nav4};
    private static final int TEXT = 0xFFF1EAFF;
    private static final int MUTED = 0xFF9A85C4;
    private static final int LIGHT = 0xFFA78BFA;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<AppItem> apps = new ArrayList<>();
    private SharedPreferences prefs;
    private Ring ringRam, ringBaterai, ringMemori;
    private Chart chart;
    private int tab = 0;
    private boolean scanning = false;
    private boolean loaded = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (prefs.getBoolean("live", true)) updateStats();
            handler.postDelayed(this, 2000);
        }
    };

    // ===================== SIKLUS APLIKASI =====================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF0D0A1F);
        getWindow().setNavigationBarColor(0xFF0D0A1F);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("poulxtools", Context.MODE_PRIVATE);

        setupHeader();

        ringRam = new Ring();
        ringBaterai = new Ring();
        ringMemori = new Ring();
        chart = new Chart();
        findViewById(R.id.ringRam).setBackground(ringRam);
        findViewById(R.id.ringBaterai).setBackground(ringBaterai);
        findViewById(R.id.ringMemori).setBackground(ringMemori);
        findViewById(R.id.chart).setBackground(chart);

        for (int i = 0; i < NAVS.length; i++) {
            final int index = i;
            findViewById(NAVS[i]).setOnClickListener(v -> showTab(index));
        }
        findViewById(R.id.btnSemua).setOnClickListener(v -> showTab(1));
        findViewById(R.id.btnTambah).setOnClickListener(v -> showTab(1));
        findViewById(R.id.btnClean).setOnClickListener(v -> cleanRam());

        setupTiles();
        setupSettings();

        ((EditText) findViewById(R.id.inputCari)).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderApps();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        String lastClean = prefs.getString("lastClean", null);
        if (lastClean != null) setText(R.id.txtClean, lastClean);

        applyAccent();
        showSpec();
        showTab(prefs.getInt("tab", 0));
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStats();
        handler.postDelayed(ticker, 2000);
        scanApps(); // deteksi ulang, siapa tahu ada game baru atau dihapus
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    @Override
    public void onBackPressed() {
        if (tab != 0) showTab(0);
        else super.onBackPressed();
    }

    // ===================== TAMPILAN =====================

    private void setupHeader() {
        SpannableString brand = new SpannableString("PoulXTools");
        brand.setSpan(new ForegroundColorSpan(LIGHT), 4, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) findViewById(R.id.txtBrand)).setText(brand);
        // logo opsional: res/drawable-nodpi/ic.png
        ImageView logo = findViewById(R.id.imgLogo);
        int id = getResources().getIdentifier("ic", "drawable", getPackageName());
        if (id != 0) logo.setImageResource(id);
        else logo.setVisibility(View.GONE);
    }

    private void showTab(int index) {
        if (index < 0 || index >= PAGES.length) index = 0;
        tab = index;
        for (int i = 0; i < PAGES.length; i++) {
            findViewById(PAGES[i]).setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        prefs.edit().putInt("tab", index).apply();
        paintNav();
    }

    private void paintNav() {
        int[] accent = accent();
        for (int i = 0; i < NAVS.length; i++) {
            TextView nav = findViewById(NAVS[i]);
            boolean on = i == tab;
            int color = on ? Color.WHITE : MUTED;
            NavIcon icon = new NavIcon(i, color);
            icon.setBounds(0, 0, dp(20), dp(20));
            nav.setCompoundDrawables(null, icon, null, null);
            nav.setCompoundDrawablePadding(dp(3));
            nav.setTextColor(color);
            nav.setBackground(on ? rounded(accent[1], 0xFF2A1260, 16) : null);
        }
    }

    private void setupTiles() {
        bindTile(R.id.tileDisplay, Settings.ACTION_DISPLAY_SETTINGS);
        bindTile(R.id.tileDev, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        bindTile(R.id.tileSaver, Settings.ACTION_BATTERY_SAVER_SETTINGS);
        bindTile(R.id.tileDnd, "android.settings.ZEN_MODE_SETTINGS");
        bindTile(R.id.tileApps, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS);
        bindTile(R.id.tileStorage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
        bindTile(R.id.tileWifi, Settings.ACTION_WIFI_SETTINGS);
        bindTile(R.id.tileBattery, Intent.ACTION_POWER_USAGE_SUMMARY);
    }

    private void bindTile(int id, String action) {
        TextView tile = findViewById(id);
        // baris pertama dibuat kecil dan redup
        String text = tile.getText().toString();
        int cut = text.indexOf('\n');
        if (cut > 0) {
            SpannableString s = new SpannableString(text);
            s.setSpan(new ForegroundColorSpan(MUTED), 0, cut, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new android.text.style.RelativeSizeSpan(0.75f), 0, cut,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tile.setText(s);
        }
        tile.setOnClickListener(v -> {
            try {
                startActivity(new Intent(action));
            } catch (Exception e) {
                toast("Menu ini tidak tersedia di HP kamu");
            }
        });
    }

    private void setupSettings() {
        Switch live = findViewById(R.id.swLive);
        Switch notif = findViewById(R.id.swNotif);
        live.setChecked(prefs.getBoolean("live", true));
        notif.setChecked(prefs.getBoolean("notif", true));
        live.setOnCheckedChangeListener((CompoundButton b, boolean on) ->
                prefs.edit().putBoolean("live", on).apply());
        notif.setOnCheckedChangeListener((CompoundButton b, boolean on) ->
                prefs.edit().putBoolean("notif", on).apply());

        int[] dots = {R.id.accent0, R.id.accent1, R.id.accent2, R.id.accent3};
        for (int i = 0; i < dots.length; i++) {
            final int index = i;
            findViewById(dots[i]).setOnClickListener(v -> {
                prefs.edit().putInt("accent", index).apply();
                applyAccent();
                toast("Warna diperbarui");
            });
        }
        findViewById(R.id.btnReset).setOnClickListener(v -> {
            prefs.edit().remove("pinned").remove("hidden").apply();
            renderGames();
            renderApps();
            toast("Game Cepat direset");
        });
    }

    private int[] accent() {
        int i = prefs.getInt("accent", 0);
        return ACCENTS[i >= 0 && i < ACCENTS.length ? i : 0];
    }

    private void applyAccent() {
        int[] accent = accent();
        findViewById(R.id.banner).setBackground(rounded(accent[1], 0xFF150A30, 22));
        findViewById(R.id.btnClean).setBackground(rounded(accent[0], accent[1], 30));
        findViewById(R.id.btnReset).setBackground(rounded(accent[0], accent[1], 30));
        int[] dots = {R.id.accent0, R.id.accent1, R.id.accent2, R.id.accent3};
        for (int i = 0; i < dots.length; i++) {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(ACCENTS[i][0]);
            if (ACCENTS[i][0] == accent[0]) d.setStroke(dp(3), Color.WHITE);
            findViewById(dots[i]).setBackground(d);
        }
        chart.color = accent[0];
        chart.invalidateSelf();
        paintNav();
    }

    private GradientDrawable rounded(int start, int end, int radius) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        d.setCornerRadius(dp(radius));
        return d;
    }

    // ===================== DETEKSI GAME & APLIKASI =====================

    private void scanApps() {
        if (scanning) return;
        scanning = true;
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<AppItem> found = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            try {
                for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
                    ApplicationInfo info = r.activityInfo.applicationInfo;
                    if (info.packageName.equals(getPackageName()) || !seen.add(info.packageName)) {
                        continue;
                    }
                    try {
                        AppItem a = new AppItem();
                        a.pkg = info.packageName;
                        a.name = info.loadLabel(pm).toString();
                        a.icon = info.loadIcon(pm);
                        a.size = apkSize(info);
                        a.game = isGame(info);
                        found.add(a);
                    } catch (Exception ignored) {
                        // lewati aplikasi yang gagal dibaca
                    }
                }
            } catch (Exception ignored) {
                // daftar tetap kosong kalau sistem menolak
            }
            Collections.sort(found, (x, y) -> x.name.compareToIgnoreCase(y.name));
            runOnUiThread(() -> {
                scanning = false;
                loaded = true;
                if (isDestroyed()) return;
                apps.clear();
                apps.addAll(found);
                Set<String> games = new HashSet<>();
                for (AppItem a : apps) if (a.game) games.add(a.pkg);
                prefs.edit().putStringSet("games", games).apply();
                renderGames();
                renderApps();
            });
        }).start();
    }

    @SuppressWarnings("deprecation")
    private boolean isGame(ApplicationInfo info) {
        if ((info.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return true;
        return Build.VERSION.SDK_INT >= 26 && info.category == ApplicationInfo.CATEGORY_GAME;
    }

    /** Ukuran file APK (termasuk split APK), belum termasuk data game. */
    private long apkSize(ApplicationInfo info) {
        long total = new File(info.sourceDir).length();
        if (info.splitSourceDirs != null) {
            for (String path : info.splitSourceDirs) total += new File(path).length();
        }
        return total;
    }

    /** Salinan, karena Set dari SharedPreferences tidak boleh diubah langsung. */
    private Set<String> saved(String key) {
        return new HashSet<>(prefs.getStringSet(key, new HashSet<String>()));
    }

    private boolean inQuick(AppItem a) {
        if (saved("pinned").contains(a.pkg)) return true;
        return a.game && !saved("hidden").contains(a.pkg);
    }

    private void toggleQuick(AppItem a) {
        Set<String> pinned = saved("pinned");
        Set<String> hidden = saved("hidden");
        boolean remove = inQuick(a);
        if (remove) {
            pinned.remove(a.pkg);
            hidden.add(a.pkg);
        } else {
            hidden.remove(a.pkg);
            pinned.add(a.pkg);
        }
        prefs.edit().putStringSet("pinned", pinned).putStringSet("hidden", hidden).apply();
        toast(a.name + (remove ? " dilepas dari Game Cepat" : " dipasang ke Game Cepat"));
        renderGames();
        renderApps();
    }

    private void renderGames() {
        if (!loaded) return;
        LinearLayout list = findViewById(R.id.listGame);
        list.removeAllViews();
        for (AppItem a : apps) {
            if (inQuick(a)) list.addView(row(a, false));
        }
        int n = list.getChildCount();
        setText(R.id.txtGameStatus, n == 0
                ? "Belum ada game terdeteksi. Buka Launcher lalu tekan lama aplikasinya."
                : n + " item. Ketuk untuk main, tekan lama untuk melepas.");
    }

    private void renderApps() {
        if (!loaded) return;
        LinearLayout list = findViewById(R.id.listApp);
        list.removeAllViews();
        String q = ((EditText) findViewById(R.id.inputCari)).getText()
                .toString().trim().toLowerCase(Locale.ROOT);
        for (AppItem a : apps) {
            if (a.name.toLowerCase(Locale.ROOT).contains(q) || a.pkg.contains(q)) {
                list.addView(row(a, inQuick(a)));
            }
        }
        setText(R.id.txtAppStatus, list.getChildCount() + " aplikasi");
    }

    /** Baris daftar: ikon asli, nama, ukuran. */
    private View row(AppItem a, boolean star) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF08040F);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0xFF2B1858);
        row.setBackground(bg);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(8);
        row.setLayoutParams(rowParams);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(a.icon);
        row.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textParams.leftMargin = dp(12);
        textParams.rightMargin = dp(8);

        TextView name = new TextView(this);
        name.setText(a.name);
        name.setTextColor(TEXT);
        name.setTextSize(14);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(name);

        TextView size = new TextView(this);
        size.setText("APK " + formatSize(a.size) + (a.game ? "  •  Game" : ""));
        size.setTextColor(MUTED);
        size.setTextSize(11);
        texts.addView(size);
        row.addView(texts, textParams);

        TextView mark = new TextView(this);
        mark.setText(star ? "★  ▶" : "▶");
        mark.setTextColor(LIGHT);
        mark.setTextSize(14);
        row.addView(mark);

        row.setOnClickListener(v -> launch(a));
        row.setOnLongClickListener(v -> {
            toggleQuick(a);
            return true;
        });
        return row;
    }

    private void launch(AppItem a) {
        Intent i = getPackageManager().getLaunchIntentForPackage(a.pkg);
        if (i == null) {
            toast(a.name + " tidak bisa dibuka");
            return;
        }
        try {
            startActivity(i);
        } catch (Exception e) {
            toast(a.name + " tidak bisa dibuka");
        }
    }

    // ===================== RAM CLEANER =====================

    private ActivityManager.MemoryInfo memory() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        return m;
    }

    private void cleanRam() {
        TextView button = findViewById(R.id.btnClean);
        button.setEnabled(false);
        button.setText("Membersihkan…");
        new Thread(() -> {
            long before = memory().availMem;
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            try {
                for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
                    String pkg = r.activityInfo.packageName;
                    if (!pkg.equals(getPackageName())) am.killBackgroundProcesses(pkg);
                }
            } catch (Exception ignored) {
                // sebagian sistem membatasi fitur ini
            }
            System.gc();
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            // angka asli: selisih RAM bebas sebelum dan sesudah
            long freed = Math.max(0, memory().availMem - before) / (1024 * 1024);
            String result = freed + " MB dibebaskan.";
            if (Build.VERSION.SDK_INT >= 34) {
                result += " Android 14 ke atas membatasi penutupan aplikasi lain.";
            }
            final String message = result;
            prefs.edit().putString("lastClean", message).apply();
            runOnUiThread(() -> {
                button.setEnabled(true);
                button.setText("Bersihkan RAM");
                setText(R.id.txtClean, message);
                toast(freed + " MB dibebaskan");
                updateStats();
            });
        }).start();
    }

    // ===================== INFO HP =====================

    private void updateStats() {
        ActivityManager.MemoryInfo m = memory();
        long ramUsed = m.totalMem - m.availMem;
        int ramPct = m.totalMem > 0 ? (int) (ramUsed * 100 / m.totalMem) : 0;
        setText(R.id.txtRam, ramPct + "%");
        setText(R.id.subRam, formatSize(ramUsed) + " / " + formatSize(m.totalMem));
        ringRam.set(ramPct, LIGHT);

        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long total = fs.getTotalBytes();
        long free = fs.getAvailableBytes();
        int stoPct = total > 0 ? (int) ((total - free) * 100 / total) : 0;
        setText(R.id.txtMemori, stoPct + "%");
        setText(R.id.subMemori, formatSize(free) + " sisa");
        ringMemori.set(stoPct, LIGHT);

        String live = "RAM terpakai: " + formatSize(ramUsed)
                + "\nRAM bebas: " + formatSize(m.availMem)
                + "\nRAM total: " + formatSize(m.totalMem);

        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            float temp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
            int pct = level >= 0 && scale > 0 ? level * 100 / scale : 0;
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING;
            setText(R.id.txtBaterai, pct + "%");
            setText(R.id.subBaterai, String.format(Locale.US, "%.1f°C", temp));
            ringBaterai.set(pct, LIGHT);
            chart.add(temp);
            setText(R.id.txtChart, String.format(Locale.US, "Sekarang %.1f°C", temp));
            live += "\nBaterai: " + pct + "%" + (charging ? " (mengisi)" : "")
                    + String.format(Locale.US, "\nSuhu baterai: %.1f °C", temp);
        }
        setText(R.id.txtLive, live);
    }

    @SuppressWarnings("deprecation")
    private void showSpec() {
        DisplayMetrics d = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(d);
        String chip = Build.HARDWARE;
        if (Build.VERSION.SDK_INT >= 31) chip = Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL;
        String model = Build.MANUFACTURER + " " + Build.MODEL;
        setText(R.id.txtDevice, model + " · Android " + Build.VERSION.RELEASE);
        setText(R.id.txtSpec, "Model: " + model
                + "\nVersi Android: " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")"
                + "\nProsesor: " + chip
                + "\nJumlah core: " + Runtime.getRuntime().availableProcessors()
                + "\nArsitektur: " + Build.SUPPORTED_ABIS[0]
                + "\nResolusi: " + d.widthPixels + " × " + d.heightPixels);
    }

    // ===================== BANTUAN =====================

    private void setText(int id, String text) {
        ((TextView) findViewById(id)).setText(text);
    }

    private void toast(String text) {
        if (prefs.getBoolean("notif", true)) {
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String formatSize(long bytes) {
        if (bytes >= 1073741824L) {
            return String.format(Locale.US, "%.1f GB", bytes / 1073741824.0);
        }
        return String.format(Locale.US, "%.0f MB", bytes / 1048576.0);
    }

    // ===================== GAMBAR (ring, grafik, ikon) =====================

    private abstract static class Art extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static class Ring extends Art {
        private int percent = 0;
        private int color = LIGHT;

        void set(int p, int c) {
            percent = p;
            color = c;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            float stroke = getBounds().width() * 0.11f;
            RectF r = new RectF(getBounds());
            r.inset(stroke / 2, stroke / 2);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(0xFF24123F);
            canvas.drawArc(r, 0, 360, false, paint);
            paint.setColor(color);
            canvas.drawArc(r, -90, percent * 3.6f, false, paint);
        }
    }

    private static class Chart extends Art {
        private final float[] values = new float[30];
        int color = 0xFF6D28D9;

        void add(float v) {
            System.arraycopy(values, 1, values, 0, values.length - 1);
            values[values.length - 1] = v;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            RectF area = new RectF(getBounds());
            float step = area.width() / values.length;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            for (int i = 0; i < values.length; i++) {
                if (values[i] <= 0) continue;
                float h = Math.min(1f, values[i] / 60f) * area.height();
                float left = area.left + i * step;
                canvas.drawRoundRect(new RectF(left + step * 0.15f, area.bottom - h,
                        left + step * 0.85f, area.bottom), step * 0.25f, step * 0.25f, paint);
            }
        }
    }

    /** Ikon navigasi digambar di kanvas 24x24, jadi tidak perlu file ikon. */
    private static class NavIcon extends Art {
        private final int type;

        NavIcon(int type, int color) {
            this.type = type;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            Path p = new Path();
            switch (type) {
                case 0: // Beranda
                    c.drawRect(3, 3, 11, 13, paint);
                    c.drawRect(14, 3, 21, 8, paint);
                    c.drawRect(3, 16, 11, 21, paint);
                    c.drawRect(14, 11, 21, 21, paint);
                    break;
                case 1: // Launcher
                    p.moveTo(7, 4);
                    p.lineTo(19, 12);
                    p.lineTo(7, 20);
                    p.close();
                    c.drawPath(p, paint);
                    break;
                case 2: // Booster
                    p.moveTo(13, 2);
                    p.lineTo(4, 14);
                    p.lineTo(11, 14);
                    p.lineTo(10, 22);
                    p.lineTo(19, 10);
                    p.lineTo(12, 10);
                    p.close();
                    c.drawPath(p, paint);
                    break;
                case 3: // Info HP
                    c.drawRoundRect(new RectF(6, 2, 18, 22), 2, 2, paint);
                    c.drawLine(10, 18, 14, 18, paint);
                    break;
                default: // Setelan
                    c.drawCircle(12, 12, 4, paint);
                    for (int i = 0; i < 8; i++) {
                        c.drawLine(12, 2, 12, 5, paint);
                        c.rotate(45, 12, 12);
                    }
            }
            c.restore();
        }
    }
}
