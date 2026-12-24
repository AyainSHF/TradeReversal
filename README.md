# 智者之袍（Robe of the Wise）

Minecraft **1.21.1** · **NeoForge** · Java 21 · **Curios API** 胸饰栏

> 当前版本：**0.1.1，可运行的功能实现**。<br>
> 模组 ID：`tradereversal` · 物品 ID：`tradereversal:trade_reversal_brooch`（沿用内部 ID）

> 0.1.1：物品更名为“智者之袍 / Robe of the Wise”，图标改为参考傻子村民服装配色的绿色长袍；悬停说明精简为一句“反转村民交易内容” / “Reverses villager trade contents.”。内部注册 ID 与玩法规则不变。

![双投入交易取走第一批后，输出栏显示第二批书](docs/screenshots/two-stage-output.png)

![智者之袍的物品提示：名称、body 栏位与单行说明](docs/screenshots/wise-robe-tooltip-zh_cn.png)

## 功能

- 一件 Curios **胸饰（`body`）**栏长袍：**智者之袍**。图标为参考傻子村民服装配色的绿色长袍，悬停说明只有一句“反转村民交易内容” / “Reverses villager trade contents.”。本模组为玩家提供标准 `body` 栏位，物品同时加入 `curios:body` 标签。
- 佩戴者在与**普通村民、流浪商人**，以及仍通过原版 `Merchant`／`MerchantOffer` 交易菜单成交的其他模组商人交易时，看到并完成反向交易。
- 效果按玩家、按菜单生效，不写回商人的原交易表；未佩戴者继续使用原版菜单。卸下或换上饰品后，旧菜单失效，重新打开即按当前佩戴状态显示。
- 当前服务端的**最终正常交易**是反转依据：原版声望、需求、英雄效果，以及其他模组实际反映在最终交易上的结果和数量调整都包括在内。反向报价不会再次套用同一轮折扣。
- **单投入交易**：支付原最终结果，获得原最终支付项。
- **双投入交易**：支付原最终结果，先显示第一项原支付物；**取走第一批即完成一次原交易**（扣款、消耗一次使用次数、给村民经验）；输出栏随后显示第二项。取走第二批不再扣款、不再消耗次数或经验。
- 原交易的两次支付项都原样保留，包括数量、顺序和**完整数据组件／NBT**。反向支付要求与原结果严格一致，同名不同数据或只差物品 ID 的物品不会被当作付款。
- 取走第一批后，若关闭界面、取下长袍、走远、死亡、重连或商人消失，余下已付款产出会保存到玩家的待领取记录，并在可交付时自动进入物品栏（放不下则掉落），不会丢第二批。
- 使用 Curios 标准 `body` 栏位，不修改 Curios 的界面布局。

### 反转示例

| 原最终交易（未佩戴） | 佩戴后的反向交易 |
| --- | --- |
| 24 个胡萝卜 → 1 个绿宝石 | 1 个绿宝石 → 24 个胡萝卜 |
| 5 个绿宝石 + 1 本书 → 1 本附魔书（或任意书） | 支付 1 本对应的原结果书 → 先得 5 个绿宝石，取走后显示 1 本书 |

第二行在示例数据中只是普通书，用于端到端验证两次交付；带附魔和自定义数据的原结果同样按完整物品堆支付和返还。

### 适用范围

- 商人必须仍走原版商人菜单与最终结算路径。完全替换交易界面或绕过原版商人流程的独立交易系统不在兼容范围内。
- 本实现把一条原最终交易的“一个结果物品堆”作为手中唯一新支付项，并把原的一到两个支付堆依次返还。具有多个结果物品堆或没有结果物品堆的异常/非原版形状报价无法这样严格反转；若某商人含这种报价，会打开普通原版菜单而不冒险近似反转。
- 原版村民和流浪商人同一时间只允许一个玩家处于交易界面；因此“两个玩家同时开着同一原版村民”在游戏中不会发生。实现仍按玩家会话保存状态；依次交易，以及其他允许并发打开的兼容商人，看到的是各自基于自己最终报价的视图。

## 获取方式

### 刷扫沙漠神殿的可疑的沙子

