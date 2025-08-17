package com.bytecat.algui.AlguiHacker;

import static android.os.Process.killProcess;
import static android.os.Process.myPid;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.RemoteException;

import com.bytecat.algui.ICommandService;
public class HostService extends Service {

    private final ICommandService.Stub binder = new ICommandService.Stub() {
        @Override
        public int getPid() throws RemoteException {
            return myPid();
        }

        @Override
        public int getAidlPid() throws RemoteException {
            throw new RemoteException("aidl的pid不应该调用宿主程序的pid");
        }

        @Override
        public boolean isAidlConnectApp() throws RemoteException {
            throw new RemoteException("判断aidl是否连接宿主程序不应该调用宿主程序的该方法");
        }

        @Override
        public void killSelf() throws RemoteException {
            killProcess(myPid());
        }

        @Override
        public void bindAidlToApp() throws RemoteException {
            throw new RemoteException("bindAidlToApp");

        }

        @Override
        public void setIsSecureWrites(boolean sw) throws RemoteException {
            AlguiNativeMemTool.setIsSecureWrites(sw);
        }

        @Override
        public long getModuleBaseAddr(String moduleName, int headType) throws RemoteException {
            return AlguiNativeMemTool.getModuleBaseAddr(moduleName,headType);
        }

        @Override
        public long jump(long addr, int count) throws RemoteException {
            return AlguiNativeMemTool.jump(addr,count);
        }

        @Override
        public long jump32(long addr) throws RemoteException {
            return AlguiNativeMemTool.jump32(addr);
        }

        @Override
        public long jump64(long addr) throws RemoteException {
            return AlguiNativeMemTool.jump64(addr);
        }

        @Override
        public int setMemoryAddrValue(String value, long addr, int type, boolean isFree) throws RemoteException {
            return AlguiNativeMemTool.setMemoryAddrValue(value,addr,type,isFree);
        }

        @Override
        public String getMemoryAddrData(long addr, int type) throws RemoteException {
            return AlguiNativeMemTool.getMemoryAddrData(addr,type);
        }

        @Override
        public int getDword(long addr) throws RemoteException {
            return AlguiNativeMemTool.getDword(addr);
        }

        @Override
        public float getFloat(long addr) throws RemoteException {
        return AlguiNativeMemTool.getFloat(addr);
        }

        @Override
        public double getDouble(long addr) throws RemoteException {
            return AlguiNativeMemTool.getDouble(addr);
        }

        @Override
        public long getQword(long addr) throws RemoteException {
            return AlguiNativeMemTool.getQword(addr);
        }

        @Override
        public int getWord(long addr) throws RemoteException {
            return AlguiNativeMemTool.getWord(addr);
        }

        @Override
        public byte getByte(long addr) throws RemoteException {
            return AlguiNativeMemTool.getByte(addr);
        }

        @Override
        public String getString(long addr) throws RemoteException {
            return AlguiNativeMemTool.getString(addr);
        }

        @Override
        public int getDword_t(long addr) throws RemoteException {
            return AlguiNativeMemTool.getDword_t(addr);
        }

        @Override
        public float getFloat_t(long addr) throws RemoteException {
            return AlguiNativeMemTool.getFloat_t(addr);

        }

        @Override
        public double getDouble_t(long addr) throws RemoteException {
            return AlguiNativeMemTool.getDouble_t(addr);

        }

        @Override
        public long getQword_t(long addr) throws RemoteException {
            return AlguiNativeMemTool.getQword_t(addr);

        }

        @Override
        public int getWord_t(long addr) throws RemoteException {
            return AlguiNativeMemTool.getWord_t(addr);

        }

        @Override
        public byte getByte_t(long addr) throws RemoteException {
            return AlguiNativeMemTool.getByte_t(addr);
        }

        @Override
        public String getString_t(long startAddr) throws RemoteException {
            return AlguiNativeMemTool.getString_t(startAddr);
        }

        @Override
        public void setMemoryArea(int memoryArea) throws RemoteException {
            AlguiNativeMemTool.setMemoryArea(memoryArea);
        }

        @Override
        public long[] MemorySearch(String value, int type) throws RemoteException {
            return AlguiNativeMemTool.MemorySearch(value,type);

        }

        @Override
        public long[] MemorySearchRange(String value, int type) throws RemoteException {
            return AlguiNativeMemTool.MemorySearchRange(value,type);

        }

        @Override
        public long[] MemorySearchUnited(String value, int type) throws RemoteException {
            return AlguiNativeMemTool.MemorySearchUnited(value,type);
        }

        @Override
        public long[] ImproveOffset(String value, int type, long offset) throws RemoteException {
            return AlguiNativeMemTool.ImproveOffset(value,type,offset);

        }

        @Override
        public long[] ImproveOffsetRange(String value, int type, long offset) throws RemoteException {
            return AlguiNativeMemTool.ImproveOffsetRange(value,type,offset);

        }

        @Override
        public long[] ImproveOffsetUnited(String value, int type, long offset) throws RemoteException {
            return AlguiNativeMemTool.ImproveOffsetUnited(value,type,offset);

        }

        @Override
        public long[] ImproveValue(String value, int type) throws RemoteException {
            return AlguiNativeMemTool.ImproveValue(value,type);
        }

        @Override
        public int MemoryOffsetWrite(String value, int type, long offset, boolean isFree) throws RemoteException {
            return AlguiNativeMemTool.MemoryOffsetWrite(value,type,offset,isFree);

        }

        @Override
        public int getResultCount() throws RemoteException {
            return AlguiNativeMemTool.getResultCount();

        }

        @Override
        public long[] getResultList() throws RemoteException {
            return AlguiNativeMemTool.getResultList();

        }

        @Override
        public int printResultListToFile(String filePath) throws RemoteException {
            return AlguiNativeMemTool.printResultListToFile(filePath);

        }

        @Override
        public int clearResultList() throws RemoteException {
            return AlguiNativeMemTool.clearResultList();

        }

        @Override
        public void setFreezeDelayMs(int delay) throws RemoteException {
             AlguiNativeMemTool.setFreezeDelayMs(delay);

        }

        @Override
        public int getFreezeNum() throws RemoteException {
            return AlguiNativeMemTool.getFreezeNum();
        }

        @Override
        public int addFreezeItem(String value, long addr, int type) throws RemoteException {
            return AlguiNativeMemTool.addFreezeItem(value,addr,type);

        }

        @Override
        public int removeFreezeItem(long addr) throws RemoteException {
            return AlguiNativeMemTool.removeFreezeItem(addr);

        }

        @Override
        public int removeAllFreezeItem() throws RemoteException {
            return AlguiNativeMemTool.removeAllFreezeItem();
        }

        @Override
        public int startAllFreeze() throws RemoteException {
            return AlguiNativeMemTool.startAllFreeze();

        }

        @Override
        public int stopAllFreeze() throws RemoteException {
            return AlguiNativeMemTool.stopAllFreeze();
        }

        @Override
        public String getMemoryAddrMapLine(long address) throws RemoteException {
            return AlguiNativeMemTool.getMemoryAddrMapLine(address);

        }

        @Override
        public String getMapLineMemoryAreaName(String mapLine) throws RemoteException {
            return AlguiNativeMemTool.getMapLineMemoryAreaName(mapLine);

        }

        @Override
        public String getMemoryAreaIdName(int memid) throws RemoteException {
            return AlguiNativeMemTool.getMemoryAreaIdName(memid);

        }

        @Override
        public String getMemoryAreaName() throws RemoteException {
            return AlguiNativeMemTool.getMemoryAreaName();

        }

        @Override
        public String getDataTypeName(int typeId) throws RemoteException {
            return AlguiNativeMemTool.getDataTypeName(typeId);

        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }
}
