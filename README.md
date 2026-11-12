# KR-Mod
KivotosRailway 自有mod。借鉴多位前辈内容拼凑而成（

## 1.20.1-v1.0.2 之后的更新

- 默认全高与半高屏蔽门支持红石开门，锁定的门不会因红石供能打开。
- 新增仅显示线路色带的全高玻璃隔断；端部隔断改为直角结构，并调整了模型、贴图和色带转角。
- 线路方块和隧道混凝土新增六种衍生形状，支持按实际水环境含水；线路色彩标签页增加搜索栏。
- 构建环境降为 Java 17，更新 YMTR 构建依赖并补充 Architectury API，同时整理资源名称和四种语言文本。

## 1.20.1-v1.0.3 之后的更新

- 新增 Hoshino 全高屏蔽门的门、玻璃隔断与端部隔断，包含动态门扇、连接模型及碰撞处理。
- Hoshino 上盖板加入随 YMTR 站台和线路数据变化的导向信息、左右方向切换与分叉车站显示，并持续调整玻璃分层渲染、光照和端部门框色带。
- 屏蔽门站台引导地标改用本地贴图；补充[屏蔽门建模与接入指南](docs/platform-door-modeling-guide.md)。
- 加入 PIDS、显示器和电视的模型及贴图资源；它们目前尚未注册为可放置的 KR 方块或物品。

## 运行与开发环境

1.20.1 分支使用 Java 17 和 Fabric。`fabric.mod.json` 声明的依赖包括 Fabric Loader 0.19.3 及以上、Fabric API、Architectury API 9.2.14 及以上、YMTR 1.20.1-3.6.5.2，以及 YJCM 1.2.12+mc1.20 和 ANTE 1.1.0+1.20.1；当前构建也以 YMTR 1.20.1-3.6.5.2 为 API 基准。构建前须将 `MTR-fabric-1.20.1-3.6.5.2.jar` 放入 `run/mods`，供 Gradle 编译和开发运行使用。开发时也将 `MTR-YJCM-1.20-1.2.12.jar` 与 `MTR-ANTE-1.1.0+1.20.1.jar` 放入 `run/mods`，由 Fabric 在开发运行时加载。Gradle 保留后两者的编译引用：YJCM 使用 `modCompileOnly`，ANTE 使用 `compileOnly` 以避开旧版 Loom 对较新构建 JAR 的重映射限制；发行环境仍须分别安装这三个模组，KR-Mod 不会将它们打包进自己的发行文件。

仓库仅跟踪 `run/mods/MTR-fabric-1.20.1-3.6.5.2.jar` 作为 CI 构建依赖；其他 `run/` 内容继续忽略。该 JAR 不会被打包进 KR-Mod。更新 YMTR 时须同步调整 `gradle.properties`、`.gitignore` 和模组元数据。

若 Actions 构建物存储配额已满，在 Actions 中手动运行 `Clean old build artifacts`：先用默认 `dry_run=true` 预览，再设为 `false` 清理本仓库的旧构建物；`keep=0` 会清空本仓库的 Actions 构建物，删除后无法恢复。GitHub 的存储用量更新可能需要 6 至 12 小时，之后再重跑构建上传。正式 Release 附件不受此清理工作流影响。

## 编辑说明

- 请使用 IntelliJ IDEA 打开项目，**不可以使用 Visual Studio & Vs Code 进行的工作**
- 开始编写前请确保环境正确；1.18.2 与 1.20.1 分支均使用 JDK 17
- 创造模式标签页只在 `KivotosRailwayCreativeTabs.java` 注册；标签页 ID 以 `kr_minecraft_` 开头，语言键使用 `itemGroup.kivotosrailway.kr_minecraft_<name>`。
- 新增物品时，在所属注册类提供标签页物品列表，再由 `KivotosRailwayCreativeTabs.java` 统一加入标签页。
- 新增或修改名称时，同步检查 `en_us.json`、`zh_cn.json`、`zh_hk.json` 和 `zh_tw.json`。

## 创造模式标签页

