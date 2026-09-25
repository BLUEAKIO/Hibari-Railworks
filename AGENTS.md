# KR-Mod 开发规则

这些规则适用于项目中的人工开发者和自动化编码代理。

## YMTR 源码基准

- 本项目引用的 YMTR 代码以 [KivotosRailway/Yomis-Minecraft-Transit-Railway](https://github.com/KivotosRailway/Yomis-Minecraft-Transit-Railway) 为准。
- 涉及 YMTR API、方块行为、实体类型、渲染器或放置逻辑时，必须优先查阅上述仓库的对应源码，不得仅凭记忆或其他分支推断。

## Java 与构建

- 本项目的编译与运行环境统一使用 Java 17；构建脚本、模组元数据和开发文档中的 Java 版本必须保持一致，未经明确要求不得提高最低 Java 版本。

## 创造模式标签页

- 所有创造模式标签页只能在 `src/main/java/com/kivotosrailway/KivotosRailwayCreativeTabs.java` 注册。
- 标签页注册 ID 必须以 `kr_minecraft_` 开头，例如 `kr_minecraft_railway_facilities`。
- 对应的语言键必须使用 `itemGroup.kivotosrailway.kr_minecraft_<name>`。
- 注册方块或物品的类不得直接注册创造模式标签页；它们只提供该标签页需要展示的物品列表。
- 新增标签页时，同时添加 `en_us.json` 和 `zh_cn.json` 的语言键，并保持在 `KivotosRailwayCreativeTabs.java` 集中管理。

## 默认屏蔽门

- YMTR 目标版本为 1.20.1-3.6.2.2。
- 默认全高屏蔽门 ID 使用 `kr_main_psd_*`；默认半高屏蔽门 ID 使用 `kr_main_apg_*`。
- 屏蔽门物品必须加入 `kr_minecraft_railway_facilities` 标签页；纹理和模型放在 `assets/kivotosrailway/.../railway/platform-door`，保留 PNG alpha 通道，并为相关方块使用 `RenderType.cutout()`。
- 默认全高屏蔽门保持原有完整三格结构，放置时使用 YMTR `mtr:psd_top` 的上盖板逻辑。不得新增独立上盖板、无盖板门体或玻璃隔断的 `kr_main_psd_top_*`、`kr_main_psd_*_only` 方块和物品，除非需求再次明确变更。
- 全高门为三格结构；半高门为两格结构，不能为半高门生成全高门顶罩。修改实体类型、渲染器、放置逻辑或屏蔽门注册前，确认不会导致动态门扇、全高上盖板或半高玻璃的站名、箭头消失。
- 默认全高与半高门按普通门式邻接供能规则支持红石开门：每 4 游戏刻检查门体下部、上部及上部正上方各自周围的供能信号，覆盖上方、下方及四个水平方向；门体下部正下方一格的通电红石线、全高门上盖板顶面铺设的通电红石线也必须识别。双门结构的任一侧供电时必须同步开关左右两扇。通电期间红石属于手动开门，优先级高于列车系统，任何列车写入的关门值都必须保持门为完全开启；失电后关闭并恢复列车系统控制。该规则仅适用于 KR 默认门。

## 图标、线路与建筑方块

- `KivotosRailwayBlocks.java` 仅负责 `kr_minecraft_line_color` 和 `kr_minecraft_building_blocks` 的普通方块。
- 完整线路六件套使用 `registerLineSet`；原有登记顺序固定为方块、楼梯、台阶、竖直台阶，随后追加横条（`quarter_piece`）和竖条（`vertical_quarter_piece`）。隧道混凝土使用 `registerRailConcreteSet` 并保持相同顺序。
- 创造模式物品顺序由静态初始化中的注册调用顺序决定；重构时不得改变调用位置或顺序，像 `line_hs_*` 这类原本拆开登记的项目必须保持原位置。
