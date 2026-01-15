# Android Memory Injector

一个用于 Android 应用的内存修改注入框架，可将内存操作能力（搜索、修改、冻结等）注入到任意目标 APK 中，无需 Root 权限即可在目标应用进程内进行内存操作。

---

## 📋 目录

- [项目简介](#项目简介)
- [项目架构](#项目架构)
- [注入原理](#注入原理)
- [使用方法](#使用方法)
- [技术细节](#技术细节)
- [注意事项](#注意事项)
- [常见问题](#常见问题)

---

## 🎯 项目简介

### 核心功能

本项目实现了一个完整的 Android 内存修改工具链，主要功能包括：

1. **APK 注入器**：将内存操作载荷（`.so` 和 `.dex` 文件）注入到目标 APK
2. **内存搜索**：在目标进程中搜索指定类型和值的内存地址
3. **内存修改**：修改指定地址的内存值
4. **内存冻结**：持续锁定某个地址的值（防止被游戏/应用改回）
5. **模块查询**：获取目标进程的模块基址、指针跳转等
6. **跨进程通信**：通过 AIDL 从控制端向注入的目标应用发送指令

### 适用场景

- 游戏修改器开发
- 内存分析工具
- 逆向工程研究
- Android 安全研究

---

## 🏗️ 项目架构

项目由 **3 个模块** 组成：

```
android_injector/
├── api/              # AIDL 接口定义（跨进程通信协议）
├── injector/         # 注入载荷（生成 so + dex）
└── app/              # 注入器 + 控制端 UI
```

### 1. `api` 模块 - AIDL 接口定义

**作用**：定义跨进程通信（IPC）的接口协议

**核心文件**：
- `ICommandService.aidl`：定义所有内存操作的 AIDL 接口
- `MemType.java`：定义内存类型常量（BYTE、WORD、DWORD、FLOAT 等）
- `ApiConstant.java`：定义服务名称常量

**关键接口**：
```java
interface ICommandService {
    // 内存搜索
    long[] MemorySearch(String value, int type);
    
    // 内存修改
    int MemoryOffsetWrite(String value, int type, int offset, boolean isRestore);
    
    // 内存冻结
    int addFreezeItem(String value, long addr, int type);
    int startAllFreeze();
    
    // 模块查询
    long getModuleBaseAddr(String moduleName, int headType);
    
    // 指针跳转
    long jump(long addr, int count);
    
    // ... 更多接口（共 40+ 个方法）
}
```

---

### 2. `injector` 模块 - 注入载荷

**作用**：生成将被注入到目标 APK 的核心文件（`.so` 库 + `.dex` 字节码）

#### 2.1 Native 层（C++）

**文件**：`src/main/cpp/memory.cpp` + `memory.h`

**功能**：底层内存操作实现

- **内存搜索**：`MemorySearch()`
  - 读取 `/proc/self/maps` 获取内存布局
  - 使用 `pread64` 或 `process_vm_readv`（fallback）扫描内存
  - 支持 8 种数据类型：BYTE、WORD、DWORD、QWORD、FLOAT、DOUBLE
  - 限制：最多返回 20000 个结果，最多扫描 256MB

- **内存修改**：`MemoryOffsetWrite()`
  - 使用 `pwrite64` 或 `process_vm_writev`（fallback）写入内存
  - 使用 `mprotect` 修改页权限（应对只读保护）

- **内存区域过滤**：支持 13 种内存区域
  - `RANGE_ALL`：全部内存
  - `RANGE_JAVA_HEAP`：Java 堆内存
  - `RANGE_C_HEAP`：C++ 堆内存
  - `RANGE_ANONYMOUS`：匿名内存
  - `RANGE_STACK`：栈内存
  - `RANGE_CODE_APP`：应用代码区
  - ... 等

**权限处理**：
- 优先使用 `/proc/self/mem`（需要 SELinux 允许）
- SELinux 拒绝时自动 fallback 到 `process_vm_readv/writev`（自进程访问）

#### 2.2 Java 层

**文件**：
- `AlguiNativeMemTool.java`：JNI 接口封装
- `HostService.java`：主进程服务（IPC 主端点）
- `CommandService.java`：AIDL 进程服务（IPC 子端点）

**服务架构**（双进程 IPC）：

```
目标 APP 进程
├── MainActivity（主进程）
│   └── HostService（绑定到主进程，管理内存冻结线程）
│       └── 调用 native so 库进行内存操作
│
└── CommandService（独立进程 android:process=":aidl"）
    └── 接收控制端指令 → 转发给 HostService → 执行内存操作
```

**为什么需要双进程？**
1. `CommandService` 在独立进程（`:aidl`），对外暴露 AIDL 接口（可被外部 APP 绑定）
2. `HostService` 在主进程，可以访问应用自身内存（`/proc/self/mem`）
3. 隔离控制逻辑和内存操作，提高稳定性

**核心功能**：
- **结果管理**：维护搜索结果列表（最多 20000 条）
- **内存冻结**：后台线程持续刷新指定地址的值
- **模块解析**：解析 `/proc/self/maps` 获取 so 库基址
- **指针计算**：支持多级指针跳转

---

### 3. `app` 模块 - 注入器 + 控制端

**作用**：提供 UI 界面，完成 APK 注入和远程内存操作控制

#### 3.1 注入器功能

**核心文件**：`InjectActivity.java`

**注入流程**：

1. **选择目标 APK**
   ```
   用户选择 APK → 解析包名 → 复制到缓存目录
   ```

2. **修改 AndroidManifest.xml**
   ```java
   // 添加权限（用于内存读写）
   <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
   <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
   
   // 修改 Application 属性
   <application
       android:debuggable="false"         // 允许调试
       android:extractNativeLibs="true"   // 提取 so 库
       android:isTestOnly="false">        // 允许安装
   
   // 添加 AIDL 服务（独立进程）
   <service
       android:name="com.bytecat.algui.service.CommandService"
       android:process=":aidl"
       android:exported="true">
       <intent-filter>
           <action android:name="com.jimo.api.CommandService" />
       </intent-filter>
   </service>
   
   // 添加主进程服务
   <service
       android:name="com.bytecat.algui.service.HostService"
       android:enabled="true"
       android:exported="false" />
   ```

3. **注入 Native 库**
   ```
   解压 injector.apk 的 lib/
   ├── arm64-v8a/libAlgui.so
   ├── armeabi-v7a/libAlgui.so
   ├── x86/libAlgui.so
   └── x86_64/libAlgui.so
   
   → 复制到目标 APK 的 lib/ 目录
   ```

4. **注入 DEX 字节码**
   ```
   提取 injector.apk 的 classes.dex
   → 重命名为 injector.dex
   → 添加到目标 APK 作为 classesN.dex（N = 原 dex 数量 + 1）
   ```

5. **重新打包 + 签名**
   ```
   使用 apksig 库重新签名
   → 生成 output.apk（已注入）
   ```

**工具类**：
- `Util.java`：APK 操作工具（解压、重打包、签名）
- `ApkUtils.java`：APK 信息解析
- `aXMLEncoder/aXMLDecoder`：Android 二进制 XML 编解码

#### 3.2 控制端功能

**核心文件**：`ConnectActivity.java`

**功能模块**：

1. **服务连接**（响应式状态管理）
   ```java
   // 使用 LiveData 监听连接状态
   private final MutableLiveData<ICommandService> serviceLiveData;
   
   // 自动刷新 UI（无延迟响应）
   serviceLiveData.observe(this, service -> {
       if (service != null) {
           // 显示已连接状态
           // 显示 AIDL 进程 PID
           // 检测主进程连接状态
       } else {
           // 显示未连接状态
       }
   });
   ```

2. **内存搜索**
   ```java
   // 搜索指定值
   service.MemorySearch("12345", MemType.TYPE_DWORD);
   // 返回所有匹配地址的数组
   ```

3. **内存修改**
   ```java
   // 修改所有搜索结果
   service.MemoryOffsetWrite("99999", MemType.TYPE_DWORD, 0, false);
   ```

4. **内存冻结**
   ```java
   // 添加冻结项（持续锁定某个地址的值）
   service.addFreezeItem("100", 0x12345678L, MemType.TYPE_DWORD);
   service.startAllFreeze();  // 启动冻结线程
   ```

5. **高级功能**
   - 指针跳转：`jump(addr, count)` / `jump32(addr)` / `jump64(addr)`
   - 模块基址：`getModuleBaseAddr("libunity.so", 0)`
   - 结果精炼：`ImproveValue()` / `ImproveOffset()`
   - 内存区域查询：`getMemoryAddrMapLine(addr)`

**UI 优化**：
- 使用 `ViewBinding` 绑定布局
- 使用 `ScrollView` 支持滚动（所有功能可见）
- 使用 `outputLog` TextView 显示操作结果
- 支持十六进制输入（`0x` 前缀自动识别）

---

## 🔧 注入原理

### 核心注入内容

| 注入项 | 位置 | 作用 |
|--------|------|------|
| **libAlgui.so** | `lib/{abi}/` | 底层内存读写操作（JNI 库） |
| **injector.dex** | `classesN.dex` | Java 层服务实现（HostService、CommandService） |
| **CommandService** | `AndroidManifest.xml` | 独立进程 AIDL 服务（接收外部指令） |
| **HostService** | `AndroidManifest.xml` | 主进程服务（执行内存操作） |
| **权限** | `AndroidManifest.xml` | 存储权限（可选，用于导出结果） |

### 工作流程

```
┌─────────────────────────────────────────────────────────────────────┐
│                          控制端 APP (app)                              │
│  ┌──────────────────────────────────────────────────────────────┐   │
│  │ ConnectActivity                                               │   │
│  │  1. 选择已注入的目标 APP 包名                                  │   │
│  │  2. bindService(包名, CommandService)                         │   │
│  │  3. 获取 ICommandService 代理                                 │   │
│  └────────────────────┬─────────────────────────────────────────┘   │
│                       │ AIDL 跨进程调用                              │
└───────────────────────┼──────────────────────────────────────────────┘
                        │
                        ▼
┌─────────────────────────────────────────────────────────────────────┐
│                      目标 APP (:aidl 进程)                            │
│  ┌──────────────────────────────────────────────────────────────┐   │
│  │ CommandService (独立进程)                                      │   │
│  │  1. 接收 AIDL 调用：MemorySearch(value, type)                 │   │
│  │  2. 转发给 HostService (主进程)                                │   │
│  └────────────────────┬─────────────────────────────────────────┘   │
│                       │ Binder IPC                                  │
└───────────────────────┼──────────────────────────────────────────────┘
                        │
                        ▼
┌─────────────────────────────────────────────────────────────────────┐
│                      目标 APP (主进程)                                │
│  ┌──────────────────────────────────────────────────────────────┐   │
│  │ HostService                                                   │   │
│  │  1. 调用 AlguiNativeMemTool.MemorySearch(value, type)        │   │
│  │     ↓                                                         │   │
│  │  2. JNI 调用 libAlgui.so                                      │   │
│  └────────────────────┬─────────────────────────────────────────┘   │
│                       │ JNI                                          │
│  ┌────────────────────▼─────────────────────────────────────────┐   │
│  │ libAlgui.so (Native C++)                                      │   │
│  │  1. 读取 /proc/self/maps（获取内存布局）                       │   │
│  │  2. 使用 pread64 或 process_vm_readv 扫描内存                 │   │
│  │  3. 匹配指定值 + 类型                                          │   │
│  │  4. 返回地址数组                                               │   │
│  └──────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────┘
```

### 关键技术点

#### 1. 无 Root 内存访问

- **自进程访问**：注入的 so 运行在目标进程中，可访问 `/proc/self/mem`
- **SELinux 限制**：部分设备禁止 `/proc/self/mem` 访问
- **Fallback 方案**：使用 `process_vm_readv/writev` 系统调用（内核支持自进程访问）

#### 2. 双进程 IPC 架构

```
为什么不直接把 CommandService 放在主进程？

❌ 单进程方案：
   控制端 → CommandService (主进程) → 直接操作内存
   问题：外部 APP 绑定时容易触发安全限制

✅ 双进程方案：
   控制端 → CommandService (:aidl 进程) → HostService (主进程) → 操作内存
   优势：隔离控制层和执行层，提高稳定性
```

#### 3. 内存搜索优化

- **分块读取**：每次读取 4096 字节（页大小）
- **类型对齐**：根据数据类型（2/4/8 字节）调整步长
- **结果限制**：最多 20000 个结果（防止 OOM / Binder 事务限制）
- **扫描限制**：最多扫描 256MB（防止耗时过长）

#### 4. 内存冻结机制

```java
// HostService 中的冻结线程
private void startFreezeThread() {
    new Thread(() -> {
        while (isFreezing) {
            for (FreezeItem item : freezeList) {
                // 每 100ms 刷新一次
                writeMemory(item.addr, item.value, item.type);
            }
            Thread.sleep(freezeDelayMs);
        }
    }).start();
}
```

---

## 📖 使用方法

### 1. 编译项目

```bash
# 克隆项目
git clone <项目地址>
cd android_injector

# 编译并生成注入载荷
bash injector.sh
```

**脚本执行流程**：
1. 编译 `injector` 模块 → 生成 `injector.apk`
2. 解压 `injector.apk`：
   - 提取 `classes.dex` → 重命名为 `injector.dex`
   - 提取 `lib/**/*.so`
3. 复制到 `app/src/main/assets/`
4. 编译 `app` 模块 → 生成控制端 APK

**输出文件**：
- `app/build/outputs/apk/debug/app.apk`：控制端 APP
- `app/src/main/assets/injector.dex`：注入载荷（DEX）
- `app/src/main/assets/lib/{abi}/*.so`：注入载荷（Native）

### 2. 安装控制端

```bash
adb install app/build/outputs/apk/debug/app.apk
```

### 3. 注入目标 APK

1. 打开控制端 APP
2. 选择 "注入 APK"
3. 选择目标 APK 文件（从存储中）
4. 等待注入完成（显示进度日志）
5. 在 `/sdcard/Android/data/com.jimo.app/files/` 找到 `output.apk`

### 4. 安装已注入的 APK

```bash
# 拉取到电脑
adb pull /sdcard/Android/data/com.jimo.app/files/output.apk

# 安装
adb install output.apk
```

### 5. 连接目标应用

1. 打开控制端 APP
2. 点击 "连接 AIDL" → 选择已注入的目标应用
3. 等待连接成功（显示两个进程的 PID）

### 6. 执行内存操作

#### 搜索内存

1. 选择内存类型（DWORD、FLOAT 等）
2. 选择内存区域（全部内存、Java 堆等）
3. 输入搜索值（如 `12345`）
4. 点击 "搜索"
5. 查看返回的地址数量

#### 修改内存

1. 输入新值（如 `99999`）
2. 点击 "修改"
3. 所有搜索到的地址会被修改

#### 精炼搜索

1. 修改游戏/应用中的值（如金币从 100 变为 50）
2. 在控制端输入新值 `50`
3. 点击 "精炼值" → 只保留当前值为 50 的地址
4. 重复 2-3 直到只剩几个地址

#### 冻结值

1. 输入地址（如 `0x12345678`）
2. 输入要冻结的值（如 `999`）
3. 选择数据类型
4. 点击 "添加冻结项"
5. 点击 "启动冻结" → 该地址的值会被持续锁定

#### 高级功能

- **模块基址**：
  ```
  输入模块名：libil2cpp.so
  输入头类型：0
  点击 "获取模块基址" → 返回 0x7000000000
  ```

- **指针跳转**：
  ```
  输入地址：0x7000001234
  输入跳转次数：3
  点击 "跳转" → 返回最终地址
  ```

---

## 🔬 技术细节

### 内存类型映射

| 类型 | C/C++ 类型 | Java/Kotlin 类型 | 字节数 |
|------|------------|------------------|--------|
| BYTE | `int8_t` | `byte` | 1 |
| WORD | `int16_t` | `short` | 2 |
| DWORD | `int32_t` | `int` | 4 |
| QWORD | `int64_t` | `long` | 8 |
| FLOAT | `float` | `float` | 4 |
| DOUBLE | `double` | `double` | 8 |

**Kotlin 变量对应关系**：
```kotlin
class MainActivity : AppCompatActivity() {
    private var coins: Int = 100        // → DWORD
    private var score: Long = 999999L   // → QWORD
    private var health: Float = 100.0f  // → FLOAT
    private var position: Double = 1.5  // → DOUBLE
}
```

### 内存区域说明

| 区域 ID | 名称 | 说明 | 典型用途 |
|---------|------|------|----------|
| `RANGE_ALL` | 全部内存 | 扫描所有可读内存 | 首次搜索 |
| `RANGE_JAVA_HEAP` | Java 堆 | Dalvik/ART 虚拟机堆 | Java/Kotlin 对象 |
| `RANGE_C_HEAP` | C++ 堆 | `malloc/new` 分配的内存 | Native 对象 |
| `RANGE_ANONYMOUS` | 匿名内存 | 未映射到文件的内存 | 动态分配 |
| `RANGE_STACK` | 栈内存 | 线程栈 | 局部变量 |
| `RANGE_CODE_APP` | 应用代码 | APK 中的 DEX/SO | 静态数据 |
| `RANGE_ASHMEM` | 共享内存 | Android 共享内存 | Binder 传输 |

### DEX 注入细节

**为什么需要注入 DEX？**
- so 库需要 Java 层服务来管理（HostService、CommandService）
- AIDL 接口需要在 Java 层实现
- 冻结功能需要 Java 线程

**DEX 命名规则**：
```
原 APK：
  classes.dex   (主 DEX)
  classes2.dex  (分包 DEX)

注入后：
  classes.dex   (主 DEX，不变)
  classes2.dex  (分包 DEX，不变)
  classes3.dex  (注入的 injector.dex)
```

**类加载**：
- Android 系统自动加载所有 `classes*.dex`
- 无需手动 `DexClassLoader`

### Manifest 修改细节

**关键属性**：
```xml
<!-- 允许调试（某些游戏检测此属性，设为 false 可绕过） -->
<application android:debuggable="false">

<!-- 强制提取 so 库（Android 6.0+ 默认不解压，会导致 so 加载失败） -->
<application android:extractNativeLibs="true">

<!-- 允许安装测试包（某些设备限制安装 isTestOnly=true 的 APK） -->
<application android:isTestOnly="false">
```

**服务配置**：
```xml
<!-- AIDL 服务：独立进程 + 导出 + Intent Filter -->
<service
    android:name="com.bytecat.algui.service.CommandService"
    android:process=":aidl"
    android:exported="true">
    <intent-filter>
        <action android:name="com.jimo.api.CommandService" />
    </intent-filter>
</service>

<!-- 主进程服务：不导出（仅内部访问） -->
<service
    android:name="com.bytecat.algui.service.HostService"
    android:exported="false" />
```

### APK 签名

使用 `apksig` 库（Android 官方签名工具）：
```java
ApkSigner.SignerConfig signerConfig = new ApkSigner.SignerConfig.Builder(
    "CERT",
    privateKey,
    List.of(certificate)
).build();

new ApkSigner.Builder(List.of(signerConfig))
    .setInputApk(unsignedApk)
    .setOutputApk(signedApk)
    .setV1SigningEnabled(true)  // JAR 签名（兼容旧设备）
    .setV2SigningEnabled(true)  // APK 签名 v2
    .build()
    .sign();
```

---

## ⚠️ 注意事项

### 兼容性

- **最低 Android 版本**：Android 7.0 (API 24)
- **推荐 Android 版本**：Android 10+ (API 29+)
- **架构支持**：arm64-v8a、armeabi-v7a、x86、x86_64

### 限制

1. **SELinux 限制**
   - 部分设备（如小米、华为）默认阻止 `/proc/self/mem` 访问
   - 项目已实现 fallback 到 `process_vm_readv/writev`

2. **搜索结果限制**
   - 最多返回 20000 个地址（防止 UI 卡顿 / Binder 事务过大）
   - 最多扫描 256MB 内存（防止耗时过长）

3. **Binder 事务限制**
   - 单次 AIDL 调用最多传输 1MB 数据
   - 搜索结果过多时只显示前 20 条预览

4. **目标应用限制**
   - 某些应用有完整性校验（检测 APK 签名 / DEX 哈希）
   - 某些游戏有反调试（检测 `debuggable` 属性）

### 安全建议

- **仅用于学习研究**：请勿用于破解商业应用/游戏
- **隐私保护**：注入的服务运行在目标应用进程，可访问应用内存
- **签名验证**：注入后 APK 签名会改变，部分应用可能拒绝运行

---

## ❓ 常见问题

### 1. 注入后安装失败？

**错误**：`INSTALL_FAILED_TEST_ONLY`

**解决**：
```bash
adb install -t output.apk
# 或在代码中设置 android:isTestOnly="false"（已实现）
```

### 2. 连接 AIDL 失败？

**可能原因**：
- 目标应用未启动（先打开目标 APP）
- 服务未正确注入（检查 Manifest 是否有 CommandService）
- 包名不匹配（检查选择的包名是否正确）

**调试**：
```bash
# 查看目标应用是否有 :aidl 进程
adb shell ps | grep <包名>

# 查看服务是否注册
adb shell dumpsys activity services | grep CommandService
```

### 3. 内存搜索返回空数组？

**可能原因**：
- 搜索值不存在（确认游戏中的值）
- 数据类型错误（Java `int` 应搜索 DWORD）
- 内存区域错误（尝试搜索 "全部内存"）
- SELinux 限制（已自动 fallback，查看 logcat 确认）

**调试**：
```bash
# 查看 native 日志
adb logcat | grep "emmmmmmmmm"

# 查看是否触发 fallback
adb logcat | grep "fallback"
```

### 4. 内存修改返回 -1？

**可能原因**：
- 地址无效（已被释放或权限不足）
- 页保护（只读页，已尝试 `mprotect` 修改权限）
- SELinux 限制（查看 logcat）

**解决**：
- 尝试 "安全写入模式"（`setIsSecureWrites(true)`，会先读取验证）

### 5. 冻结功能不生效？

**可能原因**：
- 未启动冻结（点击 "启动冻结"）
- 冻结延迟过长（默认 100ms，可调整）
- 目标应用修改频率更高（尝试减小延迟到 10ms）

**调试**：
```bash
# 查看冻结线程是否运行
adb logcat | grep "FreezeThread"
```

### 6. 某些游戏闪退？

**可能原因**：
- 完整性校验（检测 APK 签名变化）
- 反调试（检测 `debuggable` 属性）
- 反注入（检测注入的 DEX/SO）

**尝试**：
- 设置 `android:debuggable="false"`（已实现）
- 移除不必要的权限
- 研究目标应用的保护机制

---

## 📜 许可证

本项目仅供学习研究使用，请勿用于非法用途。

---

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

---

## 📧 联系方式

如有问题或建议，欢迎联系。

---

**最后更新**：2026-01-15
