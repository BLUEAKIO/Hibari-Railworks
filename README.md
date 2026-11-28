# Hibari Railworks 云雀铁道制作所

Fabric 1.20.1 / Java 17 铁路设施模组。Hibari 从 KR-Mod 整理而来，模组 ID 与资源命名空间为 `hibarirail`，Java 包名保留原名。

## 当前内容

- KR 默认全高屏蔽门、半高站台门、兰州与 Tokyu 全高屏蔽门，以及 KR 门的红石开门逻辑。
- 各款门在平坦地面绘制自身的站台导向箭头，不覆盖 YMTR 共用箭头资源。
- 批量编号工具可首尾点选门组、双向编号、自动填充外侧车号／门号并保存到当前维度的世界数据；工具位于铁道设施标签页首位。
- 广州 2017 样式全高屏蔽门已接入基础门体、门牌及玻璃线路图，静态外观仍在制作中。
- 线路代码和同色车站编号可从 YMTR 原生线路、车站编辑页中的 KR 入口编辑；数据由 Hibari 保存。
- 隧道混凝土建筑方块。Tokyu 顶盖复用的 Hoshino 几何和贴图仍随包提供，但不注册 Hoshino 门款。
- 兰州门款在物品提示中标明为非正式版本。

本仓库不注册线路色建筑方块、标志方块、Hoshino 屏蔽门或 KR 站台地面方块。

## 依赖与存档

运行需要 Fabric API、Architectury API、Extshape 和 YMTR 1.20.1-3.6.6.1。YMTR 是外部前置，不内嵌在 Hibari 发行 JAR 中。YJCM 与 ANTE 为可选兼容模组。

Hibari 的命名空间是 `hibarirail`，原 KR-Mod 的方块 ID 不会自动映射。打开旧世界前请先备份。先前版本保存的独立世界配置文件会保留，但当前版本不读取；线路代码与站号沿用当前 KR 数据存储。KR 控制台、现场手动屏蔽门配置与独立化链路已移除。

## 构建

使用 Java 17，并提供 `run/mods/MTR-fabric-1.20.1-3.6.6.1.jar`。运行 `gradlew.bat build` 构建。

## 许可

本仓库有权授权的自有内容按 [GPL-3.0-or-later](LICENSE) 发布；第三方内容遵循各自许可。来源与许可原文见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和 [LICENSES/third-party](LICENSES/third-party)。
