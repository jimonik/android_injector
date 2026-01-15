# Lua 脚本使用指南

## 📖 简介

本项目支持使用 Lua 脚本来自动化内存操作，避免手动点击 UI 按钮。脚本可以执行搜索、修改、冻结等所有内存操作功能。

---

## 🚀 快速开始

### 1. 打开脚本界面

主界面 → 点击 **"脚本"** 按钮 → 进入脚本管理界面

### 2. 连接目标应用

**重要**：有两种方式连接目标应用：

**方式1：在脚本中连接（推荐）**
```lua
-- 连接到目标应用，超时时间 5 秒
local conn = connect("com.example.game", 5)
if not conn.success then
    print("连接失败: " .. conn.error)
    return  -- 连接失败时停止脚本
end

-- 连接成功后继续执行
print("连接成功！AIDL PID=" .. conn.aidlPid .. ", 主进程 PID=" .. conn.mainPid)
print("开始搜索...")
```

**方式2：先在连接页面连接**
- 先在 **"连接"** 页面连接目标应用
- 然后进入脚本界面运行脚本（脚本中不需要 `connect()`）

### 3. 创建脚本

**Tab1: 脚本列表**
- 点击 **"新建脚本"** → 输入名称（如 `test.lua`）→ 创建

**Tab2: Lua 编辑器**
- 输入脚本名称
- 编写 Lua 代码
- 点击 **"保存"** → 脚本保存到 `/sdcard/Android/data/com.jimo.app/files/scripts/`
- 点击 **"运行"** → 执行脚本

---

## 🎯 可用 API

### 连接服务

```lua
-- connect(packageName, timeout) → 返回表 {success, aidlPid, mainPid, package, error}
-- packageName: 目标应用的包名
-- timeout: 超时时间（秒），默认 5 秒
local conn = connect("com.example.game", 5)

if not conn.success then
    print("连接失败: " .. (conn.error or "未知错误"))
    return  -- 停止脚本执行
end

print("连接成功！")
print("  AIDL PID: " .. conn.aidlPid)      -- AIDL 进程 PID
print("  主进程 PID: " .. conn.mainPid)     -- 目标应用主进程 PID (-1 表示未连接)
print("  包名: " .. conn.package)           -- 目标应用包名
```

**返回值说明**：

| 字段 | 类型 | 说明 |
|------|------|------|
| `success` | boolean | 是否连接成功 (true/false) |
| `aidlPid` | number | AIDL 进程的 PID，连接失败时为 -1 |
| `mainPid` | number | 目标应用主进程的 PID，未连接时为 -1 |
| `package` | string | 目标应用的包名 |
| `error` | string | 连接失败时的错误信息（success=false 时存在） |

**注意**：
- 必须先连接才能使用其他内存操作 API
- 如果已经在连接页面连接过，脚本中不需要再次调用 `connect()`
- 连接失败时会自动显示 Toast 提示
- 主进程 PID 为 -1 表示 AIDL 进程已连接，但主进程服务尚未连接

### 内存搜索

```lua
-- search(value, type) → 返回地址数组
local results = search("100", TYPE.DWORD)
print("找到 " .. #results .. " 个结果")

-- 访问结果
if #results > 0 then
    print("第一个地址: " .. string.format("0x%X", results[1]))
end
```

### 内存修改

```lua
-- write(value, type, offset) → 返回修改的数量
-- offset: 0 表示修改所有搜索结果
local count = write("999", TYPE.DWORD, 0)
print("修改了 " .. count .. " 个地址")
```

### 读取单个地址

```lua
-- readAddr(addr, type) → 返回值的字符串
local value = readAddr(0x12345678, TYPE.DWORD)
print("地址值: " .. value)
```

### 写入单个地址

```lua
-- writeAddr(value, addr, type) → 返回结果码
local result = writeAddr("999", 0x12345678, TYPE.DWORD)
if result == 0 then
    print("写入成功")
end
```

### 结果管理

```lua
-- getResultCount() → 返回当前搜索结果数量
local count = getResultCount()
print("当前结果数: " .. count)

-- clearResults() → 清空所有搜索结果
clearResults()
print("已清空结果")
```

### 精炼搜索

```lua
-- 第一次搜索
search("100", TYPE.DWORD)
print("第一次搜索完成")

-- 修改游戏中的值后，精炼搜索
local results = improve("50", TYPE.DWORD)
print("精炼后剩余 " .. #results .. " 个结果")
```

### 内存冻结

