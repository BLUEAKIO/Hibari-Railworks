# KR-Mod 开发规则

适用于本仓库的人工开发者和自动化编码代理。修改现有功能时先核对代码与实际依赖，再参考 docs；设计文档中的规划不等于已实现。

## 基准与构建

- 当前目标为 Fabric 1.20.1、Java 17。修改最低版本或依赖时同步核对 `gradle.properties`、`build.gradle`、`fabric.mod.json` 和 `docs/development.md`。
- YMTR API 基准是 `1.20.1-3.6.6`。涉及 YMTR 的方块、实体、站台数据、放置或渲染时，先查 [指定源码提交 2604613](https://github.com/yomi-china/Yomis-Minecraft-Transit-Railway/commit/2604613ec56762a2a30d24faa1d4b7aa38d9684c)，再以 `run/mods/MTR-fabric-1.20.1-3.6.6.jar` 核对实际 API。构建必须提供该 JAR；仓库跟踪它供 CI 使用，但 KR 发行 JAR 不内嵌 YMTR。
- Fabric API、Architectury API、Extshape、YMTR、YJCM 和 ANTE 是独立安装的运行时前置。YJCM 与 ANTE 的开发 JAR 分别由 `gradle.properties` 指定；当前 Gradle 仅在文件存在时将其加入编译类路径，不将它们打包。不要把 YJCM／ANTE 的客户端显示接口当作服务端列车控制接口。
- 涉及 YJCM 的 PIDS／预设或 ANTE 的数据／脚本时，分别核对 [YJCM](https://github.com/KivotosRailway/Yomis-Joban-Client-Mod) 和 [ANTE](https://github.com/aphrodite281/mtr-ante) 源码及 `run/mods` 中实际使用的 JAR，不凭其他版本猜测接口。
- `imgui-java` 的 binding、后端及 Windows／Linux／macOS 原生库通过 Jar-in-Jar 随 KR 分发；不要误列为玩家另装的 Fabric 前置。扩展形状行为和模型父级由 Extshape 运行时提供，不复制 Extshape 的 Java 类或模型模板进发行 JAR。

## 注册、资源与存档兼容

- 创造模式标签页只在 `KivotosRailwayCreativeTabs.java` 注册；ID 使用 `kr_minecraft_` 前缀，语言键使用 `itemGroup.kivotosrailway.kr_minecraft_<name>`。维护 `en_us`、`zh_cn`、`zh_hk`、`zh_tw` 四种语言。线路色标签页保持 `CATEGORY` 类型和限定本页物品的搜索；`kr_console` 始终排在铁道设施页第一项。
- 方块与物品的现有注册 ID、创造模式顺序和世界 NBT 键属于存档兼容边界。重构门体、线路形状或数据结构时，不擅自重命名 ID、改变放置高度或清除旧配置。
- `KivotosRailwayBlocks.java` 管理图标、线路和建筑方块。线路及隧道混凝土先登记原六件套，再登记竖直楼梯、栅栏、栅栏门、墙、按钮、压力板；保持原顺序。新增资源同步维护 blockstate、模型、物品模型、标签和四种语言。`tools/generate_shape_assets.py` 不应覆盖原六件套，也不应为资源不全的 `line_hs_*` 生成新增形状。
- 竖直台阶、横条、竖条和竖直楼梯经 `KrExtshapeCompatBlocks` 接入 Extshape；`processResources` 才把发行模型转换为 `extshape:block/...` 父级。检查旧世界的方向、碰撞、掉落和含水状态；干燥位置不能凭空出现水。

## KR 控制台与配置保存

- `kr_console` 对空右键打开线路控制台，对支持的 KR 屏蔽门右键打开固定现场目标的配置页。控制台及其线路、编码、交路、屏蔽门配置与预览子页统一使用 `KrImGuiScreen` 下的 ImGui；YMTR 自带编辑页及其 KR 注入入口是另一条兼容路径。
- 只在客户端渲染线程创建、打开和绘制 ImGui 屏幕；保留 `KrImGuiProbeScreen` 的输入、字体、GL 状态与释放流程。内置中文字体优先，系统字体仅作回退；字体全失败须提示，不以缺中文字形的默认字体假装可用。世界内门牌与闪灯继续由原方块实体渲染器绘制，不能改成 ImGui。
- 线路代码、同色车站编号、交路名称保存在 KR 数据中，不修改 YMTR 的线路或车站序列化。线路色牌面文字默认白色，玩家可在控制台改黑色，不恢复自动对比度判断；Hoshino 白底徽标内的站台号始终使用线路色。
- 控制台及屏蔽门配置保存须等待服务端回执。保持权限、维度、对象、修订号和请求编号校验；冲突、拒绝或超时保留草稿并显示结果，不能仅凭发包就宣称保存成功。

## 屏蔽门结构与开关

- KR 默认全高、Hoshino、兰州、Tokyu 全高门保持三格结构；KR 默认半高门保持两格结构。普通默认全高门与普通玻璃沿用 YMTR `mtr:psd_top`；默认门的端部及仅色带玻璃使用各自的内部盖板，不新增可单独取得的上盖板或无盖板物品。默认端部隔断及其 `_mirrored` 模型保持直角连接；默认端部和仅色带盖板只绘制色带。
- Hoshino 和兰州玻璃的半透明层与不透明框架分层绘制，检查透过前排门能否看到后排门。修改门扇、盖板、UV 或透明度时同时检查普通、端部、左右方向和双扇动画。
- KR 门每 4 游戏刻检查成对门及下部、上部、盖板附近的红石供能；包括门下通电红石线和全高盖板顶面红石线。任一扇受电则同步开双扇；锁定门不能被红石打开。通电期间红石优先于列车关门命令，失电后按现有逻辑关闭并等待列车系统再次控制。不要向 YMTR 原生 PSD／APG 门或电梯门注入这套红石逻辑。
- Hoshino、兰州、Tokyu 的 YMTR `setOpen(int)` 经 `KrYmtrDoorSignalAdapter` 转成 `KrDoorOpenCommand`，由 `KrDoorOpeningState` 合并红石状态，再写回 YMTR 门实体；KR 默认全高／半高门仍保留原实现。未来接入其它列车模组应另写服务端探测与适配器，不把客户端 PIDS 或盖板数据当作开门信号，也不声称目前已脱离 YMTR 运行。

## 屏蔽门显示

- Hoshino、兰州、Tokyu 的客户端 YMTR 数据先由 `KrYmtrPsdDisplayAdapter` 转为不含 YMTR 类型的 `KrPsdDisplaySnapshot`，再交世界内盖板渲染器；默认门的手动多交路画面也使用该快照，未配置时的普通盖板仍沿用 YMTR 原生画面。增加数据来源时扩展适配边界，不把另一模组对象直接塞进各款贴图缓存。
- `KrPsdDisplayData` 按维度、门款式、车站、站台和正面保存站台默认配置；连续门组可覆盖它。五类 KR 门都可现场编辑。手动模式保存有序的 Route ID 多选；空列表表示有意不显示，失效或本站不能上车的 Route 不得被同名、同色线路自动替换。每条交路独立解析下一可乘坐站、终点和停站。
- 保留自动与未定制单交路的原款画面；Hoshino 两条可合并交路可用原款分叉牌面，其他多交路显示使用服务牌。盖板信息只出现在面向站台的一侧；修改画面时核对起终点、分叉、长站名、双交路、透明层和灯，不重复绘制文字或背景。
- 文字清晰度按实际显示面积与像素密度比较，不只比较纹理倍率。各款贴图缓存共用 `KrPsdTextureQuality` 的密度与纹理上限；改变布局时同时核对预览、溢出判定、连续玻璃宽度与资源重载后的缓存释放。

## PIDS、许可与验证

- `kr_pids` 已注册为双面、双格站台信息屏，沿用 YMTR 刷子选择站台，当前显示最近两班车。`pids.json` 是由 `KrPidsGeometry` 读取的 `minecraft:geometry`，不是普通方块模型。正式物品图标和更多显示模式尚未完成；立柱、独立显示器和电视目前只有资源，不能写成已可放置。
- 根目录 `LICENSE` 声明 KR 自有内容；`THIRD_PARTY_NOTICES.md` 保持简短，集中收录的第三方许可原文放 `LICENSES/third-party/` 并随 JAR 提供。字体及内嵌库还保留各自随包许可。复制或改动外部贴图、模型、字体、代码时核对文件来源、原许可与署名，不把单独安装的前置说成已打包。
- Java 改动至少执行 `gradlew.bat build`（可在依赖已缓存时加 `--offline`）。改渲染、输入、门体或旧存档兼容时还需对应的游戏内验证；构建成功不代表这些场景已验收。只改文档时检查链接与 `git diff --check`。更新状态说明时区分代码已实现、仅在 docs 规划、尚待实机验证。
