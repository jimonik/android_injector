package com.jimo.app.script;

import android.os.RemoteException;
import android.util.Log;

import com.bytecat.algui.ICommandService;
import com.jimo.app.ScriptActivity;

import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.OneArgFunction;
import org.luaj.vm2.lib.TwoArgFunction;
import org.luaj.vm2.lib.ThreeArgFunction;
import org.luaj.vm2.lib.VarArgFunction;

/**
 * Lua 桥接类：将 ICommandService 的 AIDL 接口暴露给 Lua 脚本
 */
public class LuaBridge {

    private static final String TAG = "LuaBridge";
    private ICommandService service;
    private final OutputCallback outputCallback;
    private final ScriptActivity activity;

    public interface OutputCallback {
        void onOutput(String message);
    }

    public LuaBridge(ICommandService service, ScriptActivity activity, OutputCallback outputCallback) {
        this.service = service;
        this.activity = activity;
        this.outputCallback = outputCallback;
    }
    
    private ICommandService getService() {
        if (service == null && activity != null) {
            service = activity.getService();
        }
        if (service == null) {
            Log.e(TAG, "getService: service is null, throwing LuaError");
            throw new LuaError("Service not connected. Use connect(packageName) first.");
        }
        Log.d(TAG, "getService: service is available");
        return service;
    }

