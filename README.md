# 红外遥控实验室（IR Remote Lab）

面向 **美的 HDT22GFR 欧式快热炉（2200W）** 的 Android 原生红外遥控与编码实验工具。项目同时提供通用红外调试、候选码匹配、Room 本地码库和自定义遥控器，便于在真实编码尚未确认时持续验证、导入和替换，而不是把未经验证的数据写死成“已适配”。

> **重要：** 内置的 Midea Candidate 01 / 02 来自 IRext 的美的**风扇类** Profile，均标记为**未验证**。本应用没有确认它们适用于 HDT22GFR，也不会自动把它们当作原装遥控器编码。38 kHz 是推定载波，36/40 kHz 仅用于现场手动测试。

## 当前交付

- 完整 Android Studio / Gradle 项目，包名 `com.irremotelab.app`
- Java 17、Android 原生、Material Design 3、XML Layout
- 最低 Android 8.0（API 26），targetSdk / compileSdk 34
- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`
- 便于直接取用的 APK 副本：`dist/IR-Remote-Lab-v1.0.0-debug.apk`
- SHA-256：`16726F480CC46134480C12D34C0436A42F9F7A55429738FFFE011EAA73735BE1`
- 32 个 JVM 单元测试全部通过
- 构建与测试命令均在本机执行成功，详见 [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md)
- 使用说明：[`README.md`](README.md)
- 编码调试说明：[`docs/IR_DEBUG_GUIDE.md`](docs/IR_DEBUG_GUIDE.md)
- 第三方来源与许可证：[`docs/THIRD_PARTY_LICENSES.md`](docs/THIRD_PARTY_LICENSES.md)
- HDT22GFR 真机测试指南：[`docs/HDT22GFR_TEST_GUIDE.md`](docs/HDT22GFR_TEST_GUIDE.md)

## 功能一览

### 1. 遥控器首页

- 通过 `ConsumerIrManager.hasIrEmitter()` 检测红外发射能力
- 获取手机品牌、型号与系统版本
- 读取 `getCarrierFrequencies()` 的载波范围，显示最小/最大频率
- 展示当前选中的遥控器配置
- 美的 HDT22GFR 专用遥控面板：电源、温度加/减、档位、定时、ECO、熄屏
- 温度仅允许 **5–35 ℃**，默认 26 ℃，且明确标注“本地估计状态，非设备回传”
- 每个按键独立绑定编码；未绑定按键不会发送任何虚构数据，点击会进入绑定流程
- 长按电源/温度键可重新绑定；其他按键点击或长按均可绑定
- 一键切换遥控器、进入管理、候选匹配、编码调试和测试历史

### 2. 红外硬件与发射安全

- `AndroidManifest.xml` 只申请 `android.permission.TRANSMIT_IR`
- `android.hardware.consumerir` 声明为 `required="false"`，无红外手机仍可管理、生成、导入和导出编码
- 发射前校验：
  - 频率是否在硬件支持的范围内
  - 脉冲数组不能为空
  - 所有脉冲必须为正整数微秒
  - 脉冲数量上限 2048
  - 总时长上限 2000 ms
  - 单脉冲时长上限 1200 ms
- 捕获 `SecurityException`、`IllegalArgumentException` 和其他发射异常
- 所有发射都在后台线程执行，不阻塞 UI
- 明确提示：系统接受发射 **不代表** 目标电器收到或正确执行

### 3. 编码调试

支持：

- NEC
- Extended NEC（16 位地址）
- NEC2
- NEC-like 自定义长度（如 48 bit）
- RAW 原始脉冲
- Pronto HEX
- Flipper IR 文件导入（RAW / parsed NEC / NECext）

参数包括设备地址、指令码、完整 HEX、数据位数、MSB/LSB、载波频率、引导 Mark/Space、Bit 0/1 Mark/Space、结束 Mark、重复帧数与重复间隔。默认值：

| 参数 | 默认值 |
|---|---|
| Header Mark | 9000 μs |
| Header Space | 4500 μs |
| Bit Mark | 560 μs |
| Bit 0 Space | 565 μs |
| Bit 1 Space | 1690 μs |
| Stop Mark | 560 μs |
| 载波频率 | 38000 Hz |
| 位序 | LSB First |

快捷频率：36 / 38 / 40 / 56 kHz。实际发射时，不受当前手机支持的频率会被禁用或拒绝。

调试页还提供：

- HEX → RAW 生成
- RAW → NEC 反向解析（地址反码、Extended NEC、指令反码、32/48 位及自定义长度）
- 波形预览（Mark / Space、引导码、数据位、总时长）
- 生成、发射、保存到码库、复制 HEX/RAW/Java 发射代码、清空、导入文件
- 校验失败时明确说明，但允许保存为待研究的自定义 RAW

### 4. 候选码匹配

- 仅展示 IRext 来源候选码，内置两条：
  - Candidate 01：Profile 9476，NEC 32 bit，`01 FE 03 FC`
  - Candidate 02：Profile 9686，NEC-like 48 bit，`01 FE 03 FC 03 FC`
- 每个候选提供 **36 / 38 / 40 kHz** 三个频点；不支持的频率自动禁用
- 每次点击只发送一组，发射前弹出确认，不实现自动扫描、后台定时或全地址枚举
- 发射后记录六类人工观察结果：完全无反应、蜂鸣器、显示屏、开关机成功、其他功能、暂不确定
- 记录时间、频率、备注并写入 Room
- 匹配成功后允许：
  - 标记为已验证
  - 收藏
  - 绑定到当前遥控器的指定按键
  - 查看同 Profile 其他编码
  - 导出测试结果
- 测试历史支持查看、清空和 JSON 导出

### 5. 自定义遥控器

- 多套遥控器配置；内置 HDT22GFR 配置不可删除，但可复制
- 字段：名称、品牌、型号、设备类型、默认频率、备注
- 按键：名称、图标文字/emoji、颜色、排序、绑定编码
- 按键管理：绑定码库编码、手动输入 HEX/RAW 并绑定、解除绑定、编辑、上移/下移、删除
- 遥控器配置支持复制、JSON 导入和 JSON 导出
- 新建遥控器默认添加电源、温度减、温度加、档位四个未绑定按键

### 6. Room 本地码库

实体：

- `InfraredCode`
- `RemoteProfile`
- `RemoteButton`
- `TestRecord`

`int[]` RAW 数据通过 `IntArrayConverter` 持久化。码库支持搜索（品牌/型号/功能/协议/来源）、验证状态过滤、收藏过滤、详情、发射、绑定、删除、JSON 导入/导出和恢复内置候选码。

### 7. 导入 / 导出

- 本应用统一 JSON schema（`schemaVersion: 1`）
- 兼容 Manuals+ IRDB 风格的 `commands` / `timings_us` / `carrier_hz` / `source` 字段
- Flipper `.ir` 的 `type: raw` 与 `type: parsed`（NEC / NECext；其他 parsed 协议要求 RAW，绝不强行按 NEC 解码）
- Pronto HEX 频率与时长转换：`frequency = 1,000,000 / (word × 0.241246)`，时长 = `word × 周期`
- 没有载波字段时默认建议 38000 Hz，但保留 `frequencyVerified = false`
- 去重：同 HEX + 协议 + 频率，或同频率 + 同 RAW 脉冲

## 环境与构建

已验证环境：

- Windows 11
- Temurin JDK 17（项目内便携工具链）
- Gradle 8.7 Wrapper
- Android SDK Platform 34
- Android Build Tools 34.0.0

通用构建要求：

- JDK 17
- Android SDK Platform 34、Build Tools 34.0.0
- 网络可用（首次下载 Gradle/AndroidX/Material/Room 依赖）

```bash
# Linux / macOS
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

