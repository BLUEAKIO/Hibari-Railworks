# Hibari Railworks 开发规则

适用于本仓库。修改现有功能时先核对代码与实际依赖；内部设计资料不随公开仓库发布。

## 基准与依赖

- 目标为 Fabric 1.20.1、Java 17。修改依赖时同步核对 `gradle.properties`、`build.gradle` 和 `fabric.mod.json`。
- YMTR API 基准为 1.20.1-3.6.6.1。涉及其方块、实体、站台数据、放置或渲染时，先查 [指定源码提交 3209ee81](https://github.com/yomi-china/Yomis-Minecraft-Transit-Railway/commit/3209ee81eacf5dd70c8b4be629d89ded1d450a9e)，再核对 `run/mods/MTR-fabric-1.20.1-3.6.6.1.jar`。该 JAR 供构建使用，不内嵌进发行包。
- Fabric API、Architectury API、Extshape 和 YMTR 是运行时前置；YJCM 与 ANTE 为可选兼容模组。扩展形状的行为和模型父级由 Extshape 在运行时提供。

## 注册与存档

- 模组 ID 与资源命名空间为 `hibarirail`，Java 包名仍为 `com.kivotosrailway`。只在 `KivotosRailwayCreativeTabs.java` 注册创造模式页；维护 `en_us`、`zh_cn`、`zh_hk`、`zh_tw` 四种语言。
- 保留现有门款、方块 ID、创造模式顺序与世界 NBT 键。不注册 Hoshino 门款、KR 站台方块、线路色或标志建筑方块；Tokyu 顶盖引用的 Hoshino 几何和贴图必须保留。
- 批量编号工具保留在铁道设施标签页首位；门组编号按左下角门锚点保存在维度世界数据，不写入门方块 NBT。
- KR 控制台和独立屏蔽门显示配置已移除。线路代码、同色车站编号经 YMTR 原生线路和车站编辑页中的 KR 入口编辑，由 Hibari 保存；不修改 YMTR 的线路或车站序列化。
- 旧独立世界配置文件保持原样，当前版本不读取，也不在启动或保存时自动删除。重做迁移前先备份存档。

## 门体与显示

- 默认全高、兰州、Tokyu 门保持三格结构，默认半高门保持两格结构。普通默认全高门与普通玻璃沿用 YMTR `mtr:psd_top`；其他内部盖板维持原 ID、外观和放置高度。
- 门每 4 游戏刻检查成对门及附近红石供能；任一扇受电同步开双扇，锁定门不被红石打开。红石优先于列车关门命令。不向 YMTR 原生门注入该逻辑。
- KR 门直接沿用 YMTR 门实体的开度接口。默认门盖板使用 YMTR 原生显示；兰州、Tokyu 盖板读取 YMTR 客户端站台、线路及车站数据。保留各款渲染器、贴图缓存和资源重载后的缓存释放。
- 门下地面导向由对应 KR 门的客户端渲染器绘制，仅在平坦地面表面显示；门所在位置的 YMTR 站台原生箭头由客户端局部隐藏，不全局覆盖 YMTR 资源。
- 广州门目前仍以 Tokyu 静态模型为基础；门牌及玻璃线路图由客户端动态绘制。无站台或无线站台时动态内容留空；正式外观仍需另行制作。
- 当前广州门是 2017 样式，注册 ID 使用 guangzhou_psd_*_2017；此前无年份后缀的 ID 不自动迁移，旧世界应先备份。动态贴图保持透明底。
- 修改门扇、盖板、UV 或透明度时检查普通、端部、左右方向、双扇动画和透过前排门看到后排门的效果。线路图应显示完整站序，文字清晰度按实际显示面积和像素密度判断。

## 许可与验证

- 自有内容按根目录 `LICENSE` 的 GPL-3.0-or-later 授权；第三方许可原文置于 `LICENSES/third-party/` 并随 JAR 提供。不要把单独安装的前置说成已打包。
- Java 改动至少执行 `gradlew.bat build`。改渲染、输入、门体或旧存档兼容时还需对应的游戏内验证；构建通过不代表实机验收。只改文档时检查链接与 `git diff --check`。
- 公开分支不包含内部 `docs/` 文件及其提交历史。Git 提交信息使用中文。
