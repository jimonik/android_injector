package com.jimo.app.inject;

import android.content.Context;

import com.apk.axml.aXMLDecoder;
import com.apk.axml.aXMLEncoder;
import com.jimo.api.ApiConstant;
import com.jimo.app.util.ApkUtils;
import com.jimo.app.util.InjectedAppDetector;
import com.jimo.app.util.Util;

import org.dom4j.Document;
import org.dom4j.DocumentHelper;
import org.dom4j.Element;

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

public final class InjectEngine {

    public interface Callback {
        void onLog(String line);

        void onSuccess(String packageName, File signedApk);

        void onError(String message);
    }

    private InjectEngine() {
    }

    public static void inject(Context context, String apkPath, Callback callback) {
        String cacheDir = context.getExternalCacheDir().getAbsolutePath();
        String originPath = cacheDir + "/origin.apk";
        callback.onLog("[复制] 准备注入源 APK…");
        try {
            Files.copy(Paths.get(apkPath), Paths.get(originPath), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            callback.onError("复制 APK 失败: " + e.getMessage());
            return;
        }

        callback.onLog("[解压] 读取 APK 内容…");
        try (ZipFile zipFile = new ZipFile(apkPath)) {
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            Set<String> abis = new HashSet<>();
            Set<String> dexs = new HashSet<>();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith("lib/") && name.endsWith(".so")) {
                    String[] parts = name.split("/");
                    if (parts.length >= 2) {
                        abis.add(parts[1]);
                    }
                }
                if (name.startsWith("classes")) {
                    dexs.add(name);
                }
            }

            Map<String, byte[]> files = new HashMap<>();
            String dynamicPermission = ApiConstant.IPC_PERMISSION;
            String mManifest = new aXMLDecoder(zipFile.getInputStream(zipFile.getEntry("AndroidManifest.xml")))
                    .decode().trim();
            callback.onLog("[manifest] 解析成功");
            Document doc = DocumentHelper.parseText(mManifest);
            Element root = doc.getRootElement();
            String packageName = root.attributeValue("package");
            Element appElement = root.element("application");
            if (appElement == null) {
                callback.onError("Manifest 中缺少 application 节点");
                return;
            }
            if (InjectedAppDetector.hasCommandService(appElement)) {
                callback.onError("该 APK 已注入过，请勿重复操作");
                return;
            }

            Util.addDynamicPermission(root, dynamicPermission);
            Util.addUserPermission(root, dynamicPermission);
            callback.onLog("[manifest] 添加动态 IPC 权限: " + dynamicPermission);

            Util.setAndroidAttr(appElement, "debuggable", "false");
            Util.setAndroidAttr(appElement, "isTestOnly", "false");
            Util.setAndroidAttr(appElement, "extractNativeLibs", "true");

            Util.addService(appElement, ApiConstant.CommandServiceName, dynamicPermission,
                    "true", ":other", "true", ApiConstant.CommandServiceName, true);
            callback.onLog("[manifest] 添加服务: " + ApiConstant.CommandServiceName);

            Util.addService(appElement, ApiConstant.HostServiceName, null, null, null,
                    "true", ApiConstant.HostServiceName, false);
            callback.onLog("[manifest] 添加服务: " + ApiConstant.HostServiceName);

            files.put("AndroidManifest.xml", new aXMLEncoder().encodeString(context, doc.asXML().trim()));
            files.putAll(Util.getSo(context, abis));
            callback.onLog("[SO库] 注入架构: " + (abis.isEmpty() ? "全部" : String.join("、", abis)));

            byte[] injectorDex = Util.getAssetsDex(context);
            InjectDexHelper.validateInjectorDex(injectorDex);
            String nextDexEntry = InjectDexHelper.resolveNextDexEntry(dexs);
            files.put(nextDexEntry, injectorDex);
            callback.onLog("[DEX] 已添加 " + nextDexEntry);

            callback.onLog("[打包] 写入修改…");
            ApkUtils.addOrReplaceFiles(new File(originPath), files);

            File signFile = new File(cacheDir, "origin_sign.apk");
            callback.onLog("[签名] 开始…");
            Util.signApks(new File(originPath), signFile, context);
            callback.onLog("[完成] 输出: " + signFile.getAbsolutePath());
            callback.onSuccess(packageName, signFile);
        } catch (Exception e) {
            callback.onError(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
    }
}
