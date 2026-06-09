package com.jimo.app;

import static android.Manifest.permission.POST_NOTIFICATIONS;
import static android.Manifest.permission.REQUEST_INSTALL_PACKAGES;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.jimo.app.connect.FloatingConnectService;
import com.jimo.app.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {
    private @NonNull ActivityMainBinding bind;
    private boolean pendingStartFloating;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (pendingStartFloating) {
                    startFloatingConnectInternal();
                }
            });

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        bind=ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        requestPermissions(new String[]{REQUEST_INSTALL_PACKAGES},0);
        bind.connect.setOnClickListener(v -> startFloatingConnect());
        bind.inject.setOnClickListener(v -> startActivity(new Intent(MainActivity.this,InjectActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingStartFloating && Settings.canDrawOverlays(this)) {
            startFloatingConnectInternal();
        }
    }

    private void startFloatingConnect() {
        if (!Settings.canDrawOverlays(this)) {
            pendingStartFloating = true;
            Toast.makeText(this, "请开启「显示在其他应用上层」权限", Toast.LENGTH_LONG).show();
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
            return;
        }
        startFloatingConnectInternal();
    }

    private void startFloatingConnectInternal() {
        pendingStartFloating = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingStartFloating = true;
            notificationPermissionLauncher.launch(POST_NOTIFICATIONS);
            return;
        }
        FloatingConnectService.start(this);
        Toast.makeText(this, "悬浮窗已启动，点击右侧绿色圆球打开面板", Toast.LENGTH_LONG).show();
        moveTaskToBack(true);
    }
}


