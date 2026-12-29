# 开发与构建

独立核心位于 `common/src/core/java`，规则回归位于 `common/src/coreTest/java`。`:common:check` 运行核心回归，两端 `checkBundledCore` 核对发行包。`src/mtr3/` 用于三个旧版本，`src/pre119/` 只用于 1.17.1 和 1.18.2。

Minecraft 1.17.1、1.18.2、1.19.4、1.20.1、1.20.4，Gradle 使用 JDK 21，编译与游戏使用 JDK 17，Fabric 为主要开发端。根目录统一管理两端：

| 目录 | 内容 |
| --- | --- |
| common/src/main/java | 门体、红石、编号和车站数据等共有逻辑 |
| common/src/client/java | 两端共用的线路与车站编辑、供电选择、编号快照及门灯材质 |
| fabric/src | Fabric 注册、网络、客户端、Mixin 与测试 |
| forge/src | Forge 注册、网络、客户端和平台专属资源 |
| resources | 共用模型、贴图、语言、数据和公开 ID 清单 |
| gradle | Java 17、共享源码与许可打包约定 |

不建立根目录 src。Fabric 和 Forge 直接打包 resources 中的竖直台阶、横条（上、下）、竖条和竖直楼梯模型，竖直楼梯引用本地父模型 hibarirail:block/vertical_stairs。两端共用带来源声明的形状实现，Fabric 保留竖直台阶和横条按玩家朝向放置的行为。

## 多版本构建

默认目标为 1.20.1 + YMTR；1.20.1 和 1.20.4 可用原版 MTR 4.0.5；1.17.1、1.18.2 和 1.19.4 使用原版 MTR 3.2.2-hotfix-1。每次构建选择一个游戏版本，生成 Fabric 和 Forge 两份包。首次构建 1.18.2 时执行以下命令，下载脚本会校验两份外部依赖的 SHA-512；依赖不随模组打包。

~~~powershell
python scripts/fetch_mtr_3.py
.\gradlew.bat "-Pminecraft_version=1.18.2" build
python scripts/check_extshape_compat.py --legacy
python scripts/check_ymtr_compat.py --legacy
~~~

使用 1.17.1 或 1.19.4 时，在 `fetch_mtr_3.py`、两个检查脚本的 `--legacy` 后传入相应游戏版本，Gradle 的 `-Pminecraft_version` 也使用同一版本。启动任务示例：`runFabric-1.19.4-MTR-3.2.2-hotfix-1` 和 `runForge-1.17.1-MTR-3.2.2-hotfix-1`。Gradle 9.2 使用 JDK 21，编译与游戏运行使用 JDK 17。

