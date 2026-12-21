# 模型编辑工程

这里保存需要继续编辑的 Blockbench 工程，不作为游戏资源打包。

- [多功能钥匙](utility_key/utility_key.bbmodel)：保留顶层组 `utility_key`；[导出清单](utility_key/exports.json) 控制物品栏及左右手姿势。贴图链接到 [32 × 32 金属材质](../resources/assets/hibarirail/textures/item/utility_key.png)。
- [默认全高](mtr_psd_emergency/emergency_doors.bbmodel)、[默认半高](mtr_apg_emergency/emergency_doors.bbmodel)、[兰州](lanzhou_emergency/emergency_doors.bbmodel)、[广州 2017](guangzhou_2017_emergency/emergency_doors.bbmodel) 应急门：各自沿用单格玻璃外观，单扇端门复用标准扇。只在轨道侧增加[推杆](../resources/assets/hibarirail/textures/block/railway/common/emergency_push_bar.png)。各工程同目录的 exports.json 记录预览偏移和导出路径。
  - 左右轴 X 为 15、1；默认全高、默认半高和兰州的轴 Z 为 13，滑门从 Z=14 开始；广州的轴 Z 为 12，滑门从 Z=13 开始。保留轴侧收口和推杆间隙。默认半高两格，上沿为 Y=25，无盖板；其余三格，默认全高用色带盖板，兰州和广州双扇按本组宽度显示，端门用单格版式。
  - 广州玻璃腰线沿用普通玻璃导出数据，独立于推杆。标准和端部用纯色带；加宽双扇在三格图文的中点切开，上述工程内无需重复贴腰线。
- [Tokyu 双门](tokyu/door_pair.bbmodel)：以广州 2017 的门体为原型，独立保存左右框架、玻璃和胶条。[导出清单](tokyu/exports.json) 仅导出 body_left 和 body_right，不带腰线或提示贴纸。
- [Tokyu 应急门](tokyu_emergency/emergency_doors.bbmodel)：沿用广州 2017 的玻璃结构，轨道侧保留推杆，独立维护[导出清单](tokyu_emergency/exports.json)、[玻璃](../resources/assets/hibarirail/textures/block/railway/tokyu-railway-platform-door/tokyu_psd_glass_middle.png)和[推杆](../resources/assets/hibarirail/textures/block/railway/tokyu-railway-platform-door/tokyu_emergency.png)贴图。左右扇转轴（X、Z）为 (15, 12)、(1, 12)，标准扇宽 16，加宽扇宽 24，端门复用标准扇。固定盖板沿用 Tokyu 显示规则。
- [Hoshino 半高站台门](hoshino_apg/hoshino_apg.bbmodel)：[导出清单](hoshino_apg/exports.json) 导出左右门扇、固定门箱和两侧灯罩（left、right、cabinet、lamp_left、lamp_right）。灯面 lamp_lit_left、lamp_lit_right 沿用[全高门灯逻辑](../DEVELOPMENT.md)：有可用线路时，进站、越站预警与开关门时闪烁，无预警时双扇全开常亮、关严熄灭。灯罩按实际开口方向组合，共用一格门箱时两边都有灯罩。面向站台的一面为 −Z。每格 16 单位，门箱宽 16、高 22、箱体厚 4；单扇宽 16、高 18、离地 2，开口宽 32。
  - 门箱双轨中心 Z=12、14，门框厚 1.5，中隔板 Z=12.875～13.125。每扇全开行程 15 单位，胶条外露 1 单位。未连接侧使用 cap 封板，已连接侧使用 plug 封住空闲轨道。左右扇默认共用前轨；相邻门组若共用一格门箱，整对门沿局部 Z 平移 +2 走后轨。上下导轨到门框各留 1/16 单位。独立门组走前轨。同朝向门组共用一格门箱时，以左扇沿门排的坐标定轨，偶数走前轨、奇数走后轨；左右扇同步。
  - `preview_cabinet_right` 是沿 X 镜像的右门箱，`preview_signs` 是示例色带和门号，均不导出。打开默认隐藏的 `preview_two_tracks`，可从侧面查看相邻两扇同时收进同一门箱的状态。预览组是静态副本，编辑正式组后需手动对齐。
- [Hoshino 应急门](hoshino_emergency/emergency_doors.bbmodel)：保留标准双扇 `left`、`right` 与加宽双扇 `wide_left`、`wide_right` 四组。[导出清单](hoshino_emergency/exports.json) 会移除预览偏移，还原单扇 16 或 24 单位的门体。1 格端门按铰链方向复用标准门扇。盖板独立固定，不随门扇转动。
  - `hoshino_glass` 以 [Hoshino 单格固定玻璃](../resources/assets/hibarirail/models/block/railway/hoshino-railway-platform-door/hoshino_psd_glass_single_full.json) 的六个部件为原型，共用[固定玻璃贴图](../resources/assets/hibarirail/textures/block/railway/hoshino-railway-platform-door/hoshino_psd_glass_middle.png)。加宽款在两侧各保留 2 单位的立柱，玻璃净宽从 12 延长到 20，上下横梁只取两柱之间的纹理。
  - 每扇仅在玻璃轨道侧增加一根 `push bar`，使用[推杆贴图](../resources/assets/hibarirail/textures/block/railway/hoshino-railway-platform-door/hoshino_emergency.png)。两端接立柱内沿，Z 为 12.75～12.875，避开玻璃背面（12.5）和相邻滑门的行程（13～15）。单扇导出后的转轴为左扇 (15, 12)、右扇 (1, 12)（X、Z）。玻璃的 Z 为 11.5～12.5，非玻璃零件的 X、Z 与整数坐标之差不超过 0.25，避免进入半透明层。
- [广州 2017 双门工程](guangzhou_2017/door_pair.bbmodel)：同一工程中预览左右门体、独立高精度腰线及门上固定提示贴纸。
- [导出清单](guangzhou_2017/exports.json)：四个顶层组分别导出到门体模型和独立腰线／贴纸几何；`fixed_textures` 声明不随腰线模式切换的提示贴图。
- [三格固定玻璃腰线工程](guangzhou_2017/glass_three.bbmodel)：现有玻璃仅作参照；编辑完整腰线的高宽与正反面位置。一至两格只显示纯色色带；三格及以上保持图文大小，自动居中并延长两端底色。仅色带玻璃同样使用这套腰线规则；“仅色带”只指盖板。
- [固定玻璃导出清单](guangzhou_2017/glass_exports.json)：框架留白与背景采样设置，额外导出一份自适应布局，不重写固定玻璃模型。
- [端部玻璃色带工程](guangzhou_2017/glass_end.bbmodel)：并排预览左转角、直面和右转角，分别编辑纯色色带；当前保留内侧折角与正面，不自动补回删除的外侧面，参照玻璃不导出。
- [端部导出清单](guangzhou_2017/glass_end_exports.json)：还原三组预览偏移，导出三份独立腰线几何，不修改端部方块模型。
- [编辑、导出和构建步骤](../MODELING.md)。

在仓库根目录执行 `gradlew.bat exportPsdModels`，统一导出 Hoshino 半高站台门、Tokyu 双门、各款应急门、广州门和多功能钥匙模型，再执行 `gradlew.bat build --offline` 构建 Fabric 和 Forge。详细的分组、UV 和资源重载说明见上方编辑步骤。
