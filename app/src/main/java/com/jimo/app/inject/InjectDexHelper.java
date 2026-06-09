package com.jimo.app.inject;

import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.jimo.api.ApiConstant;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class InjectDexHelper {

    private static final Pattern DEX_NAME = Pattern.compile("^classes(\\d*)\\.dex$");
    private static final String NATIVE_TOOL_TYPE = "Lcom/jimo/inject/AlguiHacker/AlguiNativeMemTool;";

    private InjectDexHelper() {
    }

    static String resolveNextDexEntry(Set<String> dexEntries) {
        int maxIndex = 0;
        for (String entry : dexEntries) {
            Matcher matcher = DEX_NAME.matcher(entry);
            if (!matcher.matches()) {
                continue;
            }
            int index = matcher.group(1).isEmpty() ? 1 : Integer.parseInt(matcher.group(1));
            maxIndex = Math.max(maxIndex, index);
        }
        if (maxIndex <= 1) {
            return "classes2.dex";
        }
        return "classes" + (maxIndex + 1) + ".dex";
    }

    static void validateInjectorDex(byte[] injectorDex) throws IOException {
        Set<String> types = loadTypeNames(injectorDex);
        List<String> required = List.of(
                toDexType(ApiConstant.HostServiceName),
                toDexType(ApiConstant.CommandServiceName),
                NATIVE_TOOL_TYPE
        );
        List<String> missing = new ArrayList<>();
        for (String type : required) {
            if (!types.contains(type)) {
                missing.add(type);
            }
        }
        if (!missing.isEmpty()) {
            throw new IOException(
                    "injector.dex 缺少注入类，请先执行 Build > Rebuild Project 重新编译 injector 模块。"
                            + " 缺失: " + String.join(", ", missing)
            );
        }
    }

    private static Set<String> loadTypeNames(byte[] dexBytes) throws IOException {
        DexBackedDexFile dex = DexBackedDexFile.fromInputStream(
                Opcodes.getDefault(),
                new ByteArrayInputStream(dexBytes)
        );
        Set<String> types = new HashSet<>();
        for (ClassDef classDef : dex.getClasses()) {
            types.add(classDef.getType());
        }
        return types;
    }

    private static String toDexType(String className) {
        return "L" + className.replace('.', '/') + ";";
    }
}