```lua
-- freeze(value, addr, type) → 添加冻结项
freeze("999", 0x12345678, TYPE.DWORD)
print("已添加冻结项")

-- startFreeze() → 启动冻结线程
startFreeze()
print("冻结已启动")

-- stopFreeze() → 停止冻结线程
stopFreeze()
print("冻结已停止")
```

### 模块基址

```lua
-- getModuleBase(moduleName) → 返回模块基址
local base = getModuleBase("libil2cpp.so")
print("模块基址: " .. string.format("0x%X", base))
```

### 指针跳转

```lua
-- jump(addr, count) → 多级指针跳转
local finalAddr = jump(0x12345678, 3)
print("最终地址: " .. string.format("0x%X", finalAddr))
```

### 设置内存区域

```lua
-- setMemoryArea(areaId) → 设置搜索的内存区域
setMemoryArea(AREA.JAVA_HEAP)  -- 只搜索 Java 堆
print("已设置内存区域")
```

### 延迟执行

```lua
-- sleep(ms) → 延迟指定毫秒
print("等待 2 秒...")
sleep(2000)
print("继续执行")
```

### 输出日志

```lua
-- print(...) → 输出到编辑器的输出框
print("Hello, Lua!")
print("数值:", 123, "字符串:", "test")
```

---

## 📊 常量定义

### 数据类型 (TYPE)

```lua
TYPE.BYTE     -- 1 字节 (int8_t)
TYPE.WORD     -- 2 字节 (int16_t)
TYPE.DWORD    -- 4 字节 (int32_t)
TYPE.QWORD    -- 8 字节 (int64_t)
TYPE.FLOAT    -- 4 字节浮点数
TYPE.DOUBLE   -- 8 字节浮点数
```

### 内存区域 (AREA)

```lua
AREA.ALL         -- 全部内存
AREA.JAVA_HEAP   -- Java 堆内存 (Java/Kotlin 对象)
AREA.C_HEAP      -- C++ 堆内存 (native 对象)
AREA.ANONYMOUS   -- 匿名内存
AREA.STACK       -- 栈内存
```

---

## 💡 完整示例

### 示例 1：搜索并修改金币

```lua
-- 1. 连接目标应用
local conn = connect("com.example.game", 5)
if not conn.success then
    print("连接失败: " .. conn.error)
    return
end
print("✓ 已连接，AIDL PID=" .. conn.aidlPid .. ", 主进程 PID=" .. conn.mainPid)

-- 2. 搜索金币值 1000
print("开始搜索金币...")
setMemoryArea(AREA.JAVA_HEAP)  -- 搜索 Java 堆
local results = search("1000", TYPE.DWORD)
print("找到 " .. #results .. " 个结果")

-- 如果结果太多，进行精炼
if #results > 100 then
    print("结果太多，请修改金币后再次搜索")
    print("修改后输入新值（如 500）继续精炼...")
    -- 这里可以手动修改游戏，然后运行下面的代码
    -- results = improve("500", TYPE.DWORD)
else
    -- 修改所有结果为 999999
    print("修改金币为 999999")
    write("999999", TYPE.DWORD, 0)
    print("修改完成！")
end
```

### 示例 2：自动精炼脚本

```lua
-- 连接目标应用
local conn = connect("com.example.game", 5)
if not conn.success then return end

-- 第一次搜索
print("=== 第一次搜索 ===")
search("100", TYPE.DWORD)
print("结果数: " .. getResultCount())

-- 等待用户修改游戏中的值
print("请修改游戏中的值，然后运行下面的精炼")

-- 第二次精炼（假设改为 90）
-- print("=== 第二次精炼 ===")
-- improve("90", TYPE.DWORD)
-- print("结果数: " .. getResultCount())

-- 第三次精炼（假设改为 80）
-- print("=== 第三次精炼 ===")
-- improve("80", TYPE.DWORD)
-- print("结果数: " .. getResultCount())

-- 如果结果数 < 10，修改所有地址
if getResultCount() < 10 then
    print("=== 修改所有地址 ===")
    write("999", TYPE.DWORD, 0)
    print("修改完成！")
end
```

### 示例 3：冻结血量

```lua
-- 连接目标应用
local conn = connect("com.example.game", 5)
if not conn.success then return end

-- 搜索血量
print("搜索血量 100...")
local results = search("100", TYPE.FLOAT)
print("找到 " .. #results .. " 个结果")

-- 假设第一个结果是正确的血量地址
if #results > 0 then
    local bloodAddr = results[1]
    print("血量地址: " .. string.format("0x%X", bloodAddr))
    
    -- 冻结为 999
    freeze("999", bloodAddr, TYPE.FLOAT)
    print("已添加冻结项")
    
    -- 启动冻结
    startFreeze()
    print("血量已冻结！")
end
```

