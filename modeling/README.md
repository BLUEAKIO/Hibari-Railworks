# 模型编辑工程

这里保存需要继续编辑的 Blockbench 工程，不作为游戏资源打包。

- [广州 2017 双门工程](guangzhou_2017/door_pair.bbmodel)：同一工程中预览左右门体、独立高精度腰线及门上固定提示贴纸。
- [导出清单](guangzhou_2017/exports.json)：四个顶层组分别导出到门体模型和独立腰线／贴纸几何；`fixed_textures` 声明不随腰线模式切换的提示贴图。
- [三格固定玻璃腰线工程](guangzhou_2017/glass_three.bbmodel)：现有玻璃仅作参照；编辑完整腰线的高宽与正反面位置。一至两格只显示纯色色带；三格及以上保持图文大小，自动居中并延长两端底色。仅色带玻璃同样使用这套腰线规则；“仅色带”只指盖板。
- [固定玻璃导出清单](guangzhou_2017/glass_exports.json)：框架留白与背景采样设置，额外导出一份自适应布局，不重写固定玻璃模型。
- [端部玻璃色带工程](guangzhou_2017/glass_end.bbmodel)：并排预览左转角、直面和右转角，分别编辑纯色色带；当前保留内侧折角与正面，不自动补回删除的外侧面，参照玻璃不导出。
- [端部导出清单](guangzhou_2017/glass_end_exports.json)：还原三组预览偏移，导出三份独立腰线几何，不修改端部方块模型。
- [编辑、导出和构建步骤](../MODELING.md)。

在仓库根目录执行 `gradlew.bat exportPsdModels`，统一导出三个工程的八份 JSON，再执行 `gradlew.bat build --offline` 构建 Fabric 和 Forge。详细的分组、UV 和资源重载说明见上方编辑步骤。