全局战利品修饰器 `tradereversal:desert_pyramid_brooch` 只匹配战利品表 `minecraft:archaeology/desert_pyramid`（沙漠神殿可疑的沙子），在原有战利品之外以 **10%** 的独立概率额外产出一件智者之袍。它不会改原版战利品表，也不会从沙漠水井等其他考古战利品表产出。

### 与 Artifacts 的联动配方

安装了 **Artifacts** 时，可合成智者之袍。配方沿用皮革胸甲形制，只把正中间一格皮革替换为 `artifacts:villager_hat`：

```text
皮  ·  皮
皮 帽 皮
皮 皮 皮
```

- `皮` = `minecraft:leather`
- `帽` = `artifacts:villager_hat`
- 产物 = 1 个 `tradereversal:trade_reversal_brooch`
- 配方带 `neoforge:mod_loaded("artifacts")` 条件；未安装 Artifacts 时配方被跳过，模组本身和饰品其他获取方式仍可使用。Curios 仍是必需前置，Artifacts 只影响这一个联动配方。

## 版本与依赖

| 项目 | 版本 |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.268 |
| Curios API（必需） | 9.6.1+1.21.1 |
| Artifacts（可选玩法，仅联动配方） | 13.2.5 |
| Java | 21（本机 Zulu JDK 21.0.13.1） |
| Gradle Wrapper | 9.2.1 |
| ModDevGradle | 2.0.151 |
| Parchment | 1.21.1 / 2024.11.17 |

成品模组不内嵌 Curios 或 Artifacts。开发运行通过 `localRuntime` 额外加载 Artifacts 13.2.5（以及它带入的 ExpandAbility 12.0.0）来验证联动配方，但不会把它们写成发布依赖或打进模组 JAR。

## 构建和运行

本机 Java 不在 PATH 中。`tools/gradle.cmd` 在 `JAVA_HOME` 不可用时，会从 `D:\JAVA` 下寻找 Zulu 21。

```powershell
# 编译、运行 JUnit、打包
.\tools\gradle.cmd build --no-daemon

# 真实服务器世界中的 6 个 GameTest（交易、两阶段产出、余额、概率）
.\tools\gradle.cmd runGameTestServer --no-daemon

# 开发客户端（自动加载 Curios 与 Artifacts）
.\tools\gradle.cmd runClient --no-daemon

# 开发专用服务器
.\tools\gradle.cmd runServer --no-daemon

# 手动验证用的快速进入世界（世界需已存在于 run/saves）
.\tools\gradle.cmd runClient --no-daemon -PquickPlayWorld=ReversalManual
```

首次构建会下载 Gradle、Minecraft／NeoForge 构件并运行 NeoForm 反编译与重编译，耗时数分钟。运行目录为 `run/`，构建产物在 `build/libs/tradereversal-0.1.1.jar`。

## 下载源说明

当前网络无法直连 `maven.neoforged.net`。构建配置会重写 ModDevGradle 自动加入的仓库，无需另外传 init script：

- **NeoForge Releases 主源**：BMCLAPI 的稳定镜像入口 `https://mirror.nyist.edu.cn/bmclapi/`。  
  直接用 `bmclapi2.bangbang93.com/maven/` 曾跳转到不可达的 USTC 节点；固定到南阳理工的 BMCLAPI 镜像端点后稳定下载。
- **BMCLAPI 缺失的构件**：回退到 `https://neoforged.forgecdn.net/releases/`（例如 NeoForm Runtime）。
- **Minecraft 依赖 BOM**：`net.neoforged:minecraft-dependencies:1.21.1` 从 ForgeCDN 的 `mojang-meta` 获取。
- **Curios**：来自官方 Maven `https://maven.theillusivec4.top/`。
- **Artifacts（仅开发运行）**：来自 Modrinth Maven `https://api.modrinth.com/maven`。
- Minecraft 本体、资源索引和 Mojang 官方库仍从 Mojang／Minecraft 官方地址下载。

仓库与依赖配置见 [build.gradle](build.gradle)。

## 实现概览

