# Hibari Railworks 

云雀铁道制作所 MTR 拓展，为你的车站添置更多种类的屏蔽门及相应工具。

![站台屏蔽门与线路指引](assets/readme/platform-screen-doors.png)

广州地铁 2017 样式屏蔽门可显示门牌、连续玻璃线路图及逐格地面导向；另有通用、Tokyu 等门款。使用批量编号工具可分别设置内外侧编号，轨道侧显示车号和门号。

![广州门与地面导向](assets/readme/guangzhou-2017-ground-guide.jpg)

### 安装：
适用于 Minecraft 1.20.1、Java 17。Fabric 版需安装 Fabric API 和对应 YMTR；Forge 版需 Forge 47 和对应 YMTR。YMTR 基准为 1.20.1-3.6.7.1。Hibari 不单独要求 Architectury API，但当前 YMTR 仍需它。Hibari 与 KR-Mod 不能同时安装。

源码按 `common/`、`fabric/`、`forge/` 和 `resources/` 整理；根目录运行 `gradlew.bat build` 构建两端，`runFabricClient`／`runForgeClient` 分别启动开发客户端。Forge 运行时行为仍需逐项验收，当前两端功能差异见 [开发说明](DEVELOPMENT.md)。

广州门扇、玻璃和端部的独立腰线及固定提示贴纸可用 Blockbench 编辑，源工程、导出命令和自适应规则见[模型编辑说明](MODELING.md)。

### 许可：
有权授权的自有内容采用 [LGPL-3.0-or-later](LICENSE)；第三方素材及其他贡献遵循各自原许可，见[第三方声明](THIRD_PARTY_NOTICES.md)。
