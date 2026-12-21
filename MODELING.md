# 广州 2017 屏蔽门的 Blockbench 编辑流程

编辑源位于 [modeling/guangzhou_2017](modeling/guangzhou_2017/)，游戏资源统一放在 resources，两端共用。门体仍使用 32×32 纹理；腰线和固定提示贴纸使用独立纹理与渲染层，无需放大门体纹理。

| 编辑源 | 内容 | 导出清单 |
| --- | --- | --- |
| [door_pair.bbmodel](modeling/guangzhou_2017/door_pair.bbmodel) | 左右门体、腰线与固定提示贴纸 | [exports.json](modeling/guangzhou_2017/exports.json) |
| [glass_three.bbmodel](modeling/guangzhou_2017/glass_three.bbmodel) | 三格固定玻璃的自适应腰线 | [glass_exports.json](modeling/guangzhou_2017/glass_exports.json) |
| [glass_end.bbmodel](modeling/guangzhou_2017/glass_end.bbmodel) | 端部左转角、直面和右转角色带 | [glass_end_exports.json](modeling/guangzhou_2017/glass_end_exports.json) |

## 编辑与导出

1. 使用 Blockbench 打开工程，保持 Free Model 格式和逐面 UV。纹理通过相对路径关联仓库中的 PNG；移动整个仓库后仍可使用。
2. 门扇编辑 body_left、body_right、waist_left、waist_right；玻璃编辑 waist_glass；端部编辑 waist_end_left、waist_end_straight、waist_end_right。保留顶层组名与清单中的预览偏移。参照玻璃不导出，不写回烘焙模型。
3. 修改图片后保存实际链接的 PNG，再重新加载纹理并保存工程。导出器解码并比较 RGBA 像素，忽略 PNG 压缩和附加信息差异；工程内嵌预览与实际图片颜色或透明度不一致时会拒绝导出。
4. 首次安装 Python 3.10＋和 Pillow，然后在仓库根目录执行：

```powershell
python -m pip install -r scripts/requirements-modeling.txt
.\gradlew.bat exportPsdModels
.\gradlew.bat build --offline
python scripts/check_extshape_compat.py
```

可用 -PpsdPython 指定装好依赖的 Python 解释器。导出任务统一生成 46 份 JSON，包含本页的广州工程及[多功能钥匙、Hoshino 半高门、Tokyu 双门和各款应急门](modeling/README.md)；构建只检查导出一致性，不静默覆盖编辑结果。不要直接修改生成 JSON。

## 门扇腰线与固定提示贴纸

腰线面绑定 #waist，生产默认由 StyleResolver 读取服务端供电与整对门索引：接触网显示注意空隙，第三轨按门序交替两种带电警示；同一对门的左右扇保持一致。供电方式在 YMTR 线路编辑页选择，同站台多线第三轨优先。ModeContents／ModeResolver 仍为显式扩展保留两个独立内容槽位，resetModeResolver() 恢复生产联动。固定贴纸与玻璃腰线不参与这种切换。

固定提示贴纸通过 exports.json 的 fixed_textures 声明，面分别绑定 #notice_light_bell 和 #notice_queue_by_arrows。两张 PNG 不随腰线模式切换，沿用门扇动画坐标。各纹理使用自己的 UV 分辨率；保留工程中的裁切和翻转，不根据 PNG 像素尺寸自动重设 UV。

## 固定玻璃腰线

- 一至两格只显示原 PNG 空白列中的红色带与黄色细带，不显示图文。
- 三格及以上保留完整图文比例，整段居中，两端延长底色；各格仅绘制自己的切片。
- “仅色带玻璃”中的仅色带只约束上方盖板。它下方的腰线与普通线路图玻璃采用同一规则，三格及以上照常显示完整图文。
- 连接按同一注册方块、同方向和互相匹配的 side 状态识别。普通玻璃与仅色带玻璃各自形成连接段；中间缺块、端点未加载或连接不完整时暂不显示。

glass_three.bbmodel 的几何决定宽高、表面位置和 UV。当前三格腰线 X 尺寸为 46，两端各留 1 模型单位；修改时保持完整 PNG 的宽高比和完整 UV。支持 north／south 任意单面或双面、零厚度及各面独立翻转 UV；不会自动补面或增厚。glass_exports.json 的 end_insets 控制每端留白，background_pixel 选择用于延长底色的空白列。

## 端部色带

glass_end.bbmodel 中三种形态独立编辑。当前左转角只保留 north＋west 面，右转角保留 north＋east 面，直面仅保留 north 面；导出不补回已删除的面。端部仅采样空白色带，保留几何与竖向 UV，不参与普通玻璃图文居中。

形态跟随原方块状态：只有左侧为空时选择左转角，只有右侧为空时选择右转角，两侧都为空或都不为空时选择直面。端部和普通玻璃的高度独立可编辑，需要齐平时应同时调整。

## 资源与验证

运行时几何位于 [psd/guangzhou_2017/waist](resources/assets/hibarirail/psd/guangzhou_2017/waist/)，独立 PNG 位于 [textures/psd/guangzhou_2017/waist](resources/assets/hibarirail/textures/psd/guangzhou_2017/waist/)。腰线不进入方块图集，不依赖站台或线路数据，使用环境光照。F3＋T 会清理布局、连接、切片和固定材质缓存；资源包可以覆盖同路径资源。

发行包检查确认 Fabric／Forge 均含完整资源、固定材质绑定和渲染器，不包含编辑工程或测试代码。构建和回归通过不代表实机验收；修改后仍需分别检查门扇开合、正反面、短长玻璃、端部接缝、仅色带盖板和资源重载。启动测试客户端前应先取得本次验证许可。
