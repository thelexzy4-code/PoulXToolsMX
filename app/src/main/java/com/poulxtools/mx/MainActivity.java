package com.poulxtools.mx;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.*;

public class MainActivity extends AppCompatActivity {

    LinearLayout pageBeranda, pageLauncher, pageBooster, pageInfo, pageSetelan;
    TextView navBeranda, navLauncher, navBooster, navInfo, navSetelan;
    LinearLayout listGame, listApp;
    SharedPreferences prefs;
    Set<String> gameSet, appSet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences("poulx", MODE_PRIVATE);
        gameSet = new HashSet<>(prefs.getStringSet("games", new HashSet<>()));
        appSet = new HashSet<>(prefs.getStringSet("apps", new HashSet<>()));

        pageBeranda = findViewById(R.id.pageBeranda);
        pageLauncher = findViewById(R.id.pageLauncher);
        pageBooster = findViewById(R.id.pageBooster);
        pageInfo = findViewById(R.id.pageInfo);
        pageSetelan = findViewById(R.id.pageSetelan);
        navBeranda = findViewById(R.id.navBeranda);
        navLauncher = findViewById(R.id.navLauncher);
        navBooster = findViewById(R.id.navBooster);
        navInfo = findViewById(R.id.navInfo);
        navSetelan = findViewById(R.id.navSetelan);
        listGame = findViewById(R.id.listGame);
        listApp = findViewById(R.id.listApp);

