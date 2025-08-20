package com.bytecat.algui;

import static android.os.Process.myPid;

import android.app.Activity;
import android.content.Intent;

import com.bytecat.algui.AlguiHacker.AlguiNativeMemTool;
import com.bytecat.algui.service.VpnPermissionActivity;


public class MemApp {
    private static Activity act;
    public static void init(Activity activity) {
        act=activity;
        AlguiNativeMemTool.init(myPid());
    }

    public static void startVpn() {
        Intent intent = new Intent(act, VpnPermissionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        act.startActivity(intent);
    }
}
