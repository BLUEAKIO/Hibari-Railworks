# KR-Mod 开发规则

这些规则适用于项目中的人工开发者和自动化编码代理。

## 创造模式标签页

- 所有创造模式标签页只能在 `src/main/java/com/kivotosrailway/KivotosRailwayCreativeTabs.java` 注册。
- 标签页注册 ID 必须以 `kr_minecraft_` 开头，例如 `kr_minecraft_railway_facilities`。
- 对应的语言键必须使用 `itemGroup.kivotosrailway.kr_minecraft_<name>`。
- 注册方块或物品的类不得直接注册创造模式标签页；它们只提供该标签页需要展示的物品列表。
- 新增标签页时，同时添加 `en_us.json` 和 `zh_cn.json` 的语言键，并保持在 `KivotosRailwayCreativeTabs.java` 集中管理。

## 默认屏蔽门

- YMTR 目标版本为 1.20.1-3.6.2.2。
- 默认全高屏蔽门 ID 使用 `kr_main_psd_*`；默认半高屏蔽门 ID 使用 `kr_main_apg_*`。不得恢复或新增不带 `main` 的默认屏蔽门 ID。
- 屏蔽门物品必须加入 `kr_minecraft_railway_facilities` 标签页。
- 屏蔽门纹理和模型放在 `assets/kivotosrailway/.../railway/platform-door`，保留 PNG alpha 通道，并为相关方块使用 `RenderType.cutout()`。
- KR 屏蔽门使用 KR 自有方块实体类型和客户端渲染器注册。全高上盖板的渲染必须跟随 YMTR `mtr:psd_top` 的站名、方向箭头、路线图和线路色带逻辑。修改实体类型、渲染器、放置逻辑或屏蔽门注册前，先确认不会导致动态门扇、全高上盖板或半高玻璃的站名、箭头消失。
- 全高门为三格结构；半高门为两格结构，不能为半高门生成全高门顶罩。
- 独立上盖板在下方放置或拆除普通方块时不得自动移除；只有下方仍为屏蔽门结构时，才更新其屏蔽门相关状态。
- 上盖板使用 `content_type` 状态区分 `door`、`glass`、`end` 和 `none`。自动上盖板根据下方结构设置该状态；独立 `kr_main_psd_top_door`、`kr_main_psd_top_glass`、`kr_main_psd_top_glass_end` 必须分别设置为 `door`、`glass`、`end`。不得注册或恢复泛用 `kr_main_psd_top`。
- `kr_main_psd_door_only`、`kr_main_psd_glass_only` 和 `kr_main_psd_glass_end_only` 仅放置两格高的全高门体、玻璃隔断或端部隔断，不得自动生成上盖板。
- `kr_main_psd_door_only`、`kr_main_psd_glass_only`、`kr_main_psd_glass_end_only` 与三个 `kr_main_psd_top_*` 都是独立注册的实际方块，不能退化为复用完整结构方块的纯物品；必须各自拥有 blockstate、方块语言键和正确的 `asItem()` 返回值。
- `kr_main_psd_glass` 与 `kr_main_psd_glass_only` 必须可通过刷子连接为同一段连续玻璃；不能重新使用 YMTR 仅按同一方块实例连接的默认行为。
- 不得注册或恢复 `kr_main_psd_top`。完整全高结构和独立上盖板必须使用 `kr_main_psd_top_door`、`kr_main_psd_top_glass`、`kr_main_psd_top_glass_end` 三个方块 ID。
- 全高门的方块实体类型必须同时接受 `kr_main_psd_door` 与 `kr_main_psd_door_only`；上盖板方块实体类型必须同时接受三个 `kr_main_psd_top_*` 方块，避免动态门扇或盖板渲染失效。
- 独立 `kr_main_psd_top*` 与各 `kr_main_psd_*_only` 上下叠放时不得建立拆除关联；拆除上盖板不得移除下方的两格结构。

## 图标、线路与建筑方块

- `KivotosRailwayBlocks.java` 仅负责 `kr_minecraft_line_color` 和 `kr_minecraft_building_blocks` 的普通方块。
- 完整线路四件套使用 `registerLineSet`；该方法的登记顺序固定为方块、楼梯、台阶、竖直台阶。
- 隧道混凝土使用 `registerRailConcreteSet`。新增同类方块优先复用已有注册方法。
- 创造模式物品顺序由静态初始化中的注册调用顺序决定。重构时不得改变调用位置或顺序；像 `line_hs_*` 这类原本拆开登记的项目必须保持原位置。
