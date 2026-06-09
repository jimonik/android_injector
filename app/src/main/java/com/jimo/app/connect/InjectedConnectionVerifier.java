package com.jimo.app.connect;

import android.app.ActivityManager;
import android.content.Context;
import android.os.DeadObjectException;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.jimo.inject.ICommandService;
import com.jimo.api.ConnectLog;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 校验注入应用 AIDL 链路是否真正可用。
 */
public final class InjectedConnectionVerifier {

    private static final String TAG = ConnectLog.TAG;

    public enum Failure {
        OK("连接正常"),
        SERVICE_NULL("CommandService 为空"),
        BINDER_DEAD("CommandService Binder 已失效"),
        AIDL_NOT_CONNECTED("主进程 HostService 未就绪"),
        TASK_INACTIVE("目标应用已不在任务栈"),
        MAIN_PID_INVALID("主进程 PID 无效"),
        AIDL_PID_INVALID(":other 进程 PID 无效"),
        PID_SNAPSHOT_CHANGED("进程 PID 已变化"),
        MAIN_PID_NOT_MATCH("主进程 PID 与连接前不一致"),
        TEST_EMPTY("主进程 test() 无响应"),
        REMOTE_ERROR("AIDL 调用异常"),
        SNAPSHOT_CAPTURE_FAILED("无法记录连接快照");

        public final String message;

        Failure(String message) {
            this.message = message;
        }
    }

    public static final class VerifyResult {
        public final boolean success;
        public final Failure failure;

        private VerifyResult(boolean success, Failure failure) {
            this.success = success;
            this.failure = failure;
        }

        public static VerifyResult ok() {
            return new VerifyResult(true, Failure.OK);
        }

        public static VerifyResult fail(Failure failure) {
            return new VerifyResult(false, failure);
        }
    }

    public static final class ConnectionSnapshot {
        public final int mainPid;
        public final int aidlPid;

        public ConnectionSnapshot(int mainPid, int aidlPid) {
            this.mainPid = mainPid;
            this.aidlPid = aidlPid;
        }

        @Nullable
        public static ConnectionSnapshot capture(@Nullable ICommandService service) {
            if (service == null) {
                return null;
            }
            try {
                int mainPid = service.getPid();
                int aidlPid = service.getAidlPid();
                if (mainPid <= 0) {
                    return null;
                }
                if (aidlPid > 0 && aidlPid == mainPid) {
                    return null;
                }
                return new ConnectionSnapshot(mainPid, Math.max(aidlPid, 0));
            } catch (RemoteException e) {
                return null;
            }
        }

        @Nullable
        public static ConnectionSnapshot captureDual(@Nullable ICommandService hostService,
                                                     @Nullable ICommandService commandService) {
            if (hostService == null || commandService == null) {
                return null;
            }
            try {
                int mainPid = hostService.getPid();
                int aidlPid = commandService.getAidlPid();
                if (mainPid <= 0 || aidlPid <= 0 || aidlPid == mainPid) {
                    return null;
                }
                return new ConnectionSnapshot(mainPid, aidlPid);
            } catch (RemoteException e) {
                return null;
            }
        }
    }

    private InjectedConnectionVerifier() {
    }

