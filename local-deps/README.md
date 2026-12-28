# 本地铁路模组

| 目录 | 适用版本 | 获取方式 |
| --- | --- | --- |
| `ymtr/` | 1.20.1 + YMTR | 仓库包含 3.6.7.1、3.6.7.2、3.6.7.4 的 Fabric 和 Forge 包，默认 3.6.7.1。 |
| `mtr/` | 1.17.1、1.18.2、1.19.4 + 原版 MTR | 在仓库根目录执行 `python scripts/fetch_mtr_1182.py 1.19.4`（按需替换游戏版本，省略为 1.18.2），下载并校验 3.2.2-hotfix-1 的两端包。 |
| `mtr/` | 1.20.1、1.20.4 + 原版 MTR 4.0.5 | 执行 `python scripts/fetch_mtr_405.py 1.20.4`，省略游戏版本则使用 1.20.1。 |

MTR 4 使用 `MTR-<fabric 或 forge>-4.0.5+<游戏版本>.jar`，其他前置保持文件名 `MTR-<fabric 或 forge>-<游戏版本>-<铁路模组版本>.jar`。Gradle 自动选择前置，无需复制到游戏目录。切换 YMTR 示例：`.\gradlew.bat runFabricClient1_20_1 "-Pymtr_version=1.20.1-3.6.7.4"`。

其他开发模组放在各自运行目录的 `mods/` 下。ForgeGradle 在开发时加载重映射后的依赖。Hibari 的发行包不内嵌铁路模组。详见[开发说明](../DEVELOPMENT.md)。