以 1.18.2 为例，旧版产物在各加载器的 `build/1.18.2/libs`，文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.18.2-<yyyyMMdd-HHmmss>-MTR3.jar`。日常构建检查所有目标，发布时只打包版本号有变动的组合。由 Stonecutter 0.8.3 管理各版本源码。编辑 common、fabric、forge 的 src 目录，不直接修改 sources/versions 下的生成文件。共用核心由独立的 Architectury common 模块编译。

| 目标 | Fabric | Forge |
| --- | --- | --- |
| 1.17.1 + MTR 3.2.2-hotfix-1 | `runFabric-1.17.1-MTR-3.2.2-hotfix-1` | `runForge-1.17.1-MTR-3.2.2-hotfix-1` |
| 1.18.2 + MTR 3.2.2-hotfix-1 | `runFabric-1.18.2-MTR-3.2.2-hotfix-1` | `runForge-1.18.2-MTR-3.2.2-hotfix-1` |
| 1.19.4 + MTR 3.2.2-hotfix-1 | `runFabric-1.19.4-MTR-3.2.2-hotfix-1` | `runForge-1.19.4-MTR-3.2.2-hotfix-1` |
| 1.20.1 + YMTR 3.6.7.1 | `runFabric-1.20.1-YMTR-3.6.7.1` | `runForge-1.20.1-YMTR-3.6.7.1` |
| 1.20.1 + MTR 4.0.5 | `runFabric-1.20.1-MTR-4.0.5` | `runForge-1.20.1-MTR-4.0.5` |
| 1.20.4 + MTR 4.0.5 | `runFabric-1.20.4-MTR-4.0.5` | `runForge-1.20.4-MTR-4.0.5` |

在 IDEA 的运行配置中选择游戏版本和加载器，例如 `Hibari 1.18.2 + MTR 3.2.2-hotfix-1 - Fabric`。也可以在根目录执行 `.\gradlew.bat <任务名>`。旧版命令如 `runFabricClient1_18_2` 仍可用。一次选择一个游戏版本，直接运行根目录的 `runClient` 会提示选择加载器。旧版不启用 1.20.1 专用的 Sodium 适配和 YMTR 字体包。

运行目录按游戏版本、模组版本、铁路前置和加载器分开。以 `mod_version=1.0.0` 为例：

- 1.20.1：`run/1.20.1-Hibari1.0.0-YMTR/` 下的 `fabric/` 和 `forge/`。
- 1.18.2：`run/1.18.2-Hibari1.0.0-MTR/` 下的 `fabric/` 和 `forge/`。

本地构建的时间戳不影响存档目录。升级旧工作区时，先备份，再将旧版子目录中的存档、配置和附加模组按加载器移到对应的新目录。铁路前置统一放在 [local-deps](local-deps/README.md)，不需要复制到 `mods/`。

1.18.2 实机检查需启用 `-PhibariRuntimeChecks`，配合 `-PhibariLineSettingsChecks` 或 `-PhibariWaistPowerChecks` 二选一。

## 1.20.1 命令

- `gradlew.bat build`：同时构建 Fabric 和 Forge，运行 Fabric 回归测试。
- `gradlew.bat runFabricClient`：启动当前配置版本的 Fabric 客户端，默认 1.20.1。
- `gradlew.bat runForgeClient`：启动当前配置版本的 Forge 客户端，默认 1.20.1。
- `python scripts/check_extshape_compat.py`：检查两端发行包、依赖、许可、形状和共有资源。

依赖缓存完整时可追加 --offline。IDEA 使用 JDK 21 作为 Gradle JVM，并可使用 .run/ 中的双端启动配置。

Fabric 客户端 Mixin 映射表在 Loom 中固定为 hibarirail.client.refmap.json，普通客户端与 Sodium 可选配置共用，不随发行 JAR 名称变化。发行包检查会逐一确认所有配置引用的映射表存在且非空。

YMTR API 基准为 1.20.1-3.6.7.1，对照上游提交 6cebeed91b42ee9f486b5d42005ad01ecdc80c07 与实际平台 JAR：

- Fabric：local-deps/ymtr/MTR-fabric-1.20.1-3.6.7.1.jar
- Forge：local-deps/ymtr/MTR-forge-1.20.1-3.6.7.1.jar

两份依赖均供开发和 CI 使用，不内嵌进发行 JAR。可选 YJCM／ANTE 由 gradle.properties 指定 Fabric 开发 JAR，Forge 不直接依赖其客户端接口。Architectury 由当前 YMTR 要求，开发环境继续加载；Hibari 不另行声明前置。

## YMTR 新旧版本兼容

默认编译基准与运行最低版本均保留 `1.20.1-3.6.7.1`，同时支持 `1.20.1-3.6.7.2` 和 `1.20.1-3.6.7.4`。三版双端 JAR 集中保存在 `local-deps/ymtr/`，供编译、开发启动和兼容检查使用，不内嵌进 Hibari 发行包。

分别用新版和基准依赖构建并检查两端正式包。要复核 3.6.7.2 编译，可替换第一条命令的版本号：

```powershell
.\gradlew.bat build --offline "-Pymtr_version=1.20.1-3.6.7.4"
python scripts/check_extshape_compat.py
python scripts/check_ymtr_compat.py
.\gradlew.bat build --offline
python scripts/check_extshape_compat.py
python scripts/check_ymtr_compat.py
```

`check_ymtr_compat.py` 读取 Hibari 发行包实际引用的 YMTR 类型、成员、双端编辑页字段和 Mixin refmap 目标，分别对照三版平台 JAR，并检查四种语言的编辑文案；同时检查真实版本、Java 17、最低前置与未内嵌 YMTR。推送和 Release 工作流在默认基准构建后执行此项检查。接口检查不代替游戏内验收。

编译和开发运行均按 `-Pymtr_version` 选择同一份前置。Fabric 将选中的 YMTR 和对应运行目录 `mods/` 下的其他模组暂存到 `fabric/build/ymtr-runtime/mods/`，按模组 ID 排除重复的 MTR。Forge 由 Architectury Loom 加载所选依赖。启动游戏前仍须取得本次许可。

共有测试补充可选 `hibari.ymtrChecks`／`hibari.expectedYmtrVersion` JVM 属性，用于记录实际加载版本与检查 YMTR 目标类；`hibari.runtimeChecksOutput` 可指定独立报告目录。已有腰线测试入口开启后，设置 `hibari.glassWaistChecks=true` 可切换为 1／2／3／5 格普通和仅色带玻璃正反面、资源重载及无线路状态检查；`hibari.glassWaistOutput` 可单独指定输出位置。这些属性只用于显式加载的测试模组，不进入正式包。

2026-12-15 使用 Java 17 分别按 YMTR 3.6.7.1、3.6.7.2 完成根目录双端离线构建，模型导出、回归与两轮发行包检查均通过。Fabric 的 47 个 YMTR 类型、102 处成员引用及 Mixin 目标，Forge 的 38 个类型、78 处成员引用均可在两版解析；每端另有 9 处 Minecraft 继承调用由双版本编译核对。标准产物已恢复为最低版本编译。

本轮没有启动客户端，构建检查不能替代新版实机验收。

## 兼容范围

Fabric、Forge 均提供隧道混凝土 12 种形状、默认全高／半高门、Hoshino 全高／半高门、Tokyu、广州 2017 和保留注册的兰州门，含红石、盖板显示、地面导向、编号查询和车站显示数据同步。兰州门不出现在创造模式页。

旧版默认门保留独立兼容入口，旧物品可转为新 `mtr_*` ID。Forge 加载旧 Fabric 配方簿时只清理当前不存在的 `extshape:` 配方，并先备份受影响的玩家数据。字体兼容资源包仅修正 YMTR 的 `legacy_unicode` 提供器，字体和第三方许可随包保留。

Fabric、Forge 共用 YMTR 原生线路和车站编辑入口，支持线路代码、同色站号、批量编号及改色，空车站显示本地化提示。服务端验证编辑权限和线路关联，使用 `hibarirail_station_codes.dat`。Forge 使用 `hibarirail.forge.refmap.json`，同时保留 Jade 和 JEI 的模组名显示。

Fabric 和 Forge 共用站台箭头判断：仅在自有门体、玻璃下方及其水平相邻站台格选用无箭头模型，不修改世界方块或覆盖 MTR 资源。Hoshino、兰州、Tokyu、广州 2017 的固定玻璃分别绘制不透明框架和半透明玻璃，Forge 以方块状态绑定模型，包含旧 ID 别名。活动门扇继续使用共用渲染器。两版 Forge 均需实机复查前后两排玻璃、门体开合、相邻站台箭头和资源重载。

构建与包检查通过不代表已完成实机验收；首次切换加载器前备份世界并用副本测试。NeoForge 尚未接入。

编号工具的选门、预览、内外侧编辑与批量保存已接入 Forge，服务端规则与 Fabric 共用 common 的 DoorNumberService；权限检查、门组校验和世界 NBT 格式一致。旧物品转换覆盖玩家刻、打开容器、容器转移、鼠标持有栈和掉落实体，保留数量、物品 NBT 和 Forge 能力数据。

内外侧编号按维度和左下门扇位置一同同步。外侧编号仅在工具中编辑和预览，不在世界内绘制，旧存档沿用原编号数据。

发行包检查会拒绝旧外侧编号渲染器和渲染层对 `DoorNumberCache.outsideAt` 的直接调用。实机复查时，先确认客户端已收到非空外侧编号，再检查广州 2017 门的轨道侧在关门、开门、资源重载和保存重进后均不显示该编号，并用默认半高门核对编辑、自动填充及重进后的预览。上述场景仍待本项目实机验收。

门号查询在排入服务器任务前按玩家限流：单包最多 128 个锚点，允许突发 1024 个、每秒补充 512 个；保存允许突发两次、每秒补充一次。客户端分批查询并重试，断线及世界切换清理状态。Forge 消息固定收发方向，协议版本 5 在门组响应中同步内外侧编号，Fabric 使用第二版门组查询和响应通道，拒绝不兼容旧端，联机双方须使用匹配版本。Release 标签严格校验版本字符，通过环境变量传给 Gradle，推送与发布工作流运行异常标签回归检查。

使用 `gradlew.bat runFabricClient -PhibariRuntimeChecks --offline` 或 `gradlew.bat runForgeClient -PhibariRuntimeChecks --offline` 启用测试模组。结果分别写入 `fabric/build/runtime-checks/report.json` 和 `forge/build/runtime-checks/report.json`，测试模组不进入发行包。

2026-12-13 本轮实测：Java 17 下 Fabric 与 Forge 均完成上述交互回归，两个报告的 success 均为 true、stage 均为 14。编号 A01/A02 和外侧 2车3门/2车4门均完成服务端保存、磁盘重读与客户端同步；切换到 YMTR 无编辑权限的冒险模式后拒绝覆盖。测试只使用新建 qa-fixes-* 世界，没有打开原存档。根目录双端 build --offline、令牌桶并发回归、Release 标签回归和发行包检查通过；这不等同于完整旧世界、全部门款画面或正式安装包的全场景验收。

双端通过 PsdLampRenderer 绘制独立门灯，亮灯满亮：Hoshino 全高 #FFFF00、Tokyu #FF8000、广州 2017 #FF8C00、兰州 #FF8800。Hoshino 双轨半高门的灯位于固定门箱，共箱两侧按各自门组独立控制。全开时胶条外露 1/16 格，空槽按实际收纳轨道封闭。

Hoshino 全高和双轨半高滑门在站台有可用线路、门组完整且未锁定、未被红石接管时，按 YMTR 列车的实际路径触发黄色门灯预警。预警距离取当前速度下约 5 秒的行程，限制在 50～200 格。计划停靠的列车确认到站停稳后解除预警，离站时不重复触发；通过列车须等车尾越过站台末端 2 格并确认净空。预警期间黄灯亮 10 刻、灭 10 刻，其余时间按门扇开度显示。预警只控制门灯，不发出开关门指令。

门灯专项检查使用 `-PhibariRuntimeChecks -PhibariLampChecks`。

默认全高、默认半高、Hoshino 全高、Tokyu、兰州、广州 2017 具有标准、加宽和单扇端部应急门。标准双扇占两格，加宽双扇占三格，端门占一格。站台侧开门需要多功能钥匙，轨道侧可直接开启。碰撞箱在开合过半时切换，选取框跟随转动。实体不触发防夹暂停，门扇外伸不能覆盖已有方块。兰州沿用只注册、不在创造模式页列出的规则。广州标准、加宽、端部三种应急门均在屏蔽门页列出。腰线限制在玻璃范围内；地标固定在地面，紧邻单侧滑门时显示指向该滑门的斜箭头，其余格保留连续黄线。

2026-12-13 门灯验证：两端根构建 `build --offline` 与发行包检查通过；本轮未单独启动客户端验收门灯。

2026-12-15 同步门灯配色及独立灯面：共有改动覆盖 common、Fabric、Forge 和离线预览工具，保留 Hibari 包名、资源命名空间、品牌与 LGPL 许可。Java 17 下根目录 `exportPsdModels build --offline`、两端发行包及 YMTR 3.6.7.1／3.6.7.2 接口兼容检查均通过；Tokyu 左右向亮灭离线预览通过解码 RGBA 像素比对。本次未启动客户端，昼夜视觉对比、开关门闪烁和资源重载仍待实机验收；此前的实测记录不能替代本次视觉验收。

安装 JEI 或 Jade 时，Fabric、Forge 的 `hibarirail` 所属模组名称统一显示为 `Hibari Railworks`，覆盖 JEI 物品提示及 Jade 的背包、方块提示，保留各提示模组的名称显示条件、格式及其他模组名称；兼容代码不改注册 ID，不要求或内嵌 JEI、Jade。未安装提示模组时不额外添加名称行。此项已通过双端构建与发行包检查，Hibari 独立运行环境尚未单独实测。

## 线路供电与广州门扇腰线

2026-12-15 同步到 common、Fabric 与 Forge：在 YMTR 原生线路编辑页选择第三轨或接触网，默认接触网，按线路 ID 在当前维度独立保存；同色线路互不覆盖。服务端校验编辑权限、线路存在性、供电 ID 与请求频率。保留旧编号与站号，供电追加在 `power_supplies` 中，不改变 YMTR 序列化或列车牵引行为。

广州 2017 门扇按实际站台 ID 汇总全部关联线路，含隐藏线路；任意第三轨即显示带电警示，最后一条第三轨改回接触网后恢复注意空隙。第三轨两张图按整对门的空间顺序显示 1／2／1／2……，同对左右上下统一，固定玻璃不占序号，非数字门号不影响排序。同站台、同高度、同朝向、同一直线排作为排序范围，沿 facing.getClockWise() 递增；平行排和不同站台分别计数。

服务端在 `hibarirail_guangzhou_waist_layouts.dat` 保存完整确认的门排，通过原门实体同步 `hibarirail_waist`；客户端不按视距重新编号。未加载区块不当作终点，也不强制加载；未知索引的第三轨门暂用第一种警示。结构增删后重排，开关门和锁定不改变顺序。仅替换门扇 #waist 材质，保留固定贴纸、玻璃长短段、端部色带、模型、PNG、UV、公开 ID 与其他门款。

供电设置与腰线联动的实机检查分别使用 `-PhibariRuntimeChecks -PhibariLineSettingsChecks` 和 `-PhibariRuntimeChecks -PhibariWaistPowerChecks`，后者可加 `-I scripts/guangzhou-waist-power-runtime.gradle` 隔离运行目录。

本轮未启动客户端，选择器、供电联动、门扇随动及重载后显示仍待实机验收。

本轮根目录 `exportPsdModels build --offline` 通过 Fabric、Forge 构建、29 项导出测试、供电与门排持久化回归；两端发行包与 YMTR 3.6.7.1／3.6.7.2 接口兼容检查通过，最低版本不变。检查覆盖 603 项共有资源、Hibari 元数据、LGPL 与第三方许可、Mixin 映射表及测试代码隔离；构建和发布工作流继续从根目录构建、检查两端。这些检查不代表已完成上述实机项目。

## 产物与发布

广州 2017 的独立腰线、门上固定提示贴纸、普通／仅色带玻璃自适应腰线与端部色带已同步到 Fabric、Forge。门扇双模式按整对门选择内容，固定提示贴纸不参与模式切换。“仅色带”只限制盖板，下方腰线与普通线路图玻璃一致。Blockbench 工程、八份 JSON 的导出和校验步骤见 [MODELING.md](MODELING.md)。构建及发布工作流安装 Pillow 并检查导出结果，资源处理和 Fabric 重映射会清除构建目录内的旧输出，避免已经迁移的贴图残留在方块图集。

同时补齐 Fabric 的 Tokyu 单格玻璃盖板空白规则，使其与现有 Forge 行为一致。公开编辑工程只保留纹理相对路径，清理旧本机绝对路径；几何、UV、内嵌预览像素和独立 PNG 不变。两份历史贴图脚本的注释也清除内部设计文件和节点标识，注明当前应使用 Blockbench 导出流程。

腰线实机检查使用 `gradlew.bat runFabricClient -PhibariRuntimeChecks -PhibariWaistChecks --offline`，Forge 端将任务替换为 `runForgeClient`。

本地运行 `gradlew.bat build` 时，两端 JAR 的文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.20.1-<yyyyMMdd-HHmmss>-YMTR.jar`。时间取自 Git HEAD 的提交时间（`%ct`，统一为 UTC+8），同一提交重复构建或仅修改工作区时文件名相同。包内版本仍为 `mod_version`。

