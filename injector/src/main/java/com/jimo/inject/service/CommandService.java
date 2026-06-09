package com.jimo.inject.service;

import static android.os.Process.myPid;

import android.app.ActivityManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import com.jimo.inject.AlguiHacker.AlguiNativeMemTool;
import com.jimo.inject.ICommandService;
import com.jimo.api.ApiConstant;
import com.jimo.api.ConnectLog;

import java.util.List;

public class CommandService extends Service {
    private static final String TAG = ConnectLog.TAG;
    private ICommandService service;
    private IBinder ibinder;
    private boolean bindingHost;
    private final IBinder.DeathRecipient hostDeathRecipient = this::clearHostConnection;
    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            clearHostConnection();
            ibinder = binder;
            bindingHost = true;
            Log.i(TAG, "宿主的ipc other进程 连接上了 宿主进程");
            service = ICommandService.Stub.asInterface(binder);
            try {
                binder.linkToDeath(hostDeathRecipient, 0);
            } catch (RemoteException e) {
                clearHostConnection();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.i(TAG, "宿主的ipc other进程 断开了 宿主进程");
            clearHostConnection();
        }

        @Override
        public void onBindingDied(ComponentName name) {
            Log.i(TAG, "宿主进程 Binder 已死亡");
            clearHostConnection();
        }
    };


    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "onCreate: CommandService pid=" + myPid());
        bindHostServiceIfNeeded();
    }

    private void bindHostServiceIfNeeded() {
        if (service != null && ibinder != null && ibinder.pingBinder()) {
            return;
        }
        Intent intent = ApiConstant.createServiceIntent(getPackageName(), ApiConstant.HostServiceName);
        try {
            try {
                startService(intent);
                Log.i(TAG, "startHostService: pkg=" + getPackageName());
            } catch (Exception e) {
                Log.w(TAG, "startHostService: " + e.getMessage());
            }
            int flags = Context.BIND_AUTO_CREATE | Context.BIND_IMPORTANT;
            boolean bound = bindService(intent, connection, flags);
            bindingHost = bound;
            Log.i(TAG, "bindHostServiceIfNeeded: bound=" + bound + " pkg=" + getPackageName());
        } catch (Exception e) {
            bindingHost = false;
            Log.w(TAG, "bindHostServiceIfNeeded failed: " + e.getMessage());
        }
    }


    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            unbindService(connection);
        } catch (Exception ignore) {
        }
        clearHostConnection();
    }

    private void clearHostConnection() {
        if (ibinder != null) {
            try {
                ibinder.unlinkToDeath(hostDeathRecipient, 0);
            } catch (Exception ignore) {
            }
        }
        ibinder = null;
        service = null;
        bindingHost = false;
    }

    private ICommandService connectedHost() {
        if (service != null && ibinder != null && ibinder.pingBinder()) {
            return service;
        }
        return null;
    }

    private boolean isMainProcessAlive(int pid) {
        if (!AlguiNativeMemTool.isProcessAlive(pid)) {
            return false;
        }
        String processName = AlguiNativeMemTool.readProcessName(pid);
        return getPackageName().equals(processName);
    }

    private boolean hasActiveAppTask() {
        try {
            if (service != null && ibinder != null && ibinder.pingBinder()) {
                return service.isAppTaskActive();
            }
        } catch (RemoteException e) {
            clearHostConnection();
        }
        ActivityManager activityManager =
                (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (activityManager == null) {
            return false;
        }
        List<ActivityManager.AppTask> tasks = activityManager.getAppTasks();
        return tasks != null && !tasks.isEmpty();
    }
    private final ICommandService.Stub binder = new ICommandService.Stub() {
        @Override
        public void bindAidlToApp() {
            Log.i(TAG, "bindAidlToApp");
            bindHostServiceIfNeeded();
        }



        @Override
        public String test() throws RemoteException {
            ICommandService host = connectedHost();
            if (host == null) {
                bindHostServiceIfNeeded();
                return "";
            }
            try {
                return host.test();
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public boolean isAidlConnectApp()  {
            if (service == null || ibinder == null) {
                Log.i(TAG, "isAidlConnectApp: HostService 未绑定，重试 bind");
                bindHostServiceIfNeeded();
                return false;
            }
            if (!ibinder.pingBinder()) {
                Log.i(TAG, "isAidlConnectApp: HostService Binder 已失效");
                clearHostConnection();
                bindHostServiceIfNeeded();
                return false;
            }
            try {
                int hostPid = service.getPid();
                if (hostPid <= 0) {
                    Log.i(TAG, "isAidlConnectApp: 主进程 pid 无效");
                    return false;
                }
                String testResult = service.test();
                boolean alive = testResult != null && !testResult.isEmpty();
                if (!alive) {
                    Log.i(TAG, "isAidlConnectApp: 主进程无响应 pid=" + hostPid);
                    clearHostConnection();
                    return false;
                }
                if (!isMainProcessAlive(hostPid)) {
                    Log.w(TAG, "isAidlConnectApp: 进程名校验未通过 pid=" + hostPid + "，test 正常仍视为已连接");
                }
                return true;
            } catch (RemoteException e) {
                Log.i(TAG, "isAidlConnectApp: 主进程 IPC 异常");
                clearHostConnection();
                return false;
            }
        }

        @Override
        public boolean isAppTaskActive() {
            return hasActiveAppTask();
        }

        @Override
        public void killSelf(boolean onlyMainProcess) throws RemoteException {
            try {
                service.killSelf(onlyMainProcess);
            } catch (RemoteException ignore) {
            }
            unbindService(connection);
            service=null;
            ibinder=null;
            if(!onlyMainProcess){
               android.os.Process.killProcess(myPid());
            }

        }

        @Override
        public int getPid()  {
            ICommandService host = connectedHost();
            if (host == null) {
                bindHostServiceIfNeeded();
                return -1;
            }
            try {
                return host.getPid();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int getAidlPid()  {
            return myPid();
        }


        @Override
        public void setIsSecureWrites(boolean sw)  {
            try {
                service.setIsSecureWrites(sw);
            } catch (RemoteException ignore) {

            }
        }

        @Override
        public long getModuleBaseAddr(String moduleName, int headType)  {
            try {
                return service.getModuleBaseAddr(moduleName,headType);
            } catch (RemoteException ignore) {
                return -1;
            }
        }

        @Override
        public long jump(long addr, int count)  {
            try {
                return service.jump(addr,count);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public long jump32(long addr)  {
            try {
                return service.jump32(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public long jump64(long addr)  {
            try {
                return service.jump64(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int setMemoryAddrValue(String value, long addr, int type, boolean isFree)  {
            try {
                return service.setMemoryAddrValue(value,addr,type,isFree);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public String getMemoryAddrData(long addr, int type)  {
            try {
                return service.getMemoryAddrData(addr,type);
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public int getDword(long addr)  {
            try {
                return service.getDword(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public float getFloat(long addr)  {
            try {
                return service.getFloat(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public double getDouble(long addr)  {
            try {
                return service.getDouble(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public long getQword(long addr)  {
            try {
                return service.getQword(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int getWord(long addr)  {
            try {
                return service.getWord(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public byte getByte(long addr)  {
            try {
                return service.getByte(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public String getString(long addr)  {
            try {
                return service.getString(addr);
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public int getDword_t(long addr)  {
            try {
                return service.getDword_t(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public float getFloat_t(long addr)  {
            try {
                return service.getFloat_t(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public double getDouble_t(long addr)  {
            try {
                return service.getDouble_t(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public long getQword_t(long addr)  {
            try {
                return service.getQword_t(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int getWord_t(long addr)  {
            try {
                return service.getWord_t(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public byte getByte_t(long addr)  {
            try {
                return service.getByte_t(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public String getString_t(long startAddr)  {
            try {
                return service.getString_t(startAddr);
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public void setMemoryArea(int memoryArea)  {
            try {
                service.setMemoryArea(memoryArea);
            } catch (RemoteException ignore) {

            }
        }

        @Override
        public long[] MemorySearch(String value, int type)  {
            try {
                return service.MemorySearch(value,type);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public long[] MemorySearchRange(String value, int type)  {
            try {
                return service.MemorySearchRange(value,type);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public long[] MemorySearchUnited(String value, int type)  {
            try {
                return service.MemorySearchUnited(value,type);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public long[] ImproveOffset(String value, int type, long offset)  {
            try {
                return service.ImproveOffset(value,type,offset);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public long[] ImproveOffsetRange(String value, int type, long offset)  {
            try {
                return service.ImproveOffsetRange(value,type,offset);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public long[] ImproveOffsetUnited(String value, int type, long offset)  {
            try {
                return service.ImproveOffsetUnited(value,type,offset);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public long[] ImproveValue(String value, int type)  {
            try {
                return service.ImproveValue(value,type);
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public int MemoryOffsetWrite(String value, int type, long offset, boolean isFree)  {
            try {
                return service.MemoryOffsetWrite(value,type,offset,isFree);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int getResultCount()  {
            try {
                return service.getResultCount();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public long[] getResultList()  {
            try {
                return service.getResultList();
            } catch (RemoteException e) {
                return new long[]{};
            }
        }

        @Override
        public int printResultListToFile(String filePath)  {
            try {
                return service.printResultListToFile(filePath);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int clearResultList()  {
            try {
                return service.clearResultList();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public void setFreezeDelayMs(int delay)  {
            try {
                service.setFreezeDelayMs(delay);
            } catch (RemoteException ignore) {
            }
        }

        @Override
        public int getFreezeNum()  {
            try {
                return service.getFreezeNum();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int addFreezeItem(String value, long addr, int type)  {
            try {
                return service.addFreezeItem(value,addr,type);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int removeFreezeItem(long addr)  {
            try {
                return service.removeFreezeItem(addr);
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int removeAllFreezeItem()  {
            try {
                return service.removeAllFreezeItem();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int startAllFreeze()  {
            try {
                return service.startAllFreeze();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public int stopAllFreeze()  {
            try {
                return service.stopAllFreeze();
            } catch (RemoteException e) {
                return -1;
            }
        }

        @Override
        public String getMemoryAddrMapLine(long address)  {
            try {
                return service.getMemoryAddrMapLine(address);
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public String getMapLineMemoryAreaName(String mapLine)  {
            try {
                return service.getMapLineMemoryAreaName(mapLine);
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public String getMemoryAreaIdName(int memid)  {
            try {
                return service.getMemoryAreaIdName(memid);
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public String getMemoryAreaName()  {
            try {
                return service.getMemoryAreaName();
            } catch (RemoteException e) {
                return "";
            }
        }

        @Override
        public String getDataTypeName(int typeId)  {
            try {
                return service.getDataTypeName(typeId);
            } catch (RemoteException e) {
                return "";
            }
        }
    };


    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }
}