- `kivotosrailway:kr_minecraft_line_color`：图标与线路方块，标签页内可搜索。
- `kivotosrailway:kr_minecraft_building_blocks`：建筑方块。
- `kivotosrailway:kr_minecraft_railway_facilities`：铁道设施与屏蔽门。

## 默认屏蔽门

默认屏蔽门使用 KR 自有 ID，并显示在“KR Minecraft | 铁道设施”标签页：

- 全高屏蔽门：`kr_main_psd_door`、`kr_main_psd_glass`、`kr_main_psd_glass_end`、`kr_main_psd_glass_color_strip`（仅显示色带的玻璃隔断）。
- 半高屏蔽门：`kr_main_apg_door`、`kr_main_apg_glass`、`kr_main_apg_glass_end`。

全高屏蔽门维持三格完整结构：普通门和普通玻璃隔断自动生成 YMTR 的 `mtr:psd_top`；端部隔断与仅显示色带的隔断使用各自的 KR 内部上盖板，以保留 YMTR 的站台关联行为并控制色带渲染。端部隔断上盖板只显示直角转折的线路色带，不显示站名和箭头；仅显示色带的隔断上盖板也不显示站名和箭头。半高屏蔽门为两格结构。上盖板不可单独拿取，也没有无盖板全高部件。屏蔽门贴图和模型保持在 `assets/kivotosrailway/.../railway/platform-door`。

站台方块上的屏蔽门引导地标使用本地 `assets/kivotosrailway/textures/block/railway/platform-door/kr_main_platform_arrow.png`。KR-Mod 内置的常启用资源包 `resourcepacks/platform_door_guide` 将 YMTR 的四个共享 `mtr:block/platform_arrow_*` 模型指向该贴图；修改它会同时影响使用这些模型的 YMTR 站台方块及其 PSD/APG 门，不仅限于 KR 的屏蔽门。

制作其他外观和结构时，参见[屏蔽门建模与接入指南](docs/platform-door-modeling-guide.md)。

Hoshino 全高屏蔽门另有门 `kr_hoshino_psd_door`、玻璃隔断 `kr_hoshino_psd_glass` 和端部隔断 `hoshino_psd_glass_end`，使用不可单独拿取的内部盖板。盖板从 YMTR 数据取得站台编码、站名、线路色和目的地等信息，刷子可切换导向的左右方向；玻璃与门扇分别处理不透明框架和透明玻璃。Hoshino 玻璃采用透明渲染层，不能按默认门的 `cutout` 配置统一处理。

KR 自绘的彩色牌面文字根据线路 RGB 颜色的实际亮度选择黑字或白字，覆盖 Hoshino 目的地、Tokyu 线路／站号牌和兰州换乘标记；固定深灰底或白底的文字保留各自设计配色。YMTR 原生门的文字仍由 YMTR 绘制。

兰州全高屏蔽门使用 `lanzhou_psd_door`、`lanzhou_psd_glass`、`lanzhou_psd_glass_end`，同样在铁道设施标签页。普通门和玻璃使用不可单独拿取的兰州盖板 `lanzhou_psd_top`，端部隔断使用 `lanzhou_psd_glass_end_top`。门盖板的本站／下一站文字由 YMTR 站台和线路数据生成，刷子可切换画面；玻璃盖板以 Figma 排版为基础，从 YMTR 当前线路生成整条线路的全部车站及各站可识别的换乘线路信息，线路较长时按玻璃连续段宽度缩放。底部蓝色横条连续铺满；线路方向可随刷子的方向设置翻转。端部盖板仅绘制线路色带。门扇模型由专用渲染器随 YMTR 开度移动。兰州玻璃目前只有一组外形，刷子能调整连接状态，但尚无不同连接外形的模型。

KR 的默认全高与半高门、Hoshino、兰州和 Tokyu 全高门按普通门式邻接供能规则支持红石开门：门体下部、上部及上部正上方任一位置周围收到红石信号，即会以手动开门的优先级打开该门；检测范围包括上方、下方和四个水平方向。门体下部正下方一格的通电红石线，以及全高门上盖板顶面铺设的通电红石线也会被识别。双门结构的任一侧收到供电时，左右两扇会同步开关。红石失电后关闭并恢复列车系统控制；锁定的门不会被红石打开。该输入每 4 游戏刻检查一次。KR-Mod 不再向 YMTR 原生屏蔽门注入红石开门逻辑。