GitHub Actions、显式传入 `-Pmod_version=<版本>` 或无 `.git` 的源码包使用模组版本命名。两个兼容性检查脚本默认匹配本次提交；检查指定版本时加 `--mod-version <版本>`。

1.20.1 + YMTR 的正式包输出到 `fabric/build/libs` 和 `forge/build/libs`，文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.20.1-<模组版本>-YMTR.jar`。推送及 PR 工作流构建并检查两端；发布流程只上传验证通过的安装包。

1.20.1 + 原版 MTR 4.0.5 先运行 `python scripts/fetch_mtr_405.py`，再运行 `gradlew.bat build -Pmtr4=true`；输出到 `fabric/build/1.20.1-mtr4/libs` 和 `forge/build/1.20.1-mtr4/libs`，文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.20.1-<模组版本>-MTR4.jar`，可用 `python scripts/check_mtr_405.py <fabric|forge> <jar>` 检查。

1.20.4 + 原版 MTR 4.0.5 使用 Java 17、Fabric API 0.97.3+1.20.4 或 Forge 49.2.13。先运行 `python scripts/fetch_mtr_405.py 1.20.4`，再运行 `gradlew.bat build "-Pminecraft_version=1.20.4"`。两端产物分别位于 `fabric/build/1.20.4-mtr4/libs` 和 `forge/build/1.20.4-mtr4/libs`，单独检查时运行 `python scripts/check_mtr_405.py <fabric|forge> <jar> 1.20.4`。Forge 开发启动目录由 `prepareMtr4RunMod` 单独合并，避免编译和资源输出互相覆盖。

