package com.jimo.app.util;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;

import com.jimo.api.ApiConstant;

import org.dom4j.Element;

/**
 * 通过注入时写入的 CommandService 判断是否已注入，避免修改 versionName 被目标应用检测。
 */
public final class InjectedAppDetector {

    private InjectedAppDetector() {
    }

    public static boolean isInjected(PackageManager pm, String packageName) {
        try {
            PackageInfo info = pm.getPackageInfo(packageName, PackageManager.GET_SERVICES);
            return hasCommandService(info.services);
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static boolean hasCommandService(ServiceInfo[] services) {
        if (services == null) {
            return false;
        }
        for (ServiceInfo service : services) {
            if (service != null && ApiConstant.CommandServiceName.equals(service.name)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasCommandService(Element appElement) {
        if (appElement == null) {
            return false;
        }
        for (Object obj : appElement.elements("service")) {
            if (!(obj instanceof Element)) {
                continue;
            }
            Element service = (Element) obj;
            String name = service.attributeValue("name");
            if (name == null) {
                name = service.attributeValue("android:name");
            }
            if (ApiConstant.CommandServiceName.equals(name)) {
                return true;
            }
        }
        return false;
    }
}
