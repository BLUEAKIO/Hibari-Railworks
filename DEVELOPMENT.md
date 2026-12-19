# 开发与构建

Minecraft 1.20.1 与 1.18.2，Java 17，Fabric 为主要开发端。根目录统一管理两端：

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

默认目标为 1.20.1 + YMTR；1.18.2 使用原版 MTR 3.2.2-hotfix-1。每次构建选择一种游戏与铁路模组组合，生成 Fabric 和 Forge 两份包。首次构建 1.18.2 时执行以下命令，下载脚本会校验两份外部依赖的 SHA-512；依赖不随模组打包。

~~~powershell
python scripts/fetch_mtr_1182.py
.\gradlew.bat "-Pminecraft_version=1.18.2" build
python scripts/check_extshape_compat.py --legacy
python scripts/check_ymtr_compat.py --legacy
~~~

旧版产物在各加载器的 `build/1.18.2/libs`，文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.18.2-<yyyyMMdd-HHmmss>-MTR.jar`。工作流在推送时检查两个版本；Release 仍针对 1.20.1。旧版共用源码由 `scripts/legacy_sources.py` 转换，平台差异放在各模块 `src/1.18.2` 下。请修改源码或转换规则，不直接编辑 `build/1.18.2/generated/legacy`。

| 目标 | Fabric | Forge |
| --- | --- | --- |
| 1.18.2 + MTR | `runFabricClient1_18_2` | `runForgeClient1_18_2` |
| 1.20.1 + YMTR | `runFabricClient1_20_1` | `runForgeClient1_20_1` |
| 1.20.1 + MTR 4.0.6 | `runFabricClient1_20_1Mtr4` | `runForgeClient1_20_1Mtr4` |

1.18.2 的开发目录为 `run/1.18.2` 与 `forge/run/1.18.2`。1.20.1 + YMTR 继续使用 `run` 与 `forge/run`。可以在根目录用 `gradlew.bat <任务名>` 选择版本。旧版不启用 1.20.1 专用的 Sodium 适配和 YMTR 字体包。

1.18.2 客户端回归可在对应启动任务后添加 `-PkrRuntimeChecks`，并从 `-PkrLineSettingsChecks`（线路、供电、编号及保存）与 `-PkrWaistPowerChecks`（腰线、供电及门体）中选择一项。测试世界单独创建。铁路设施页按公开物品顺序核对，兰州门通过独立放置用例检查。

## 1.20.1 + MTR 4.0.6（实验）

前置来自上游 [4.0.6 分支的固定提交 240524a](https://github.com/Minecraft-Transit-Railway/Minecraft-Transit-Railway/commit/240524a18d59edeb75cf8040cb209b91b428b5d7)。该提交的版本字段仍是 `4.0.5`；脚本用 `-Pversion=4.0.6` 自编开发包，不代表官方正式发行。请为每种组合选择对应的 Hibari 包，在独立实例里使用一种铁路前置。

~~~powershell
python scripts/prepare_mtr4.py --jdk21 "C:\Java\zulu-21"
.\gradlew.bat "-Prailway=MTR4" exportPsdModels build
python scripts/check_mtr4.py
python scripts/check_extshape_compat.py --mtr4
~~~

准备脚本优先校验并复用 `fabric/local-deps/MTR-fabric-4.0.6+1.20.1.jar` 和 `forge/local-deps/MTR-forge-4.0.6+1.20.1.jar`，可用 `--fabric <路径> --forge <路径>` 提供已有运行包。缺少依赖时，脚本用 Git 下载到 `.gradle/upstream-mtr4`，固定构建工具 commons-io 2.18.0，使用 JDK 21 运行上游 Gradle、JDK 17 编译游戏代码。请按实际安装路径改写示例。两个前置仅保存在本地，不嵌入 Hibari。

两端输出在各自的 `build/1.20.1-mtr4/libs` 下，后缀为 `-MTR4.jar`。专用启动任务自动选择 MTR 4，目录分别为 `run/1.20.1-mtr4` 和 `forge/run/1.20.1-mtr4`。现有 CI 与发布流程不自动构建这个实验组合。

`scripts/mtr4_sources.py` 转换共享源码中的方块回调和编辑器入口；手写适配在 `common/src/mtr4`。服务端按维度向模拟器请求线路数据，编辑时等待新的回复再检查玩家、权限、线路和站点。列车使用 MTR 4 客户端的门开度，红石覆盖由服务端同步。发行包检查覆盖实际成员、编辑器注入目标和资源。

MTR 4 实机回归：分别使用 `runFabricClient1_20_1Mtr4 -PkrRuntimeChecks` 和 `runForgeClient1_20_1Mtr4 -PkrRuntimeChecks`，前一端退出后再启动另一端。测试模组会新建独立的 `qa-mtr4-*` 超平坦世界，向模拟器发送站台、车站和线路数据，检查原生编辑页的改色、编号与供电保存，放置五对门并通过 MTR 的 `RenderVehicleHelper.canOpenDoors` 模拟车门位置和开度。还会检查视野外关门、红石、刷子锁定、资源重载，并重新打开本次创建的世界。报告和截图位于各端 `build/1.20.1-mtr4/runtime-checks`。此项验证车门检测接口，不覆盖整列列车按时刻表进站。

## 1.20.1 + YMTR 命令

- `gradlew.bat build`：同时构建 Fabric 和 Forge，运行 Fabric 回归测试。
- `gradlew.bat runFabricClient`：Fabric 开发客户端，运行目录 run/。
- `gradlew.bat runForgeClient`：Forge 开发客户端，运行目录 forge/run/。
- `python scripts/check_extshape_compat.py`：检查两端发行包、依赖、许可、形状和共有资源。

依赖缓存完整时可追加 --offline。IDEA 使用 JDK 17 作为 Gradle JVM，并可使用 .run/ 中的双端启动配置。

Fabric 客户端 Mixin 映射表在 Loom 中固定为 hibarirail.client.refmap.json，普通客户端与 Sodium 可选配置共用，不随发行 JAR 名称变化。发行包检查会逐一确认所有配置引用的映射表存在且非空。

YMTR API 基准为 1.20.1-3.6.7.1，对照上游提交 6cebeed91b42ee9f486b5d42005ad01ecdc80c07 与实际平台 JAR：

- Fabric：run/mods/MTR-fabric-1.20.1-3.6.7.1.jar
- Forge：forge/local-deps/MTR-forge-1.20.1-3.6.7.1.jar

两份依赖均供开发和 CI 使用，不内嵌进发行 JAR。可选 YJCM／ANTE 由 gradle.properties 指定 Fabric 开发 JAR，Forge 不直接依赖其客户端接口。Architectury 由当前 YMTR 要求，开发环境继续加载；Hibari 不另行声明前置。

## YMTR 新旧版本兼容

默认编译基准与运行最低版本均保留 `1.20.1-3.6.7.1`，同时支持 `1.20.1-3.6.7.2` 和 `1.20.1-3.6.7.4`。两版新增的开发 JAR 按平台保存在 `fabric/local-deps/` 和 `forge/local-deps/`，与基准 JAR 一并供兼容检查使用，不内嵌进 Hibari 发行包。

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

Fabric 先从 `fabric/local-deps/` 查找所选编译依赖，再回退到 `run/mods/`；`-Pymtr_version` 不自动替换运行目录里的 Fabric 模组。实机测试新版时先备份配置，使用独立目录或只保留一版 YMTR，避免重复加载。Forge 从 `forge/local-deps/` 选择编译及开发运行依赖，不应在 `forge/run/mods/` 再放另一版。启动游戏前仍须取得本次许可。

共有测试补充可选 `kr.ymtrChecks`／`kr.expectedYmtrVersion` JVM 属性，用于记录实际加载版本与检查 YMTR 目标类；`kr.runtimeChecksOutput` 可指定独立报告目录。已有腰线测试入口开启后，设置 `kr.glassWaistChecks=true` 可切换为 1／2／3／5 格普通和仅色带玻璃正反面、资源重载及无线路状态检查；`kr.glassWaistOutput` 可单独指定输出位置。这些属性只用于显式加载的测试模组，不进入正式包。

2026-12-15 使用 Java 17 分别按 YMTR 3.6.7.1、3.6.7.2 完成根目录双端离线构建，模型导出、回归与两轮发行包检查均通过。Fabric 的 47 个 YMTR 类型、102 处成员引用及 Mixin 目标，Forge 的 38 个类型、78 处成员引用均可在两版解析；每端另有 9 处 Minecraft 继承调用由双版本编译核对。标准产物已恢复为最低版本编译。

本轮同步没有启动 Hibari 客户端；KR 已有的实测结果不计作 Hibari 的新版实机验收。共有改动同时覆盖 Fabric、Forge，Hibari 的包名、品牌、LGPL 许可与公开内容范围保持不变。

## 兼容范围

Forge 已对齐 KR 的共有实现：隧道混凝土 12 种形状、默认全高／半高门、Tokyu、广州 2017 和保留注册的兰州门，含红石、盖板显示、地面导向、编号查询和车站显示数据同步。兰州门不出现在创造模式页；不注册 KR 独有门款或线路色、标志方块。

旧 hibarirail:kr_main_* 注册保留，旧物品可转为新 mtr_* ID；NBT 键与世界数据文件名保持兼容。Forge 加载旧 Fabric 配方簿时只清理当前不存在的 extshape: 配方，并先备份受影响的玩家数据。字体兼容资源包仅修正 YMTR 的 legacy_unicode 提供器，字体和第三方许可随包保留。

Fabric、Forge 共用 YMTR 原生线路和车站编辑入口，支持线路代码、同色站号、批量编号及改色，空车站显示本地化提示。服务端验证编辑权限和线路关联，沿用 `kivotosrailway_station_codes.dat`。Forge 使用 `hibarirail.forge.refmap.json`，同时保留 Jade 和 JEI 的模组名显示。

Forge 与 Fabric 尚未达到所有交互和渲染行为完全一致：原生站台箭头屏蔽、部分门扇材质替换和玻璃分层仍沿用 KR Forge 当前的移植进度。构建与包检查通过不代表已完成实机验收；首次切换加载器前备份世界并用副本测试。NeoForge 尚未接入。

编号工具的选门、预览、内外侧编辑与批量保存已接入 Forge，服务端规则与 Fabric 共用 common 的 DoorNumberService；权限检查、门组校验和世界 NBT 格式一致。旧物品转换覆盖玩家刻、打开容器、容器转移、鼠标持有栈和掉落实体，保留数量、物品 NBT 和 Forge 能力数据。

内外侧编号按维度和左下门扇位置一同同步。全高门的外侧编号位于轨道侧盖板中央，半高门随左扇上部移动。留空或清空时不显示，旧存档沿用原编号数据。

门号查询在排入服务器任务前按玩家限流：单包最多 128 个锚点，允许突发 1024 个、每秒补充 512 个；保存允许突发两次、每秒补充一次。客户端分批查询并重试，断线及世界切换清理状态。Forge 消息固定收发方向，协议版本 5 在门组响应中同步内外侧编号，Fabric 使用第二版门组查询和响应通道，拒绝不兼容旧端，联机双方须使用匹配版本。Release 标签严格校验版本字符，通过环境变量传给 Gradle，推送与发布工作流运行异常标签回归检查。

开发交互回归：分别运行 `gradlew.bat runFabricClient -PkrRuntimeChecks --offline`、`gradlew.bat runForgeClient -PkrRuntimeChecks --offline`，依次启动以免 YMTR 端口冲突。仅此开关加载对应平台 src/test 测试模组；自动创建独立 qa-fixes-* 世界，验证旧别名物品、容器转移、快捷栏、背包、副手、鼠标持有栈、掉落、中键选取、编号预览、内外侧保存、磁盘重读、权限撤销和非法包数量。报告分别在 fabric/build/runtime-checks/report.json、forge/build/runtime-checks/report.json；运行任务要求生成本次的成功报告，测试代码不进入发行 JAR。其他尚未对齐的 Forge 画面和编辑入口仍需另行验收。

2026-12-13 本轮实测：Java 17 下 Fabric 与 Forge 均完成上述交互回归，两个报告的 success 均为 true、stage 均为 14。编号 A01/A02 和外侧 2车3门/2车4门均完成服务端保存、磁盘重读与客户端同步；切换到 YMTR 无编辑权限的冒险模式后拒绝覆盖。测试只使用新建 qa-fixes-* 世界，没有打开原存档。根目录双端 build --offline、令牌桶并发回归、Release 标签回归和发行包检查通过；这不等同于完整旧世界、全部门款画面或正式安装包的全场景验收。

Tokyu 与广州 2017 门灯点亮时使用亮黄色 `#FFFF00` 和 `IGui.MAX_LIGHT_GLOWING` 满亮光照，熄灯使用深棕色 `#702500`；两端共用客户端 `PsdLampTexture` 定义配色。Tokyu 在既有 50×13 像素灯面上叠加独立 1×1 不透明黄色纹理，牌面始终保留熄灯底色，闪烁状态不进入牌面缓存键；广州保持独立透明底椭圆纹理与原有轮廓、尺寸，使用相同配色。两端资源重载均释放共用灯纹理。熄灭灯面、门牌正文、线路图及门体继续按原有环境光渲染，开关门与闪烁规则不变。

