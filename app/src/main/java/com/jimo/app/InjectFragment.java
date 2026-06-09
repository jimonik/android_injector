package com.jimo.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.jimo.app.databinding.FragmentInjectBinding;
import com.jimo.app.inject.ApkFileHelper;
import com.jimo.app.inject.ApkPreviewLoader;
import com.jimo.app.inject.InjectEngine;
import com.jimo.app.util.Util;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

public class InjectFragment extends Fragment {

    private FragmentInjectBinding bind;
    private ApkPreviewLoader.Preview currentPreview;
    private String packageName;
    private final AtomicBoolean injecting = new AtomicBoolean(false);

    private final ActivityResultLauncher<Intent> installedAppLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                            String apkPath = result.getData().getStringExtra("sourceDir");
                            String label = result.getData().getStringExtra("appLabel");
                            loadPreview(apkPath, ApkPreviewLoader.SOURCE_INSTALLED, label);
                        }
                    });

    private final ActivityResultLauncher<String[]> pickApkLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri != null) {
                            loadPreviewFromUri(uri);
                        }
                    });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        bind = FragmentInjectBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        bind.selectInstalled.setOnClickListener(v -> openInstalledAppPicker());
        bind.selectFile.setOnClickListener(v ->
                pickApkLauncher.launch(new String[]{"application/vnd.android.package-archive", "*/*"}));
        bind.inject.setOnClickListener(v -> startInject());
        bind.install.setOnClickListener(v -> Util.installApk(requireContext()));
        bind.uninstall.setOnClickListener(v -> uninstallOriginal());
        refreshSignedApkState();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSignedApkState();
        refreshUninstallButton();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }

    private void openInstalledAppPicker() {
        if (injecting.get()) {
            Toast.makeText(requireContext(), "注入进行中，请稍候", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(requireContext(), AppListActivity.class);
        intent.putExtra("selectInjected", false);
        installedAppLauncher.launch(intent);
    }

    private void loadPreviewFromUri(Uri uri) {
        if (injecting.get()) {
            Toast.makeText(requireContext(), "注入进行中，请稍候", Toast.LENGTH_SHORT).show();
            return;
        }
        setLoadingPreview(true);
        appendLog("[选择] 正在读取 APK 文件…\n");
        new Thread(() -> {
            try {
                String apkPath = ApkFileHelper.copyUriToCache(requireContext(), uri);
                String fileName = new File(apkPath).getName();
                ApkPreviewLoader.Preview preview = ApkPreviewLoader.load(
                        requireContext(), apkPath, ApkPreviewLoader.SOURCE_FILE, fileName);
                requireActivity().runOnUiThread(() -> applyPreview(preview));
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    setLoadingPreview(false);
                    appendLog("[错误] 读取文件失败: " + e.getMessage() + "\n");
                    Toast.makeText(requireContext(), "读取 APK 失败", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void loadPreview(String apkPath, String sourceType, String displayName) {
        if (injecting.get()) {
            Toast.makeText(requireContext(), "注入进行中，请稍候", Toast.LENGTH_SHORT).show();
            return;
        }
        setLoadingPreview(true);
        appendLog("[选择] 正在解析 " + sourceType + "…\n");
        new Thread(() -> {
            ApkPreviewLoader.Preview preview = ApkPreviewLoader.load(
                    requireContext(), apkPath, sourceType, displayName);
            requireActivity().runOnUiThread(() -> applyPreview(preview));
        }).start();
    }

    private void applyPreview(ApkPreviewLoader.Preview preview) {
        if (bind == null) return;
        setLoadingPreview(false);
        currentPreview = preview;
        if (!preview.isValid()) {
            bind.tvSourceInfo.setText(preview.error != null ? preview.error : "解析失败");
            bind.inject.setEnabled(false);
            appendLog("[错误] " + bind.tvSourceInfo.getText() + "\n");
            return;
        }

        packageName = preview.packageName;
        StringBuilder info = new StringBuilder();
        info.append(preview.displayName).append("\n");
        info.append("包名: ").append(preview.packageName).append("\n");
        info.append("来源: ").append(preview.sourceType);
        if (preview.installedOnDevice) {
            info.append("（设备已安装）");
        }
        bind.tvSourceInfo.setText(info);

        if (preview.alreadyInjected) {
            bind.inject.setEnabled(false);
            bind.tvInjectHint.setText("该 APK 已包含注入服务，无需重复注入");
            appendLog("[提示] 已注入，跳过\n");
            Toast.makeText(requireContext(), "该 APK 已注入过", Toast.LENGTH_SHORT).show();
        } else {
            bind.inject.setEnabled(true);
            bind.tvInjectHint.setText("确认信息无误后点击「开始注入」");
            appendLog("[就绪] 可开始注入\n");
        }
        refreshUninstallButton();
    }

    private void startInject() {
        if (currentPreview == null || !currentPreview.isValid() || currentPreview.alreadyInjected) {
            Toast.makeText(requireContext(), "请先选择有效的 APK", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!injecting.compareAndSet(false, true)) {
            return;
        }
        setInjectingUi(true);
        bind.injectStatus.setText("");
        appendLog("[开始] 注入 " + currentPreview.packageName + "\n\n");

        new Thread(() -> InjectEngine.inject(requireContext(), currentPreview.apkPath, new InjectEngine.Callback() {
            @Override
            public void onLog(String line) {
                requireActivity().runOnUiThread(() -> appendLog(line + "\n"));
            }

            @Override
            public void onSuccess(String pkg, File signedApk) {
                requireActivity().runOnUiThread(() -> {
                    if (bind == null) return;
                    packageName = pkg;
                    injecting.set(false);
                    setInjectingUi(false);
                    bind.inject.setEnabled(false);
                    bind.tvInjectHint.setText("注入完成：若设备已安装原包，请先卸载再安装");
                    appendLog("\n[成功] 请先卸载原应用，再安装注入包\n");
                    refreshSignedApkState();
                    refreshUninstallButton();
                    Toast.makeText(requireContext(), "注入完成", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String message) {
                requireActivity().runOnUiThread(() -> {
                    if (bind == null) return;
                    injecting.set(false);
                    setInjectingUi(false);
                    if (currentPreview != null && currentPreview.isValid() && !currentPreview.alreadyInjected) {
                        bind.inject.setEnabled(true);
                    }
                    appendLog("\n[失败] " + message + "\n");
                    Toast.makeText(requireContext(), "注入失败", Toast.LENGTH_SHORT).show();
                });
            }
        })).start();
    }

    private void uninstallOriginal() {
        if (packageName == null || packageName.isEmpty()) {
            Toast.makeText(requireContext(), "请先选择或注入目标应用", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Util.isAppInstalled(requireContext(), packageName)) {
            Util.uninstallApp(requireContext(), packageName);
        } else {
            Toast.makeText(requireContext(), "设备未安装该包: " + packageName, Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshSignedApkState() {
        if (bind == null) return;
        File signed = new File(requireContext().getExternalCacheDir(), "origin_sign.apk");
        bind.install.setEnabled(signed.exists() && signed.length() > 0 && !injecting.get());
    }

    private void refreshUninstallButton() {
        if (bind == null) return;
        bind.uninstall.setEnabled(packageName != null
                && !packageName.isEmpty()
                && Util.isAppInstalled(requireContext(), packageName)
                && !injecting.get());
    }

    private void setLoadingPreview(boolean loading) {
        if (bind == null) return;
        bind.selectInstalled.setEnabled(!loading && !injecting.get());
        bind.selectFile.setEnabled(!loading && !injecting.get());
        if (loading) {
            bind.inject.setEnabled(false);
        }
    }

    private void setInjectingUi(boolean running) {
        if (bind == null) return;
        bind.selectInstalled.setEnabled(!running);
        bind.selectFile.setEnabled(!running);
        bind.inject.setEnabled(!running && currentPreview != null && currentPreview.isValid()
                && !currentPreview.alreadyInjected);
        bind.install.setEnabled(!running && new File(requireContext().getExternalCacheDir(), "origin_sign.apk").exists());
        bind.uninstall.setEnabled(!running && packageName != null && Util.isAppInstalled(requireContext(), packageName));
        bind.selectInstalled.setAlpha(running ? 0.5f : 1f);
        bind.selectFile.setAlpha(running ? 0.5f : 1f);
    }

    private void appendLog(String text) {
        if (bind == null) return;
        bind.injectStatus.append(text);
        View parent = (View) bind.injectStatus.getParent();
        if (parent != null) {
            parent.post(() -> parent.scrollTo(0, bind.injectStatus.getBottom()));
        }
    }
}
