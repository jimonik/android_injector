package com.jimo.app;

import static android.Manifest.permission.REQUEST_INSTALL_PACKAGES;
import static android.os.Process.myPid;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bytecat.algui.ICommandService;
import com.jimo.api.MemType;
import com.jimo.app.databinding.ActivityMainBinding;
import com.jimo.app.util.ApkUtils;
import com.jimo.app.util.Util;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class MainActivity extends AppCompatActivity {

    private @NonNull ActivityMainBinding bind;
    private ICommandService service;
    private IBinder ibinder;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable binderCheck = new Runnable() {
        @Override
        public void run() {
            if(service==null){
                bind.status.setText("绑定失败");
                unbindService(connection);
                return;
            }
            if (ibinder == null || !ibinder.pingBinder()) {
                Toast.makeText(MainActivity.this, "服务断开", Toast.LENGTH_SHORT).show();
                service = null;
                unbindService(connection);
                bind.status.setText("连接断开");
            } else {
                try {
                    bind.status.setText("已连接，服务端pid"+myPid()+",aidl进程PID："+service.getAidlPid()+"，宿主程序pid:"+service.getPid());
                } catch (RemoteException e) {
                    bind.status.setText("连接失败:"+ e);
                }
                handler.postDelayed(this, 5000);
            }
        }
    };
    private ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ICommandService.Stub.asInterface(binder);
            ibinder = binder;
            handler.postDelayed(binderCheck, 5000);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            ibinder = null;
            Toast.makeText(MainActivity.this, "服务已断开", Toast.LENGTH_SHORT).show();
        }
    };
    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        bind=ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });


        requestPermissions(new String[]{REQUEST_INSTALL_PACKAGES},0);
         ActivityResultLauncher<Intent> launcher =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == RESULT_OK) {
                                Intent data = result.getData();
                                if (data != null) {
                                    String sourceDir = data.getStringExtra("sourceDir");
                                    new Thread(() -> startToParse(sourceDir)).start();
                                }
                            }
                        });

        bind.select.setOnClickListener(v -> {
            launcher.launch(new Intent(MainActivity.this, AppListActivity.class));
        });
//        bind.bindApp.setOnClickListener(v -> {
//            if(service!=null){
//                try {
//                    service.bindAidlToApp();
//                } catch (RemoteException e) {
//                    throw new RuntimeException(e);
//                }
//            }else{
//                Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
//            }
//        });
        bind.connect.setOnClickListener(v -> {
            if(bind.packetName.getText().toString().isEmpty()){
                Toast.makeText(this, "请输入包名名", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent("com.bytecat.algui.CommandService");
            intent.setPackage(bind.packetName.getText().toString());
            boolean res = bindService(intent, connection, Context.BIND_AUTO_CREATE);
            if(res){
                Toast.makeText(this, "绑定成功", Toast.LENGTH_SHORT).show();
            }else {
                Toast.makeText(this, "绑定失败", Toast.LENGTH_SHORT).show();
            }
        });
        bind.install.setOnClickListener(v -> Util.installApk(this));

        bind.memarea.setOnClickListener(v -> {
            if(service!=null){
                try {
                    Toast.makeText(this, "当前内存区域:"+service.getMemoryAreaName(), Toast.LENGTH_SHORT).show();
                } catch (RemoteException e) {
                    throw new RuntimeException(e);
                }
            }else{
                Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            }
        });
        bind.setmemareaANONYMOUS.setOnClickListener(v -> {
            if(service!=null){
                try {
                    service.setMemoryArea(MemType.RANGE_ANONYMOUS);
                } catch (RemoteException e) {
                    throw new RuntimeException(e);
                }
            }else{
                Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            }
        });
        bind.killSelf.setOnClickListener(v -> {
            if(service!=null){
                try {
                    service.killSelf();
                } catch (RemoteException e) {
                    throw new RuntimeException(e);
                }
            }else{
                Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            }
        });
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unbindService(connection);
        } catch (Exception ignored) {}
        handler.removeCallbacks(binderCheck);
    }



    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    private void startToParse(String apkPath) {
        runOnUiThread(() -> bind.status.setText("开始复制apk\n"));
        String originPath=getExternalCacheDir().getAbsolutePath()+"/origin.apk";
        try {
            Files.copy(Paths.get(apkPath), Paths.get(originPath), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        runOnUiThread(() -> bind.status.append("解压apk\n"));
        try {
            ZipFile zipFile = new ZipFile(apkPath);
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            Set<String> abis = new HashSet<>();
            Set<String> dexs = new HashSet<>();
            boolean injected=false;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith("lib/") && name.endsWith(".so")) {
                    String[] parts = name.split("/");
                    if (parts.length >= 2) {
                        abis.add(parts[1]);
                    }
                }
                if(name.equals("injected")){
                    injected = true;
                }
                if(name.startsWith("classes")){
                    dexs.add(name);
                }
            }
            if(injected){
                runOnUiThread(() -> bind.status.append("执行结束:已经注入过了\n"));
                return;
            }
            Map<String, byte[]> files = new HashMap<>();
            files.put("injected",new byte[]{});
            try{
                runOnUiThread(() -> bind.status.append("修改xml\n"));
                files.put("AndroidManifest.xml", Util.getManifest(this,zipFile));
            }catch (Exception e){
                e.printStackTrace();
            }
            runOnUiThread(() -> bind.status.append("修改so库\n"));
            files.putAll(Util.getSo(this,abis));

            try{
                runOnUiThread(() -> bind.status.append("添加dex\n"));
                files.put("classes"+(dexs.size()+1)+".dex",Util.getDex(this));
            }catch (Exception e){
                e.printStackTrace();
            }
            zipFile.close();
            runOnUiThread(() -> bind.status.append("开始添加替换压缩文件\n"));
            ApkUtils.addOrReplaceFiles(new File(originPath),files);
            runOnUiThread(() -> bind.status.append("开始签名\n"));
            Util.signApks(new File(originPath),new File(getExternalCacheDir().getAbsolutePath(),"origin_sign.apk"),this);
            runOnUiThread(() -> bind.status.append("修改完毕,请卸载原包后安装\n"));

            File apkFile = new File(getExternalCacheDir(), "origin_sign.apk");
            if (!apkFile.exists()) {
                return;
            }
            String pName =Util. getPackageNameFromApk(this, apkFile.getAbsolutePath());

            if(Util.isAppInstalled(this,pName)){
                Util.uninstallApp(this,pName);
                return;
            }
        } catch (IOException e) {
            runOnUiThread(() -> bind.status.append("报错："+e.getMessage()+"\n"));
            e.printStackTrace();
        }
    }
}


