package com.jimo.app;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.jimo.app.adp.AppListAdapter;
import com.jimo.app.databinding.ActivityAppListBinding;
import com.jimo.app.util.InjectedAppDetector;

import java.util.ArrayList;

public class AppListActivity extends AppCompatActivity {

    private boolean selectInjected;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        @NonNull ActivityAppListBinding bind = ActivityAppListBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        selectInjected=getIntent().getBooleanExtra("selectInjected",false);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        PackageManager pm = getPackageManager();
        ArrayList<PackageInfo> app = new ArrayList<>();
        AppListAdapter adp = new AppListAdapter(
                this,
                pm,
                selectInjected,
                app,
                appInfo -> {
            String packageName = appInfo.applicationInfo.packageName;
            CharSequence label = appInfo.applicationInfo.loadLabel(pm);
            Intent data = new Intent();
            data.putExtra("sourceDir", appInfo.applicationInfo.sourceDir);
            data.putExtra("packageName", packageName);
            data.putExtra("appLabel", label != null ? label.toString() : packageName);
            setResult(RESULT_OK, data);
            finish();
        });
        bind.list.setAdapter(adp);
        bind.list.setLayoutManager(new LinearLayoutManager(this));
        for (PackageInfo pkg : pm.getInstalledPackages(PackageManager.GET_SERVICES)) {
            if ((pkg.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                continue;
            }
            boolean isInjected = InjectedAppDetector.isInjected(pm, pkg.packageName);
            if (selectInjected != isInjected) {
                continue;
            }
            app.add(pkg);
        }
        adp.notifyDataSetChanged();
    }
}