### 示例 4：使用模块基址计算偏移

```lua
-- 连接目标应用
local conn = connect("com.example.game", 5)
if not conn.success then return end

-- 获取 libil2cpp.so 基址
local base = getModuleBase("libil2cpp.so")
print("libil2cpp.so 基址: " .. string.format("0x%X", base))

-- 计算偏移地址（假设金币偏移是 0x123456）
local coinAddr = base + 0x123456
print("金币地址: " .. string.format("0x%X", coinAddr))

-- 读取金币值
local value = readAddr(coinAddr, TYPE.DWORD)
print("当前金币: " .. value)

-- 修改金币
writeAddr("999999", coinAddr, TYPE.DWORD)
print("金币已修改为 999999")
```

### 示例 5：循环修改（持续监控）

```lua
-- 连接目标应用
local conn = connect("com.example.game", 5)
if not conn.success then return end

-- 持续监控并修改金币
print("开始循环修改...")

-- 先搜索金币
search("1000", TYPE.DWORD)
print("初始结果数: " .. getResultCount())

-- 循环 10 次，每次间隔 1 秒
for i = 1, 10 do
    print("第 " .. i .. " 次修改")
    write("999999", TYPE.DWORD, 0)
    sleep(1000)  -- 等待 1 秒
end

print("循环修改完成！")
```

---

## 🛠️ 脚本管理

### 脚本存储位置

```
/sdcard/Android/data/com.jimo.app/files/scripts/
  ├── test.lua
  ├── coin_hack.lua
  └── blood_freeze.lua
```

### 脚本操作

**Tab1: 脚本列表**
- **加载**：加载脚本到编辑器（切换到 Tab2）
- **运行**：直接运行脚本（后台执行）
- **删除**：删除脚本文件

**Tab2: Lua 编辑器**
- **保存**：保存当前编辑的脚本
- **运行**：执行当前编辑器中的代码（输出显示在下方）

---

## ⚠️ 注意事项

1. **服务连接**：运行脚本前必须先连接目标应用（通过 "连接" 页面）
2. **线程安全**：脚本在后台线程运行，避免长时间阻塞（如无限循环）
3. **错误处理**：脚本错误会显示在输出框，不会崩溃应用
4. **结果限制**：搜索结果最多 20000 个，超出会被截断
5. **Lua 语法**：使用标准 Lua 5.2 语法（LuaJ 实现）

---

## 🎓 Lua 基础

如果你不熟悉 Lua，这里是一些基本语法：

### 变量

```lua
local number = 123
local string = "hello"
local boolean = true
```

### 条件判断

```lua
if number > 100 then
    print("大于 100")
elseif number == 100 then
    print("等于 100")
else
    print("小于 100")
end
```

### 循环

```lua
-- for 循环
for i = 1, 10 do
    print("循环: " .. i)
end

-- while 循环
local count = 0
while count < 5 do
    print("count: " .. count)
    count = count + 1
end
```

### 数组（表）

```lua
local array = {10, 20, 30}
print(array[1])  -- 输出 10 (Lua 数组从 1 开始)
print(#array)    -- 输出数组长度 3

-- 遍历数组
for i, value in ipairs(array) do
    print(i, value)
end
```

### 函数

```lua
function add(a, b)
    return a + b
end

local result = add(10, 20)
print(result)  -- 输出 30
```

---

## 🐛 调试技巧

### 1. 使用 print 输出调试信息

```lua
print("开始执行")
local results = search("100", TYPE.DWORD)
print("results = " .. #results)  -- 输出结果数量
print("第一个地址 = " .. string.format("0x%X", results[1]))
```

### 2. 分步执行

把复杂脚本拆分成多个小脚本，逐步验证：

```lua
-- 脚本 1：只搜索
search("100", TYPE.DWORD)
print("搜索完成")

-- 脚本 2：修改
write("999", TYPE.DWORD, 0)
print("修改完成")
```

### 3. 捕获错误

```lua
local success, error = pcall(function()
    -- 可能出错的代码
    local results = search("abc", TYPE.DWORD)
end)

if not success then
    print("错误: " .. error)
end
```

---

## 📚 更多资源

- **Lua 官方文档**：https://www.lua.org/manual/5.2/
- **LuaJ 项目**：https://sourceforge.net/projects/luaj/
- **项目 README**：[README.md](README.md)

---

**祝你脚本编写愉快！** 🎉
