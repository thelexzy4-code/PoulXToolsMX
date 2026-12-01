package com.poulxtools.mx;

import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView txtBaterai = findViewById(R.id.txtBaterai);
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent battery = registerReceiver(null, filter);
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int persen = (int) ((level / (float) scale) * 100);
        txtBaterai.setText(persen + "%");

        findViewById(R.id.btnTambah).setOnClickListener(v ->
            Toast.makeText(this, "Tambah Game - Segera", Toast.LENGTH_SHORT).show());
    }
}
