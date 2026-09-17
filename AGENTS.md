# KR-Mod 开发规则

这些规则适用于项目中的人工开发者和自动化编码代理。

## 创造模式标签页

- 所有创造模式标签页只能在 `src/main/java/com/kivotosrailway/KivotosRailwayCreativeTabs.java` 注册。
- 标签页注册 ID 必须以 `kr_minecraft_` 开头，例如 `kr_minecraft_railway_facilities`。
- 对应的语言键必须使用 `itemGroup.kivotosrailway.kr_minecraft_<name>`。
- 注册方块或物品的类不得直接注册创造模式标签页；它们只提供该标签页需要展示的物品列表。
- 新增标签页时，同时添加 `en_us.json` 和 `zh_cn.json` 的语言键，并保持在 `KivotosRailwayCreativeTabs.java` 集中管理。