### 发布草稿

在 `main` 分支的 `gradle.properties` 中只改本次要发布的版本号，不写 v。同一基础版本的目标共用一份草稿和 Tag：正式版本（如 `1.3.0`）与同一版本的预发布目标（如 `1.3.0-rc.1`）会进入同一份 `v1.3.0` 草稿，各自的包名与包内版本仍保留预发布后缀。同一次推送里出现不同基础版本时，工作流按版本分组，各自生成对应草稿和 Tag。普通开发构建仍使用 `mod_version`，不影响发布。

- `mod_version_ymtr`：1.20.1 + YMTR，源码取触发工作流的提交。
- `mod_version_mtr3_1171`：1.17.1 + MTR 3.2.2-hotfix-1。Fabric 与 Forge 各提供一个安装包。
- `mod_version_mtr3`：1.18.2 + MTR 3.2.2-hotfix-1，保留原字段。
- `mod_version_mtr3_1194`：1.19.4 + MTR 3.2.2-hotfix-1。
- `mod_version_mtr4`：1.20.1 + 原版 MTR 4.0.5，使用触发工作流的提交，构建时传入 `-Pmtr4=true`。
- `mod_version_mtr4_1204`：1.20.4 + 原版 MTR 4.0.5，可独立发布或与 1.20.1 同批发布。首次填入前不创建发行包；旧 Tag 缺少此字段时只补原有目标的包。