```bat
:: Windows
gradlew.bat testDebugUnitTest
gradlew.bat assembleDebug
```

APK 输出：

```
app/build/outputs/apk/debug/app-debug.apk
```

安装：

```bat
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

应用不需要登录、后端、网络权限或存储权限。文件导入/导出使用系统 Storage Access Framework，不申请广泛存储权限。

## 快速使用

1. 在支持红外的 Android 手机上安装 APK。
2. 首次启动阅读安全声明；首页会显示本机红外能力和载波范围。
3. 在“红外码库”确认内置 Midea Candidate 01/02 存在。
4. 进入“候选编码匹配”，对准 HDT22GFR，先测试 38 kHz；每次只点一次，等待并观察设备。
5. 根据实际现象记录结果。只有真机确认开关机成功后才标记“已验证”。
6. 在候选码“更多操作”中绑定到内置 HDT22GFR 遥控器的电源键。
7. 未验证的候选码即使在系统层发射成功，也不得视为已适配。
8. 温度、档位、定时、ECO、熄屏目前没有经验证的 HDT22GFR 编码，保留为未配置，等待后续导入/测试。

## 项目结构

```text
com.irremotelab.app
├── MainActivity.java
├── IrRemoteLabApp.java
├── data
│   ├── converter/IntArrayConverter
│   ├── dao/{InfraredCodeDao, RemoteProfileDao, RemoteButtonDao, TestRecordDao}
│   ├── database/AppDatabase
│   ├── entity/{InfraredCode, RemoteProfile, RemoteButton, TestRecord, ...}
│   └── repository/IrRepository
├── infrared
│   ├── InfraredManager
│   ├── InfraredEncoder
│   ├── InfraredValidator
│   ├── CodeSignalFactory
│   ├── CodeDeduplicator
│   ├── NecTiming
│   ├── RawUtils / HexUtils
│   └── protocol/{NecEncoder, ExtendedNecEncoder, NecLikeEncoder, ProntoEncoder, NecDecoder}
├── importer
│   ├── JsonCodeImporter
│   ├── JsonCodeExporter
│   ├── ManualsPlusImporter
│   ├── FlipperCodeImporter
│   └── ImportedCode / ImportResult
├── ui
│   ├── remote/{RemoteFragment, RemoteEditActivity, RemoteButtonEditAdapter}
│   ├── debug/{DebugFragment, WaveformView}
│   ├── matching/{MatchingActivity, CandidateAdapter}
│   ├── library/{LibraryFragment, InfraredCodeAdapter}
│   ├── history/{HistoryActivity, HistoryAdapter}
│   ├── settings/SettingsFragment
│   └── common/{IrTransmitter, CodePickerDialog}
├── viewmodel/{LibraryViewModel, HistoryViewModel}
└── utils/{AppPrefs, FileUtils, ThemeUtils, UiUtils}
```

红外编码、校验、解码和导入逻辑不依赖 Activity，可直接在 JVM 上运行单元测试。

## 测试

执行：

```bat
gradlew.bat testDebugUnitTest
```

当前结果：**32 tests, 0 failures**，覆盖：

- 标准 NEC 32 位生成
- Extended NEC 16 位地址
- NEC-like 48 位生成
- HEX ↔ LSB 位序
- RAW 参数校验
- NEC 指令反码校验
- Pronto HEX 频率/时长
- 本应用 JSON 导入
- Manuals+ 风格 JSON 导入
- Flipper RAW 导入
- Flipper parsed NEC 导入
- 不支持协议不得降级成 NEC
- 候选码去重
- 非法载波频率检测
- 无红外硬件兼容
- 内置两条候选码 67/99 个脉冲及 68060/95060 μs 精确校验

详见 [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md)。

## 已知限制

- 没有真机红外硬件，无法在本构建环境验证真实发射距离、角度和美的设备响应。
- 未获得 HDT22GFR 原装遥控器的协议/地址/功能编码。候选码仅来自公开 IRext 美的风扇数据，未验证。
- Manuals+ 下载地址对自动访问返回 HTTP 403；未能取得完整 84 条记录，Profile 9689/9691/9692/9693 等未获得的数据**没有编造**。应用保留完整的离线导入能力。
- 目前没有经验证的 HDT22GFR 温度、档位、定时、ECO、熄屏编码；这些按键默认未配置。
- `ConsumerIrManager` 只表示 Android 已接受发射请求，不代表电器已接收。
- 不同厂商手机可能报告不准确或不完整的载波范围；应用会在无范围时使用 30–60 kHz 保守区间并捕获系统异常。

## 安全声明

HDT22GFR 为 2200W 大功率取暖器。禁止无人值守连续发码、自动扫描、后台定时发射或全地址/全指令暴力枚举。所有候选测试必须由现场用户在设备旁主动触发并观察。

## 数据来源

- IRext Offline Database（MIT）：<https://github.com/irext/database>
- IRext Core（MIT）：<https://github.com/irext/core>
- Manuals+ IRDB 导出格式参考（未重新分发完整数据库）
- Flipper-IRDB（GPL-3.0，仅格式兼容）：<https://github.com/Lucaslhm/Flipper-IRDB>
- probonopd/irdb：<https://github.com/probonopd/irdb>
- AndroidX / Material Components（Apache-2.0）
- Gson（Apache-2.0）

详细版权与许可证文本见 [`docs/THIRD_PARTY_LICENSES.md`](docs/THIRD_PARTY_LICENSES.md)。

## 免责声明

本项目是红外实验工具，不是美的官方产品，也不隶属于美的。内置候选码未经 HDT22GFR 真机验证。使用本工具造成的设备异常、误操作或安全问题由使用者自行承担。
