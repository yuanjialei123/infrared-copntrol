# 第三方码库来源与许可证

本应用内置的数据仅包含需求方明确给出的两组 IRext 美的风扇候选电源码。没有抓取、重新分发或内置完整的 Manuals+、Flipper-IRDB 或其他第三方数据库。

## 1. IRext Offline Database

- 项目：<https://github.com/irext/database>
- 相关项目：<https://github.com/irext/core>
- 许可证：MIT License
- 用途：内置两条候选编码的来源标注；Profile 9476 / 9686
- 内置候选码：
  - Candidate 01：Profile 9476，NEC 32 bit，`01 FE 03 FC`
  - Candidate 02：Profile 9686，NEC-like 48 bit，`01 FE 03 FC 03 FC`
- 状态：未验证是否适用于 HDT22GFR；38 kHz 为推定值

MIT License 文本：

```text
MIT License

Copyright (c) 2019 IRext

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## 2. Manuals+ IRDB 导出格式

- 来源示例（原始需求给出）：
  - Candidate 01 命令 JSON：<https://manuals.plus/devices/irdb/export/command/e32fcc936c0ad71981bcc9c2a10368ce8ef9e492d43398cc4bec2b6f5f9c1908/0d4b25e7ad57a26dadb40816305f649f/json>
  - Candidate 02 命令 JSON：<https://manuals.plus/devices/irdb/export/command/38884d62a2b8cc17e1ba797b7681499405ca2c85607c4d3ad4340bbf5c8db7b0/3b6d3a806f0f42113737be5aff826d0c/json>
  - 美的风扇合集：<https://manuals.plus/devices/irdb/export/remote/irext-mainland-midea-fans/json>
- 尝试结果：Manuals+ 对自动访问返回 HTTP 403；未获得完整 84 条记录，因此**没有编造或补全数据**。
- 应用仅实现对该类 JSON 的导入兼容（`commands`、`timings_us`、`carrier_hz`、`source` 等字段），不重新分发完整 Manuals+ 数据库。
- 用户导入的 Manuals+ 文件，其版权和许可仍归原数据提供方；用户应自行确认使用权限。

## 3. Flipper-IRDB

- 项目：<https://github.com/Lucaslhm/Flipper-IRDB>
- 许可证：GNU General Public License v3.0（仓库声明）
- 用途：仅实现 `.ir` 文件格式兼容，便于用户导入自己合法持有的 Flipper IR 文件
- 本应用不包含 Flipper-IRDB 的数据文件，也不是 Flipper-IRDB 的衍生作品
- 用户导入的 `.ir` 文件，其许可证由文件来源决定；应用会标注“用户导入文件，许可证未声明”

## 4. probonopd/irdb

- 项目：<https://github.com/probonopd/irdb>
- 用途：协议资料与格式参考
- 本应用未复制其数据库内容

## 5. IRremote / IRremoteESP8266

- <https://github.com/Arduino-IRremote/Arduino-IRremote>
- <https://github.com/crankyoldgit/IRremoteESP8266>
- 用途：NEC/Pronto 等公开协议知识参考
- 本应用未复制其源代码；NEC 时序属于公开的红外协议常识

## 6. AndroidX / Material Components / Gson

- AndroidX（Apache License 2.0）：<https://developer.android.com/jetpack/androidx>
- Material Components for Android（Apache License 2.0）：<https://github.com/material-components/material-components-android>
- Gson（Apache License 2.0）：<https://github.com/google/gson>

这些依赖通过 Gradle 以二进制依赖形式引入，其许可证文本随 AAR/JAR 元数据提供。

## 7. 免责声明

第三方数据可能包含错误、过时或不适用于目标设备的编码。所有内置候选码均保持“未验证”状态，用户必须在 HDT22GFR 真机上自行测试并承担使用风险。应用不隶属于美的、IRext、Manuals+ 或 Flipper。
