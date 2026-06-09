package com.jimo.app.connect;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Outline;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.jimo.inject.ICommandService;
import com.jimo.api.ApiConstant;
import com.jimo.api.ConnectLog;
import com.jimo.app.MainActivity;
import com.jimo.app.R;
import com.google.android.material.tabs.TabLayout;

import com.jimo.app.script.LuaScriptRunner;
import com.jimo.app.script.ScriptPickerEntry;
import com.jimo.app.script.ScriptRepository;
import com.jimo.app.settings.AppPrefs;

import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class FloatingConnectService extends Service {

    private static final String TAG = ConnectLog.TAG;
    private static final String CHANNEL_ID = "floating_connect";
    private static final int NOTIFICATION_ID = 1001;
    private static final long CONNECTION_CHECK_INTERVAL_MS = 1000L;
    private static final int VERIFY_MAX_ATTEMPTS = 12;
    private static final int VERIFY_MAX_ATTEMPTS_COMMAND = 12;
    private static final long VERIFY_RETRY_MS_HOST = 500L;
    private static final long VERIFY_RETRY_MS_COMMAND = 500L;
    private static final long VERIFY_INITIAL_DELAY_HOST = 300L;
    private static final long VERIFY_INITIAL_DELAY_COMMAND = 500L;
    public static final String ACTION_STOP = "com.jimo.app.action.STOP_FLOATING";

    private WindowManager windowManager;
    private View floatBall;
    private View floatPanel;
    private WindowManager.LayoutParams ballParams;
    private WindowManager.LayoutParams panelParams;
    private boolean ballAttached;
    private boolean panelShowing;
    private boolean panelPrepared;

    private TextView tvPanelTitle;
    private TextView tvPanelScale;
    private View viewAppList;
    private int basePanelWidthPx;
    private int basePanelHeightPx;
    private float panelWidthScale = FloatingPanelPrefs.DEFAULT_SCALE;
    private float panelHeightScale = FloatingPanelPrefs.DEFAULT_SCALE;
    private View viewConnected;
    private View viewScriptList;
    private RecyclerView appList;
    private TabLayout floatScriptTabLayout;
    private RecyclerView scriptListDefault;
    private RecyclerView scriptListUser;
    private TextView tvEmptyApps;
    private TextView tvEmptyDefaultScripts;
    private TextView tvEmptyUserScripts;
    private ImageView ivConnectedIcon;
    private TextView tvConnectedName;
    private Button btnRunScript;
    private Button btnClearScriptLog;
    private TextView tvScriptLog;
    private ScrollView scrollScriptLog;
    private FloatingInjectedAppAdapter appAdapter;
    private FloatingScriptAdapter defaultScriptAdapter;
    private FloatingScriptAdapter userScriptAdapter;
    private final AtomicBoolean scriptRunning = new AtomicBoolean(false);

    @Nullable
    private PackageInfo connectedApp;
    @Nullable
    private ICommandService hostService;
    @Nullable
    private IBinder hostServiceBinder;
    @Nullable
    private ICommandService commandService;
    @Nullable
    private IBinder serviceBinder;
    @Nullable
    private InjectServiceFacade serviceFacade;
    private Set<Integer> mainPidsBeforeBind = java.util.Collections.emptySet();
    @Nullable
    private InjectedConnectionVerifier.ConnectionSnapshot connectionSnapshot;
    private boolean connecting;
    private int verifySessionId;
    private boolean hostBindRequested;
    private boolean commandBindRequested;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final IBinder.DeathRecipient hostDeathRecipient = () -> mainHandler.post(this::onConnectionLost);
    private final IBinder.DeathRecipient commandDeathRecipient = () -> mainHandler.post(this::onConnectionLost);
    private final Runnable connectionWatchdog = this::checkConnectionAlive;
    private final ServiceConnection hostServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            hostService = ICommandService.Stub.asInterface(binder);
            hostServiceBinder = binder;
            try {
                binder.linkToDeath(hostDeathRecipient, 0);
            } catch (RemoteException e) {
                mainHandler.post(() -> onConnectFailed("HostService Binder linkToDeath 失败"));
                return;
            }
            Log.i(TAG, "主进程 HostService 绑定成功: " + name);
            if (AppPrefs.isConnectViaCommandService(FloatingConnectService.this)) {
                if (connectedApp != null) {
                    bindCommandService(connectedApp.packageName);
                }
            } else {
                commandService = hostService;
                serviceBinder = hostServiceBinder;
                scheduleVerifySession();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            onConnectionLost();
        }

        @Override
        public void onBindingDied(ComponentName name) {
            onConnectionLost();
        }

        @Override
        public void onNullBinding(ComponentName name) {
            onConnectFailed("HostService 返回空绑定");
        }
    };
    private final ServiceConnection aidlConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            commandService = ICommandService.Stub.asInterface(binder);
            serviceBinder = binder;
            try {
                binder.linkToDeath(commandDeathRecipient, 0);
            } catch (RemoteException e) {
                mainHandler.post(() -> onConnectFailed("CommandService Binder linkToDeath 失败"));
                return;
            }
            Log.i(TAG, "子进程 CommandService 绑定成功: " + name);
            scheduleVerifySession();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            onConnectionLost();
        }

        @Override
        public void onBindingDied(ComponentName name) {
            onConnectionLost();
        }

        @Override
        public void onNullBinding(ComponentName name) {
            onConnectFailed("CommandService 返回空绑定");
        }
    };

    public static void start(Context context) {
        Intent intent = new Intent(context, FloatingConnectService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stop(Context context) {
        Intent intent = new Intent(context, FloatingConnectService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (!FloatingOverlayHelper.canDrawOverlays(this)) {
            Log.e(TAG, "无悬浮窗权限，停止服务");
            toast("悬浮窗权限未授予");
            stopSelf();
            return;
        }
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        try {
            startForegroundInternal();
        } catch (Exception e) {
            Log.e(TAG, "前台服务启动失败，继续尝试显示悬浮球", e);
        }
        try {
            showFloatBall();
            Log.i(TAG, "悬浮球已添加");
        } catch (Exception e) {
            Log.e(TAG, "悬浮球添加失败", e);
            toast("悬浮窗显示失败: " + e.getMessage());
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        stopConnectionWatchdog();
        unbindTargetService();
        panelShowing = false;
        ballAttached = false;
        removeView(floatPanel);
        removeView(floatBall);
        super.onDestroy();
    }

    private Context themedContext() {
        return new ContextThemeWrapper(getApplicationContext(), R.style.Theme_Algui);
    }

    private void startForegroundInternal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "悬浮连接",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("内存修改工具")
                .setContentText("悬浮窗运行中，点击悬浮球打开面板")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setOngoing(true)
                .build();
        startForeground(NOTIFICATION_ID, notification);
    }

    private void showFloatBall() {
        int ballSize = dp(56);
        floatBall = LayoutInflater.from(themedContext()).inflate(R.layout.layout_float_ball, null);
        ballParams = FloatingOverlayHelper.createBallParams(ballSize);
        Point size = getScreenSize();
        ballParams.x = Math.max(0, size.x - ballSize - dp(12));
        ballParams.y = Math.max(dp(80), size.y / 4);
        attachBall();
        floatBall.setElevation(dp(8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            floatBall.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
            floatBall.setClipToOutline(true);
        }
        FloatingOverlayHelper.attachDrag(floatBall, floatBall, windowManager, ballParams, this::togglePanel);
    }

    private void ensurePanelPrepared() {
        if (panelPrepared) {
            updatePanelContent();
            return;
        }
        Context themed = themedContext();
        floatPanel = LayoutInflater.from(themed).inflate(R.layout.layout_float_connect_panel, null);
        basePanelWidthPx = dp(260);
        basePanelHeightPx = dp(340);
        FloatingPanelPrefs.PanelScale savedScale = FloatingPanelPrefs.getPanelScale(getApplicationContext());
        panelWidthScale = savedScale.widthScale;
        panelHeightScale = savedScale.heightScale;
        Point size = getScreenSize();
        int panelWidth = Math.round(basePanelWidthPx * panelWidthScale);
        int panelHeight = Math.round(basePanelHeightPx * panelHeightScale);
        panelParams = FloatingOverlayHelper.createPanelParams(panelWidth, panelHeight);
        panelParams.x = Math.max(0, (size.x - panelWidth) / 2);
        panelParams.y = Math.max(dp(60), (size.y - panelHeight) / 4);

        tvPanelTitle = floatPanel.findViewById(R.id.tvPanelTitle);
        tvPanelScale = floatPanel.findViewById(R.id.tvPanelScale);
        updateScaleLabel(panelWidthScale, panelHeightScale);
        viewAppList = floatPanel.findViewById(R.id.viewAppList);
        viewConnected = floatPanel.findViewById(R.id.viewConnected);
        viewScriptList = floatPanel.findViewById(R.id.viewScriptList);
        appList = floatPanel.findViewById(R.id.appList);
        floatScriptTabLayout = floatPanel.findViewById(R.id.floatScriptTabLayout);
        scriptListDefault = floatPanel.findViewById(R.id.scriptListDefault);
        scriptListUser = floatPanel.findViewById(R.id.scriptListUser);
        tvEmptyApps = floatPanel.findViewById(R.id.tvEmptyApps);
        tvEmptyDefaultScripts = floatPanel.findViewById(R.id.tvEmptyDefaultScripts);
        tvEmptyUserScripts = floatPanel.findViewById(R.id.tvEmptyUserScripts);
        ivConnectedIcon = floatPanel.findViewById(R.id.ivConnectedIcon);
        tvConnectedName = floatPanel.findViewById(R.id.tvConnectedName);
        btnRunScript = floatPanel.findViewById(R.id.btnRunScript);
        btnClearScriptLog = floatPanel.findViewById(R.id.btnClearScriptLog);
        tvScriptLog = floatPanel.findViewById(R.id.tvScriptLog);
        scrollScriptLog = floatPanel.findViewById(R.id.scrollScriptLog);
        Button btnDisconnect = floatPanel.findViewById(R.id.btnDisconnect);
        Button btnBackMain = floatPanel.findViewById(R.id.btnBackMain);
        Button btnBackConnected = floatPanel.findViewById(R.id.btnBackConnected);
        ImageButton btnClose = floatPanel.findViewById(R.id.btnPanelClose);

        PackageManager pm = getPackageManager();
        appAdapter = new FloatingInjectedAppAdapter(pm, this::connectToApp);
        appList.setLayoutManager(new LinearLayoutManager(themed));
        appList.setAdapter(appAdapter);
        FloatingScriptAdapter.OnScriptClickListener scriptClickListener = entry -> {
            hideScriptPicker();
            runScriptEntry(entry);
        };
        defaultScriptAdapter = new FloatingScriptAdapter(scriptClickListener);
        userScriptAdapter = new FloatingScriptAdapter(scriptClickListener);
        scriptListDefault.setLayoutManager(new LinearLayoutManager(themed));
        scriptListUser.setLayoutManager(new LinearLayoutManager(themed));
        scriptListDefault.setAdapter(defaultScriptAdapter);
        scriptListUser.setAdapter(userScriptAdapter);
        if (floatScriptTabLayout.getTabCount() == 0) {
            floatScriptTabLayout.addTab(floatScriptTabLayout.newTab().setText("默认脚本"));
            floatScriptTabLayout.addTab(floatScriptTabLayout.newTab().setText("用户脚本"));
        }
        floatScriptTabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showFloatScriptTab(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        btnDisconnect.setOnClickListener(v -> disconnect());
        btnRunScript.setOnClickListener(v -> showScriptPicker());
        btnClearScriptLog.setOnClickListener(v -> {
            if (tvScriptLog != null) {
                tvScriptLog.setText("");
            }
        });
        btnBackMain.setOnClickListener(v -> returnToMain());
        btnBackConnected.setOnClickListener(v -> hideScriptPicker());
        btnClose.setOnClickListener(v -> hidePanel());

        View panelHeader = floatPanel.findViewById(R.id.panelHeader);
        FloatingOverlayHelper.attachDrag(panelHeader, floatPanel, windowManager, panelParams);

        FloatingOverlayHelper.PanelSizeChangeListener sizeListener = this::onPanelSizeChanged;
        View resizeCorner = floatPanel.findViewById(R.id.resizeHandleCorner);
        View resizeRight = floatPanel.findViewById(R.id.resizeHandleRight);
        View resizeBottom = floatPanel.findViewById(R.id.resizeHandleBottom);
        FloatingOverlayHelper.attachPanelResize(
                resizeCorner, floatPanel, windowManager, panelParams,
                basePanelWidthPx, basePanelHeightPx,
                FloatingPanelPrefs.MIN_SCALE, FloatingPanelPrefs.MAX_SCALE,
                FloatingOverlayHelper.ResizeMode.UNIFORM, sizeListener);
        FloatingOverlayHelper.attachPanelResize(
                resizeRight, floatPanel, windowManager, panelParams,
                basePanelWidthPx, basePanelHeightPx,
                FloatingPanelPrefs.MIN_SCALE, FloatingPanelPrefs.MAX_SCALE,
                FloatingOverlayHelper.ResizeMode.WIDTH_ONLY, sizeListener);
        FloatingOverlayHelper.attachPanelResize(
                resizeBottom, floatPanel, windowManager, panelParams,
                basePanelWidthPx, basePanelHeightPx,
                FloatingPanelPrefs.MIN_SCALE, FloatingPanelPrefs.MAX_SCALE,
                FloatingOverlayHelper.ResizeMode.HEIGHT_ONLY, sizeListener);

        panelPrepared = true;
        updatePanelContent();
    }

    private void onPanelSizeChanged(float widthScale, float heightScale) {
        panelWidthScale = FloatingPanelPrefs.clamp(widthScale);
        panelHeightScale = FloatingPanelPrefs.clamp(heightScale);
        updateScaleLabel(panelWidthScale, panelHeightScale);
        FloatingPanelPrefs.savePanelScale(getApplicationContext(), panelWidthScale, panelHeightScale);
    }

    private void updateScaleLabel(float widthScale, float heightScale) {
        if (tvPanelScale == null) {
            return;
        }
        String text = FloatingPanelPrefs.formatScaleText(widthScale, heightScale);
        if (widthScale <= FloatingPanelPrefs.MIN_SCALE + 0.01f
                && heightScale <= FloatingPanelPrefs.MIN_SCALE + 0.01f) {
            text += " (已达最小)";
        }
        tvPanelScale.setText(text);
    }

    private void updatePanelContent() {
        if (isConnectionAlive()) {
            showConnectedView();
        } else if (connectedApp != null || commandService != null) {
            onConnectionLost();
        } else {
            showAppListView();
        }
    }

    private void showAppListView() {
        if (viewAppList == null) {
            return;
        }
        viewAppList.setVisibility(View.VISIBLE);
        viewConnected.setVisibility(View.GONE);
        if (viewScriptList != null) {
            viewScriptList.setVisibility(View.GONE);
        }
        tvPanelTitle.setText("选择应用");
        refreshAppList();
    }

    private void showConnectedView() {
        if (viewConnected == null || connectedApp == null) {
            return;
        }
        PackageManager pm = getPackageManager();
        viewAppList.setVisibility(View.GONE);
        if (viewScriptList != null) {
            viewScriptList.setVisibility(View.GONE);
        }
        viewConnected.setVisibility(View.VISIBLE);
        String modeShort = AppPrefs.isConnectViaCommandService(this) ? "子进程" : "主进程";
        tvPanelTitle.setText("已连接 · " + modeShort);
        ivConnectedIcon.setImageDrawable(pm.getApplicationIcon(connectedApp.applicationInfo));
        tvConnectedName.setText(pm.getApplicationLabel(connectedApp.applicationInfo));
        updateScriptButtons();
    }

    private void updateScriptButtons() {
        if (btnRunScript == null) {
            return;
        }
        btnRunScript.setEnabled(!scriptRunning.get());
    }

    private void showScriptPicker() {
        if (viewScriptList == null || defaultScriptAdapter == null || userScriptAdapter == null) {
            return;
        }
        viewAppList.setVisibility(View.GONE);
        viewConnected.setVisibility(View.GONE);
        viewScriptList.setVisibility(View.VISIBLE);
        tvPanelTitle.setText("执行脚本");
        List<ScriptPickerEntry> defaultEntries = ScriptRepository.listDefaultPickerEntries(this);
        List<ScriptPickerEntry> userEntries = ScriptRepository.listUserPickerEntries(this);
        defaultScriptAdapter.submitList(defaultEntries);
        userScriptAdapter.submitList(userEntries);
        if (floatScriptTabLayout != null) {
            TabLayout.Tab tab = floatScriptTabLayout.getTabAt(0);
            if (tab != null) {
                tab.select();
            }
        }
        showFloatScriptTab(0, defaultEntries.size(), userEntries.size());
    }

    private void showFloatScriptTab(int index) {
        int defaultCount = defaultScriptAdapter != null ? defaultScriptAdapter.getItemCount() : 0;
        int userCount = userScriptAdapter != null ? userScriptAdapter.getItemCount() : 0;
        showFloatScriptTab(index, defaultCount, userCount);
    }

    private void showFloatScriptTab(int index, int defaultCount, int userCount) {
        if (scriptListDefault == null || scriptListUser == null) {
            return;
        }
        boolean isDefault = index == 0;
        scriptListDefault.setVisibility(isDefault && defaultCount > 0 ? View.VISIBLE : View.GONE);
        scriptListUser.setVisibility(!isDefault && userCount > 0 ? View.VISIBLE : View.GONE);
        if (tvEmptyDefaultScripts != null) {
            tvEmptyDefaultScripts.setVisibility(isDefault && defaultCount == 0 ? View.VISIBLE : View.GONE);
        }
        if (tvEmptyUserScripts != null) {
            tvEmptyUserScripts.setVisibility(!isDefault && userCount == 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void hideScriptPicker() {
        if (viewScriptList == null) {
            return;
        }
        viewScriptList.setVisibility(View.GONE);
        if (isConnectionAlive()) {
            showConnectedView();
        } else {
            showAppListView();
        }
    }

    private void runScriptEntry(ScriptPickerEntry entry) {
        if (getActiveService() == null || connectedApp == null) {
            toast("请先连接目标应用");
            return;
        }
        if (!scriptRunning.compareAndSet(false, true)) {
            toast("脚本正在执行中");
            return;
        }
        updateScriptButtons();
        appendScriptLog("\n──────────────\n");
        LuaScriptRunner.runByRef(this, getActiveService(), entry.scriptRef(), connectedApp.packageName,
                new LuaScriptRunner.Callback() {
                    @Override
                    public void onLog(String message) {
                        mainHandler.post(() -> appendScriptLog(message + "\n"));
                    }

                    @Override
                    public void onFinished(boolean success, @Nullable String error) {
                        mainHandler.post(() -> {
                            scriptRunning.set(false);
                            updateScriptButtons();
                            if (success) {
                                appendScriptLog("✓ 执行完成\n");
                            } else {
                                appendScriptLog("✗ 失败: " + (error != null ? error : "未知错误") + "\n");
                                toast("脚本执行失败");
                            }
                        });
                    }
                });
    }

    private void appendScriptLog(String text) {
        if (tvScriptLog == null) {
            return;
        }
        tvScriptLog.append(text);
        if (scrollScriptLog != null) {
            scrollScriptLog.post(() -> scrollScriptLog.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void refreshAppList() {
        if (appAdapter == null) {
            return;
        }
        List<PackageInfo> apps = InjectedAppLoader.load(getPackageManager());
        appAdapter.submitList(apps);
        boolean empty = apps.isEmpty();
        appList.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvEmptyApps.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void connectToApp(PackageInfo app) {
        if (connecting) {
            return;
        }
        mainPidsBeforeBind = InjectedConnectionVerifier.snapshotMainProcessPids(
                getApplicationContext(), app.packageName);
        String connectMode = InjectConnectMode.displayLabel(this);
        Log.i(TAG, "开始连接: " + app.packageName + " 模式=" + connectMode
                + " 连接前主进程快照=" + mainPidsBeforeBind);
        connecting = true;
        connectedApp = app;
        unbindTargetService();
        prepareTargetForConnect(app.packageName);
        bindHostService(app.packageName);
    }

    private void bindHostService(String packageName) {
        if (hostBindRequested) {
            return;
        }
        hostBindRequested = true;
        Intent intent = ApiConstant.createServiceIntent(packageName, ApiConstant.HostServiceName);
        boolean bound = bindService(intent, hostServiceConnection, Context.BIND_AUTO_CREATE);
        if (!bound) {
            onConnectFailed("HostService bindService 返回 false，请确认目标应用已重新注入");
        }
    }

    private void bindCommandService(String packageName) {
        if (commandBindRequested) {
            return;
        }
        commandBindRequested = true;
        Intent intent = ApiConstant.createServiceIntent(packageName, ApiConstant.CommandServiceName);
        boolean bound = bindService(intent, aidlConnection, Context.BIND_AUTO_CREATE);
        if (!bound) {
            onConnectFailed("CommandService bindService 返回 false，请确认目标应用已重新注入");
        }
    }

    @Nullable
    private ICommandService getActiveService() {
        return serviceFacade != null ? serviceFacade : commandService;
    }

    private void scheduleVerifySession() {
        int session = ++verifySessionId;
        long delay = AppPrefs.isConnectViaCommandService(this)
                ? VERIFY_INITIAL_DELAY_COMMAND
                : VERIFY_INITIAL_DELAY_HOST;
        mainHandler.postDelayed(() -> verifyConnectionAttempt(0, session), delay);
    }

    private void cancelVerifySession() {
        verifySessionId++;
    }

    private long verifyRetryDelayMs() {
        return AppPrefs.isConnectViaCommandService(this)
                ? VERIFY_RETRY_MS_COMMAND
                : VERIFY_RETRY_MS_HOST;
    }

    private void verifyConnectionAttempt(int attempt, int session) {
        if (session != verifySessionId || !connecting) {
            return;
        }
        if (connectedApp == null) {
            onConnectFailed("目标应用已取消");
            return;
        }
        boolean dualMode = AppPrefs.isConnectViaCommandService(this);
        InjectedConnectionVerifier.VerifyResult result;
        if (dualMode) {
            if (hostService == null || commandService == null
                    || hostServiceBinder == null || serviceBinder == null
                    || !hostServiceBinder.pingBinder() || !serviceBinder.pingBinder()) {
                onConnectFailed("双绑定未完成或 Binder 已失效");
                return;
            }
            result = InjectedConnectionVerifier.verifyDualForConnect(
                    hostService, hostServiceBinder, commandService, serviceBinder, mainPidsBeforeBind);
        } else {
            ICommandService service = commandService;
            IBinder binder = serviceBinder;
            if (service == null || binder == null || !binder.pingBinder()) {
                onConnectFailed("目标服务未绑定或 Binder 已失效");
                return;
            }
            result = InjectedConnectionVerifier.verifyForConnect(
                    service, binder, mainPidsBeforeBind);
        }
        if (session != verifySessionId || !connecting) {
            return;
        }
        if (result.success) {
            if (dualMode) {
                serviceFacade = new InjectServiceFacade(hostService, commandService);
                connectionSnapshot = InjectedConnectionVerifier.ConnectionSnapshot.captureDual(
                        hostService, commandService);
            } else {
                serviceFacade = null;
                connectionSnapshot = InjectedConnectionVerifier.ConnectionSnapshot.capture(commandService);
            }
            if (connectionSnapshot == null) {
                onConnectFailed(InjectedConnectionVerifier.Failure.SNAPSHOT_CAPTURE_FAILED.message);
                return;
            }
            String mode = connectionSnapshot.aidlPid > 0
                    ? " aidlPid=" + connectionSnapshot.aidlPid
                    : " (直连主进程)";
            Log.i(TAG, "连接成功: " + connectedApp.packageName
                    + " mainPid=" + connectionSnapshot.mainPid + mode);
            connecting = false;
            startConnectionWatchdog();
            showConnectedView();
            LuaScriptRunner.runDefaultScriptIfAny(this, getActiveService(), connectedApp.packageName);
            return;
        }
        if (attempt + 1 < verifyMaxAttempts()) {
            Log.d(TAG, "连接重试 " + (attempt + 1) + "/" + verifyMaxAttempts()
                    + ": " + result.failure.message);
            retryPrepareConnection(result.failure, attempt);
            long retryDelay = verifyRetryDelayMs();
            mainHandler.postDelayed(() -> verifyConnectionAttempt(attempt + 1, session), retryDelay);
            return;
        }
        onConnectFailed(result.failure.message);
    }

    private void checkConnectionAlive() {
        if (connectedApp == null) {
            stopConnectionWatchdog();
            return;
        }
        if (isConnectionAlive()) {
            scheduleConnectionWatchdog();
            return;
        }
        Log.i(TAG, "目标应用已断开，回到应用列表");
        onConnectionLost();
    }

    private void startConnectionWatchdog() {
        stopConnectionWatchdog();
        mainHandler.postDelayed(connectionWatchdog, 500);
    }

    private void scheduleConnectionWatchdog() {
        mainHandler.postDelayed(connectionWatchdog, CONNECTION_CHECK_INTERVAL_MS);
    }

    private void stopConnectionWatchdog() {
        mainHandler.removeCallbacks(connectionWatchdog);
    }

    private void onConnectFailed(String reason) {
        Log.w(TAG, "连接失败: " + reason);
        cancelVerifySession();
        connecting = false;
        stopConnectionWatchdog();
        mainPidsBeforeBind = java.util.Collections.emptySet();
        connectionSnapshot = null;
        connectedApp = null;
        unbindTargetService();
        toast("连接失败: " + reason);
        showAppListView();
    }

    private void onConnectionLost() {
        if (connectedApp == null && connectionSnapshot == null
                && commandService == null && hostService == null) {
            return;
        }
        Log.i(TAG, "连接已断开，回到应用列表");
        cancelVerifySession();
        connecting = false;
        stopConnectionWatchdog();
        mainPidsBeforeBind = java.util.Collections.emptySet();
        connectionSnapshot = null;
        connectedApp = null;
        unbindTargetService();
        if (panelShowing) {
            showAppListView();
        }
    }

    private void disconnect() {
        stopConnectionWatchdog();
        unbindTargetService();
        mainPidsBeforeBind = java.util.Collections.emptySet();
        connectionSnapshot = null;
        connectedApp = null;
        connecting = false;
        showAppListView();
    }

    private boolean isConnectionAlive() {
        if (connectedApp == null) {
            return false;
        }
        InjectedConnectionVerifier.VerifyResult result;
        if (AppPrefs.isConnectViaCommandService(this) && hostService != null && commandService != null) {
            result = InjectedConnectionVerifier.verifyDualForWatchdog(
                    hostService, hostServiceBinder, commandService, serviceBinder, connectionSnapshot);
        } else {
            result = InjectedConnectionVerifier.verifyForWatchdog(
                    commandService, serviceBinder, connectionSnapshot);
        }
        if (!result.success) {
            Log.w(TAG, "心跳检测断开: " + result.failure.message);
        }
        return result.success;
    }

    private void prepareTargetForConnect(String packageName) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            try {
                startActivity(launch);
                Log.i(TAG, "已唤醒目标应用界面: " + packageName);
            } catch (Exception e) {
                Log.w(TAG, "唤醒目标应用失败: " + e.getMessage());
            }
        } else {
            Log.w(TAG, "无法获取启动 Intent: " + packageName);
        }
    }

    private void retryPrepareConnection(InjectedConnectionVerifier.Failure failure, int attempt) {
        if (connectedApp == null) {
            return;
        }
        if (failure == InjectedConnectionVerifier.Failure.AIDL_NOT_CONNECTED
                || failure == InjectedConnectionVerifier.Failure.TEST_EMPTY
                || failure == InjectedConnectionVerifier.Failure.MAIN_PID_INVALID
                || failure == InjectedConnectionVerifier.Failure.AIDL_PID_INVALID) {
            if (attempt == 1 || attempt == 4 || attempt == 8 || attempt == 12) {
                prepareTargetForConnect(connectedApp.packageName);
            }
        }
    }

    private void releaseServiceBinder() {
        if (hostServiceBinder != null) {
            try {
                hostServiceBinder.unlinkToDeath(hostDeathRecipient, 0);
            } catch (Exception ignored) {
            }
            hostServiceBinder = null;
        }
        if (serviceBinder != null) {
            try {
                serviceBinder.unlinkToDeath(commandDeathRecipient, 0);
            } catch (Exception ignored) {
            }
            serviceBinder = null;
        }
        hostService = null;
        commandService = null;
        serviceFacade = null;
    }

    private void unbindTargetService() {
        cancelVerifySession();
        hostBindRequested = false;
        commandBindRequested = false;
        releaseServiceBinder();
        try {
            unbindService(hostServiceConnection);
        } catch (Exception ignored) {
        }
        try {
            unbindService(aidlConnection);
        } catch (Exception ignored) {
        }
    }

    private int verifyMaxAttempts() {
        return AppPrefs.isConnectViaCommandService(this)
                ? VERIFY_MAX_ATTEMPTS_COMMAND
                : VERIFY_MAX_ATTEMPTS;
    }

    private void returnToMain() {
        Log.i(TAG, "返回主页面，关闭悬浮窗与悬浮球");
        stopConnectionWatchdog();
        mainPidsBeforeBind = java.util.Collections.emptySet();
        connectionSnapshot = null;
        connectedApp = null;
        connecting = false;
        unbindTargetService();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        stopSelf();
    }

    private void togglePanel() {
        if (panelShowing) {
            hidePanel();
        } else {
            showPanel();
        }
    }

    private void attachBall() {
        if (floatBall == null || ballAttached) {
            return;
        }
        windowManager.addView(floatBall, ballParams);
        ballAttached = true;
    }

    private void detachBall() {
        if (!ballAttached) {
            return;
        }
        removeView(floatBall);
        ballAttached = false;
    }

    private void showPanel() {
        if (panelShowing) {
            return;
        }
        try {
            ensurePanelPrepared();
            detachBall();
            windowManager.addView(floatPanel, panelParams);
            panelShowing = true;
            if (connectedApp != null) {
                mainHandler.post(this::checkConnectionAlive);
            }
        } catch (Exception e) {
            Log.e(TAG, "面板显示失败", e);
            toast("面板打开失败: " + e.getMessage());
            attachBall();
        }
    }

    private void hidePanel() {
        if (!panelShowing) {
            return;
        }
        removeView(floatPanel);
        panelShowing = false;
        attachBall();
    }

    private Point getScreenSize() {
        Point size = new Point();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Rect bounds = windowManager.getCurrentWindowMetrics().getBounds();
            size.x = bounds.width();
            size.y = bounds.height();
        } else {
            windowManager.getDefaultDisplay().getSize(size);
        }
        return size;
    }

    private void removeView(View view) {
        if (view != null && view.getParent() != null) {
            windowManager.removeView(view);
        }
    }

    private void toast(String message) {
        mainHandler.post(() -> Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show());
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
