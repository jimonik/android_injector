package com.jimo.app.inject;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import com.apk.axml.aXMLDecoder;
import com.jimo.app.util.InjectedAppDetector;

import org.dom4j.Document;
import org.dom4j.DocumentHelper;
import org.dom4j.Element;

import java.io.File;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class ApkPreviewLoader {

    public static final String SOURCE_INSTALLED = "已安装应用";
    public static final String SOURCE_FILE = "APK 文件";

    public static class Preview {
        public final String apkPath;
        public final String packageName;
        public final String displayName;
        public final String sourceType;
        public final boolean alreadyInjected;
        public final boolean installedOnDevice;
        public final String error;

        private Preview(String apkPath, String packageName, String displayName, String sourceType,
                        boolean alreadyInjected, boolean installedOnDevice, String error) {
            this.apkPath = apkPath;
            this.packageName = packageName;
            this.displayName = displayName;
            this.sourceType = sourceType;
            this.alreadyInjected = alreadyInjected;
            this.installedOnDevice = installedOnDevice;
            this.error = error;
        }

        public boolean isValid() {
            return error == null && packageName != null && !packageName.isEmpty();
        }

        public static Preview error(String message) {
            return new Preview(null, null, null, null, false, false, message);
        }
    }

    private ApkPreviewLoader() {
    }

    public static Preview load(Context context, String apkPath, String sourceType, String displayName) {
        File file = new File(apkPath);
        if (!file.exists() || !file.isFile()) {
            return Preview.error("APK 文件不存在");
        }
        try (ZipFile zipFile = new ZipFile(file)) {
            ZipEntry manifestEntry = zipFile.getEntry("AndroidManifest.xml");
            if (manifestEntry == null) {
                return Preview.error("无效的 APK：缺少 AndroidManifest.xml");
            }
            String manifest = new aXMLDecoder(zipFile.getInputStream(manifestEntry)).decode().trim();
            Document doc = DocumentHelper.parseText(manifest);
            Element root = doc.getRootElement();
            String packageName = root.attributeValue("package");
            if (packageName == null || packageName.isEmpty()) {
                return Preview.error("无法解析包名");
            }
            Element appElement = root.element("application");
            if (appElement == null) {
                return Preview.error("Manifest 中缺少 application 节点");
            }
            boolean alreadyInjected = InjectedAppDetector.hasCommandService(appElement);
            boolean installed = isInstalled(context, packageName);
            String label = resolveLabel(context, packageName, displayName);
            return new Preview(apkPath, packageName, label, sourceType, alreadyInjected, installed, null);
        } catch (Exception e) {
            return Preview.error("解析 APK 失败: " + e.getMessage());
        }
    }

    private static String resolveLabel(Context context, String packageName, String fallback) {
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info = pm.getPackageInfo(packageName, 0);
            CharSequence label = info.applicationInfo.loadLabel(pm);
            if (label != null && label.length() > 0) {
                return label.toString();
            }
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return fallback != null && !fallback.isEmpty() ? fallback : packageName;
    }

    private static boolean isInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
