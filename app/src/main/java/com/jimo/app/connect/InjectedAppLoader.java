package com.jimo.app.connect;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import com.jimo.app.util.InjectedAppDetector;

import java.util.ArrayList;
import java.util.List;

public final class InjectedAppLoader {

    private InjectedAppLoader() {
    }

    public static List<PackageInfo> load(PackageManager pm) {
        List<PackageInfo> apps = new ArrayList<>();
        for (PackageInfo pkg : pm.getInstalledPackages(PackageManager.GET_SERVICES)) {
            if ((pkg.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                continue;
            }
            if (InjectedAppDetector.isInjected(pm, pkg.packageName)) {
                apps.add(pkg);
            }
        }
        return apps;
    }
}
