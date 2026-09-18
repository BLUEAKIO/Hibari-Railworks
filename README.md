# KR-Mod
KivotosRailway 自有mod。借鉴多位前辈内容拼凑而成（

## 编辑说明
- 请使用 IntelliJ IDEA 打开项目，**不可以使用 Visual Studio & Vs Code 进行的工作**
- 开始编写前请确保环境正确，位于 1.18.2 分支时请使用 Jdk 17，位于 1.20.1 分支时请使用 Jdk 21
- 创造模式标签页只在 `KivotosRailwayCreativeTabs.java` 注册；所有标签页 ID 和语言键必须以 `kr_minecraft_` 开头。
- 新增物品时，在所属注册类提供标签页物品列表，再由 `KivotosRailwayCreativeTabs.java` 统一加入标签页。

## 创造模式标签页

标签页统一在 `src/main/java/com/kivotosrailway/KivotosRailwayCreativeTabs.java` 注册：

- `kivotosrailway:kr_minecraft_line_color`：图标与线路方块。
- `kivotosrailway:kr_minecraft_building_blocks`：建筑方块。
- `kivotosrailway:kr_minecraft_railway_facilities`：铁道设施与屏蔽门。

## 默认屏蔽门

项目依赖 YMTR 1.20.1-3.6.2.2。默认屏蔽门使用 KR 自有 ID，并显示在“KR Minecraft | 铁道设施”标签页：

- 全高屏蔽门：`kr_main_psd_door`、`kr_main_psd_glass`、`kr_main_psd_glass_end`。
- 半高屏蔽门：`kr_main_apg_door`、`kr_main_apg_glass`、`kr_main_apg_glass_end`。

全高门为三格结构，半高门为两格结构。完整全高门放置时会自动生成对应的上盖板；可单独放置的上盖板仅使用按用途拆分的物品 ID。独立上盖板在下方普通方块被放置或拆除时会保留。门扇、全高上盖板和半高玻璃的动态内容均使用 KR 自有方块实体类型；上盖板沿用 YMTR 的站名、方向箭头、路线图和线路色带显示逻辑。屏蔽门贴图和模型位于 `assets/kivotosrailway/.../railway/platform-door`。

独立全高部件：

- `kr_main_psd_top_door`：固定为门上盖板状态，显示门对应的站名或方向箭头。
- `kr_main_psd_top_glass`：固定为玻璃上盖板状态，显示路线图或方向箭头。
- `kr_main_psd_top_glass_end`：固定为端部隔断上盖板状态，不显示站名或路线图。
- `kr_main_psd_door_only`：仅放置双门门体，不生成上盖板。
- `kr_main_psd_glass_only`：仅放置玻璃隔断，不生成上盖板。
- `kr_main_psd_glass_end_only`：仅放置端部隔断，不生成上盖板。

每个独立部件都有自己的方块 ID，因此方块名称会正确区分“有盖板”“无盖板”和“盖板本体”。这些独立上盖板与两格门体、玻璃隔断可以上下叠放，但不形成拆除关联：拆除任一上盖板不会拆除下方结构。

## 普通方块注册

`KivotosRailwayBlocks.java` 负责图标、线路和建筑方块。完整的线路四件套通过 `registerLineSet` 注册，固定顺序为方块、楼梯、台阶、竖直台阶。隧道混凝土四件套通过 `registerRailConcreteSet` 注册。创造模式物品顺序取决于这些方法调用的顺序。

## 借物表
- 隧道混凝土：贴图借用了 [Metropolis](https://github.com/DoveCotMC/Metropolis)

## 鸣谢
- GitHub Copilot：没他这个模组应该是写不出来的（
- ChatGPT Codex：同上
- Google Gemini：同上
- 以及所有提供过帮助的朋友们：不管是技术上的还是精神上的，感谢你们的支持和鼓励！
