package com.jimo.app.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.jimo.app.MainActivity;
import com.jimo.app.connect.FloatingLauncher;
import com.jimo.app.databinding.FragmentSettingsBinding;
import com.jimo.app.script.ScriptPickerEntry;
import com.jimo.app.script.ScriptRepository;
import java.util.ArrayList;
import java.util.List;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding bind;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        bind = FragmentSettingsBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        bind.switchAutoFloating.setChecked(AppPrefs.isAutoStartFloating(requireContext()));
        bind.switchAutoFloating.setOnCheckedChangeListener((buttonView, isChecked) ->
                AppPrefs.setAutoStartFloating(requireContext(), isChecked));

        refreshConnectModeUi();
        bind.radioConnectMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean viaCommand = checkedId == bind.radioConnectCommand.getId();
            AppPrefs.setConnectViaCommandService(requireContext(), viaCommand);
            String mode = viaCommand ? "子进程 CommandService" : "主进程 HostService";
            Toast.makeText(requireContext(), "已切换为 " + mode + "，下次连接生效", Toast.LENGTH_SHORT).show();
        });

        bind.btnStartFloatingNow.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).startFloatingConnect();
            }
        });
        bind.btnStopFloating.setOnClickListener(v -> FloatingLauncher.stop(requireContext()));

        bind.btnPickDefaultScript.setOnClickListener(v -> showScriptPicker());
        bind.btnClearDefaultScript.setOnClickListener(v -> {
            AppPrefs.setDefaultScriptRef(requireContext(), null);
            refreshDefaultScriptLabel();
            Toast.makeText(requireContext(), "已清除自动脚本", Toast.LENGTH_SHORT).show();
        });

        refreshDefaultScriptLabel();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshConnectModeUi();
        refreshDefaultScriptLabel();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }

    private void refreshConnectModeUi() {
        if (bind == null) {
            return;
        }
        if (AppPrefs.isConnectViaCommandService(requireContext())) {
            bind.radioConnectCommand.setChecked(true);
        } else {
            bind.radioConnectHost.setChecked(true);
        }
    }

    private void refreshDefaultScriptLabel() {
        if (bind == null) return;
        String ref = AppPrefs.getDefaultScriptRef(requireContext());
        if (ref == null || ref.isEmpty()) {
            bind.tvDefaultScript.setText("自动脚本：未选择");
            return;
        }
        for (ScriptPickerEntry entry : ScriptRepository.listPickerEntries(requireContext())) {
            if (entry.scriptRef().equals(ref)) {
                String prefix = entry.type == ScriptPickerEntry.Type.DEFAULT ? "[默认] " : "[用户] ";
                bind.tvDefaultScript.setText("自动脚本：" + prefix + entry.displayName());
                return;
            }
        }
        bind.tvDefaultScript.setText("自动脚本：" + ref);
    }

    private void showScriptPicker() {
        List<ScriptPickerEntry> entries = ScriptRepository.listPickerEntries(requireContext());
        if (entries.isEmpty()) {
            Toast.makeText(requireContext(), "暂无可用脚本", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> labels = new ArrayList<>();
        for (ScriptPickerEntry entry : entries) {
            String prefix = entry.type == ScriptPickerEntry.Type.DEFAULT ? "[默认] " : "[用户] ";
            labels.add(prefix + entry.displayName());
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("选择自动执行脚本")
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    ScriptPickerEntry picked = entries.get(which);
                    AppPrefs.setDefaultScriptRef(requireContext(), picked.scriptRef());
                    refreshDefaultScriptLabel();
                    Toast.makeText(requireContext(), "已设置: " + picked.displayName(), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
