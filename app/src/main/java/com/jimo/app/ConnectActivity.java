package com.jimo.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.jimo.app.connect.ConnectController;
import com.jimo.app.databinding.ActivityConnectBinding;

public class ConnectActivity extends AppCompatActivity {

    private ActivityConnectBinding bind;
    private ConnectController controller;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        bind = ActivityConnectBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        controller = new ConnectController(this, this, bind);
        ActivityResultLauncher<Intent> launcher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        String packageName = result.getData().getStringExtra("packageName");
                        if (packageName != null) {
                            controller.bindToPackage(packageName);
                        }
                    }
                });
        controller.setAppPickerLauncher(() -> {
            Intent intent = new Intent(ConnectActivity.this, AppListActivity.class);
            intent.putExtra("selectInjected", true);
            launcher.launch(intent);
        });
    }

    @Override
    protected void onDestroy() {
        if (controller != null) {
            controller.destroy();
        }
        super.onDestroy();
    }
}
