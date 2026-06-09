package com.jimo.app;

import static android.Manifest.permission.POST_NOTIFICATIONS;
import static android.Manifest.permission.REQUEST_INSTALL_PACKAGES;

import android.annotation.SuppressLint;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.jimo.app.connect.FloatingLauncher;
import com.jimo.app.databinding.ActivityMainBinding;
import com.jimo.app.settings.AppPrefs;

public class MainActivity extends AppCompatActivity {

    private @NonNull ActivityMainBinding bind;
    private boolean pendingStartFloating;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (pendingStartFloating && granted) {
                    finishStartFloating();
                }
            });

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        bind = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(bind.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });
        ViewCompat.setOnApplyWindowInsetsListener(bind.bottomNav, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bars.bottom);
            return insets;
        });

        requestPermissions(new String[]{REQUEST_INSTALL_PACKAGES}, 0);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host);
        NavController navController = navHostFragment.getNavController();
        NavigationUI.setupWithNavController(bind.bottomNav, navController);

        int tab = getIntent().getIntExtra("tab", 0);
        if (tab == 1 && navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() != R.id.nav_scripts) {
            navController.navigate(R.id.nav_scripts);
        } else if (tab == 2 && navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() != R.id.nav_settings) {
            navController.navigate(R.id.nav_settings);
        }

        if (AppPrefs.isAutoStartFloating(this)) {
            pendingStartFloating = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingStartFloating && FloatingLauncher.canDrawOverlays(this)) {
            finishStartFloating();
        }
    }

    public void startFloatingConnect() {
        pendingStartFloating = true;
        if (!FloatingLauncher.canDrawOverlays(this)) {
            Toast.makeText(this, "请开启「显示在其他应用上层」权限", Toast.LENGTH_LONG).show();
            FloatingLauncher.requestOverlayPermission(this);
            return;
        }
        finishStartFloating();
    }

    private void finishStartFloating() {
        if (!pendingStartFloating) {
            return;
        }
        if (!FloatingLauncher.hasNotificationPermission(this)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(POST_NOTIFICATIONS);
            }
            return;
        }
        pendingStartFloating = false;
        FloatingLauncher.tryStart(this, null);
        moveTaskToBack(true);
    }
}
