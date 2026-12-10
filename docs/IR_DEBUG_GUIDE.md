# 红外编码调试说明

本文件说明 IR Remote Lab 中红外协议、时序参数、位序、RAW、Pronto HEX 与 Flipper IR 的处理方式，以及如何安全地在 HDT22GFR 上做实验。

## 1. 红外发射基础

应用使用 Android `ConsumerIrManager`：

```java
ConsumerIrManager ir = (ConsumerIrManager) context.getSystemService(Context.CONSUMER_IR_SERVICE);
if (ir != null && ir.hasIrEmitter()) {
    ir.transmit(frequencyHz, patternUs);
}
```

`patternUs` 是交替的 **Mark（载波开启）** 与 **Space（载波关闭）** 时长，单位微秒。最后一项通常是结束 Mark。

系统 API 返回成功只表示请求已交给红外驱动，不代表：

- 目标电器收到了信号；
- 信号协议正确；
- 地址/指令适用于该型号；
- 电器执行了功能。

## 2. NEC 默认时序

| 参数 | 默认值 |
|---|---:|
| Header Mark | 9000 μs |
| Header Space | 4500 μs |
| Bit Mark | 560 μs |
| Bit 0 Space | 565 μs |
| Bit 1 Space | 1690 μs |
| Stop Mark | 560 μs |
| 位序 | 每字节 LSB First |
| 载波 | 38000 Hz |

标准 NEC 32 位帧由四个字节组成：

```text
地址, 地址反码, 指令, 指令反码
```

例如地址 `0x01`、指令 `0x03`：

```text
01 FE 03 FC
```

生成的 RAW 长度为：

```text
2（引导）+ 32×2（数据）+ 1（结束）= 67
```

Candidate 01 的完整 RAW 总时长为 **68060 μs**。

## 3. Extended NEC

Extended NEC 使用 16 位地址，低字节先发送，地址**不做反码**：

```text
地址低字节, 地址高字节, 指令, 指令反码
```

例如 `address=0x1234`、`command=0x56`：

```text
34 12 56 A9
```

应用在反向解析时，如果地址反码校验失败且第二字节不是第一字节的反码，会提示“可能是 Extended NEC 或自定义协议”。

## 4. NEC-like 48 位

部分厂商在标准 NEC 后附加重复的指令/反码字节。例如 Candidate 02：

```text
01 FE 03 FC 03 FC
```

该帧共 48 bit：

```text
2 + 48×2 + 1 = 99 个脉冲
```

默认时序仍按 NEC 处理，但应用不会把它宣称为标准 NEC。总时长 **95060 μs**。

## 5. 位序

- `LSB_FIRST`：每个字节先发 bit 0，再发 bit 7，是 NEC 的惯例。
- `MSB_FIRST`：每个字节先发 bit 7。

位序错误会造成 HEX 看起来正确、实际完全无法被设备识别，因此调试时不要随意切换。应用的反向解析器按 NEC 惯例（LSB First）解释 RAW。

## 6. 载波频率

默认 38000 Hz。快捷选项：

- 36000 Hz
- 38000 Hz
- 40000 Hz
- 56000 Hz

发射前会检查手机 `getCarrierFrequencies()` 报告的范围。若手机不报告范围，应用允许 30–60 kHz 保守区间并捕获系统异常；这属于兼容处理，不代表该频率一定被硬件支持。

候选码的 38 kHz 是**推定值**，`frequencyVerified=false`。36/40 kHz 只是人工试验频点。

## 7. RAW 规则

- 使用空格、逗号、分号或换行分隔
- 每个值必须是正整数微秒
- 不允许 0 或负数
- 应用限制最多 2048 个元素、总时长不超过 2000 ms
- 偶数长度会给出警告（最后一项通常是结束 Mark）
- 无法解析为 NEC 的 RAW 仍可保存为“待研究”编码

## 8. RAW → NEC 反向解析

解析流程：

1. 检查 Header Mark 是否在约 6500–11500 μs
2. 检查 Header Space 是否在约 3200–5800 μs
3. 每对 Mark/Space：
   - Mark 必须在约 250–1000 μs
   - Space > 1000 μs 判为 1，否则判为 0
4. 检查结束 Mark
5. 位数必须为 8 的整数倍
6. 按 LSB First 重组字节

输出：

- 位数与 HEX
- 地址（标准 NEC 或 16 位扩展地址）
- 地址反码是否有效
- 指令与指令反码是否有效
- 自定义长度/扩展帧警告

校验失败会明确显示，但不会阻止保存原始 RAW。逆向解析属于“可能性判断”，不是协议鉴定。

## 9. Pronto HEX

Pronto 0000 格式：

```text
0000 FFFF NNNN MMMM <burst pair 1> <burst pair 2>
```

- `FFFF` 是频率码字
- 载波频率 = `1,000,000 / (FFFF × 0.241246)` Hz
- 每个时长 = 码字 × 载波周期（微秒）
- `NNNN` / `MMMM` 是两段 burst 的 pair 数

示例：

```text
0000 006D 0004 0000 0156 00AB 0015 0041 0015 0015 0015 0041
```

- `006D` → 约 38029 Hz
- `0156` → 约 8993 μs
- `00AB` → 约 4497 μs
- `0015` → 约 552 μs
- `0041` → 约 1709 μs

应用会使用 Pronto 内嵌频率覆盖输入框频率。不是所有 Pronto 数据都能反向识别为 NEC；应用不会强行按 NEC 解释。

## 10. Flipper IR

支持：

```text
name: Power
type: raw
frequency: 38000
data: 9000 4500 560 1690 ...
```

```text
name: Power
type: parsed
protocol: NEC
address: 01 00 00 00
command: 03 00 00 00
frequency: 38000
```

处理规则：

- RAW 完整保留
- NEC / NECext 按其真实地址宽度生成
- 其他 parsed 协议如果带 RAW `data`，按 RAW 导入并备注原协议
- 其他 parsed 协议若无 RAW，明确拒绝，不会降级成 NEC
- 未提供频率时默认 38000 Hz，但标记为未验证

## 11. 调试工作流建议

1. 先复制或记录原始遥控器的 HEX/RAW/Pronto（如已有）。
2. 在调试页选择协议，填入数据。
3. 点击“生成红外编码”，检查波形、脉冲数、总时长。
4. 检查手机硬件是否支持该频率。
5. 对准设备，单次发射，观察 5–10 秒。
6. 在候选匹配页记录人工观察结果；不要在调试页反复连发。
7. 只有真机确认功能可靠后才标记已验证。
8. 未确认的 RAW 保存为“待研究”，不要写成“已适配”。

## 12. 常见问题

| 现象 | 可能原因 |
|---|---|
| 系统提示发射成功但设备无反应 | 协议/地址/指令错误、频率错误、距离/角度不对、设备不支持 |
| 点击测试按钮无反应 | 手机无红外、频率不支持、未完成绑定；应用会给出提示 |
| NEC 反码校验失败 | Extended NEC、厂商自定义帧、位序错误、RAW 噪声 |
| 48 位帧被当成 32 位 | 使用了只接受 32 位的工具；本应用允许自定义位数 |
| Pronto 导入失败 | 类型不是 0000/0100、码字不足、频率码字为 0、数据长度不匹配 |
| Flipper parsed 无法导入 | 应用暂不实现该协议；请从 Flipper 导出 RAW |

## 13. 安全限制

- 不提供自动扫描
- 不提供全地址/全指令枚举
- 不提供后台定时发射
- 不提供无人值守连续测试
- 2200W 设备测试必须有人在场，注意电源、插座、通风和周围可燃物