    @NonNull
    public static Set<Integer> snapshotMainProcessPids(Context context, String packageName) {
        Set<Integer> pids = new HashSet<>();
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) {
            return pids;
        }
        List<ActivityManager.RunningAppProcessInfo> processes = am.getRunningAppProcesses();
        if (processes == null) {
            return pids;
        }
        for (ActivityManager.RunningAppProcessInfo info : processes) {
            if (packageName.equals(info.processName)) {
                pids.add(info.pid);
            }
        }
        return pids;
    }

    public static boolean verifyServiceConnection(@Nullable ICommandService service,
                                                    @Nullable IBinder binder) {
        return verify(service, binder, null, null, true).success;
    }

    public static boolean verifyServiceConnection(@Nullable ICommandService service,
                                                    @Nullable IBinder binder,
                                                    @Nullable ConnectionSnapshot snapshot,
                                                    @Nullable Set<Integer> mainPidsBeforeBind) {
        return verify(service, binder, snapshot, mainPidsBeforeBind, true).success;
    }

    public static VerifyResult verifyForConnect(@Nullable ICommandService service,
                                                 @Nullable IBinder binder,
                                                 @Nullable Set<Integer> mainPidsBeforeBind) {
        return verify(service, binder, null, mainPidsBeforeBind, false);
    }

    public static VerifyResult verifyDualForConnect(@Nullable ICommandService hostService,
                                                    @Nullable IBinder hostBinder,
                                                    @Nullable ICommandService commandService,
                                                    @Nullable IBinder commandBinder,
                                                    @Nullable Set<Integer> mainPidsBeforeBind) {
        return verifyDual(hostService, hostBinder, commandService, commandBinder,
                null, mainPidsBeforeBind, false);
    }

    public static VerifyResult verifyForWatchdog(@Nullable ICommandService service,
                                                  @Nullable IBinder binder,
                                                  @Nullable ConnectionSnapshot snapshot) {
        return verify(service, binder, snapshot, null, true);
    }

    public static VerifyResult verifyDualForWatchdog(@Nullable ICommandService hostService,
                                                     @Nullable IBinder hostBinder,
                                                     @Nullable ICommandService commandService,
                                                     @Nullable IBinder commandBinder,
                                                     @Nullable ConnectionSnapshot snapshot) {
        return verifyDual(hostService, hostBinder, commandService, commandBinder,
                snapshot, null, true);
    }

    private static VerifyResult verifyDual(@Nullable ICommandService hostService,
                                           @Nullable IBinder hostBinder,
                                           @Nullable ICommandService commandService,
                                           @Nullable IBinder commandBinder,
                                           @Nullable ConnectionSnapshot snapshot,
                                           @Nullable Set<Integer> mainPidsBeforeBind,
                                           boolean requireActiveTask) {
        if (hostService == null || commandService == null) {
            return logFail(Failure.SERVICE_NULL, null);
        }
        if (hostBinder != null && !hostBinder.pingBinder()) {
            return logFail(Failure.BINDER_DEAD, "HostService Binder 已失效");
        }
        if (commandBinder != null && !commandBinder.pingBinder()) {
            return logFail(Failure.BINDER_DEAD, "CommandService Binder 已失效");
        }
        try {
            int mainPid = hostService.getPid();
            int aidlPid = commandService.getAidlPid();
            if (mainPid <= 0) {
                return logFail(Failure.MAIN_PID_INVALID, "mainPid=" + mainPid);
            }
            if (aidlPid <= 0) {
                return logFail(Failure.AIDL_PID_INVALID, "aidlPid=" + aidlPid);
            }
            if (aidlPid == mainPid) {
                return logFail(Failure.AIDL_PID_INVALID, "aidlPid=" + aidlPid + " mainPid=" + mainPid);
            }
            if (requireActiveTask && !isAppTaskActiveSafe(hostService)) {
                return logFail(Failure.TASK_INACTIVE, "isAppTaskActive=false");
            }
            if (snapshot != null) {
                if (mainPid != snapshot.mainPid) {
                    return logFail(Failure.PID_SNAPSHOT_CHANGED,
                            "expect main=" + snapshot.mainPid + " actual main=" + mainPid);
                }
                if (aidlPid != snapshot.aidlPid) {
                    return logFail(Failure.PID_SNAPSHOT_CHANGED,
                            "expect aidl=" + snapshot.aidlPid + " actual aidl=" + aidlPid);
                }
            }
            if (mainPidsBeforeBind != null && !mainPidsBeforeBind.isEmpty()
                    && !mainPidsBeforeBind.contains(mainPid)) {
                return logFail(Failure.MAIN_PID_NOT_MATCH,
                        "mainPid=" + mainPid + " snapshot=" + mainPidsBeforeBind);
            }
            String testResult = hostService.test();
            if (testResult == null || testResult.isEmpty()) {
                return logFail(Failure.TEST_EMPTY, null);
            }
            Log.d(TAG, "verify ok (dual): mainPid=" + mainPid + " aidlPid=" + aidlPid
                    + " requireTask=" + requireActiveTask
                    + " testLen=" + testResult.length());
            return VerifyResult.ok();
        } catch (DeadObjectException e) {
            return logFail(Failure.REMOTE_ERROR, "DeadObject: " + e.getMessage());
        } catch (RemoteException e) {
            return logFail(Failure.REMOTE_ERROR, e.getMessage());
        } catch (RuntimeException e) {
            return logFail(Failure.REMOTE_ERROR, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static VerifyResult verify(@Nullable ICommandService service,
                                       @Nullable IBinder binder,
                                       @Nullable ConnectionSnapshot snapshot,
                                       @Nullable Set<Integer> mainPidsBeforeBind,
                                       boolean requireActiveTask) {
        if (service == null) {
            return logFail(Failure.SERVICE_NULL, null);
        }
        if (binder != null && !binder.pingBinder()) {
            return logFail(Failure.BINDER_DEAD, null);
        }
        try {
            int aidlPid = service.getAidlPid();
            boolean directHost = aidlPid <= 0;
            if (!directHost) {
                if (!service.isAidlConnectApp()) {
                    return logFail(Failure.AIDL_NOT_CONNECTED, "isAidlConnectApp=false");
                }
            }
            int mainPid = service.getPid();
            if (mainPid <= 0) {
                return logFail(directHost ? Failure.MAIN_PID_INVALID : Failure.AIDL_NOT_CONNECTED,
                        "mainPid=" + mainPid);
            }
            if (!directHost && aidlPid == mainPid) {
                return logFail(Failure.AIDL_PID_INVALID, "aidlPid=" + aidlPid + " mainPid=" + mainPid);
            }
            if (requireActiveTask && !isAppTaskActiveSafe(service)) {
                return logFail(Failure.TASK_INACTIVE, "isAppTaskActive=false");
            }
            if (snapshot != null) {
                if (mainPid != snapshot.mainPid) {
                    return logFail(Failure.PID_SNAPSHOT_CHANGED,
                            "expect main=" + snapshot.mainPid + " actual main=" + mainPid);
                }
                if (snapshot.aidlPid > 0 && aidlPid != snapshot.aidlPid) {
                    return logFail(Failure.PID_SNAPSHOT_CHANGED,
                            "expect aidl=" + snapshot.aidlPid + " actual aidl=" + aidlPid);
                }
            }
            if (mainPidsBeforeBind != null && !mainPidsBeforeBind.isEmpty()
                    && !mainPidsBeforeBind.contains(mainPid)) {
                return logFail(Failure.MAIN_PID_NOT_MATCH,
                        "mainPid=" + mainPid + " snapshot=" + mainPidsBeforeBind);
            }
            String testResult = service.test();
            if (testResult == null || testResult.isEmpty()) {
                return logFail(Failure.TEST_EMPTY, null);
            }
            Log.d(TAG, "verify ok: mainPid=" + mainPid + " aidlPid=" + aidlPid
                    + " requireTask=" + requireActiveTask
                    + " testLen=" + testResult.length());
            return VerifyResult.ok();
        } catch (DeadObjectException e) {
            return logFail(Failure.REMOTE_ERROR, "DeadObject: " + e.getMessage());
        } catch (RemoteException e) {
            return logFail(Failure.REMOTE_ERROR, e.getMessage());
        } catch (RuntimeException e) {
            return logFail(Failure.REMOTE_ERROR, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static boolean isAppTaskActiveSafe(ICommandService service) throws RemoteException {
        try {
            return service.isAppTaskActive();
        } catch (RemoteException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("isAppTaskActive") || msg.contains("transaction")) {
                Log.w(TAG, "isAppTaskActive 不可用，可能未重新注入目标应用");
            }
            throw e;
        }
    }

    private static VerifyResult logFail(Failure failure, @Nullable String detail) {
        if (detail == null || detail.isEmpty()) {
            Log.w(TAG, "verify fail: " + failure.name() + " - " + failure.message);
        } else {
            Log.w(TAG, "verify fail: " + failure.name() + " - " + failure.message + " (" + detail + ")");
        }
        return VerifyResult.fail(failure);
    }

    @NonNull
    public static Set<Integer> immutableSnapshot(@Nullable Set<Integer> pids) {
        if (pids == null || pids.isEmpty()) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(new HashSet<>(pids));
    }
}
