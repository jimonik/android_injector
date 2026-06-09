package com.jimo.app.connect;

import android.os.RemoteException;

import androidx.annotation.NonNull;

import com.jimo.inject.ICommandService;

/**
 * 子进程连接模式：IPC 走控制端直连的 HostService，getAidlPid 走 CommandService。
 */
public final class InjectServiceFacade extends ICommandService.Stub {

    private final ICommandService ipc;
    private final ICommandService aidl;

    public InjectServiceFacade(@NonNull ICommandService ipc, @NonNull ICommandService aidl) {
        this.ipc = ipc;
        this.aidl = aidl;
    }

    @Override
    public int getPid() throws RemoteException {
        return ipc.getPid();
    }

    @Override
    public int getAidlPid() throws RemoteException {
        return aidl.getAidlPid();
    }

    @Override
    public boolean isAidlConnectApp() throws RemoteException {
        String test = ipc.test();
        return test != null && !test.isEmpty();
    }

    @Override
    public boolean isAppTaskActive() throws RemoteException {
        return ipc.isAppTaskActive();
    }

    @Override
    public void killSelf(boolean onlyMainProcess) throws RemoteException {
        ipc.killSelf(onlyMainProcess);
    }

    @Override
    public void bindAidlToApp() throws RemoteException {
        aidl.bindAidlToApp();
    }

    @Override
    public String test() throws RemoteException {
        return ipc.test();
    }

    @Override
    public void setIsSecureWrites(boolean sw) throws RemoteException {
        ipc.setIsSecureWrites(sw);
    }

    @Override
    public long getModuleBaseAddr(String moduleName, int headType) throws RemoteException {
        return ipc.getModuleBaseAddr(moduleName, headType);
    }

    @Override
    public long jump(long addr, int count) throws RemoteException {
        return ipc.jump(addr, count);
    }

    @Override
    public long jump32(long addr) throws RemoteException {
        return ipc.jump32(addr);
    }

    @Override
    public long jump64(long addr) throws RemoteException {
        return ipc.jump64(addr);
    }

    @Override
    public int setMemoryAddrValue(String value, long addr, int type, boolean isFree) throws RemoteException {
        return ipc.setMemoryAddrValue(value, addr, type, isFree);
    }

    @Override
    public String getMemoryAddrData(long addr, int type) throws RemoteException {
        return ipc.getMemoryAddrData(addr, type);
    }

    @Override
    public int getDword(long addr) throws RemoteException {
        return ipc.getDword(addr);
    }

    @Override
    public float getFloat(long addr) throws RemoteException {
        return ipc.getFloat(addr);
    }

    @Override
    public double getDouble(long addr) throws RemoteException {
        return ipc.getDouble(addr);
    }

    @Override
    public long getQword(long addr) throws RemoteException {
        return ipc.getQword(addr);
    }

    @Override
    public int getWord(long addr) throws RemoteException {
        return ipc.getWord(addr);
    }

    @Override
    public byte getByte(long addr) throws RemoteException {
        return ipc.getByte(addr);
    }

    @Override
    public String getString(long addr) throws RemoteException {
        return ipc.getString(addr);
    }

    @Override
    public int getDword_t(long addr) throws RemoteException {
        return ipc.getDword_t(addr);
    }

    @Override
    public float getFloat_t(long addr) throws RemoteException {
        return ipc.getFloat_t(addr);
    }

    @Override
    public double getDouble_t(long addr) throws RemoteException {
        return ipc.getDouble_t(addr);
    }

    @Override
    public long getQword_t(long addr) throws RemoteException {
        return ipc.getQword_t(addr);
    }

    @Override
    public int getWord_t(long addr) throws RemoteException {
        return ipc.getWord_t(addr);
    }

    @Override
    public byte getByte_t(long addr) throws RemoteException {
        return ipc.getByte_t(addr);
    }

    @Override
    public String getString_t(long startAddr) throws RemoteException {
        return ipc.getString_t(startAddr);
    }

    @Override
    public void setMemoryArea(int memoryArea) throws RemoteException {
        ipc.setMemoryArea(memoryArea);
    }

    @Override
    public long[] MemorySearch(String value, int type) throws RemoteException {
        return ipc.MemorySearch(value, type);
    }

    @Override
    public long[] MemorySearchRange(String value, int type) throws RemoteException {
        return ipc.MemorySearchRange(value, type);
    }

    @Override
    public long[] MemorySearchUnited(String value, int type) throws RemoteException {
        return ipc.MemorySearchUnited(value, type);
    }

    @Override
    public long[] ImproveOffset(String value, int type, long offset) throws RemoteException {
        return ipc.ImproveOffset(value, type, offset);
    }

    @Override
    public long[] ImproveOffsetRange(String value, int type, long offset) throws RemoteException {
        return ipc.ImproveOffsetRange(value, type, offset);
    }

    @Override
    public long[] ImproveOffsetUnited(String value, int type, long offset) throws RemoteException {
        return ipc.ImproveOffsetUnited(value, type, offset);
    }

    @Override
    public long[] ImproveValue(String value, int type) throws RemoteException {
        return ipc.ImproveValue(value, type);
    }

    @Override
    public int MemoryOffsetWrite(String value, int type, long offset, boolean isFree) throws RemoteException {
        return ipc.MemoryOffsetWrite(value, type, offset, isFree);
    }

    @Override
    public int getResultCount() throws RemoteException {
        return ipc.getResultCount();
    }

    @Override
    public long[] getResultList() throws RemoteException {
        return ipc.getResultList();
    }

    @Override
    public int printResultListToFile(String filePath) throws RemoteException {
        return ipc.printResultListToFile(filePath);
    }

    @Override
    public int clearResultList() throws RemoteException {
        return ipc.clearResultList();
    }

    @Override
    public void setFreezeDelayMs(int delay) throws RemoteException {
        ipc.setFreezeDelayMs(delay);
    }

    @Override
    public int getFreezeNum() throws RemoteException {
        return ipc.getFreezeNum();
    }

    @Override
    public int addFreezeItem(String value, long addr, int type) throws RemoteException {
        return ipc.addFreezeItem(value, addr, type);
    }

    @Override
    public int removeFreezeItem(long addr) throws RemoteException {
        return ipc.removeFreezeItem(addr);
    }

    @Override
    public int removeAllFreezeItem() throws RemoteException {
        return ipc.removeAllFreezeItem();
    }

    @Override
    public int startAllFreeze() throws RemoteException {
        return ipc.startAllFreeze();
    }

    @Override
    public int stopAllFreeze() throws RemoteException {
        return ipc.stopAllFreeze();
    }

    @Override
    public String getMemoryAddrMapLine(long address) throws RemoteException {
        return ipc.getMemoryAddrMapLine(address);
    }

    @Override
    public String getMapLineMemoryAreaName(String mapLine) throws RemoteException {
        return ipc.getMapLineMemoryAreaName(mapLine);
    }

    @Override
    public String getMemoryAreaIdName(int memid) throws RemoteException {
        return ipc.getMemoryAreaIdName(memid);
    }

    @Override
    public String getMemoryAreaName() throws RemoteException {
        return ipc.getMemoryAreaName();
    }

    @Override
    public String getDataTypeName(int typeId) throws RemoteException {
        return ipc.getDataTypeName(typeId);
    }
}
