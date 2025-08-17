package com.bytecat.algui.AlguiHacker;

import static android.os.Process.myPid;

import android.app.Application;

public class MemApp extends Application {
    public static MemApp instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance=this;
        AlguiNativeMemTool.init(myPid());
    }
}
