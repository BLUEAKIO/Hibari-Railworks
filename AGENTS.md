# Hibari Railworks 开发规则

适用于本仓库。修改现有功能时先核对代码与实际依赖；内部设计资料不随公开仓库发布。

## 基准与依赖

- Hibari 与 KR-Mod 不能同时安装：两者共享 hibarirail 注册 ID，模组元数据已声明互斥。

- 本分支默认 Minecraft 1.20.1 + YMTR，另支持 1.18.2 + 原版 MTR 3.2.2-hotfix-1，使用 Java 17，以 Fabric 为主要开发端。顶层按 `common`（共用 Java）、`fabric`（Fabric 实现与测试）、`forge`（Forge 实现与配置）、`resources`（共有资源）分工；不建立根目录 `src`。根目录 settings.gradle 纳入 fabric、forge；build 同时构建两端。runFabricClient 与 runForgeClient 分别使用 run/、forge/run/。修改依赖同步核对两端 build.gradle、gradle.properties 和模组元数据；具体命令及已知差异见 DEVELOPMENT.md。
- 改动共用代码时两个版本均需构建和检查。1.18.2 先执行 `python scripts/fetch_mtr_1182.py`，构建加 `-Pminecraft_version=1.18.2`，两个检查脚本加 `--legacy`。旧版适配在各模块的 `src/1.18.2` 及 `scripts/legacy_sources.py`，禁止直接编辑构建生成的源码。
- 1.20.1 的 YMTR API 基准为 1.20.1-3.6.7.1。涉及其方块、实体、站台数据、放置或渲染时，先查 [指定源码提交 6cebeed9](https://github.com/yomi-china/Yomis-Minecraft-Transit-Railway/commit/6cebeed91b42ee9f486b5d42005ad01ecdc80c07)，再核对对应平台的 `run/mods/MTR-fabric-1.20.1-3.6.7.1.jar` 或 `forge/local-deps/MTR-forge-1.20.1-3.6.7.1.jar`。两份 JAR 供开发和 CI 使用，不内嵌进发行包。
- 1.20.1 的 Fabric 端以 Fabric API 和 YMTR 为运行时前置；Forge 端以对应 YMTR 为运行时前置。Hibari 不单独声明 Architectury API 前置，但当前 YMTR 仍需它，开发环境继续加载。两端直接使用 resources 中的扩展形状模型，不改写为 Extshape 父模型。两端共用四类形状及水平角方向的移植实现，保留 SolidBlock 的来源声明及 LGPL v3 许可，不打包完整 Extshape 或其模型模板。YJCM／ANTE 为可选兼容模组。

## 注册与存档

- 模组 ID 与资源命名空间为 `hibarirail`，Java 包名为 `dev.hibari`。Fabric 只在 `HibariRailworksCreativeTabs.java`、Forge 只在 `ForgeCreativeTabs.java` 注册相同的创造模式页；维护 `en_us`、`zh_cn`、`zh_hk`、`zh_tw` 四种语言。
- 保留现有门款、方块 ID、创造模式顺序与世界 NBT 键。不注册 Hoshino 门款、KR 站台方块、线路色或标志建筑方块；Tokyu 顶盖复用的 Hoshino 资源仍须保留。广州门扇、玻璃和盖板使用广州独立模型与贴图。
- 批量编号工具保留在铁道设施标签页首位；门组编号按左下角门锚点保存在维度世界数据，不写入门方块 NBT。
- 内侧连续编号与外侧车号／门号分别保存；外侧支持自动填充及逐组修改。外侧编号随门组查询和保存同步；全高门在轨道侧盖板居中显示，半高门随左扇移动，留空时不绘制。
- KR 控制台和独立屏蔽门显示配置已移除。线路代码、同色车站编号经 YMTR 原生线路和车站编辑页中的 Hibari 入口编辑，由 Hibari 保存；不修改 YMTR 的线路或车站序列化。
- 线路供电方式在两端原生线路编辑页选择，按维度内的线路 ID 保存，默认接触网；同色线路互相独立。服务端校验 YMTR 编辑权限、线路存在性及供电 ID。保留既有世界数据文件名与 NBT 键；供电配置只控制显示，不改变列车牵引。
- 旧独立世界配置文件保持原样，当前版本不读取，也不在启动或保存时自动删除。重做迁移前先备份存档。

## 门体与显示

以下描述以 Fabric 实现为基准；Forge 已接入 KR 的共有移植实现，尚未完全对齐的交互与渲染见 DEVELOPMENT.md，不能将构建通过描述为实机验收。

- 默认全高、兰州、Tokyu 门保持三格结构，默认半高门保持两格结构。普通默认全高门与普通玻璃沿用 YMTR `mtr:psd_top`；其他内部盖板维持原 ID、外观和放置高度。
- 门每 4 游戏刻检查成对门及附近红石供能；任一扇受电同步开双扇，锁定门不被红石打开。红石优先于列车关门命令。不向 YMTR 原生门注入该逻辑。
- Hibari 门直接沿用 YMTR 门实体的开度接口。默认门盖板使用 YMTR 原生显示；兰州、Tokyu 盖板读取 YMTR 客户端站台、线路及车站数据。保留各款渲染器、贴图缓存和资源重载后的缓存释放。
- 门下地面导向由对应门的客户端渲染器绘制，仅在平坦地面表面显示；YMTR 站台在 Hibari 门扇、玻璃及其邻格附近的原生箭头由客户端局部隐藏。原版、Indigo 和可选 Sodium 0.5.x 渲染路径都须保持该行为，不全局覆盖 YMTR 资源。
- 广州门扇与普通、端部及仅色带玻璃使用独立的广州模型与贴图；门牌及玻璃线路图由客户端动态绘制，底部线路色条保留。独立腰线与门上固定提示贴纸在 Fabric、Forge 均接入；没有站台或线路时腰线仍显示默认静态内容。门扇按实际站台汇总全部关联线路（含隐藏线路），任一第三轨即第三轨优先；两种警示图按整对活动门的服务端索引交替，固定玻璃不计数。同站台、同高度、同朝向和同一直线排分别排序；未加载区块不视为终点，不按客户端可见门或可编辑门号重新编号。默认 StyleResolver 读取已同步选择，ModeContents／ModeResolver 保留显式覆盖；固定贴纸不参与切换。普通与仅色带玻璃共用自适应腰线：一至两格纯色，三格及以上完整图文居中、两端延长底色；“仅色带”只约束盖板，不限制下方玻璃腰线。端部按实际 touching 状态与工程启用的面绘制纯色色带，不补面。九张地贴按门扇、靠门玻璃、中段与末端逐格选择；128 × 158 门扇地贴向站台侧延伸。无站台或无可用线路时动态内容留空。
- 当前广州门是 2017 样式，注册 ID 使用 guangzhou_psd_*_2017；此前无年份后缀的 ID 不自动迁移，旧世界应先备份。动态贴图保持透明底。
- 修改门扇、盖板、UV 或透明度时检查普通、端部、左右方向、双扇动画和透过前排门看到后排门的效果。线路图应显示完整站序，文字清晰度按实际显示面积和像素密度判断。

## 许可与验证

- 启动 Minecraft 客户端验证前先说明范围，取得本次明确许可；旧任务的启动许可不沿用于新任务。构建与发行包检查不启动游戏。
- Blockbench 源工程放 modeling，步骤见 MODELING.md。先运行 exportPsdModels，再运行根目录 build；不要直接改生成 JSON 或把高精度腰线放回方块图集。导出器使用 Python 3.10＋和 Pillow，PNG 按解码后的 RGBA 像素检查。保留作者几何、单／双面与 UV 方向。固定提示贴纸由 fixed_textures 声明，使用独立材质，不随腰线双模式切换。
- 有权授权的自有内容按根目录 `LICENSE` 的 LGPL-3.0-or-later 授权；其他作者的历史贡献和第三方内容保留原许可。第三方许可原文置于 `LICENSES/third-party/` 并随 JAR 提供。不要把单独安装的前置说成已打包。
- Java 改动至少执行 `gradlew.bat build`。改渲染、输入、门体或旧存档兼容时还需对应的游戏内验证；构建通过不代表实机验收。只改文档时检查链接与 `git diff --check`。
- 公开分支不包含内部 `docs/` 文件及其提交历史。Git 提交信息使用中文。
