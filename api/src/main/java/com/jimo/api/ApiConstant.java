package com.jimo.api;

import android.content.ComponentName;
import android.content.Intent;

public class ApiConstant {
    public static final String IPC_PERMISSION = "com.jimo.inject.PERMISSION";
    public static String CommandServiceName = "com.jimo.inject.service.CommandService";
    public static String HostServiceName = "com.jimo.inject.service.HostService";

    public static Intent createServiceIntent(String packageName, String serviceClassName) {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName(packageName, serviceClassName));
        return intent;
    }
}