## 线路与车站编号

铁道设施标签页首位的 `kr_console` 是 KR 独立控制台物品；手持对空右键可打开线路搜索列表，同名同色的不同方向合并为一条线路。进入后可切换查看各方向的起终点，并统一编辑线路代码及所有方向的沿线站号。「交路设置」可逐条给 YMTR 行驶交路标注普通、快速或自定义名称，数据按 Route ID 保存在 KR 世界数据中。

手持 `kr_console` 对着 KR 默认全高／半高、Hoshino、兰州或 Tokyu 屏蔽门的门体、玻璃或顶盖右键，可打开对应款式的显示配置页。页面自动识别站台和显示正面，可选择自动模式或按勾选顺序手动保存多条本站可上车的交路；手动不选时不显示线路服务。配置按维度、款式、车站 ID、站台 ID 和正面朝向分别保存，作用于本站台同款式同正面的门，而非单独门组。旧版 Hoshino 配置会自动归入 Hoshino 款式。页面提供首条交路摘要、权限校验和修订冲突提示。当前不按门面容量限制可选数量：Hoshino 画面仍只呈现首条和至多一个同色分支；兰州与 Tokyu 使用所选首条生成既有画面；默认全高与半高门在手动模式下使用简明线路画面。各款式的完整多交路排版和最终画面预览尚未实现；端部及仅色带部件仍不显示线路文字。

YMTR 的线路编辑页由 KR-Mod 注入“线路代码”字段，并按线路站序列出可滚动的站号输入框；关闭线路页时批量保存改动。车站编辑页仍保留“车站编号”入口，按本站接入线路的颜色去重。同色上下行共用编号，不同颜色可分别填写相同站号，例如 `JY-01` 与 `JJ-01`。数据保存在 KR 的世界数据中并同步给客户端，不改动 YMTR 原有车站、线路序列化格式；Tokyu 屏蔽门已使用这些编号，其他屏蔽门与 PIDS 画面尚未接入。

## PIDS

铁道设施标签页新增 `kr_pids` 双面站台信息屏。放置时需要横向两个空位；用 YMTR 的刷子右击，可沿用 YMTR 的 PIDS 配置界面选择站台。屏幕读取 YMTR 的站台时刻表，显示最近两班车的线路、目的地和预计到站时间；没有班次时显示空闲提示。原有的双面斜置 `minecraft:geometry` 模型由专用渲染器绘制，显示文字覆盖在两侧屏幕上。当前为首版实现，游戏内的模型对齐和显示效果仍需验证。

立柱、独立显示器和电视目前仍只有模型与贴图，尚未注册为可放置物件。YJCM 的预设机制和 ANTE 的脚本画面未接入此屏幕。

## 普通方块注册

`KivotosRailwayBlocks.java` 负责图标、线路和建筑方块。完整线路方块通过 `registerLineSet` 注册，原有顺序为方块、楼梯、台阶、竖直台阶、横条和竖条，随后追加竖直楼梯、栅栏、栅栏门、墙、按钮和压力板；隧道混凝土使用相同顺序。横条为半高、半深的四分之一方块，竖条为位于方块四角之一的竖直四分之一方块。支持含水的形状在干燥位置默认无水，放入已有水的位置时才会含水。创造模式物品顺序取决于这些方法调用的顺序。

## 借物表

- 隧道混凝土：贴图借用了 [Metropolis](https://github.com/DoveCotMC/Metropolis)
- 站台方块上的屏蔽门引导地标：原始贴图来自 [YMTR](https://github.com/KivotosRailway/Yomis-Minecraft-Transit-Railway)

## 鸣谢

- Extshape：扩展的方块的响应代码
- Metropolis：一部分与屏蔽门有关的代码的灵感
- GitHub Copilot：没他这个模组应该是写不出来的（
- ChatGPT Codex：同上
- Google Gemini：同上
- 以及所有提供过帮助的朋友们：不管是技术上的还是精神上的，感谢你们的支持和鼓励！
