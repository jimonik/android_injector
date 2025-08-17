package com.bytecat.algui.AlguiHacker;

import static android.os.Process.myPid;

import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;
import android.widget.Toast;


import com.bytecat.algui.ICommandService;

public class CommandService extends Service {
    private static final String TAG = "emmmmmmmm";
    private ICommandService service;
    private IBinder ibinder;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable binderCheck = new Runnable() {
        @Override
        public void run() {
            if(service==null){
                unbindService(connection);
                return;
            }
            if (ibinder == null || !ibinder.pingBinder()) {
                Log.i(TAG, "binderCheck: 服务断开");
                service = null;
                unbindService(connection);
            } else {

                handler.postDelayed(this, 5000);
            }
        }
    };
    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            ibinder =binder;
            Log.i(TAG, "宿主的ipc other进程 连接上了 宿主进程");
            service = ICommandService.Stub.asInterface(binder);
            handler.postDelayed(binderCheck, 5000);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.i(TAG, "宿主的ipc other进程 断开了 宿主进程");
            ibinder =null;
            service =null;
        }
    };


    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "onCreate: CommandService");
        Intent intent = new Intent("com.bytecat.algui.AlguiHacker.HostService");
        intent.setPackage(getPackageName());
        bindService(intent, connection, Context.BIND_AUTO_CREATE);
    }


    @Override
    public void onDestroy() {
        super.onDestroy();
        unbindService(connection);
        ibinder =null;
    }

    private final ICommandService.Stub binder = new ICommandService.Stub() {
        @Override
        public void bindAidlToApp() throws RemoteException {

        }

        @Override
        public boolean isAidlConnectApp() throws RemoteException {
            Log.i(TAG, "isAidlConnectApp: appBinder"+ ibinder);
            Log.i(TAG, "isAidlConnectApp: hostService"+ service);
            if(ibinder ==null){
                return  false;
            }
            if(service ==null){
                return  false;
            }
            if(!ibinder.pingBinder()){
                return  false;
            }else{
                return  true;
            }
        }

        @Override
        public int getPid() throws RemoteException {
            return service.getPid();
        }

        @Override
        public int getAidlPid() throws RemoteException {
            return myPid();
        }



        @Override
        public void killSelf() throws RemoteException {
            service.killSelf();
        }



        @Override
        public void setIsSecureWrites(boolean sw) throws RemoteException {
            service.setIsSecureWrites(sw);
        }

        @Override
        public long getModuleBaseAddr(String moduleName, int headType) throws RemoteException {
            return service.getModuleBaseAddr(moduleName,headType);
        }

        @Override
        public long jump(long addr, int count) throws RemoteException {
            return service.jump(addr,count);
        }

        @Override
        public long jump32(long addr) throws RemoteException {
            return service.jump32(addr);
        }

        @Override
        public long jump64(long addr) throws RemoteException {
            return service.jump64(addr);
        }

        @Override
        public int setMemoryAddrValue(String value, long addr, int type, boolean isFree) throws RemoteException {
            return service.setMemoryAddrValue(value,addr,type,isFree);
        }

        @Override
        public String getMemoryAddrData(long addr, int type) throws RemoteException {
            return service.getMemoryAddrData(addr,type);
        }

        @Override
        public int getDword(long addr) throws RemoteException {
            return service.getDword(addr);
        }

        @Override
        public float getFloat(long addr) throws RemoteException {
            return service.getFloat(addr);
        }

        @Override
        public double getDouble(long addr) throws RemoteException {
            return service.getDouble(addr);
        }

        @Override
        public long getQword(long addr) throws RemoteException {
            return service.getQword(addr);
        }

        @Override
        public int getWord(long addr) throws RemoteException {
            return service.getWord(addr);
        }

        @Override
        public byte getByte(long addr) throws RemoteException {
            return service.getByte(addr);
        }

        @Override
        public String getString(long addr) throws RemoteException {
            return service.getString(addr);
        }

        @Override
        public int getDword_t(long addr) throws RemoteException {
            return service.getDword_t(addr);
        }

        @Override
        public float getFloat_t(long addr) throws RemoteException {
            return service.getFloat_t(addr);
        }

        @Override
        public double getDouble_t(long addr) throws RemoteException {
            return service.getDouble_t(addr);
        }

        @Override
        public long getQword_t(long addr) throws RemoteException {
            return service.getQword_t(addr);
        }

        @Override
        public int getWord_t(long addr) throws RemoteException {
            return service.getWord_t(addr);
        }

        @Override
        public byte getByte_t(long addr) throws RemoteException {
            return service.getByte_t(addr);
        }

        @Override
        public String getString_t(long startAddr) throws RemoteException {
            return service.getString_t(startAddr);
        }

        @Override
        public void setMemoryArea(int memoryArea) throws RemoteException {
            service.setMemoryArea(memoryArea);
        }

        @Override
        public long[] MemorySearch(String value, int type) throws RemoteException {
            return service.MemorySearch(value,type);
        }

        @Override
        public long[] MemorySearchRange(String value, int type) throws RemoteException {
            return service.MemorySearchRange(value,type);
        }

        @Override
        public long[] MemorySearchUnited(String value, int type) throws RemoteException {
            return service.MemorySearchUnited(value,type);
        }

        @Override
        public long[] ImproveOffset(String value, int type, long offset) throws RemoteException {
            return service.ImproveOffset(value,type,offset);
        }

        @Override
        public long[] ImproveOffsetRange(String value, int type, long offset) throws RemoteException {
            return service.ImproveOffsetRange(value,type,offset);
        }

        @Override
        public long[] ImproveOffsetUnited(String value, int type, long offset) throws RemoteException {
            return service.ImproveOffsetUnited(value,type,offset);
        }

        @Override
        public long[] ImproveValue(String value, int type) throws RemoteException {
            return service.ImproveValue(value,type);
        }

        @Override
        public int MemoryOffsetWrite(String value, int type, long offset, boolean isFree) throws RemoteException {
            return service.MemoryOffsetWrite(value,type,offset,isFree);
        }

        @Override
        public int getResultCount() throws RemoteException {
            return service.getResultCount();
        }

        @Override
        public long[] getResultList() throws RemoteException {
            return service.getResultList();
        }

        @Override
        public int printResultListToFile(String filePath) throws RemoteException {
            return service.printResultListToFile(filePath);
        }

        @Override
        public int clearResultList() throws RemoteException {
            return service.clearResultList();
        }

        @Override
        public void setFreezeDelayMs(int delay) throws RemoteException {
            service.setFreezeDelayMs(delay);
        }

        @Override
        public int getFreezeNum() throws RemoteException {
            return service.getFreezeNum();
        }

        @Override
        public int addFreezeItem(String value, long addr, int type) throws RemoteException {
            return service.addFreezeItem(value,addr,type);
        }

        @Override
        public int removeFreezeItem(long addr) throws RemoteException {
            return service.removeFreezeItem(addr);
        }

        @Override
        public int removeAllFreezeItem() throws RemoteException {
            return service.removeAllFreezeItem();
        }

        @Override
        public int startAllFreeze() throws RemoteException {
            return service.startAllFreeze();
        }

        @Override
        public int stopAllFreeze() throws RemoteException {
            return service.stopAllFreeze();
        }

        @Override
        public String getMemoryAddrMapLine(long address) throws RemoteException {
            return service.getMemoryAddrMapLine(address);
        }

        @Override
        public String getMapLineMemoryAreaName(String mapLine) throws RemoteException {
            return service.getMapLineMemoryAreaName(mapLine);
        }

        @Override
        public String getMemoryAreaIdName(int memid) throws RemoteException {
            return service.getMemoryAreaIdName(memid);
        }

        @Override
        public String getMemoryAreaName() throws RemoteException {
            return service.getMemoryAreaName();
        }

        @Override
        public String getDataTypeName(int typeId) throws RemoteException {
            return service.getDataTypeName(typeId);
        }
    };


    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }
}
