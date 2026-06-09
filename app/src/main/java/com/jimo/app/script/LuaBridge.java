package com.jimo.app.script;

import android.os.RemoteException;
import android.util.Log;

import com.bytecat.algui.ICommandService;
import com.jimo.api.ConnectLog;
import com.jimo.api.MemType;

import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.OneArgFunction;
import org.luaj.vm2.lib.TwoArgFunction;
import org.luaj.vm2.lib.ThreeArgFunction;
import org.luaj.vm2.lib.VarArgFunction;

@FunctionalInterface
interface RemoteAction {
    LuaValue run(ICommandService service) throws RemoteException;
}

@FunctionalInterface
interface RemoteVoidAction {
    void run(ICommandService service) throws RemoteException;
}

/**
 * 将 ICommandService 全部 AIDL 方法映射到 Lua 全局函数（snake_case），并保留常用别名。
 */
public class LuaBridge {

    private static final String TAG = ConnectLog.TAG;

    private final LuaServiceProvider provider;
    private final OutputCallback outputCallback;

    public interface OutputCallback {
        void onOutput(String message);
    }

    public LuaBridge(LuaServiceProvider provider, OutputCallback outputCallback) {
        this.provider = provider;
        this.outputCallback = outputCallback;
    }

    public void register(org.luaj.vm2.Globals globals) {
        registerPrint(globals);
        registerConnect(globals);
        registerConstants(globals);

        // --- 连接 / 进程 ---
        register0(globals, "get_pid", s -> LuaValue.valueOf(s.getPid()));
        register0(globals, "get_aidl_pid", s -> LuaValue.valueOf(s.getAidlPid()));
        register0(globals, "is_aidl_connect_app", s -> LuaValue.valueOf(s.isAidlConnectApp()));
        register0(globals, "is_app_task_active", s -> LuaValue.valueOf(s.isAppTaskActive()));
        register1(globals, "kill_self", (s, a) -> {
            s.killSelf(a.optboolean(1, true));
            return LuaValue.NIL;
        });
        register0(globals, "bind_aidl_to_app", s -> {
            s.bindAidlToApp();
            return LuaValue.NIL;
        });
        register0(globals, "test", s -> LuaValue.valueOf(s.test()));
        register1(globals, "set_secure_writes", (s, a) -> {
            s.setIsSecureWrites(a.checkboolean(1));
            return LuaValue.NIL;
        });

        // --- 模块 / 指针 ---
        register2(globals, "get_module_base_addr", (s, a) ->
                LuaValue.valueOf(s.getModuleBaseAddr(a.checkjstring(1), a.optint(2, MemType.HEAD_XA))));
        register2(globals, "jump", (s, a) -> LuaValue.valueOf(s.jump(a.checklong(1), a.checkint(2))));
        register1(globals, "jump32", (s, a) -> LuaValue.valueOf(s.jump32(a.checklong(1))));
        register1(globals, "jump64", (s, a) -> LuaValue.valueOf(s.jump64(a.checklong(1))));

        // --- 地址读写 ---
        register3(globals, "set_memory_addr_value", (s, a) -> LuaValue.valueOf(
                s.setMemoryAddrValue(a.checkjstring(1), a.checklong(2), a.checkint(3), a.optboolean(4, false))));
        register2(globals, "get_memory_addr_data", (s, a) ->
                LuaValue.valueOf(s.getMemoryAddrData(a.checklong(1), a.checkint(2))));

        // --- 读内存（外部）---
        register1(globals, "get_dword", (s, a) -> LuaValue.valueOf(s.getDword(a.checklong(1))));
        register1(globals, "get_float", (s, a) -> LuaValue.valueOf(s.getFloat(a.checklong(1))));
        register1(globals, "get_double", (s, a) -> LuaValue.valueOf(s.getDouble(a.checklong(1))));
        register1(globals, "get_qword", (s, a) -> LuaValue.valueOf(s.getQword(a.checklong(1))));
        register1(globals, "get_word", (s, a) -> LuaValue.valueOf(s.getWord(a.checklong(1))));
        register1(globals, "get_byte", (s, a) -> LuaValue.valueOf(s.getByte(a.checklong(1))));
        register1(globals, "get_string", (s, a) -> LuaValue.valueOf(s.getString(a.checklong(1))));

        // --- 读内存（本进程 _t）---
        register1(globals, "get_dword_t", (s, a) -> LuaValue.valueOf(s.getDword_t(a.checklong(1))));
        register1(globals, "get_float_t", (s, a) -> LuaValue.valueOf(s.getFloat_t(a.checklong(1))));
        register1(globals, "get_double_t", (s, a) -> LuaValue.valueOf(s.getDouble_t(a.checklong(1))));
        register1(globals, "get_qword_t", (s, a) -> LuaValue.valueOf(s.getQword_t(a.checklong(1))));
        register1(globals, "get_word_t", (s, a) -> LuaValue.valueOf(s.getWord_t(a.checklong(1))));
        register1(globals, "get_byte_t", (s, a) -> LuaValue.valueOf(s.getByte_t(a.checklong(1))));
        register1(globals, "get_string_t", (s, a) -> LuaValue.valueOf(s.getString_t(a.checklong(1))));

        // --- 搜索 ---
        register1(globals, "set_memory_area", (s, a) -> {
            s.setMemoryArea(a.checkint(1));
            return LuaValue.NIL;
        });
        register2(globals, "memory_search", (s, a) -> toTable(s.MemorySearch(a.checkjstring(1), a.checkint(2))));
        register2(globals, "memory_search_range", (s, a) -> toTable(s.MemorySearchRange(a.checkjstring(1), a.checkint(2))));
        register2(globals, "memory_search_united", (s, a) -> toTable(s.MemorySearchUnited(a.checkjstring(1), a.checkint(2))));
        register3(globals, "improve_offset", (s, a) -> toTable(s.ImproveOffset(a.checkjstring(1), a.checkint(2), a.checklong(3))));
        register3(globals, "improve_offset_range", (s, a) -> toTable(s.ImproveOffsetRange(a.checkjstring(1), a.checkint(2), a.checklong(3))));
        register3(globals, "improve_offset_united", (s, a) -> toTable(s.ImproveOffsetUnited(a.checkjstring(1), a.checkint(2), a.checklong(3))));
        register2(globals, "improve_value", (s, a) -> toTable(s.ImproveValue(a.checkjstring(1), a.checkint(2))));
        register4(globals, "memory_offset_write", (s, a) -> LuaValue.valueOf(
                s.MemoryOffsetWrite(a.checkjstring(1), a.checkint(2), a.checklong(3), a.optboolean(4, false))));
        register0(globals, "get_result_count", s -> LuaValue.valueOf(s.getResultCount()));
        register0(globals, "get_result_list", s -> toTable(s.getResultList()));
        register1(globals, "print_result_list_to_file", (s, a) -> LuaValue.valueOf(s.printResultListToFile(a.checkjstring(1))));
        register0(globals, "clear_result_list", s -> LuaValue.valueOf(s.clearResultList()));

        // --- 冻结 ---
        register1(globals, "set_freeze_delay_ms", (s, a) -> {
            s.setFreezeDelayMs(a.checkint(1));
            return LuaValue.NIL;
        });
        register0(globals, "get_freeze_num", s -> LuaValue.valueOf(s.getFreezeNum()));
        register3(globals, "add_freeze_item", (s, a) -> LuaValue.valueOf(
                s.addFreezeItem(a.checkjstring(1), a.checklong(2), a.checkint(3))));
        register1(globals, "remove_freeze_item", (s, a) -> LuaValue.valueOf(s.removeFreezeItem(a.checklong(1))));
        register0(globals, "remove_all_freeze_item", s -> LuaValue.valueOf(s.removeAllFreezeItem()));
        register0(globals, "start_all_freeze", s -> LuaValue.valueOf(s.startAllFreeze()));
        register0(globals, "stop_all_freeze", s -> LuaValue.valueOf(s.stopAllFreeze()));

        // --- 内存信息 ---
        register1(globals, "get_memory_addr_map_line", (s, a) -> LuaValue.valueOf(s.getMemoryAddrMapLine(a.checklong(1))));
        register1(globals, "get_map_line_memory_area_name", (s, a) -> LuaValue.valueOf(s.getMapLineMemoryAreaName(a.checkjstring(1))));
        register1(globals, "get_memory_area_id_name", (s, a) -> LuaValue.valueOf(s.getMemoryAreaIdName(a.checkint(1))));
        register0(globals, "get_memory_area_name", s -> LuaValue.valueOf(s.getMemoryAreaName()));
        register1(globals, "get_data_type_name", (s, a) -> LuaValue.valueOf(s.getDataTypeName(a.checkint(1))));

        registerAliases(globals);
        globals.set("sleep", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                try {
                    Thread.sleep(arg.checklong());
                    return LuaValue.NIL;
                } catch (InterruptedException e) {
                    throw new LuaError("sleep interrupted");
                }
            }
        });
        Log.i(TAG, "Lua AIDL API 注册完成");
    }

    private void registerAliases(org.luaj.vm2.Globals globals) {
        globals.set("search", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue type) {
                return callRemote(args -> {
                    ICommandService s = requireService();
                    s.clearResultList();
                    return toTable(s.MemorySearch(value.checkjstring(), type.checkint()));
                });
            }
        });
        globals.set("write", new ThreeArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue type, LuaValue offset) {
                return callRemote(args -> LuaValue.valueOf(requireService().MemoryOffsetWrite(
                        value.checkjstring(), type.checkint(), offset.checklong(), false)));
            }
        });
        globals.set("improve", globals.get("improve_value"));
        globals.set("read_addr", globals.get("get_memory_addr_data"));
        globals.set("write_addr", new ThreeArgFunction() {
            @Override
            public LuaValue call(LuaValue value, LuaValue addr, LuaValue type) {
                return callRemote(a -> LuaValue.valueOf(requireService().setMemoryAddrValue(
                        value.checkjstring(), addr.checklong(), type.checkint(), false)));
            }
        });
        globals.set("freeze", globals.get("add_freeze_item"));
        globals.set("start_freeze", globals.get("start_all_freeze"));
        globals.set("stop_freeze", globals.get("stop_all_freeze"));
        globals.set("get_module_base", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue moduleName) {
                return callRemote(a -> LuaValue.valueOf(requireService().getModuleBaseAddr(moduleName.checkjstring(), 0)));
            }
        });
        globals.set("get_result_count", globals.get("get_result_count"));
        globals.set("clear_results", globals.get("clear_result_list"));
        globals.set("set_memory_area", globals.get("set_memory_area"));
    }

    private void registerConnect(org.luaj.vm2.Globals globals) {
        globals.set("connect", new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue packageName, LuaValue timeout) {
                LuaTable result = new LuaTable();
                if (provider.getService() != null) {
                    result.set("success", LuaValue.TRUE);
                    result.set("package", packageName.checkjstring());
                    return result;
                }
                boolean ok = provider.connectSync(packageName.checkjstring(), timeout.optint(5));
                result.set("success", LuaValue.valueOf(ok));
                result.set("package", packageName.checkjstring());
                if (!ok) {
                    result.set("error", "连接失败或超时");
                }
                return result;
            }
        });
        globals.set("is_connected", new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                return LuaValue.valueOf(provider.getService() != null);
            }
        });
    }

    private void registerPrint(org.luaj.vm2.Globals globals) {
        globals.set("print", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= args.narg(); i++) {
                    if (i > 1) sb.append('\t');
                    sb.append(args.arg(i).tojstring());
                }
                if (outputCallback != null) {
                    outputCallback.onOutput(sb.toString());
                }
                Log.i(TAG, "[Lua] " + sb);
                return LuaValue.NIL;
            }
        });
    }

    private void registerConstants(org.luaj.vm2.Globals globals) {
        LuaTable types = new LuaTable();
        types.set("BYTE", MemType.TYPE_BYTE);
        types.set("WORD", MemType.TYPE_WORD);
        types.set("DWORD", MemType.TYPE_DWORD);
        types.set("FLOAT", MemType.TYPE_FLOAT);
        types.set("QWORD", MemType.TYPE_QWORD);
        types.set("DOUBLE", MemType.TYPE_DOUBLE);
        globals.set("TYPE", types);

        LuaTable areas = new LuaTable();
        areas.set("ALL", MemType.RANGE_ALL);
        areas.set("JAVA_HEAP", MemType.RANGE_JAVA_HEAP);
        areas.set("C_HEAP", MemType.RANGE_C_HEAP);
        areas.set("C_ALLOC", MemType.RANGE_C_ALLOC);
        areas.set("C_DATA", MemType.RANGE_C_DATA);
        areas.set("C_BSS", MemType.RANGE_C_BSS);
        areas.set("ANONYMOUS", MemType.RANGE_ANONYMOUS);
        areas.set("JAVA", MemType.RANGE_JAVA);
        areas.set("STACK", MemType.RANGE_STACK);
        areas.set("ASHMEM", MemType.RANGE_ASHMEM);
        areas.set("VIDEO", MemType.RANGE_VIDEO);
        areas.set("OTHER", MemType.RANGE_OTHER);
        areas.set("B_BAD", MemType.RANGE_B_BAD);
        areas.set("CODE_APP", MemType.RANGE_CODE_APP);
        areas.set("CODE_SYSTEM", MemType.RANGE_CODE_SYSTEM);
        globals.set("AREA", areas);
    }

    private ICommandService requireService() {
        ICommandService service = provider.getService();
        if (service == null) {
            throw new LuaError("未连接目标服务，请先 connect(packageName)");
        }
        return service;
    }

    private LuaValue callRemote(RemoteAction action) {
        try {
            return action.run(requireService());
        } catch (RemoteException e) {
            throw new LuaError(e.getMessage());
        }
    }

    private void register0(org.luaj.vm2.Globals globals, String name, RemoteAction action) {
        globals.set(name, new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                return callRemote(action);
            }
        });
    }

    private void register1(org.luaj.vm2.Globals globals, String name, VarArgRemoteAction action) {
        globals.set(name, new OneArgFunction() {
            @Override
            public LuaValue call(LuaValue arg) {
                return callRemote(s -> action.run(s, arg));
            }
        });
    }

    private void register2(org.luaj.vm2.Globals globals, String name, VarArgRemoteAction action) {
        globals.set(name, new TwoArgFunction() {
            @Override
            public LuaValue call(LuaValue a1, LuaValue a2) {
                return callRemote(s -> action.run(s, LuaValue.varargsOf(new LuaValue[]{a1, a2})));
            }
        });
    }

    private void register3(org.luaj.vm2.Globals globals, String name, VarArgRemoteAction action) {
        globals.set(name, new ThreeArgFunction() {
            @Override
            public LuaValue call(LuaValue a1, LuaValue a2, LuaValue a3) {
                return callRemote(s -> action.run(s, LuaValue.varargsOf(new LuaValue[]{a1, a2, a3})));
            }
        });
    }

    private void register4(org.luaj.vm2.Globals globals, String name, VarArgRemoteAction action) {
        globals.set(name, new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                return callRemote(s -> action.run(s, args));
            }
        });
    }

    @FunctionalInterface
    interface VarArgRemoteAction {
        LuaValue run(ICommandService service, Varargs args) throws RemoteException;
    }

    private static LuaTable toTable(long[] values) {
        LuaTable table = new LuaTable();
        if (values == null) {
            return table;
        }
        for (int i = 0; i < values.length; i++) {
            table.set(i + 1, LuaValue.valueOf(values[i]));
        }
        return table;
    }
}