推送时会检查当前工作树的公开命名。可用 `python scripts/check_public_names.py` 检查当前工作树；命令末尾可附加待检查的 JAR 路径。双端发行包检查也会检查包内文件名和内容。

每个组合首次发布前留空，发布后保留上次版本号。六个目标同填 `1.3.2` 时生成一份 `v1.3.2` 草稿，共十二个安装包。正式版本与同基础版本的预发布目标仍可合并到一份草稿。每组版本都必须是新的未使用版本号，不要提前清空旧值或复用已发布的版本号。

例如把 `mod_version_ymtr` 改成 `1.2.0` 并推送。Actions 构建并检查双端后准备草稿，标题和标签均为 `v1.2.0`。仅含预发布版本的草稿（如 `1.2.0-rc.1`）会勾选预发布。未更新组合仍核对原版的两端附件。不要提前创建同名标签。

正文从「更新内容」开始，按「新增、改进、修复、说明」写列表。替换示例并删除空分类，通用更新只写一次，特有更新用 `【1.20.1 / Forge】` 或 `【MTR4】` 等标注范围。不另附下载表或前置清单。末尾的 **Full Changelog** 自动对比最近一次已发布版本，正式版跳过预发布，没有可比较版本时省略。维护者在 GitHub Releases 核对正文与 Assets 附件，再手动发布。

