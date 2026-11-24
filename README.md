# Hibari Railworks 云雀铁道制作所

Fabric 1.20.1 / Java 17 铁路设施模组。本仓库从 KR-Mod 整理而来，模组 ID 与内容命名空间现为 hibarirail；Java 包名保留原有名称。

## 现有内容

- KR 默认全高屏蔽门、半高站台门、兰州与 Tokyu 全高屏蔽门，含站台显示和 KR 门的红石开门逻辑。
- kr_console：线路代码、同色车站编号、交路名称及屏蔽门显示配置；可从控制台进入存档级设置页。
- 控制台提供当前维度的只读配置健康检查；线路代码重复时给出明确提示。
- 隧道混凝土建筑方块；屏蔽门和线路控制台需要 YMTR。

本仓库不注册线路色建筑方块、标志方块、对应创造模式标签页或 Hoshino 全高屏蔽门。Tokyu 顶盖仍复用三份原 Hoshino 顶盖几何模型；它们是 Tokyu 运行所需的通用资源。线路颜色及牌面文字颜色配置仍供现有屏蔽门显示使用。

## 存档兼容

本仓库的模组 ID 为 hibarirail，原 KR-Mod 保持不变。旧方块 ID 不会自动映射到新命名空间，线路色及 Hoshino 方块也已移除；打开旧世界前请先备份。线路编号与屏蔽门配置首次读取时从旧名称的数据文件迁入世界内 `hibarirail/dimensions/`；旧文件保留。

实验性的 `hibarirail:kr_standalone_apg_door` 和 `hibarirail:kr_standalone_apg_glass` 已移除。使用过这两个方块的存档在升级后无法解析对应 ID，请先备份。

## 构建

使用 Java 17。构建需要 `run/mods/MTR-fabric-1.20.1-3.6.6.1.jar`，然后运行 `./gradlew build`（Windows：`gradlew.bat build`）。运行时需要 Fabric API、Architectury API 和 Extshape；屏蔽门及线路控制台还需 YMTR 3.6.6 或 3.6.6.1。

## 许可

本仓库有权授权的自有内容按 [GPL-3.0-or-later](LICENSE) 发布；第三方内容仍遵循各自的许可，来源与许可原文见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和 [LICENSES/third-party](LICENSES/third-party)。
