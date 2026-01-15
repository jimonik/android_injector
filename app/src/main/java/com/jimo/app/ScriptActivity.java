package com.jimo.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bytecat.algui.ICommandService;
import com.jimo.api.ApiConstant;
import com.jimo.app.databinding.ActivityScriptBinding;
import com.jimo.app.script.ScriptListFragment;

import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class ScriptActivity extends AppCompatActivity {

    public ActivityScriptBinding bind;
    private ICommandService service;
    private CountDownLatch connectionLatch;
    
    private ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ICommandService.Stub.asInterface(binder);
            if (connectionLatch != null) {
                connectionLatch.countDown();
            }
            runOnUiThread(() -> Toast.makeText(ScriptActivity.this, "服务已连接", Toast.LENGTH_SHORT).show());
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            runOnUiThread(() -> Toast.makeText(ScriptActivity.this, "服务已断开", Toast.LENGTH_SHORT).show());
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 注册当前实例，供 LuaEditorActivity 使用
        ScriptActivityHolder.setInstance(this);
        
        EdgeToEdge.enable(this);
        bind = ActivityScriptBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        
        // 处理状态栏和导航栏的 padding
        ViewCompat.setOnApplyWindowInsetsListener(bind.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 设置脚本列表 Fragment
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(bind.fragmentContainer.getId(), new ScriptListFragment())
                    .commit();
        }

        // 尝试从 Intent 获取包名并连接服务
        String packageName = getIntent().getStringExtra("packageName");
        if (packageName != null) {
            connectToService(packageName);
        }
    }

    public void connectToService(String packageName) {
        Intent intent = new Intent(ApiConstant.CommandServiceName);
        intent.setPackage(packageName);
        try {
            unbindService(connection);
        } catch (Exception ignore) {}
        bindService(intent, connection, Context.BIND_AUTO_CREATE);
    }
    
    /**
     * 同步连接服务（用于 Lua 脚本）
     * @param packageName 目标应用包名
     * @param timeoutSeconds 超时时间（秒）
     * @return 是否连接成功
     */
    public boolean connectToServiceSync(String packageName, int timeoutSeconds) {
        connectionLatch = new CountDownLatch(1);
        
        Intent intent = new Intent(ApiConstant.CommandServiceName);
        intent.setPackage(packageName);
        try {
            unbindService(connection);
        } catch (Exception ignore) {}
        
        boolean bound = bindService(intent, connection, Context.BIND_AUTO_CREATE);
        if (!bound) {
            runOnUiThread(() -> Toast.makeText(this, "绑定服务失败", Toast.LENGTH_SHORT).show());
            return false;
        }
        
        try {
            // 等待连接完成（最多等待 timeoutSeconds 秒）
            boolean connected = connectionLatch.await(timeoutSeconds, TimeUnit.SECONDS);
            if (!connected) {
                runOnUiThread(() -> Toast.makeText(this, "连接超时", Toast.LENGTH_SHORT).show());
                return false;
            }
            return service != null;
        } catch (InterruptedException e) {
            runOnUiThread(() -> Toast.makeText(this, "连接被中断", Toast.LENGTH_SHORT).show());
            return false;
        }
    }

    public ICommandService getService() {
        return service;
    }
    
    public void setService(ICommandService service) {
        this.service = service;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // 清除实例引用
        ScriptActivityHolder.clear();
        
        try {
            unbindService(connection);
        } catch (Exception ignored) {}
    }
}
