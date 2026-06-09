package com.jimo.app.connect;

import static android.os.Process.myPid;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.jimo.inject.ICommandService;
import com.jimo.api.ApiConstant;
import com.jimo.api.ConnectLog;
import com.jimo.api.MemType;
import com.jimo.app.R;
import com.jimo.app.adp.MemTypeAdapter;
import com.jimo.app.adp.MemTypeAreaAdapter;
import com.jimo.app.bean.MemTypeBean;
import com.jimo.app.databinding.ActivityConnectBinding;

import java.util.ArrayList;
import java.util.Arrays;


public class ConnectController {

    private static final String TAG = ConnectLog.TAG;

    private final Context context;
    @Nullable
    private final LifecycleOwner lifecycleOwner;
    private final ActivityConnectBinding bind;
    private Runnable appPickerLauncher;
    private final Observer<ICommandService> statusObserver = this::onServiceStatusChanged;

    private final MutableLiveData<ICommandService> serviceLiveData = new MutableLiveData<>(null);
    
    private ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            serviceLiveData.postValue(ICommandService.Stub.asInterface(binder));
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            serviceLiveData.postValue(null);
            Toast.makeText(context, "服务已断开", Toast.LENGTH_SHORT).show();
        }

        @Override
        public void onBindingDied(ComponentName name) {
            ServiceConnection.super.onBindingDied(name);
            serviceLiveData.postValue(null);
        }

        @Override
        public void onNullBinding(ComponentName name) {
            ServiceConnection.super.onNullBinding(name);
            serviceLiveData.postValue(null);
        }
    };
    private MemTypeAreaAdapter memAreaAdapter;
    private MemTypeAdapter memTypeAdapter;
    private MemTypeBean typeBean;
    @Nullable
    private String selectedPackageName;
    private java.util.Set<Integer> mainPidsBeforeBind = java.util.Collections.emptySet();

    private static int parseIntFlexible(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return (int) Long.parseLong(s.substring(2), 16);
        }
        return Integer.parseInt(s);
    }

    private static long parseLongFlexible(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return Long.parseLong(s.substring(2), 16);
        }
        return Long.parseLong(s);
    }

    private void appendOut(String s) {
        String old = bind.outputLog.getText() == null ? "" : bind.outputLog.getText().toString();
        bind.outputLog.setText(old + "\n" + s);
    }

    // 获取 service 实例（自动判空并 Toast）
    private ICommandService getService() {
        ICommandService service = serviceLiveData.getValue();
        if (service == null) {
            Toast.makeText(context, "请先连接", Toast.LENGTH_SHORT).show();
        }
        return service;
    }
    

    
    // 辅助方法：简化 AIDL 调用（自动判空 + 异常处理）
    private void withService(ServiceAction action) {
        ICommandService service = getService();
        if (service == null) return;
        try {
            action.run(service);
        } catch (RemoteException e) {
            Toast.makeText(context, "调用失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    @FunctionalInterface
    interface ServiceAction {
        void run(ICommandService service) throws RemoteException;
    }

    // 响应式刷新状态：自动 observe serviceLiveData 变化
    private void observeServiceStatus() {
        if (lifecycleOwner != null) {
            serviceLiveData.observe(lifecycleOwner, statusObserver);
        } else {
            serviceLiveData.observeForever(statusObserver);
        }
    }

    private void onServiceStatusChanged(ICommandService service) {
            if (service == null) {
                bind.connectStatus1.setText("连接失败");
                bind.connectStatus1.setTextColor(ContextCompat.getColor(context, R.color.red));
                bind.statusImg1.setBackground(ContextCompat.getDrawable(context, R.drawable.status_not_connect));
                bind.tvAidlPid.setText("PID:未连接");
                bind.connectStatus2.setText("连接失败");
                bind.connectStatus2.setTextColor(ContextCompat.getColor(context, R.color.red));
                bind.statusImg2.setBackground(ContextCompat.getDrawable(context, R.drawable.status_not_connect));
                bind.tvMainProcessPid.setText("PID:未连接");
                return;
            }

            // AIDL 进程已连接
            bind.connectStatus1.setText("连接成功");
            bind.connectStatus1.setTextColor(ContextCompat.getColor(context, R.color.black));
            bind.statusImg1.setBackground(ContextCompat.getDrawable(context, R.drawable.status_connect));
            try {
                bind.tvAidlPid.setText("PID:" + service.getAidlPid());
            } catch (RemoteException e) {
                bind.tvAidlPid.setText("PID:获取失败");
            }

            verifyMainProcessConnection(service, 0);
    }

    private void verifyMainProcessConnection(ICommandService service, int attempt) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            InjectedConnectionVerifier.VerifyResult result = InjectedConnectionVerifier.verifyForConnect(
                    service, null, mainPidsBeforeBind);
            if (result.success) {
                try {
                    bind.tvMainProcessPid.setText("PID:" + service.getPid());
                } catch (RemoteException e) {
                    bind.tvMainProcessPid.setText("PID:获取失败");
                }
                bind.connectStatus2.setText("连接成功");
                bind.connectStatus2.setTextColor(ContextCompat.getColor(context, R.color.black));
                bind.statusImg2.setBackground(ContextCompat.getDrawable(context, R.drawable.status_connect));
                return;
            }
            if (attempt + 1 < 6) {
                verifyMainProcessConnection(service, attempt + 1);
                return;
            }
            bind.connectStatus2.setText("连接失败: " + result.failure.message);
            bind.connectStatus2.setTextColor(ContextCompat.getColor(context, R.color.red));
            bind.statusImg2.setBackground(ContextCompat.getDrawable(context, R.drawable.status_not_connect));
            bind.tvMainProcessPid.setText("PID:获取失败");
            Log.w(TAG, "连接失败: " + result.failure.message);
            serviceLiveData.postValue(null);
            try {
                context.unbindService(connection);
            } catch (Exception ignored) {
            }
        }, 400);
    }


    @SuppressLint("SetTextI18n")
    public ConnectController(@NonNull Context context,
                             @Nullable LifecycleOwner lifecycleOwner,
                             @NonNull ActivityConnectBinding bind) {
        this.context = context;
        this.lifecycleOwner = lifecycleOwner;
        this.bind = bind;
        bind.tvPidself.setText("PID:" + myPid());
        observeServiceStatus();
        setupViews();
    }

    public void setAppPickerLauncher(Runnable appPickerLauncher) {
        this.appPickerLauncher = appPickerLauncher;
    }

    public void bindToPackage(String packageName) {
        mainPidsBeforeBind = InjectedConnectionVerifier.snapshotMainProcessPids(context, packageName);
        selectedPackageName = packageName;
        bind.packetName.setText("已选择" + packageName);
        Intent intent = ApiConstant.createServiceIntent(
                packageName, InjectConnectMode.serviceClassName(context));
        try {
            context.unbindService(connection);
        } catch (Exception ignore) {
        }
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE);
    }

    public void destroy() {
        if (lifecycleOwner == null) {
            serviceLiveData.removeObserver(statusObserver);
        }
        try {
            context.unbindService(connection);
        } catch (Exception ignored) {
        }
    }

    private void setupViews() {
        bind.connectAidl.setOnClickListener(v -> {
            if (appPickerLauncher != null) {
                appPickerLauncher.run();
            }
        });
        bind.reconnect.setOnClickListener(v -> withService(service -> service.bindAidlToApp()));
        bind.killSelf.setOnClickListener(v -> withService(service -> service.killSelf(true)));
        bind.getCurrentMemType.setOnClickListener(v -> 
            withService(service -> Toast.makeText(context, "当前内存区域:" + service.getMemoryAreaName(), Toast.LENGTH_SHORT).show())
        );

        bind.memAreaSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                withService(service -> {
                        MemTypeBean bean = memAreaAdapter.getItem(position);
                        Log.i(TAG, "【设置内存区域】setMemoryArea(areaId=" + bean.value + ", name=" + bean.name + ")");
                        service.setMemoryArea(bean.value);
                        Log.i(TAG, "【设置内存区域】设置成功");
                    Toast.makeText(context, "已设置" + bean.name, Toast.LENGTH_SHORT).show();
                });
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        ArrayList<MemTypeBean>areaTypes= new ArrayList<>();
        areaTypes.add(new MemTypeBean("全部内存",MemType.RANGE_ALL));
        areaTypes.add(new MemTypeBean("A匿名内存",MemType.RANGE_ANONYMOUS));
        areaTypes.add(new MemTypeBean("AS安卓共享内存",MemType.RANGE_ASHMEM));
        areaTypes.add(new MemTypeBean("错误的内存区域",MemType.RANGE_B_BAD));
        areaTypes.add(new MemTypeBean("C++ 未初始化的内容(CB内存)",MemType.RANGE_C_BSS));
        areaTypes.add(new MemTypeBean("C++ 分配的内存(CA内存)",MemType.RANGE_C_ALLOC));
        areaTypes.add(new MemTypeBean("C++ 的数据段(CD内存)",MemType.RANGE_C_DATA));
        areaTypes.add(new MemTypeBean("C++ 堆内存(CH内存)",MemType.RANGE_C_HEAP));
        areaTypes.add(new MemTypeBean("应用程序代码区域",MemType.RANGE_CODE_APP));
        areaTypes.add(new MemTypeBean("系统代码区域",MemType.RANGE_CODE_SYSTEM));
        areaTypes.add(new MemTypeBean("Java 虚拟机内存",MemType.RANGE_JAVA));
        areaTypes.add(new MemTypeBean("Java 虚拟机堆内存",MemType.RANGE_JAVA_HEAP));
        areaTypes.add(new MemTypeBean("栈内存区域(s内存)",MemType.RANGE_STACK));
        areaTypes.add(new MemTypeBean("视频内存区域(v内存)",MemType.RANGE_VIDEO));
        areaTypes.add(new MemTypeBean("其他内存区域(o内存)",MemType.RANGE_OTHER));
        memAreaAdapter = new MemTypeAreaAdapter(context,areaTypes);
        bind.memAreaSpinner.setAdapter(memAreaAdapter);


        ArrayList<MemTypeBean>types= new ArrayList<>();
        types.add(new MemTypeBean("BYTE",MemType.TYPE_BYTE));
        types.add(new MemTypeBean("DOUBLE",MemType.TYPE_DOUBLE));
        types.add(new MemTypeBean("DWORD",MemType.TYPE_DWORD));
        types.add(new MemTypeBean("FLOAT",MemType.TYPE_FLOAT));
        types.add(new MemTypeBean("QWORD",MemType.TYPE_QWORD));
        types.add(new MemTypeBean("WORD",MemType.TYPE_WORD));
        memTypeAdapter = new MemTypeAdapter(context,types);
        bind.memTypeSpinner.setAdapter(memTypeAdapter);
        bind.memTypeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                 typeBean = memTypeAdapter.getItem(position);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        bind.search.setOnClickListener(v -> {
                if(typeBean==null){
                    Toast.makeText(context,"请先选择搜索的类型",Toast.LENGTH_SHORT).show();
                    return;
                }
            withService(service -> {
                    String value = bind.searchText.getText().toString();
                    int type = typeBean.value;
                    Log.i(TAG, "【搜索】clearResultList");
                    service.clearResultList();
                    Log.i(TAG, "【搜索】MemorySearch(value=" + value + ", type=" + type + ")");
                    long[] res = service.MemorySearch(value, type);
                    Log.i(TAG, "【搜索】返回 " + res.length + " 个结果");
                // 结果可能很多，直接 Arrays.toString 会卡 UI / 甚至导致 Binder 事务过大
                int showN = Math.min(res.length, 20);
                String preview = Arrays.toString(Arrays.copyOf(res, showN));
                Toast.makeText(
                        context,
                        "返回条数=" + res.length + "，预览前" + showN + "条=" + preview,
                        Toast.LENGTH_SHORT
                ).show();
            });
        });
        bind.edit.setOnClickListener(v -> {
            if(typeBean==null){
                Toast.makeText(context,"请先选择写入的数据类型(与搜索类型一致)",Toast.LENGTH_SHORT).show();
                return;
            }
            withService(service -> {
                int count = service.getResultCount();
                Log.i(TAG, "【写入】getResultCount=" + count);
                if(count <= 0){
                    Toast.makeText(context,"请先搜索到结果后再写入",Toast.LENGTH_SHORT).show();
                    return;
                }
                String value = bind.editText.getText().toString();
                int type = typeBean.value;
                int offset = 0;
                boolean isFree = false;
                Log.i(TAG, "【写入】MemoryOffsetWrite(value=" + value + ", type=" + type + ", offset=" + offset + ", isFree=" + isFree + ")");
                int r = service.MemoryOffsetWrite(value, type, offset, isFree);
                Log.i(TAG, "【写入】返回=" + r);
                Toast.makeText(
                        context,
                        "写入完成，结果数=" + count + "，返回码=" + r,
                        Toast.LENGTH_SHORT
                ).show();
            });
        });

        // ====== 更多功能：全部列出（无弹窗） ======
        bind.btnResultCount.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                int c = service.getResultCount();
                appendOut("结果数量=" + c);
            } catch (RemoteException e) {
                appendOut("结果数量失败:" + e.getMessage());
            }
        });
        bind.btnResultPreview.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                long[] list = service.getResultList();
                int showN = Math.min(list.length, 20);
                appendOut("结果预览前" + showN + "=" + Arrays.toString(Arrays.copyOf(list, showN)));
            } catch (RemoteException e) {
                appendOut("结果预览失败:" + e.getMessage());
            }
        });
        bind.btnResultClear.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                int r = service.clearResultList();
                appendOut("清空结果返回=" + r);
                } catch (RemoteException e) {
                appendOut("清空结果失败:" + e.getMessage());
            }
        });
        bind.btnResultExportLocal.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                int count = service.getResultCount();
                long[] list = service.getResultList();
                java.io.File dir = context.getExternalCacheDir();
                if (dir == null) {
                    appendOut("导出失败：getExternalCacheDir 为空");
                    return;
                }
                java.io.File out = new java.io.File(dir, "result_list_" + System.currentTimeMillis() + ".txt");
                java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
                fos.write(("count=" + count + "\n").getBytes());
                for (long v1 : list) {
                    fos.write((String.format("0x%X\n", v1)).getBytes());
                }
                fos.close();
                appendOut("已导出：" + out.getAbsolutePath());
            } catch (Exception e) {
                appendOut("导出失败:" + e.getMessage());
            }
        });
        bind.btnResultPrintToFile.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                String path = bind.etResultPrintPath.getText().toString().trim();
                if(path.isEmpty()){
                    Toast.makeText(context, "请输入目标APP内文件路径", Toast.LENGTH_SHORT).show();
                    return;
                }
                int r = service.printResultListToFile(path);
                appendOut("printResultListToFile 返回=" + r + " path=" + path);
            } catch (RemoteException e) {
                appendOut("printResultListToFile 失败:" + e.getMessage());
            }
        });

        bind.btnReadAddr.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long addr = parseLongFlexible(bind.etAddr.getText().toString());
                String data = service.getMemoryAddrData(addr, typeBean.value);
                appendOut("getMemoryAddrData addr=" + String.format("0x%X", addr) + " -> " + data);
            } catch (Exception e) {
                appendOut("读地址失败:" + e.getMessage());
            }
        });
        bind.btnWriteAddr.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long addr = parseLongFlexible(bind.etAddr.getText().toString());
                String value = bind.etWriteValue.getText().toString();
                int r = service.setMemoryAddrValue(value, addr, typeBean.value, false);
                appendOut("setMemoryAddrValue addr=" + String.format("0x%X", addr) + " value=" + value + " 返回=" + r);
            } catch (Exception e) {
                appendOut("写地址失败:" + e.getMessage());
            }
        });

        // getXxx 系列（addr 同 etAddr）
        bind.btnGetDword.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getDword=" + service.getDword(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getDword失败:" + e.getMessage()); }
        });
        bind.btnGetQword.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getQword=" + service.getQword(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getQword失败:" + e.getMessage()); }
        });
        bind.btnGetFloat.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getFloat=" + service.getFloat(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getFloat失败:" + e.getMessage()); }
        });
        bind.btnGetDouble.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getDouble=" + service.getDouble(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getDouble失败:" + e.getMessage()); }
        });
        bind.btnGetWord.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getWord=" + service.getWord(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getWord失败:" + e.getMessage()); }
        });
        bind.btnGetByte.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getByte=" + service.getByte(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getByte失败:" + e.getMessage()); }
        });
        bind.btnGetString.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("getString=" + service.getString(parseLongFlexible(bind.etAddr.getText().toString()))); }
            catch (Exception e) { appendOut("getString失败:" + e.getMessage()); }
        });

        // 模块/指针
        bind.btnGetModuleBase.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                String mod = bind.etModuleName.getText().toString();
                int head = parseIntFlexible(bind.etHeadType.getText().toString());
                long base = service.getModuleBaseAddr(mod, head);
                appendOut("getModuleBaseAddr " + mod + " -> " + String.format("0x%X", base));
            } catch (Exception e) {
                appendOut("getModuleBaseAddr失败:" + e.getMessage());
            }
        });
        bind.btnJump.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                long addr = parseLongFlexible(bind.etJumpAddr.getText().toString());
                int count = parseIntFlexible(bind.etJumpCount.getText().toString());
                long out = service.jump(addr, count);
                appendOut("jump -> " + String.format("0x%X", out));
            } catch (Exception e) {
                appendOut("jump失败:" + e.getMessage());
            }
        });
        bind.btnJump32.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                long addr = parseLongFlexible(bind.etJumpAddr.getText().toString());
                long out = service.jump32(addr);
                appendOut("jump32 -> " + String.format("0x%X", out));
            } catch (Exception e) {
                appendOut("jump32失败:" + e.getMessage());
            }
        });
        bind.btnJump64.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                long addr = parseLongFlexible(bind.etJumpAddr.getText().toString());
                long out = service.jump64(addr);
                appendOut("jump64 -> " + String.format("0x%X", out));
            } catch (Exception e) {
                appendOut("jump64失败:" + e.getMessage());
            }
        });

        // 改善
        bind.btnImproveValue.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long[] res = service.ImproveValue(bind.etImproveValue.getText().toString(), typeBean.value);
                appendOut("ImproveValue 返回=" + res.length);
            } catch (Exception e) {
                appendOut("ImproveValue失败:" + e.getMessage());
            }
        });
        bind.btnImproveOffset.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long off = parseLongFlexible(bind.etImproveOffset.getText().toString());
                long[] res = service.ImproveOffset(bind.etImproveOffsetValue.getText().toString(), typeBean.value, off);
                appendOut("ImproveOffset 返回=" + res.length);
            } catch (Exception e) {
                appendOut("ImproveOffset失败:" + e.getMessage());
            }
        });
        bind.btnImproveOffsetRange.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long off = parseLongFlexible(bind.etImproveOffsetRangeOffset.getText().toString());
                long[] res = service.ImproveOffsetRange(bind.etImproveOffsetRangeValue.getText().toString(), typeBean.value, off);
                appendOut("ImproveOffsetRange 返回=" + res.length);
            } catch (Exception e) {
                appendOut("ImproveOffsetRange失败:" + e.getMessage());
            }
        });
        bind.btnImproveOffsetUnited.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long off = parseLongFlexible(bind.etImproveOffsetUnitedOffset.getText().toString());
                long[] res = service.ImproveOffsetUnited(bind.etImproveOffsetUnitedValue.getText().toString(), typeBean.value, off);
                appendOut("ImproveOffsetUnited 返回=" + res.length);
            } catch (Exception e) {
                appendOut("ImproveOffsetUnited失败:" + e.getMessage());
            }
        });

        // 冻结
        bind.btnSetFreezeDelay.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                service.setFreezeDelayMs(parseIntFlexible(bind.etFreezeDelay.getText().toString()));
                appendOut("setFreezeDelayMs ok");
            } catch (Exception e) {
                appendOut("setFreezeDelayMs失败:" + e.getMessage());
            }
        });
        bind.btnGetFreezeNum.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("freezeNum=" + service.getFreezeNum()); }
            catch (Exception e) { appendOut("getFreezeNum失败:" + e.getMessage()); }
        });
        bind.btnAddFreezeItem.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            if(typeBean == null){
                Toast.makeText(context, "请先选择数据类型", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                int r = service.addFreezeItem(
                        bind.etFreezeValue.getText().toString(),
                        parseLongFlexible(bind.etFreezeAddr.getText().toString()),
                        typeBean.value
                );
                appendOut("addFreezeItem 返回=" + r);
            } catch (Exception e) {
                appendOut("addFreezeItem失败:" + e.getMessage());
            }
        });
        bind.btnRemoveFreezeItem.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                int r = service.removeFreezeItem(parseLongFlexible(bind.etRemoveFreezeAddr.getText().toString()));
                appendOut("removeFreezeItem 返回=" + r);
            } catch (Exception e) {
                appendOut("removeFreezeItem失败:" + e.getMessage());
            }
        });
        bind.btnRemoveAllFreeze.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("removeAllFreezeItem 返回=" + service.removeAllFreezeItem()); }
            catch (Exception e) { appendOut("removeAllFreezeItem失败:" + e.getMessage()); }
        });
        bind.btnStartFreeze.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("startAllFreeze 返回=" + service.startAllFreeze()); }
            catch (Exception e) { appendOut("startAllFreeze失败:" + e.getMessage()); }
        });
        bind.btnStopFreeze.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("stopAllFreeze 返回=" + service.stopAllFreeze()); }
            catch (Exception e) { appendOut("stopAllFreeze失败:" + e.getMessage()); }
        });

        // 工具
        bind.btnGetMapLine.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                long addr = parseLongFlexible(bind.etAddr.getText().toString());
                appendOut("mapLine=" + service.getMemoryAddrMapLine(addr));
            } catch (Exception e) {
                appendOut("getMemoryAddrMapLine失败:" + e.getMessage());
            }
        });
        bind.btnGetMapAreaName.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try {
                long addr = parseLongFlexible(bind.etAddr.getText().toString());
                String line = service.getMemoryAddrMapLine(addr);
                appendOut("areaName=" + service.getMapLineMemoryAreaName(line));
            } catch (Exception e) {
                appendOut("getMapLineMemoryAreaName失败:" + e.getMessage());
            }
        });
        bind.btnGetMemIdName.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("memIdName=" + service.getMemoryAreaIdName(parseIntFlexible(bind.etMemId.getText().toString()))); }
            catch (Exception e) { appendOut("getMemoryAreaIdName失败:" + e.getMessage()); }
        });
        bind.btnGetTypeName.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { appendOut("typeName=" + service.getDataTypeName(parseIntFlexible(bind.etTypeId.getText().toString()))); }
            catch (Exception e) { appendOut("getDataTypeName失败:" + e.getMessage()); }
        });
        bind.btnSecureWritesOn.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { service.setIsSecureWrites(true); appendOut("setIsSecureWrites=true"); }
            catch (Exception e) { appendOut("setIsSecureWrites失败:" + e.getMessage()); }
        });
        bind.btnSecureWritesOff.setOnClickListener(v -> {
            ICommandService service = getService(); if(service == null) return;
            try { service.setIsSecureWrites(false); appendOut("setIsSecureWrites=false"); }
            catch (Exception e) { appendOut("setIsSecureWrites失败:" + e.getMessage()); }
        });
    }
}