官网使用同一份 Release 正文；数据格式和导出方法见 [官网更新日志](changelog/README.md)。

常规构建和发布构建均使用 Loom 默认下载源，本地仍可使用镜像。发布工作流按游戏版本和铁路分支在独立运行器构建 Fabric、Forge，逐组校验后直接添加到同一草稿，最后核对全部附件；无需 Actions 临时构件。

给已有草稿或已发布版本补包时，进入 Actions → Build release jars → Run workflow，选择 `main`，填写完整标签（如 `v1.2.0`）。目标为 `main` 的草稿按触发时的提交构建，指定提交的草稿按该提交构建。若构建期间 `main` 已前移，请重新触发。已发布版本按原标签构建（也支持 `1.20.1-v1.1.1`）。只补缺少的 JAR，保留标题、正文和已有附件。Tag 留空时按当前 `gradle.properties` 的全部非空版本分组生成草稿。

## 版本清单与回归检查

- `scripts/targets.json` 定义六组游戏版本及前置分支，供 Stonecutter、Gradle、自动构建矩阵和发布脚本共用。发布版本仍取自 `gradle.properties` 的各个 `mod_version_<目标>`。用 `python scripts/build_targets.py` 查看矩阵。
- 运行 `python -m unittest discover -s scripts` 和 `python -m unittest discover -s tools`。根构建按编译目录核对两端发行包的 Common 类（含内部类）；源码位置改变时重建对应平台的编译输出。
- 首次读取当前维度门号时优先使用有效主文件。主文件缺失或损坏时从有效的 `.dat.bak` 恢复，保留损坏副本；存在异常文件且无有效备份时停止读取，不用空数据覆盖。
- 发布重试先校验同名附件的大小和 SHA-256，缺少摘要时下载核对；汇总时下载检查安装包内容和模组版本。冲突时停止，人工核查，不自动替换。
