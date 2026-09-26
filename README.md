# KR-Mod
KivotosRailway 自有mod。借鉴多位前辈内容拼凑而成（

## 编辑说明
- 请使用 IntelliJ IDEA 打开项目，**不可以使用 Visual Studio & Vs Code 进行的工作**
- 开始编写前请确保环境正确；1.18.2 与 1.20.1 分支均使用 JDK 17
- 创造模式标签页只在 `KivotosRailwayCreativeTabs.java` 注册；所有标签页 ID 和语言键必须以 `kr_minecraft_` 开头。
- 新增物品时，在所属注册类提供标签页物品列表，再由 `KivotosRailwayCreativeTabs.java` 统一加入标签页。

## 创造模式标签页

- `kivotosrailway:kr_minecraft_line_color`：图标与线路方块。
- `kivotosrailway:kr_minecraft_building_blocks`：建筑方块。
- `kivotosrailway:kr_minecraft_railway_facilities`：铁道设施与屏蔽门。

## 默认屏蔽门

项目依赖 YMTR 1.20.1-3.6.2.2。默认屏蔽门使用 KR 自有 ID，并显示在“KR Minecraft | 铁道设施”标签页：

- 全高屏蔽门：`kr_main_psd_door`、`kr_main_psd_glass`、`kr_main_psd_glass_end`。
- 半高屏蔽门：`kr_main_apg_door`、`kr_main_apg_glass`、`kr_main_apg_glass_end`。

全高屏蔽门维持原有三格完整结构，放置时自动生成 YMTR 的 `mtr:psd_top` 上盖板；半高屏蔽门为两格结构。当前不提供可单独拿取的上盖板或无盖板全高部件。屏蔽门贴图和模型保持在 `assets/kivotosrailway/.../railway/platform-door`，不按部件拆分模型目录。

默认全高与半高门按普通门式邻接供能规则支持红石开门：门体下部、上部及上部正上方任一位置周围收到红石信号，即会以手动开门的优先级打开该门；检测范围包括上方、下方和四个水平方向。门体下部正下方一格的通电红石线，以及全高门上盖板顶面铺设的通电红石线也会被识别。双门结构的任一侧收到供电时，左右两扇会同步开关。红石失电后关闭并恢复列车系统控制。该输入每 4 游戏刻检查一次，仅作用于 KR 默认门。

## 普通方块注册

`KivotosRailwayBlocks.java` 负责图标、线路和建筑方块。完整线路方块通过 `registerLineSet` 注册，顺序为方块、楼梯、台阶、竖直台阶、横条和竖条；隧道混凝土使用相同顺序。横条为半高、半深的四分之一方块，竖条为位于方块四角之一的竖直四分之一方块。创造模式物品顺序取决于这些方法调用的顺序。

## 借物表
- 隧道混凝土：贴图借用了 [Metropolis](https://github.com/DoveCotMC/Metropolis)

## 鸣谢
- Extshape：扩展的方块的响应代码
- Metropolis：一部分与屏蔽门有关的代码的灵感
- GitHub Copilot：没他这个模组应该是写不出来的（
- ChatGPT Codex：同上
- Google Gemini：同上
- 以及所有提供过帮助的朋友们：不管是技术上的还是精神上的，感谢你们的支持和鼓励！
