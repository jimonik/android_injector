package com.jimo.app.script;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;

import com.bytecat.algui.ICommandService;
import com.jimo.api.ApiConstant;
import com.jimo.api.ConnectLog;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class LuaConnectionHelper implements LuaServiceProvider {

    private static final String TAG = ConnectLog.TAG;

    private final Context appContext;
    @Nullable
    private ICommandService service;
    @Nullable
    private CountDownLatch latch;
    private final AtomicBoolean bound = new AtomicBoolean(false);

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ICommandService.Stub.asInterface(binder);
            Log.i(TAG, "Lua 连接成功: " + name);
            if (latch != null) {
                latch.countDown();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            Log.w(TAG, "Lua 连接断开: " + name);
        }
    };

    public LuaConnectionHelper(Context context) {
        this.appContext = context.getApplicationContext();
    }

    @Override
    @Nullable
    public ICommandService getService() {
        return service;
    }

    @Override
    public void setService(@Nullable ICommandService service) {
        this.service = service;
    }

    @Override
    public boolean connectSync(String packageName, int timeoutSeconds) {
        if (service != null) {
            return true;
        }
        disconnect();
        latch = new CountDownLatch(1);
        Intent intent = ApiConstant.createServiceIntent(packageName, ApiConstant.HostServiceName);
        boolean ok = appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE);
        if (!ok) {
            Log.w(TAG, "Lua bindService 失败: " + packageName);
            return false;
        }
        bound.set(true);
        try {
            boolean connected = latch.await(timeoutSeconds, TimeUnit.SECONDS);
            return connected && service != null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void disconnect() {
        if (bound.compareAndSet(true, false)) {
            try {
                appContext.unbindService(connection);
            } catch (Exception ignored) {
            }
        }
        service = null;
        latch = null;
    }
}
