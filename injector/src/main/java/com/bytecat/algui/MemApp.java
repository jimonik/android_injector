package com.bytecat.algui;

import static android.os.Process.myPid;

import android.app.Activity;

import com.bytecat.algui.AlguiHacker.AlguiNativeMemTool;
public class MemApp {
    private static Activity act;
    public static void init(Activity activity) {
        act=activity;
        AlguiNativeMemTool.init(myPid());
    }
}
