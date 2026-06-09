package com.jimo.app.script;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;

import com.jimo.inject.ICommandService;
import com.jimo.api.ApiConstant;
import com.jimo.api.ConnectLog;
import com.jimo.app.connect.InjectServiceFacade;
import com.jimo.app.settings.AppPrefs;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class LuaConnectionHelper implements LuaServiceProvider {

    private static final String TAG = ConnectLog.TAG;

    private final Context appContext;
    @Nullable
    private ICommandService service;
    @Nullable
    private ICommandService hostService;
    @Nullable
    private ICommandService commandService;
    @Nullable
    private CountDownLatch latch;
    private final AtomicBoolean hostBound = new AtomicBoolean(false);
    private final AtomicBoolean commandBound = new AtomicBoolean(false);

    private final ServiceConnection hostConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            hostService = ICommandService.Stub.asInterface(binder);
            Log.i(TAG, "Lua HostService 连接成功: " + name);
            if (!AppPrefs.isConnectViaCommandService(appContext)) {
                service = hostService;
                countDownLatch();
            } else if (pendingPackage != null) {
                bindCommandService(pendingPackage);
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            hostService = null;
            service = null;
            Log.w(TAG, "Lua HostService 连接断开: " + name);
        }
    };

    private final ServiceConnection commandConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            commandService = ICommandService.Stub.asInterface(binder);
            if (hostService != null) {
                service = new InjectServiceFacade(hostService, commandService);
            } else {
                service = commandService;
            }
            Log.i(TAG, "Lua CommandService 连接成功: " + name);
            countDownLatch();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            commandService = null;
            service = null;
            Log.w(TAG, "Lua CommandService 连接断开: " + name);
        }
    };

    @Nullable
    private String pendingPackage;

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
        pendingPackage = packageName;
        Intent hostIntent = ApiConstant.createServiceIntent(packageName, ApiConstant.HostServiceName);
        boolean ok = appContext.bindService(hostIntent, hostConnection, Context.BIND_AUTO_CREATE);
        if (!ok) {
            Log.w(TAG, "Lua HostService bindService 失败: " + packageName);
            return false;
        }
        hostBound.set(true);
        if (!AppPrefs.isConnectViaCommandService(appContext)) {
            return awaitConnected(timeoutSeconds);
        }
        return awaitConnected(timeoutSeconds);
    }

    private void bindCommandService(String packageName) {
        if (commandBound.get()) {
            return;
        }
        Intent intent = ApiConstant.createServiceIntent(packageName, ApiConstant.CommandServiceName);
        boolean ok = appContext.bindService(intent, commandConnection, Context.BIND_AUTO_CREATE);
        if (!ok) {
            Log.w(TAG, "Lua CommandService bindService 失败: " + packageName);
            countDownLatch();
            return;
        }
        commandBound.set(true);
    }

    private boolean awaitConnected(int timeoutSeconds) {
        try {
            boolean connected = latch.await(timeoutSeconds, TimeUnit.SECONDS);
            return connected && service != null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void countDownLatch() {
        if (latch != null) {
            latch.countDown();
        }
    }

    public void disconnect() {
        if (commandBound.compareAndSet(true, false)) {
            try {
                appContext.unbindService(commandConnection);
            } catch (Exception ignored) {
            }
        }
        if (hostBound.compareAndSet(true, false)) {
            try {
                appContext.unbindService(hostConnection);
            } catch (Exception ignored) {
            }
        }
        hostService = null;
        commandService = null;
        service = null;
        latch = null;
        pendingPackage = null;
    }
}