- `registry/ModRegistries` 注册物品、战利品修饰器类型和玩家数据附件。
- `trade/TradeInversion` 把最终正常交易反向并拆分合法堆叠批次；`ItemStackRules` 做完整组件和数量比较。
- `trade/ServerReversalMenu` 是只给佩戴者使用的服务端菜单子类。客户端仍使用原版 `MerchantScreen` 和 `MerchantMenu`；本模组通过原版交易界面的同步协议发送按玩家计算的反向报价。
- 原版 `MerchantOffer` 的最终 `getCostA()`、`getCostB()`、`assemble()` 被用来生成报价，因此声望/英雄折扣、需求变化和通过这套最终交易路径生效的模组修改会自然进入反转依据。
- 待领取产出保存在 `tradereversal:pending_payout` 玩家 Attachment 中（完整 `ItemStack` 编解码，`copyOnDeath`）；菜单关闭或玩家重新上线但未处于有效领取界面时自动交付。
- 两处范围很小的 Mixin：`Merchant#openTradingScreen` 在服务端为佩戴者打开反转菜单；`ServerPlayer#sendMerchantOffers` 把原版补货/推送重定向为佩戴者视图。客户端 `MerchantContainerClientMixin` 只负责让已经付款的第二批在客户端不被原版结果重算清掉。
- 战利品：`AddItemWithChanceLootModifier` 使用独立概率追加物品；JSON 条件限定只作用于沙漠神殿考古表。
- 数据文件：物品模型/图标/中英文、Curios 槽位与物品标签、10% 全局战利品修饰器、Artifacts 条件配方。

## 验证结果

2026-12-24 在本机完成：

- **JUnit：8 个测试通过，0 失败。** 其中 6 个为反转数量、顺序、大堆叠拆分、完整组件匹配等规则测试；2 个在 NeoForge 数据包加载服务器中确认物品、战利品修饰器类型和 Artifacts 条件配方。
- **GameTest：6 个通过，0 失败。** 覆盖单投入反转与恢复；双投入最终折扣＋NBT＋两阶段产出；关闭/取下饰品后的第二批交付；切换交易不复制付款；非佩戴者使用原版菜单；5000 次沙漠神殿表采样约 10% 且沙漠水井表不产出。
- **0.1.1 外观与本地化实机复核**：在开发客户端中确认绿色长袍图标、中文名称“智者之袍”与单行说明“反转村民交易内容”，以及英文名称“Robe of the Wise”与单行说明“Reverses villager trade contents.”；并重走双投入取走第一批后的两阶段界面，更新截图。开发客户端已正常保存退出。
- **真实客户端手动验证（含最终构建复核）**：原版风格交易界面出现 `1 绿宝石 ↔ 24 胡萝卜` 与 `附魔书 → 5 绿宝石 / 书`；单投入可连续成交两次且每次只扣 1 绿宝石；从单投入切到双投入后背包只有一个 62 绿宝石付款堆；取走双投入第一批后无需重开界面，输出栏显示第二批书；取走第二批后交易结清。最终物品计数为绿宝石 69（初始 64 + 产出 5）、书 4（初始 3 + 产出 1）。取下长袍后同一村民恢复原方向显示。移除诊断代码并重新构建后，再次在本机客户端确认两批产出显示正常。验证用开发客户端已停止。
- **构建**：`clean build runGameTestServer` 成功，产物 `build/libs/tradereversal-0.1.1.jar`；客户端启动日志确认加载 Minecraft 1.21.1、NeoForge 21.1.268、Curios 9.6.1、Artifacts 13.2.5 与本模组。
- 手动测试用的世界、数据包、截图中间文件位于 `run/`，被 `.gitignore` 忽略；最终截图已复制到 [docs/screenshots/two-stage-output.png](docs/screenshots/two-stage-output.png)、[docs/screenshots/wise-robe-tooltip-zh_cn.png](docs/screenshots/wise-robe-tooltip-zh_cn.png) 与 [docs/screenshots/wise-robe-tooltip.png](docs/screenshots/wise-robe-tooltip.png)。

## 已知边界与后续

- 未承诺兼容完全替换商人交易界面的模组；未提供跨版本移植。
- 没有自定义可视化配置；当前规则固定为第一版行为。Curios 的槽位数量由玩家/整合包配置决定，但饰品自身会在玩家数据中提供至少一个标准 `body` 槽位分配。
- `mod_license` 仍是占位值 `All Rights Reserved`，发布前应确定正式许可证。[TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt) 保留自官方 MDK 的模板许可声明，不等同于本模组代码许可证。