    /**
     * 注册所有 API 到 Lua 全局表
     */
    public void register(org.luaj.vm2.Globals globals) {

        // 判断是否已连接：isConnected() → 返回 true/false
        // 连接服务：connect(packageName, timeout) → 返回表 {success=true/false, aidlPid, mainPid}
        // 自动检测并复用已有连接，无需手动调用 isConnected()
        globals.set("connect", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue packageName, LuaValue timeout) {
                org.luaj.vm2.LuaTable result = new org.luaj.vm2.LuaTable();
                try {
                    Log.i(TAG, "========== connect() 开始 ==========");
                    
                    // 检查是否已经连接
                    if (service != null) {
                        Log.w(TAG, "connect: 已有连接，跳过重复连接");
                        try {
                            int aidlPid = service.getAidlPid();
                            int mainPid = -1;
                            boolean mainConnected = service.isAidlConnectApp();
                            if (mainConnected) {
                                mainPid = service.getPid();
                            }
                            
                            result.set("success", LuaValue.TRUE);
                            result.set("aidlPid", LuaValue.valueOf(aidlPid));
                            result.set("mainPid", LuaValue.valueOf(mainPid));
                            result.set("package", packageName.tojstring());
                            
                            if (outputCallback != null) {
                                outputCallback.onOutput("✓ 使用已有连接 (AIDL PID=" + aidlPid + ", 主 PID=" + mainPid + ")");
                            }
                            Log.i(TAG, "connect: 使用已有连接成功");
                            return result;
                        } catch (RemoteException e) {
                            Log.w(TAG, "connect: 已有连接但无效，重新连接");
                            service = null;
                        }
                    }
                    
                    if (activity == null) {
                        Log.e(TAG, "connect: activity is null");
                        if (outputCallback != null) {
                            outputCallback.onOutput("✗ Activity 不可用");
                        }
                        result.set("success", LuaValue.FALSE);
                        result.set("error", "Activity 不可用");
                        Log.e(TAG, "connect: 返回失败 (activity null)");
                        return result;
                    }
                    int timeoutSeconds = timeout.isnil() ? 5 : timeout.toint();
                    String pkg = packageName.tojstring();
                    Log.i(TAG, "connect: pkg=" + pkg + ", timeout=" + timeoutSeconds);
                    
                    if (outputCallback != null) {
                        outputCallback.onOutput("[LuaBridge] 正在连接 " + pkg + "...");
                    }
                    
                    Log.i(TAG, "connect: 调用 connectToServiceSync");
                    boolean connected = activity.connectToServiceSync(pkg, timeoutSeconds);
                    Log.i(TAG, "connect: connectToServiceSync 返回 " + connected);
                    
                    if (connected) {
                        service = activity.getService();
                        Log.i(TAG, "connect: activity.getService() 返回 " + (service != null ? "not null" : "NULL"));
                        if (service != null) {
                            // 获取 PID 信息
                            int aidlPid = -1;
                            int mainPid = -1;
                            boolean mainConnected = false;
                            
                            try {
                                aidlPid = service.getAidlPid();
                                Log.i(TAG, "connect: AIDL PID = " + aidlPid);
                            } catch (RemoteException e) {
                                Log.e(TAG, "connect: 获取 AIDL PID 失败", e);
                            }
                            
                            try {
                                mainConnected = service.isAidlConnectApp();
                                Log.i(TAG, "connect: 主进程连接状态 = " + mainConnected);
                                if (mainConnected) {
                                    mainPid = service.getPid();
                                    Log.i(TAG, "connect: 主进程 PID = " + mainPid);
                                }
                            } catch (RemoteException e) {
                                Log.e(TAG, "connect: 获取主进程 PID 失败", e);
                            }
                            
                            result.set("success", LuaValue.TRUE);
                            result.set("aidlPid", LuaValue.valueOf(aidlPid));
                            result.set("mainPid", LuaValue.valueOf(mainPid));
                            result.set("package", pkg);
                            
                            String msg = "✓ 已连接到 " + pkg + "\n" +
                                       "  AIDL PID: " + aidlPid + "\n" +
                                       "  主进程 PID: " + (mainConnected ? String.valueOf(mainPid) : "未连接");
                            if (outputCallback != null) {
                                outputCallback.onOutput(msg);
                            }
                            Log.i(TAG, "========== connect: 返回成功 ==========");
                            return result;
                        } else {
                            if (outputCallback != null) {
                                outputCallback.onOutput("✗ 连接失败: service 为 null");
                            }
                            result.set("success", LuaValue.FALSE);
                            result.set("error", "service 为 null");
                            Log.w(TAG, "========== connect: 返回失败 (service null) ==========");
                            return result;
                        }
                    } else {
                        // 连接失败，确保 service 为 null
                        service = null;
                        if (outputCallback != null) {
                            outputCallback.onOutput("✗ 连接失败: " + pkg);
                        }
                        result.set("success", LuaValue.FALSE);
                        result.set("error", "连接超时或应用未安装");
                        Log.w(TAG, "========== connect: 返回失败 (连接失败) ==========");
                        return result;
                    }
                } catch (Exception e) {
                    Log.e(TAG, "connect: 发生异常", e);
                    service = null;
                    if (outputCallback != null) {
                        outputCallback.onOutput("✗ 连接异常: " + e.getMessage());
                    }
                    result.set("success", LuaValue.FALSE);
                    result.set("error", e.getMessage());
                    Log.e(TAG, "========== connect: 返回失败 (异常) ==========");
                    return result;
                }
            }
        });

        // 注册 print 函数（输出到 UI）
        globals.set("print", new VarArgFunction() {
            @Override
            public LuaValue invoke(org.luaj.vm2.Varargs args) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= args.narg(); i++) {
                    if (i > 1) sb.append("\t");
                    sb.append(args.arg(i).tojstring());
                }
                if (outputCallback != null) {
                    outputCallback.onOutput(sb.toString());
                }
                return LuaValue.NIL;
            }
        });

        // 内存搜索：search(value, type)
        globals.set("search", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue type) {
                try {
                    String valueStr = value.tojstring();
                    int typeInt = type.toint();
                    
                    ICommandService svc = getService();
                    
                    // 重要：搜索前先清空旧结果（参考 ConnectActivity）
                    Log.i(TAG, "【Lua-搜索】clearResultList");
                    svc.clearResultList();
                    
                    Log.i(TAG, "【Lua-搜索】MemorySearch(value=" + valueStr + ", type=" + typeInt + ")");
                    long[] results = svc.MemorySearch(valueStr, typeInt);
                    Log.i(TAG, "【Lua-搜索】返回 " + results.length + " 个结果");
                    
                    if (results.length > 0) {
                        Log.i(TAG, "【Lua-搜索】前几个地址: " + 
                            String.format("0x%X", results[0]) + 
                            (results.length > 1 ? ", 0x" + String.format("%X", results[1]) : ""));
                    }
                    
                    org.luaj.vm2.LuaTable table = new org.luaj.vm2.LuaTable();
                    for (int i = 0; i < results.length; i++) {
                        table.set(i + 1, LuaValue.valueOf(results[i]));
                    }
                    return table;
                } catch (RemoteException e) {
                    Log.e(TAG, "【Lua-搜索】RemoteException", e);
                    throw new LuaError("search failed: " + e.getMessage());
                } catch (Exception e) {
                    Log.e(TAG, "【Lua-搜索】Exception", e);
                    throw new LuaError("search error: " + e.getMessage());
                }
            }
        });

        // 内存修改：write(value, type, offset)
        globals.set("write", new ThreeArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue type, LuaValue offset) {
                try {
                    String valueStr = value.tojstring();
                    int typeInt = type.toint();
                    int offsetInt = offset.toint();
                    
                    ICommandService svc = getService();
                    
                    // 先检查结果数量
                    int count = svc.getResultCount();
                    Log.i(TAG, "【Lua-写入】getResultCount=" + count);
                    
                    if (count <= 0) {
                        Log.w(TAG, "【Lua-写入】结果数为 0，无法写入");
                        if (outputCallback != null) {
                            outputCallback.onOutput("✗ write 失败：没有搜索结果");
                        }
                        return LuaValue.valueOf(-1);
                    }
                    
                    // 获取结果列表前几个地址，用于调试
                    long[] list = svc.getResultList();
                    Log.i(TAG, "【Lua-写入】getResultList 返回 " + list.length + " 个地址");
                    if (list.length > 0) {
                        Log.i(TAG, "【Lua-写入】第一个地址 = 0x" + Long.toHexString(list[0]));
                    }
                    
                    boolean isFree = false;
                    Log.i(TAG, "【Lua-写入】MemoryOffsetWrite(value=" + valueStr + ", type=" + typeInt + ", offset=" + offsetInt + ", isFree=" + isFree + ")");
                    int result = svc.MemoryOffsetWrite(valueStr, typeInt, offsetInt, isFree);
                    Log.i(TAG, "【Lua-写入】返回=" + result);
                    
                    if (result == -1) {
                        Log.e(TAG, "【Lua-写入】返回 -1，写入失败（可能是权限或地址无效）");
                        if (outputCallback != null) {
                            outputCallback.onOutput("✗ write 返回 -1（权限不足或地址无效）");
                        }
                    } else {
                        Log.i(TAG, "【Lua-写入】成功写入 " + result + " 个地址");
                    }
                    
                    return LuaValue.valueOf(result);
                } catch (RemoteException e) {
                    Log.e(TAG, "【Lua-写入】RemoteException", e);
                    throw new LuaError("write failed: " + e.getMessage());
                } catch (Exception e) {
                    Log.e(TAG, "【Lua-写入】Exception", e);
                    throw new LuaError("write error: " + e.getMessage());
                }
            }
        });

        // 获取结果数量：getResultCount()
        globals.set("getResultCount", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                try {
                    return LuaValue.valueOf(getService().getResultCount());
                } catch (RemoteException e) {
                    throw new LuaError("getResultCount failed: " + e.getMessage());
                }
            }
        });

        // 清空结果：clearResults()
        globals.set("clearResults", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                try {
                    return LuaValue.valueOf(getService().clearResultList());
                } catch (RemoteException e) {
                    throw new LuaError("clearResults failed: " + e.getMessage());
                }
            }
        });

        // 精炼值：improve(value, type)
        globals.set("improve", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue type) {
                try {
                    long[] results = getService().ImproveValue(value.tojstring(), type.toint());
                    org.luaj.vm2.LuaTable table = new org.luaj.vm2.LuaTable();
                    for (int i = 0; i < results.length; i++) {
                        table.set(i + 1, LuaValue.valueOf(results[i]));
                    }
                    return table;
                } catch (RemoteException e) {
                    throw new LuaError("improve failed: " + e.getMessage());
                }
            }
        });

        // 读取地址：readAddr(addr, type)
        globals.set("readAddr", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue addr, LuaValue type) {
                try {
                    String data = getService().getMemoryAddrData(addr.tolong(), type.toint());
                    return LuaValue.valueOf(data);
                } catch (RemoteException e) {
                    throw new LuaError("readAddr failed: " + e.getMessage());
                }
            }
        });

        // 写入地址：writeAddr(value, addr, type)
        globals.set("writeAddr", new ThreeArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue addr, LuaValue type) {
                try {
                    int result = getService().setMemoryAddrValue(value.tojstring(), addr.tolong(), type.toint(), false);
                    return LuaValue.valueOf(result);
                } catch (RemoteException e) {
                    throw new LuaError("writeAddr failed: " + e.getMessage());
                }
            }
        });

        // 添加冻结项：freeze(value, addr, type)
        globals.set("freeze", new ThreeArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue addr, LuaValue type) {
                try {
                    int result = getService().addFreezeItem(value.tojstring(), addr.tolong(), type.toint());
                    return LuaValue.valueOf(result);
                } catch (RemoteException e) {
                    throw new LuaError("freeze failed: " + e.getMessage());
                }
            }
        });

        // 启动冻结：startFreeze()
        globals.set("startFreeze", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                try {
                    return LuaValue.valueOf(getService().startAllFreeze());
                } catch (RemoteException e) {
                    throw new LuaError("startFreeze failed: " + e.getMessage());
                }
            }
        });

        // 停止冻结：stopFreeze()
        globals.set("stopFreeze", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                try {
                    return LuaValue.valueOf(getService().stopAllFreeze());
                } catch (RemoteException e) {
                    throw new LuaError("stopFreeze failed: " + e.getMessage());
                }
            }
        });

        // 获取模块基址：getModuleBase(moduleName)
        globals.set("getModuleBase", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue moduleName) {
                try {
                    long base = getService().getModuleBaseAddr(moduleName.tojstring(), 0);
                    return LuaValue.valueOf(base);
                } catch (RemoteException e) {
                    throw new LuaError("getModuleBase failed: " + e.getMessage());
                }
            }
        });

        // 指针跳转：jump(addr, count)
        globals.set("jump", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue addr, LuaValue count) {
                try {
                    long result = getService().jump(addr.tolong(), count.toint());
                    return LuaValue.valueOf(result);
                } catch (RemoteException e) {
                    throw new LuaError("jump failed: " + e.getMessage());
                }
            }
        });

        // 设置内存区域：setMemoryArea(areaId)
        globals.set("setMemoryArea", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue areaId) {
                try {
                    int area = areaId.toint();
                    Log.i(TAG, "【Lua-设置内存区域】setMemoryArea(areaId=" + area + ")");
                    ICommandService svc = getService();
                    svc.setMemoryArea(area);
                    Log.i(TAG, "【Lua-设置内存区域】设置成功");
                    return LuaValue.NIL;
                } catch (RemoteException e) {
                    Log.e(TAG, "【Lua-设置内存区域】RemoteException", e);
                    throw new LuaError("setMemoryArea failed: " + e.getMessage());
                } catch (Exception e) {
                    Log.e(TAG, "【Lua-设置内存区域】Exception", e);
                    throw new LuaError("setMemoryArea error: " + e.getMessage());
                }
            }
        });

        // 注册类型常量（参考 MemType.java）
        org.luaj.vm2.LuaTable types = new org.luaj.vm2.LuaTable();
        types.set("BYTE", 1);
        types.set("WORD", 2);
        types.set("DWORD", 4);
        types.set("FLOAT", 16);
        types.set("QWORD", 32);
        types.set("DOUBLE", 64);
        globals.set("TYPE", types);

        // 注册内存区域常量（参考 MemType.java）
        org.luaj.vm2.LuaTable areas = new org.luaj.vm2.LuaTable();
        areas.set("ALL", 0);
        areas.set("JAVA_HEAP", 2);
        areas.set("C_HEAP", 1);
        areas.set("C_ALLOC", 4);
        areas.set("C_DATA", 8);
        areas.set("C_BSS", 16);
        areas.set("ANONYMOUS", 32);
        areas.set("JAVA", 65536);
        areas.set("STACK", 64);
        areas.set("ASHMEM", 524288);
        areas.set("VIDEO", 1048576);
        areas.set("OTHER", -2080896);
        areas.set("B_BAD", 131072);
        areas.set("CODE_APP", 16384);
        areas.set("CODE_SYSTEM", 32768);
        globals.set("AREA", areas);
        
        Log.i(TAG, "常量注册完成: TYPE.DWORD=" + types.get("DWORD") + ", AREA.JAVA_HEAP=" + areas.get("JAVA_HEAP"));

        // 添加 sleep 函数（延迟执行）
        globals.set("sleep", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                try {
                    Thread.sleep(arg.tolong());
                    return LuaValue.NIL;
                } catch (InterruptedException e) {
                    throw new LuaError("sleep interrupted: " + e.getMessage());
                }
            }
        });
    }
}
