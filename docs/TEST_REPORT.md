# 构建与测试报告

生成时间：2026-12-10（Asia/Shanghai）  
项目：IR Remote Lab / 红外遥控实验室  
工作目录：`D:\code\Infrared-control`

## 1. 构建环境

| 项目 | 值 |
|---|---|
| OS | Windows 11 |
| JDK | Temurin 17.0.21.1（项目内便携工具链） |
| Gradle | 8.7（Wrapper） |
| Android Gradle Plugin | 8.5.0 |
| compileSdk / targetSdk | 34 / 34 |
| minSdk | 26 |
| Build Tools | 34.0.0 |
| Android SDK Platform | android-34 |
| 构建模式 | Debug |

## 2. 执行命令

```bat
gradlew.bat testDebugUnitTest
gradlew.bat assembleDebug
gradlew.bat lintDebug
```

## 3. 单元测试结果

```text
BUILD SUCCESSFUL
32 tests, 0 failures, 0 errors, 0 skipped
```

| 测试类 | 测试数 | 失败 | 错误 |
|---|---:|---:|---:|
| `ImportersTest` | 6 | 0 | 0 |
| `CandidateDataTest` | 1 | 0 | 0 |
| `CodeDeduplicatorTest` | 4 | 0 | 0 |
| `NecEncodingTest` | 11 | 0 | 0 |
| `ProntoEncodingTest` | 3 | 0 | 0 |
| `ValidationTest` | 7 | 0 | 0 |
| **合计** | **32** | **0** | **0** |

测试覆盖：

1. 标准 NEC 编码生成（67 脉冲、默认时序）
2. Extended NEC（16 位地址、反码行为）
3. NEC-like 48 位编码（99 脉冲）
4. HEX 低位优先转换及 MSB/LSB 区别
5. RAW 数据校验（空、0、负数、过长）
6. 指令反码校验与警告
7. Pronto HEX 频率/时长转换
8. 本应用 JSON 码库导入
9. Manuals+ 风格 JSON 导入
10. Flipper RAW 与 parsed NEC 导入
11. 不支持协议不会被静默当作 NEC
12. 候选编码去重
13. 非法载波频率检测
14. 无红外硬件兼容处理
15. 内置候选码与规格逐脉冲比对（67 / 99，68060 / 95060 μs）
16. 重复帧与间隔
17. 自定义位序/位数

测试结果 XML：

```
app/build/test-results/testDebugUnitTest/
```

HTML 报告：

```
app/build/reports/tests/testDebugUnitTest/index.html
```

## 4. APK 构建结果

```text
BUILD SUCCESSFUL
```

| 项目 | 值 |
|---|---|
| 文件 | `app/build/outputs/apk/debug/app-debug.apk` |
| 交付副本 | `dist/IR-Remote-Lab-v1.0.0-debug.apk` |
| SHA-256 | `16726F480CC46134480C12D34C0436A42F9F7A55429738FFFE011EAA73735BE1` |
| 大小 | 6,385,582 bytes（约 6.1 MiB） |
| 包名 | `com.irremotelab.app` |
| versionCode | 1 |
| versionName | 1.0.0-debug |
| minSdk | 26 |
| targetSdk | 34 |
| 启动 Activity | `com.irremotelab.app.MainActivity` |
| TRANSMIT_IR | 已声明 |
| consumerir 硬件 | `required=false` |
| 签名 | 项目内 debug.keystore |

用 `aapt dump badging` 实际检查 APK：

```text
package: name='com.irremotelab.app' versionCode='1' versionName='1.0.0-debug'
sdkVersion:'26'
targetSdkVersion:'34'
uses-permission: name='android.permission.TRANSMIT_IR'
uses-feature-not-required: name='android.hardware.consumerir'
launchable-activity: name='com.irremotelab.app.MainActivity'
```

## 5. Lint

```text
0 errors, 238 warnings
```

Lint 无错误。警告主要为：

- 依赖存在更新版本
- 部分中文文案直接写在布局/Java 中，未全部抽取到 `strings.xml`
- 部分视觉/国际化建议

未使用 lint baseline 隐藏任何错误。

## 6. 未能在本环境验证的项目

- 真实红外发射：构建机没有红外发射器；用户已在本机 Android 手机上成功安装并打开 APK，但 `ConsumerIrManager` 的真实发射、角度、距离和 HDT22GFR 响应仍需现场测试。
- 真机启动：**用户确认 APK 已安装并成功打开**；模拟器启动验证因本机临时目录权限限制未完成，未作为验收依据。
- HDT22GFR 功能适配：无原装遥控器协议数据，内置两条候选码均保持未验证。

## 7. 结论

- 项目可编译、可安装（Debug APK 已生成）。
- 单元测试全部通过。
- 核心业务逻辑已接入：`ConsumerIrManager`、Room 持久化、候选码测试记录、按键绑定、协议编码/解码、导入导出。
- 红外发射与 HDT22GFR 适配状态必须由真机测试确认，当前不得声称已适配。