2026-12-13 门灯同步验证：两端根构建 build --offline 与发行包检查通过。KR 两端已在独立新建测试世界完成昼夜亮灭专项检查；Hibari 本轮未单独启动客户端验收门灯，不将 KR 的实测结果视为 Hibari 的实机验收。

2026-12-15 同步门灯配色及独立灯面：共有改动覆盖 common、Fabric、Forge 和离线预览工具，保留 Hibari 包名、资源命名空间、品牌与 LGPL 许可。Java 17 下根目录 `exportPsdModels build --offline`、两端发行包及 YMTR 3.6.7.1／3.6.7.2 接口兼容检查均通过；Tokyu 左右向亮灭离线预览与 KR 的解码 RGBA 像素一致。本次未启动两仓客户端，昼夜视觉对比、开关门闪烁和资源重载仍待实机验收；此前的实测记录不能替代本次视觉验收。

安装 JEI 或 Jade 时，Fabric、Forge 的 `hibarirail` 所属模组名称统一显示为 `Hibari Railworks`，覆盖 JEI 物品提示及 Jade 的背包、方块提示，保留各提示模组的名称显示条件、格式及其他模组名称；兼容代码不改注册 ID，不要求或内嵌 JEI、Jade。未安装提示模组时不额外添加名称行。此项已通过双端构建与发行包检查，Hibari 独立运行环境尚未单独实测。

