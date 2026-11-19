# KR-Mod

KivotosRailway 的 Minecraft 铁道设施模组，当前开发分支面向 Fabric 1.20.1 与 Java 17。

## 主要内容

- KR 默认全高／半高、Hoshino、兰州和 Tokyu 屏蔽门；包含动态站台导向及 KR 门的红石开门逻辑。结构与贴图见[屏蔽门建模指南](docs/platform-door-modeling-guide.md)，Tokyu 排版见[专项说明](docs/tokyu-psd.md)。
- `kr_console` 可集中编辑线路代码、沿线站号和交路名称；对着 KR 屏蔽门右键可设置其显示内容。见[线路与车站编号](docs/line-and-station-codes.md)和[屏蔽门显示配置](docs/player-configurable-psd-service-display.md)。
- `kr_pids` 双面站台信息屏，以及线路、隧道混凝土和建筑方块。见[PIDS 现状](docs/pids.md)和[开发与资源说明](docs/development.md)。

## 构建

使用 Java 17，并将 `MTR-fabric-1.20.1-3.6.6.jar` 放入 `run/mods`，然后运行 `./gradlew build`（Windows 为 `gradlew.bat build`）。运行时还需安装 Fabric API、Architectury API、YMTR、YJCM、ANTE 和 Extshape；具体版本、JAR 位置及构建说明见[开发文档](docs/development.md)。

## 文档

- [KR 配置备份与恢复](docs/config-backup.md)
- [KR 世界数据集中存放方案（规划）](docs/kr-world-data-storage-plan.md)
- [版本更新摘要](docs/project-history.md)
- [开发环境、资源与方块注册](docs/development.md)
- [屏蔽门建模与接入](docs/platform-door-modeling-guide.md)
- [屏蔽门显示配置与未完成事项](docs/player-configurable-psd-service-display.md)
- [线路与车站编号](docs/line-and-station-codes.md)
- [PIDS 现状](docs/pids.md)
- [Hoshino 显示设计备忘](docs/hoshino-psd-service-display-plan.md)
- [Tokyu 屏蔽门](docs/tokyu-psd.md)
- [YMTR／YJCM／ANTE 接口梳理](docs/ymtr-yjcm-ante-interfaces.md)
- [Extshape 前置接入试验](docs/extshape-integration-trial.md)
- [致谢与资源来源](docs/credits.md)

## 许可

KR-Mod 自有内容的版权声明见 [LICENSE](LICENSE)。第三方资源与依赖的来源、许可及原文见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和 [LICENSES/third-party](LICENSES/third-party)。
