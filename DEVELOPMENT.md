# 开发与构建

Minecraft 1.20.1，Java 17，Fabric 为主要开发端。根目录统一管理两端：

| 目录 | 内容 |
| --- | --- |
| common/src/main/java | 门体、红石、编号和车站数据等共有逻辑 |
| fabric/src | Fabric 注册、网络、客户端、Mixin 与测试 |
| forge/src | Forge 注册、网络、客户端和平台专属资源 |
| resources | 共用模型、贴图、语言、数据和公开 ID 清单 |
| gradle | Java 17、共享源码与许可打包约定 |

不建立根目录 src。Fabric 构建时将扩展形状模型转换为外部 Extshape 父级；Forge 使用带来源声明的形状移植和共用资源中的完整几何，不改动源资源。

## 命令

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

## 兼容范围

Forge 已对齐 KR 的共有实现：隧道混凝土 12 种形状、默认全高／半高门、Tokyu、广州 2017 和保留注册的兰州门，含红石、盖板显示、地面导向、编号查询和车站显示数据同步。兰州门不出现在创造模式页；不注册 KR 独有门款或线路色、标志方块。

旧 hibarirail:kr_main_* 注册保留，旧物品可转为新 mtr_* ID；NBT 键与世界数据文件名保持兼容。Forge 加载旧 Fabric 配方簿时只清理当前不存在的 extshape: 配方，并先备份受影响的玩家数据。字体兼容资源包仅修正 YMTR 的 legacy_unicode 提供器，字体和第三方许可随包保留。

Forge 与 Fabric 尚未达到所有交互和渲染行为完全一致：YMTR 编辑页面扩展、原生站台箭头屏蔽、部分门扇材质替换和玻璃分层仍沿用 KR Forge 当前的移植进度。构建与包检查通过不代表已完成实机验收；首次切换加载器前备份世界并用副本测试。NeoForge 尚未接入。

编号工具的选门、预览、内外侧编辑与批量保存已接入 Forge，服务端规则与 Fabric 共用 common 的 DoorNumberService；权限检查、门组校验和世界 NBT 格式一致。旧物品转换覆盖玩家刻、打开容器、容器转移、鼠标持有栈和掉落实体，保留数量、物品 NBT 和 Forge 能力数据。

门号查询在排入服务器任务前按玩家限流：单包最多 128 个锚点，允许突发 1024 个、每秒补充 512 个；保存允许突发两次、每秒补充一次。客户端分批查询并重试，断线及世界切换清理状态。Forge 消息固定收发方向，协议版本 2 拒绝不兼容旧端。Release 标签严格校验版本字符，通过环境变量传给 Gradle，推送与发布工作流运行异常标签回归检查。

开发交互回归：分别运行 `gradlew.bat runFabricClient -PkrRuntimeChecks --offline`、`gradlew.bat runForgeClient -PkrRuntimeChecks --offline`，依次启动以免 YMTR 端口冲突。仅此开关加载对应平台 src/test 测试模组；自动创建独立 qa-fixes-* 世界，验证旧别名物品、容器转移、快捷栏、背包、副手、鼠标持有栈、掉落、中键选取、编号预览、内外侧保存、磁盘重读、权限撤销和非法包数量。报告分别在 fabric/build/runtime-checks/report.json、forge/build/runtime-checks/report.json；运行任务要求生成本次的成功报告，测试代码不进入发行 JAR。其他尚未对齐的 Forge 画面和编辑入口仍需另行验收。

2026-12-13 本轮实测：Java 17 下 Fabric 与 Forge 均完成上述交互回归，两个报告的 success 均为 true、stage 均为 14。编号 A01/A02 和外侧 2车3门/2车4门均完成服务端保存、磁盘重读与客户端同步；切换到 YMTR 无编辑权限的冒险模式后拒绝覆盖。测试只使用新建 qa-fixes-* 世界，没有打开原存档。根目录双端 build --offline、令牌桶并发回归、Release 标签回归和发行包检查通过；这不等同于完整旧世界、全部门款画面或正式安装包的全场景验收。

Tokyu 与广州 2017 门灯点亮时使用 IGui.MAX_LIGHT_GLOWING 满亮光照，与 KR 的 Hoshino 基准一致。Tokyu 只叠加既有 50×13 像素灯面的发光层；广州独立椭圆灯面切换满亮光照。熄灭灯面、门牌正文、线路图及门体继续按原有环境光渲染，Fabric 与 Forge 使用相同处理。

2026-12-13 门灯同步验证：两端根构建 build --offline 与发行包检查通过。KR 两端已在独立新建测试世界完成昼夜亮灭专项检查；Hibari 本轮未单独启动客户端验收门灯，不将 KR 的实测结果视为 Hibari 的实机验收。

安装 JEI 或 Jade 时，Fabric、Forge 的 `hibarirail` 所属模组名称统一显示为 `Hibari Railworks`，覆盖 JEI 物品提示及 Jade 的背包、方块提示，保留各提示模组的名称显示条件、格式及其他模组名称；兼容代码不改注册 ID，不要求或内嵌 JEI、Jade。未安装提示模组时不额外添加名称行。此项已通过双端构建与发行包检查，Hibari 独立运行环境尚未单独实测。

## 产物与发布

广州 2017 的独立腰线、门上固定提示贴纸、普通／仅色带玻璃自适应腰线与端部色带已同步到 Fabric、Forge。门扇双模式按整对门选择内容，固定提示贴纸不参与模式切换。“仅色带”只限制盖板，下方腰线与普通线路图玻璃一致。Blockbench 工程、八份 JSON 的导出和校验步骤见 [MODELING.md](MODELING.md)。构建及发布工作流安装 Pillow 并检查导出结果，资源处理和 Fabric 重映射会清除构建目录内的旧输出，避免已经迁移的贴图残留在方块图集。

同时补齐 Fabric 的 Tokyu 单格玻璃盖板空白规则，使其与 KR 和现有 Forge 行为一致。公开编辑工程只保留纹理相对路径，清理旧本机绝对路径；几何、UV、内嵌预览像素和独立 PNG 不变。两份历史贴图脚本的注释也清除内部设计文件和节点标识，注明当前应使用 Blockbench 导出流程。

腰线游戏内验证入口为 `gradlew.bat runFabricClient -PkrRuntimeChecks -PkrWaistChecks --offline` 和对应的 `runForgeClient`，仍需先取得启动许可。测试仅创建独立 qa-guangzhou-waist-* 世界；测试代码与编辑工程不进入发行包。本次同步未启动客户端，门扇开合、正反面、玻璃长短段、端部接缝和资源重载仍待 Hibari 独立实机验收。Hoshino 专用列车预警不属于此次共有功能同步。

根构建输出 fabric/build/libs/Hibari-Railworks-Fabric-1.20.1-<版本>.jar 与 forge/build/libs/Hibari-Railworks-Forge-1.20.1-<版本>.jar。推送及 PR 工作流构建并检查两端；发布工作流从 1.20.1-v<版本> 标签解析版本，只上传校验后的两份正式包，不上传 sources 或开发依赖。