## 线路供电与广州门扇腰线

2026-12-15 同步到 common、Fabric 与 Forge：在 YMTR 原生线路编辑页选择第三轨或接触网，默认接触网，按线路 ID 在当前维度独立保存；同色线路互不覆盖。服务端校验编辑权限、线路存在性、供电 ID 与请求频率。已有编号、站号及 `kivotosrailway_station_codes.dat` 文件名保持兼容，供电追加在 `power_supplies` 中，不改变 YMTR 序列化或列车牵引行为。

广州 2017 门扇按实际站台 ID 汇总全部关联线路，含隐藏线路；任意第三轨即显示带电警示，最后一条第三轨改回接触网后恢复注意空隙。第三轨两张图按整对门的空间顺序显示 1／2／1／2……，同对左右上下统一，固定玻璃不占序号，非数字门号不影响排序。同站台、同高度、同朝向、同一直线排作为排序范围，沿 facing.getClockWise() 递增；平行排和不同站台分别计数。

服务端在 `kivotosrailway_guangzhou_waist_layouts.dat` 保存完整确认的门排，通过原门实体同步 `kr_waist`；客户端不按视距重新编号。未加载区块不当作终点，也不强制加载；未知索引的第三轨门暂用第一种警示。结构增删后重排，开关门和锁定不改变顺序。仅替换门扇 #waist 材质，保留固定贴纸、玻璃长短段、端部色带、模型、PNG、UV、公开 ID 与其他门款。

