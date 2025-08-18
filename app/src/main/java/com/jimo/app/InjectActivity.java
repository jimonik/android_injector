package com.jimo.app;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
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

import com.jimo.app.databinding.ActivityInjectBinding;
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

public class InjectActivity extends AppCompatActivity {

    private @NonNull ActivityInjectBinding bind;

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        bind= ActivityInjectBinding.inflate(getLayoutInflater());
        setContentView(bind.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        bind.install.setOnClickListener(v -> Util.installApk(this));
        bind.uninstall.setOnClickListener(v ->{
            String originPath=getExternalCacheDir().getAbsolutePath()+"/origin.apk";
            File f = new File(originPath);
            if(!f.exists()){
                Toast.makeText(this,"请先选择app进行注入",Toast.LENGTH_SHORT).show();
                return;
            }
            String pName =Util. getPackageNameFromApk(this, originPath);
            if(Util.isAppInstalled(this,pName)){
                Util.uninstallApp(this,pName);
            }
        });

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
            launcher.launch(new Intent(InjectActivity.this, AppListActivity.class));
        });
    }

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    private void startToParse(String apkPath) {
        runOnUiThread(() -> bind.injectStatus.setText("开始复制apk\n"));
        String originPath=getExternalCacheDir().getAbsolutePath()+"/origin.apk";
        try {
            Files.copy(Paths.get(apkPath), Paths.get(originPath), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        runOnUiThread(() -> bind.injectStatus.append("解压apk\n"));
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
                runOnUiThread(() -> bind.injectStatus.append("执行结束:已经注入过了\n"));
                return;
            }
            Map<String, byte[]> files = new HashMap<>();
            files.put("injected",new byte[]{});
            try{
                runOnUiThread(() -> bind.injectStatus.append("修改xml\n"));
                files.put("AndroidManifest.xml", Util.getManifest(this,zipFile));
            }catch (Exception e){
                e.printStackTrace();
            }
            runOnUiThread(() -> bind.injectStatus.append("修改so库\n"));
            files.putAll(Util.getSo(this,abis));

            try{
                runOnUiThread(() -> bind.injectStatus.append("添加dex\n"));
                files.put("classes"+(dexs.size()+1)+".dex",Util.getDex(this));
            }catch (Exception e){
                e.printStackTrace();
            }
            zipFile.close();
            runOnUiThread(() -> bind.injectStatus.append("开始添加替换压缩文件\n"));
            ApkUtils.addOrReplaceFiles(new File(originPath),files);
            runOnUiThread(() -> bind.injectStatus.append("开始签名\n"));
            Util.signApks(new File(originPath),new File(getExternalCacheDir().getAbsolutePath(),"origin_sign.apk"),this);
            runOnUiThread(() -> bind.injectStatus.append("修改完毕,请卸载原包后安装\n"));
        } catch (IOException e) {
            runOnUiThread(() -> bind.injectStatus.append("报错："+e.getMessage()+"\n"));
            e.printStackTrace();
        }
    }
}