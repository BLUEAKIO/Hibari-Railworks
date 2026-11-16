# KR-Mod 开发规则

这些规则适用于项目中的人工开发者和自动化编码代理。

## YMTR 源码基准

- 本项目引用的 YMTR 代码以 [yomi-china/Yomis-Minecraft-Transit-Railway@2604613](https://github.com/yomi-china/Yomis-Minecraft-Transit-Railway/commit/2604613ec56762a2a30d24faa1d4b7aa38d9684c) 为准。
- 涉及 YMTR API、方块行为、实体类型、渲染器或放置逻辑时，必须优先查阅上述仓库的对应源码，不得仅凭记忆或其他分支推断。
- 涉及 YJCM 的 PIDS、预设或配置逻辑时，查阅 [KivotosRailway/Yomis-Joban-Client-Mod](https://github.com/KivotosRailway/Yomis-Joban-Client-Mod)；涉及 ANTE 的数据或脚本接口时，查阅 [aphrodite281/mtr-ante](https://github.com/aphrodite281/mtr-ante)，并以指定版本 JAR 核对实际 API。不要把三者的客户端显示能力误认为服务端列车控制接口。

## Java 与构建

- 本项目的编译与运行环境统一使用 Java 17；构建脚本、模组元数据和开发文档中的 Java 版本必须保持一致，未经明确要求不得提高最低 Java 版本。
- 当前构建以 YMTR 1.20.1-3.6.6 为 API 基准，并依赖 Architectury API 9.2.14 与 Extshape 1.20.1 Fabric 版；修改依赖时同步核对 `gradle.properties`、`build.gradle` 和 `fabric.mod.json`。模组元数据目前仅允许 YMTR 1.20.1-3.6.6；以指定提交的源码和 `run/mods/MTR-fabric-1.20.1-3.6.6.jar` 核对实际 API。构建时须提供该 JAR，且不得将其打包进 KR-Mod。扩展形状方块通过 Extshape 运行时依赖提供实现，KR 的原有注册 ID 与创造模式标签页保持不变；不要将 Extshape 的 Java 实现或模型模板复制进发行 JAR。
- YJCM 与 ANTE 分别按 `run/mods` 中的 `MTR-YJCM-1.20-1.2.12.jar` 和 `MTR-ANTE-1.1.0+1.20.1.jar` 接入；Fabric 模组 ID 分别为 `jsblock` 和 `mtrsteamloco`，当前是运行时必需依赖。Gradle 保留两者的编译引用：YJCM 使用 `modCompileOnly`，ANTE 因其 JAR 使用 Architectury Loom 1.9.424 构建，使用无需旧版 Loom 重映射的 `compileOnly`。开发运行时由 Fabric 从 `run/mods` 加载，发行环境须单独安装；不得将这些 JAR 打包进 KR-Mod。修改版本时同步核对 JAR 内 `fabric.mod.json` 与本项目的依赖声明。

## 创造模式标签页

- 所有创造模式标签页只能在 `src/main/java/com/kivotosrailway/KivotosRailwayCreativeTabs.java` 注册。
- 标签页注册 ID 必须以 `kr_minecraft_` 开头，例如 `kr_minecraft_railway_facilities`。
- 对应的语言键必须使用 `itemGroup.kivotosrailway.kr_minecraft_<name>`。
- 注册方块或物品的类不得直接注册创造模式标签页；它们只提供该标签页需要展示的物品列表。
- 新增或修改标签页名称时，同步维护 `en_us.json`、`zh_cn.json`、`zh_hk.json` 和 `zh_tw.json` 的语言键，并保持在 `KivotosRailwayCreativeTabs.java` 集中管理。
- `kr_minecraft_line_color` 标签页使用客户端 Mixin 提供搜索栏，但仍须保持 `CATEGORY` 类型，以便物品留在全局搜索索引中；修改搜索逻辑时检查搜索结果只包含该标签页物品。
- KR 独立控制台物品 `kr_console` 必须是 `kr_minecraft_railway_facilities` 标签页的第一项；现有屏蔽门与设施物品的相对顺序保持不变。

## 默认屏蔽门

- YMTR 构建基准为 1.20.1-3.6.6；模组元数据中的兼容版本要求见“Java 与构建”。
- 默认全高屏蔽门 ID 使用 `kr_main_psd_*`；默认半高屏蔽门 ID 使用 `kr_main_apg_*`。
- 屏蔽门物品必须加入 `kr_minecraft_railway_facilities` 标签页；纹理和模型放在 `assets/kivotosrailway/.../railway/platform-door`，保留 PNG alpha 通道。默认门使用 `RenderType.cutout()`；Hoshino 玻璃使用透明层并将不透明框架分层绘制，不得统一改为 `cutout` 或全模型透明。
- 全高屏蔽门保持完整三格结构：普通门与普通玻璃隔断使用 YMTR `mtr:psd_top`；端部隔断 `kr_main_psd_glass_end` 和仅显示色带的玻璃隔断 `kr_main_psd_glass_color_strip` 使用各自的内部 KR 上盖板，均继承 YMTR `BlockPSDTop` 逻辑且不提供独立物品。不得新增可单独拿取的上盖板、无盖板门体或玻璃隔断的 `kr_main_psd_top_*`、`kr_main_psd_*_only` 方块和物品，除非需求再次明确变更。
- 端部隔断的下层、上层和顶盖模型须保持直角连接；修改贴图、几何或 UV 时同时检查普通版与 `_mirrored` 版，以及对应的方块状态和色带转角。端部顶盖只渲染线路色带，不渲染站名和箭头；仅显示色带的隔断顶盖同样不渲染站名和箭头。
- 全高门为三格结构；半高门为两格结构，不能为半高门生成全高门顶罩。修改实体类型、渲染器、放置逻辑或屏蔽门注册前，确认普通门的动态门扇、全高上盖板及半高玻璃原有的站名和箭头仍正常工作。
- KR 默认全高与半高门、Hoshino、兰州和 Tokyu 全高门按普通门式邻接供能规则支持红石开门：每 4 游戏刻检查门体下部、上部及上部正上方各自周围的供能信号，覆盖上方、下方及四个水平方向；门体下部正下方一格的通电红石线、全高门上盖板顶面铺设的通电红石线也必须识别。双门结构的任一侧供电时必须同步开关左右两扇。通电期间红石属于手动开门，优先级高于列车系统，任何列车写入的关门值都必须保持门为完全开启；失电后关闭并恢复列车系统控制。锁定的门不得因红石供能打开。
- KR 不向 YMTR 原生 `psd_door_1`、`psd_door_2` 和 `apg_door` 注入红石逻辑；原生门行为由 YMTR 自身决定，KR 门的红石状态不得改变电梯门行为。

## Hoshino 全高屏蔽门

- Hoshino 门、玻璃隔断和端部隔断分别由 `KrHoshinoPsdDoorBlock`、`KrHoshinoPsdGlassBlock`、`KrHoshinoPsdGlassEndBlock` 实现，使用内部 `KrHoshinoPsdTopBlock` 盖板；物品由 `KivotosRailwayFacilities` 登记。维护时保留三格结构、门扇动画、玻璃连接状态和端门直角连接。
- 门扇由 `KrHoshinoPsdDoorRenderer` 分别绘制框架与玻璃；固定玻璃由 `KrHoshinoPsdLayeredModel` 分层。修改透明度、光照或模型时同时检查透过前排 Hoshino 门能否看见后排 Hoshino 门，不能只验证与默认门混用的场景。
- 上盖板信息由 `KrHoshinoPsdTopRenderer` 从 YMTR 客户端站台和线路数据取得，并由 `KrHoshinoPsdSignTextureCache` 合成画面；刷子切换左右方向。修改站名、站台编码、分叉导向或灯效果时，应同时检查起点、终点、分叉及长站名，并保持信息只出现在面向站台的一侧。

## PIDS 资源与接入状态

- `kr_pids` 是已注册的双面站台信息屏，物品位于铁道设施标签页。它继承 YMTR 的双格 PIDS 放置与刷子配置逻辑；目前显示最近两班车的线路、目的地和到站时间。其站台选择和班次筛选使用 YMTR 的 PIDS 数据接口，屏幕画面由 KR 自己渲染；不要把 YJCM／ANTE 的客户端显示能力误认为服务端控制数据。
- `assets/kivotosrailway/models/block/appliance/pids/pids.json` 为 `minecraft:geometry` 格式，由 `KrPidsGeometry` 自定义渲染器读取并绘制，不能直接作为普通 Java 方块模型。修改骨骼、屏幕旋转或贴图时，检查双面内容是否都与模型面板对齐。当前物品图标只是复用原有贴图，正式图标和更多显示模式尚未制作。
- 立柱、独立显示器和电视仍仅有模型及贴图资源，尚未注册为 KR 可放置方块或物品；不得在文档中称其已可使用。

## 图标、线路与建筑方块

- `KivotosRailwayBlocks.java` 仅负责 `kr_minecraft_line_color` 和 `kr_minecraft_building_blocks` 的普通方块。
- 完整线路六件套使用 `registerLineSet`；原有登记顺序固定为方块、楼梯、台阶、竖直台阶，随后追加横条（`quarter_piece`）和竖条（`vertical_quarter_piece`）。隧道混凝土使用 `registerRailConcreteSet` 并保持相同顺序。
- 在原有六件套之后，`registerAdditionalShapes` 依次登记竖直楼梯、栅栏、栅栏门、墙、按钮和压力板；新增线路或隧道混凝土系列时，同步生成方块状态、模型、物品模型、标签和四种语言文本。现有资源生成脚本为 `tools/generate_shape_assets.py`，不应覆盖原有六件套资源，也不应为尚无完整资源的 `line_hs_*` 占位方块生成新增的六种形状。
- 支持含水的衍生方块默认必须是干燥状态；仅放置在已有水的位置或实际灌水后，`waterlogged` 才应为 `true`。修改放置、邻居更新或模型状态时须检查干燥位置不会凭空出现水。
- 创造模式物品顺序由静态初始化中的注册调用顺序决定；重构时不得改变调用位置或顺序，像 `line_hs_*` 这类原本拆开登记的项目必须保持原位置。