自动回归覆盖供电默认值、实际磁盘保存、混合／隐藏线路、六对交替、四朝向、完整／不完整扫描、增删及布局重读。专项客户端测试入口使用 `-PkrRuntimeChecks -PkrLineSettingsChecks` 或 `-PkrRuntimeChecks -PkrWaistPowerChecks`；后者加 `-I scripts/guangzhou-waist-power-runtime.gradle` 时使用独立运行目录和全新 QA 世界。启动前仍须取得本次许可，报告必须为本次运行产生。

本轮移植尚未启动 Hibari 客户端。KR 的双端实测结果不等同于 Hibari 的实机验收；Hibari 的选择器、供电联动、门扇随动及重载后显示仍待单独验收。没有同步 KR 内部 docs、Figma 标识、Hoshino 专用预警或 KR 独有注册。

本轮根目录 `exportPsdModels build --offline` 通过 Fabric、Forge 构建、29 项导出测试、供电与门排持久化回归；两端发行包与 YMTR 3.6.7.1／3.6.7.2 接口兼容检查通过，最低版本不变。检查覆盖 603 项共有资源、Hibari 元数据、LGPL 与第三方许可、Mixin 映射表及测试代码隔离；构建和发布工作流继续从根目录构建、检查两端。日志位于 `build/kr-power-sync-checks/build-offline.log` 与 `artifact-checks.log`，均为本地生成文件，不代表已完成上述实机项目。

