# Hibari Railworks 云雀铁道制作所

Fabric 1.20.1 / Java 17 铁路设施模组。本仓库从 KR-Mod 整理而来，模组 ID 与内容命名空间现为 hibarirail；Java 包名保留原有名称。

## 现有内容

- KR 默认全高屏蔽门、半高站台门、兰州与 Tokyu 全高屏蔽门，含站台显示和 KR 门的红石开门逻辑。
- kr_console：线路代码、同色车站编号、交路名称及屏蔽门显示配置。
- kr_pids 双面站台信息屏、隧道混凝土建筑方块。

本仓库不注册线路色建筑方块、标志方块、对应创造模式标签页或 Hoshino 全高屏蔽门。Tokyu 顶盖仍复用三份原 Hoshino 顶盖几何模型；它们是 Tokyu 运行所需的通用资源。线路颜色及牌面文字颜色配置仍供现有屏蔽门显示使用。

## 存档兼容

本仓库的模组 ID 为 hibarirail，原 KR-Mod 保持不变。旧方块 ID 不会自动映射到新命名空间，线路色及 Hoshino 方块也已移除；打开旧世界前请先备份。线路编号与屏蔽门配置继续读取旧名称的数据文件，但未进行方块 ID 迁移。

## 构建

使用 Java 17。构建需要 run/mods/MTR-fabric-1.20.1-3.6.6.jar，然后运行 ./gradlew build（Windows：gradlew.bat build）。运行时还需 Fabric API、Architectury API、Extshape、YMTR、YJCM 和 ANTE；详见 [开发说明](docs/development.md)。

## 文档与许可

- [屏蔽门建模指南](docs/platform-door-modeling-guide.md)
- [屏蔽门显示配置](docs/player-configurable-psd-service-display.md)
- [线路与车站编号](docs/line-and-station-codes.md)
- [PIDS 现状](docs/pids.md)
- [数据备份与恢复](docs/config-backup.md)

本仓库有权授权的自有内容按 [GPL-3.0-or-later](LICENSE) 发布；第三方内容仍遵循各自的许可，来源与许可原文见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和 [LICENSES/third-party](LICENSES/third-party)。
