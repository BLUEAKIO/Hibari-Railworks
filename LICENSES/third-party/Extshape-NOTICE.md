# Extended Block Shapes (Extshape) 来源与修改

- 原作者：SolidBlock。
- 来源：https://github.com/SolidBlock-cn/extshape/tree/2a7704b7f878da1dd7f9f0c159e5749007aa7ea8 （1.20.1 分支，`mod_version=3.1.0`）。注意上游 `v3.1.0` 标签指向的是 Minecraft 1.21.4 源码，不能用于本次 1.20.1 移植。
- 对应发布版：Extshape 3.1.0，Minecraft 1.20.1。
- 许可：GNU Lesser General Public License v3；原文见 `Extshape-LGPL-3.0.txt`。
- 使用范围：Fabric 与 Forge 共用的竖直台阶、横条、竖条、竖直楼梯及水平角方向实现。对应上游文件为 `VerticalSlabBlock.java`、`QuarterPieceBlock.java`、`VerticalQuarterPieceBlock.java`、`VerticalStairsBlock.java` 和 `HorizontalCornerDirection.java`，位于上游 `src/main/java/pers/solid/extshape/`。
- 修改：将 Yarn/Fabric API 改为 Minecraft 1.20.1 Mojang 映射与两端通用 API，保留 Hibari 已有的 `facing`、`corner`、`half` 和 `waterlogged` 存档状态及放置方向。

该代码的原始版权仍属于 SolidBlock。Hibari 的修改部分按 LGPL-3.0-or-later 提供。完整的 LGPL v3 与其所引用的 GPL v3 条款见同目录的 Extshape-LGPL-3.0.txt；根目录 LICENSE 不覆盖此第三方代码。两端仅使用上述移植实现，模型使用 Hibari 自有资源。
