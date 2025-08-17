package com.jimo.app.util;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.RequiresApi;
import androidx.core.content.FileProvider;

import com.apk.axml.aXMLDecoder;
import com.apk.axml.aXMLEncoder;

import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.DocumentHelper;
import org.dom4j.Element;
import org.xmlpull.v1.XmlPullParserException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

import in.sunilpaulmathew.sCommon.FileUtils.sFileUtils;

public class Util {
    public static String TAG="emmmmmmmmm";


    public  static boolean isAppInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
    public static void uninstallApp( Context context,String packageName) {
        Intent intent = new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:" + packageName));
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context. startActivity(intent);
    }
    public static void installApk(Context context) {
        File apkFile = new File(context.getExternalCacheDir(), "origin_sign.apk");
        if (!apkFile.exists()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.getPackageManager().canRequestPackageInstalls()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" +context. getPackageName()));
                context. startActivity(intent);
                return;
            }
        }

        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Uri uri;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            uri = FileProvider.getUriForFile(context,
                    context.getPackageName() + ".fileprovider", apkFile);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            uri = Uri.fromFile(apkFile);
        }

        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        context. startActivity(intent);
    }
    public static void signApks(File apk, File signedAPK, Context context) {
        try {
            checkAndPrepareSigningEnvironment(context);

            APKSigner apkSigner = new APKSigner(context);
            apkSigner.sign(apk, signedAPK);
        } catch (Exception ignored) {}
    }
    public static void checkAndPrepareSigningEnvironment(Context context) {
        if (APKSigner.getPK8PrivateKey(context).exists()) {
            return;
        }

        sFileUtils.mkdir(new File(context.getFilesDir(), "signing"));
        sFileUtils.copyAssetFile("APKEditor.pk8", APKSigner.getPK8PrivateKey(context), context);
    }
    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    public static byte[] getDex(Context context) throws IOException {
        byte[] bytes;
        InputStream dexIs = context.getAssets().open("injector.dex");
        bytes = dexIs.readAllBytes();
        dexIs.close();
        return bytes;
    }
    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    public static Map<String, byte[]> getSo(Context context,Set<String> abis) {
        Map<String, byte[]> sos = new HashMap<>();
        abis.forEach((m)->{
            if(new ArrayList<>(Arrays.asList("arm64-v8a", "armeabi-v7a", "x86", "x86_64")).contains(m)){
                try {
                    InputStream is = context.getAssets().open("lib/"+m+"/libAlgui.so");
                    byte[] bytes = is.readAllBytes();
                    sos.put("lib/"+m+"/libAlgui.so",bytes);
                    is.close();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        });
        return sos;
    }
    public static String getPackageNameFromApk(Context context, String apkPath) {
        PackageManager pm = context.getPackageManager();
        PackageInfo info = pm.getPackageArchiveInfo(apkPath, 0);
        if (info != null) {
            return info.packageName;  // 包名
        }
        return null;
    }
    public static byte[] getManifest(Context context,ZipFile zipFile) throws IOException, DocumentException, XmlPullParserException {
        String mManifest = new aXMLDecoder(zipFile.getInputStream(zipFile.getEntry("AndroidManifest.xml"))).decode().trim();
        Document doc = DocumentHelper.parseText(mManifest);
        Element root = doc.getRootElement();
        String dynamicPermission = "com.bytecat.algui.PERMISSION";
        List<Element> permissions = root.elements("permission");
        boolean permission_exists = permissions.stream().anyMatch(e -> dynamicPermission.equals(e.attributeValue("android:name")));
        if (!permission_exists) {
            Log.i(TAG, "正在添加动态权限");
            Element newPerm = root.addElement("permission");
            newPerm.addAttribute("android:name", dynamicPermission);
            newPerm.addAttribute("android:protectionLevel", "0x00000000");
        }else {
            Log.i(TAG, "已有动态权限");
        }
        Element appElement = root.element("application");
        if (appElement != null) {
            String targetService = "com.bytecat.algui.AlguiHacker.CommandService";
            List<Element> services = appElement.elements("service");
            boolean service_exists = services.stream().anyMatch(s -> targetService.equals(s.attributeValue("android:name")));
            if (!service_exists) {
                Log.i(TAG, "开始添加命令服务");
                Element service = appElement.addElement("service");
                service.addAttribute("android:name", targetService);
                service.addAttribute("android:enabled", "true");
                service.addAttribute("android:exported", "true");
                service.addAttribute("android:process", ":other");
                service.addAttribute("android:permission", dynamicPermission);
                Element intentFilter = service.addElement("intent-filter");
                Element action = intentFilter.addElement("action");
                action.addAttribute("android:name", "com.bytecat.algui.CommandService");
                Element category = intentFilter.addElement("category");
                category.addAttribute("android:name", "android.intent.category.DEFAULT");
            } else {
                Log.i(TAG, "命令服务已存在，不重复添加");
            }


            String targetService1 = "com.bytecat.algui.AlguiHacker.HostService";
            List<Element> services1 = appElement.elements("service");
            boolean service_exists1 = services1.stream().anyMatch(s -> targetService1.equals(s.attributeValue("android:name")));
            if (!service_exists1) {
                Log.i(TAG, "开始添加命令服务");
                Element service = appElement.addElement("service");
                service.addAttribute("android:name", targetService1);
//                service.addAttribute("android:enabled", "true");
                service.addAttribute("android:exported", "true");
                Element intentFilter = service.addElement("intent-filter");
                Element action = intentFilter.addElement("action");
                action.addAttribute("android:name", targetService1);
            } else {
                Log.i(TAG, "命令服务已存在，不重复添加");
            }




            /*
            <service
            android:name=".AlguiHacker.HostService"
            android:exported="true">
            <intent-filter>
                <action android:name="com.bytecat.algui.AlguiHacker.HostService" />
            </intent-filter>
        </service>
             */


        } else {
            Log.i(TAG, "没找到application标签");
        }

        Log.i(TAG, "清单修改完毕");
        return new aXMLEncoder().encodeString(context, doc.asXML().trim());
    }
}