        navBeranda.setOnClickListener(v -> showPage(0));
        navLauncher.setOnClickListener(v -> showPage(1));
        navBooster.setOnClickListener(v -> showPage(2));
        navInfo.setOnClickListener(v -> showPage(3));
        navSetelan.setOnClickListener(v -> showPage(4));

        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int persen = (int) ((level / (float) scale) * 100);
        ((TextView) findViewById(R.id.txtBaterai)).setText(persen + "%");
        ((TextView) findViewById(R.id.infoBaterai)).setText("Level baterai: " + persen + "%");
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        ((TextView) findViewById(R.id.txtRam)).setText((mi.totalMem / (1024*1024*1024)) + " GB");
        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        long totalGB = (stat.getBlockCountLong() * stat.getBlockSizeLong()) / (1024L*1024L*1024L);
        ((TextView) findViewById(R.id.txtMemori)).setText(totalGB + " GB");
        ((TextView) findViewById(R.id.infoModel)).setText("Model: " + Build.MODEL);
        ((TextView) findViewById(R.id.infoAndroid)).setText("Versi Android: " + Build.VERSION.RELEASE);
        ((TextView) findViewById(R.id.infoProsesor)).setText("Prosesor: " + Build.HARDWARE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        ((TextView) findViewById(R.id.infoResolusi)).setText("Resolusi: " + dm.widthPixels + " x " + dm.heightPixels);

        findViewById(R.id.btnTambahGame).setOnClickListener(v -> pilihApp(true));
        findViewById(R.id.btnTambahApp).setOnClickListener(v -> pilihApp(false));
        findViewById(R.id.btnTentang).setOnClickListener(v -> Toast.makeText(this, "PoulXTools Mobile v2.0", Toast.LENGTH_SHORT).show());

        findViewById(R.id.btnRefreshRate).setOnClickListener(v -> openSetting(Settings.ACTION_DISPLAY_SETTINGS));
        findViewById(R.id.btnAnimasi).setOnClickListener(v -> openSetting(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        findViewById(R.id.btnHematBaterai).setOnClickListener(v -> openSetting(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        findViewById(R.id.btnDND).setOnClickListener(v -> openSetting(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        findViewById(R.id.btnWifi).setOnClickListener(v -> openSetting(Settings.ACTION_WIFI_SETTINGS));
        findViewById(R.id.btnKelolaApp).setOnClickListener(v -> openSetting(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));

        refreshLists();
    }

    void pilihApp(boolean isGame) {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(intent, 0);
        List<String> names = new ArrayList<>();
        List<String> pkgs = new ArrayList<>();
        for (ResolveInfo r : list) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            String name = r.loadLabel(pm).toString();
            names.add(name);
            pkgs.add(pkg);
        }
        List<Integer> idx = new ArrayList<>();
        for (int i=0;i<names.size();i++) idx.add(i);
        idx.sort((a,b) -> names.get(a).compareToIgnoreCase(names.get(b)));
        String[] arr = new String[names.size()];
        for (int i=0;i<idx.size();i++) arr[i] = names.get(idx.get(i));
        new AlertDialog.Builder(this)
            .setTitle(isGame ? "Pilih Game" : "Pilih Aplikasi")
            .setItems(arr, (d, which) -> {
                String pkg = pkgs.get(idx.get(which));
                if (isGame) gameSet.add(pkg); else appSet.add(pkg);
                prefs.edit().putStringSet("games", gameSet).putStringSet("apps", appSet).apply();
                refreshLists();
                Toast.makeText(this, "Ditambahkan: " + arr[which], Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    void refreshLists() {
        listGame.removeAllViews();
        listApp.removeAllViews();
        for (String pkg : gameSet) tambahItem(listGame, pkg, true);
        for (String pkg : appSet) tambahItem(listApp, pkg, false);
        if (gameSet.isEmpty()) tambahKosong(listGame, "Belum ada game");
        if (appSet.isEmpty()) tambahKosong(listApp, "Belum ada aplikasi");
    }

    void tambahKosong(LinearLayout layout, String teks) {
        TextView tv = new TextView(this);
        tv.setText(teks);
        tv.setTextColor(0xFF888888);
        tv.setTextSize(12);
        layout.addView(tv);
    }

    void tambahItem(LinearLayout layout, String pkg, boolean isGame) {
        PackageManager pm = getPackageManager();
        String name = pkg;
        try { ApplicationInfo ai = pm.getApplicationInfo(pkg, 0); name = pm.getApplicationLabel(ai).toString(); } catch (Exception e) {}
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(16, 20, 16, 20);
        row.setBackgroundColor(0xFF0D0A1F);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        TextView tv = new TextView(this);
        tv.setText(name);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(15);
        tv.setLayoutParams(lp);
        TextView hapus = new TextView(this);
        hapus.setText("  ✕  ");
        hapus.setTextColor(0xFFFF5555);
        hapus.setTextSize(16);
        hapus.setOnClickListener(v -> {
            if (isGame) gameSet.remove(pkg); else appSet.remove(pkg);
            prefs.edit().putStringSet("games", gameSet).putStringSet("apps", appSet).apply();
            refreshLists();
        });
        row.addView(tv);
        row.addView(hapus);
        row.setOnClickListener(v -> {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null) startActivity(launch);
            else Toast.makeText(this, "Tidak bisa dibuka", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, 0, 0, 8);
        row.setLayoutParams(rowLp);
        layout.addView(row);
    }

    void showPage(int p) {
        pageBeranda.setVisibility(p == 0 ? View.VISIBLE : View.GONE);
        pageLauncher.setVisibility(p == 1 ? View.VISIBLE : View.GONE);
        pageBooster.setVisibility(p == 2 ? View.VISIBLE : View.GONE);
        pageInfo.setVisibility(p == 3 ? View.VISIBLE : View.GONE);
        pageSetelan.setVisibility(p == 4 ? View.VISIBLE : View.GONE);
        navBeranda.setTextColor(p == 0 ? 0xFFFFFFFF : 0xFF9C94C7);
        navLauncher.setTextColor(p == 1 ? 0xFFFFFFFF : 0xFF9C94C7);
        navBooster.setTextColor(p == 2 ? 0xFFFFFFFF : 0xFF9C94C7);
        navInfo.setTextColor(p == 3 ? 0xFFFFFFFF : 0xFF9C94C7);
        navSetelan.setTextColor(p == 4 ? 0xFFFFFFFF : 0xFF9C94C7);
    }

    void openSetting(String action) {
        try { startActivity(new Intent(action)); }
        catch (Exception e) { Toast.makeText(this, "Tidak bisa dibuka di HP ini", Toast.LENGTH_SHORT).show(); }
    }
                     }