## 产物与发布

广州 2017 的独立腰线、门上固定提示贴纸、普通／仅色带玻璃自适应腰线与端部色带已同步到 Fabric、Forge。门扇双模式按整对门选择内容，固定提示贴纸不参与模式切换。“仅色带”只限制盖板，下方腰线与普通线路图玻璃一致。Blockbench 工程、八份 JSON 的导出和校验步骤见 [MODELING.md](MODELING.md)。构建及发布工作流安装 Pillow 并检查导出结果，资源处理和 Fabric 重映射会清除构建目录内的旧输出，避免已经迁移的贴图残留在方块图集。

同时补齐 Fabric 的 Tokyu 单格玻璃盖板空白规则，使其与 KR 和现有 Forge 行为一致。公开编辑工程只保留纹理相对路径，清理旧本机绝对路径；几何、UV、内嵌预览像素和独立 PNG 不变。两份历史贴图脚本的注释也清除内部设计文件和节点标识，注明当前应使用 Blockbench 导出流程。

腰线游戏内验证入口为 `gradlew.bat runFabricClient -PkrRuntimeChecks -PkrWaistChecks --offline` 和对应的 `runForgeClient`，仍需先取得启动许可。测试仅创建独立 qa-guangzhou-waist-* 世界；测试代码与编辑工程不进入发行包。本次同步未启动客户端，门扇开合、正反面、玻璃长短段、端部接缝和资源重载仍待 Hibari 独立实机验收。Hoshino 专用列车预警不属于此次共有功能同步。

本地运行 `gradlew.bat build` 时，两端 JAR 的文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.20.1-<yyyyMMdd-HHmmss>-YMTR.jar`。时间取自 Git HEAD 的提交时间（`%ct`，统一为 UTC+8），同一提交重复构建或仅修改工作区时文件名相同。包内版本仍为 `mod_version`。

GitHub Actions、显式传入 `-Pmod_version=<版本>` 或无 `.git` 的源码包使用模组版本命名。两个兼容性检查脚本默认匹配本次提交；检查指定版本时加 `--mod-version <版本>`。

正式包输出到 `fabric/build/libs` 和 `forge/build/libs`，文件名为 `HibariRail-MTRAddons-<Fabric|Forge>-1.20.1-<模组版本>-YMTR.jar`。推送及 PR 工作流构建并检查两端；发布工作流从 1.20.1-v<版本> 标签解析版本，只上传校验后的两份正式包，不上传 sources 或开发依赖。

发布后如需补传，在 Actions → Build release jars → Run workflow 选择 `1.20.1` 分支，填写已发布的完整标签（如 `1.20.1-v1.1.0`）。工作流从该标签取源码，在构建目录中去掉旧的 BMCLAPI 版本清单配置，检查双端发行包后只补传缺少的 JAR，保留原标签和已有附件。
