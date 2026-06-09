package com.jimo.app.util;

import java.io.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.*;

public class ApkUtils {
    public static void addOrReplaceFiles(File apkFile, Map<String, byte[]> filesToAdd) throws IOException {
        File tempFile = new File(apkFile.getParent(), "tmp_" + apkFile.getName());
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(apkFile));
             ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(tempFile))) {

            ZipEntry entry;
            byte[] buffer = new byte[4096];
            Set<String> written = new HashSet<>();

            // 复制原有文件，排除要替换的；跳过空名或重复条目
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name == null || name.isEmpty()
                        || filesToAdd.containsKey(name)
                        || written.contains(name)) {
                    drainEntry(zis, buffer);
                    continue;
                }
                written.add(name);

                ZipEntry newEntry = new ZipEntry(name);

                // 如果是 resources.arsc，使用 STORED 不压缩
                if ("resources.arsc".equals(name)) {
                    byte[] data = Util.readAllBytes(zis);
                    newEntry.setMethod(ZipEntry.STORED);
                    newEntry.setSize(data.length);
                    newEntry.setCompressedSize(data.length);
                    newEntry.setCrc(crc32(data));
                    zos.putNextEntry(newEntry);
                    zos.write(data);
                } else {
                    zos.putNextEntry(newEntry);
                    int len;
                    while ((len = zis.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
            }

            for (Map.Entry<String, byte[]> e : filesToAdd.entrySet()) {
                String name = e.getKey();
                if (name == null || name.isEmpty()) {
                    continue;
                }
                byte[] data = e.getValue();
                ZipEntry newEntry = new ZipEntry(name);
                if ("resources.arsc".equals(name) || (name.startsWith("lib/") && name.endsWith(".so"))) {
                    newEntry.setMethod(ZipEntry.STORED);
                    newEntry.setSize(data.length);
                    newEntry.setCompressedSize(data.length);
                    newEntry.setCrc(crc32(data));
                }
                zos.putNextEntry(newEntry);
                zos.write(data);
                zos.closeEntry();
            }
        }

        // 替换原文件
        if (!apkFile.delete() || !tempFile.renameTo(apkFile)) {
            throw new IOException("替换 APK 失败");
        }
    }

    private static void drainEntry(InputStream is, byte[] buffer) throws IOException {
        while (is.read(buffer) != -1) {
            // skip entry content
        }
    }

    private static long crc32(byte[] data) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(data);
        return crc.getValue();
    }

}
