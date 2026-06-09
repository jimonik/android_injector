package com.jimo.api;

import android.content.ComponentName;
import android.content.Intent;

public class ApiConstant {
    public static String CommandServiceName="com.bytecat.algui.service.CommandService";
    public static String HostServiceName="com.bytecat.algui.service.HostService";

    public static Intent createServiceIntent(String packageName, String serviceClassName) {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName(packageName, serviceClassName));
        return intent;
    }
}
