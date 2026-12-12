# 开发与构建

Minecraft 1.20.1，Java 17，Fabric 为主要开发端。根目录统一管理两端：

| 目录 | 内容 |
| --- | --- |
| common/src/main/java | 门体、红石、编号和车站数据等共有逻辑 |
| fabric/src | Fabric 注册、网络、客户端、Mixin 与测试 |
| forge/src | Forge 注册、网络、客户端和平台专属资源 |
| resources | 共用模型、贴图、语言、数据和公开 ID 清单 |
| gradle | Java 17、共享源码与许可打包约定 |

不建立根目录 src。Fabric 构建时将扩展形状模型转换为外部 Extshape 父级；Forge 使用带来源声明的形状移植和共用资源中的完整几何，不改动源资源。

## 命令

- `gradlew.bat build`：同时构建 Fabric 和 Forge，运行 Fabric 回归测试。
- `gradlew.bat runFabricClient`：Fabric 开发客户端，运行目录 run/。
- `gradlew.bat runForgeClient`：Forge 开发客户端，运行目录 forge/run/。
- `python scripts/check_extshape_compat.py`：检查两端发行包、依赖、许可、形状和共有资源。

依赖缓存完整时可追加 --offline。IDEA 使用 JDK 17 作为 Gradle JVM，并可使用 .run/ 中的双端启动配置。

Fabric 客户端 Mixin 映射表在 Loom 中固定为 hibarirail.client.refmap.json，普通客户端与 Sodium 可选配置共用，不随发行 JAR 名称变化。发行包检查会逐一确认所有配置引用的映射表存在且非空。

YMTR API 基准为 1.20.1-3.6.7.1，对照上游提交 6cebeed91b42ee9f486b5d42005ad01ecdc80c07 与实际平台 JAR：

- Fabric：run/mods/MTR-fabric-1.20.1-3.6.7.1.jar
- Forge：forge/local-deps/MTR-forge-1.20.1-3.6.7.1.jar

两份依赖均供开发和 CI 使用，不内嵌进发行 JAR。可选 YJCM／ANTE 由 gradle.properties 指定 Fabric 开发 JAR，Forge 不直接依赖其客户端接口。Architectury 由当前 YMTR 要求，开发环境继续加载；Hibari 不另行声明前置。

## 兼容范围

Forge 已对齐 KR 的共有实现：隧道混凝土 12 种形状、默认全高／半高门、Tokyu、广州 2017 和保留注册的兰州门，含红石、盖板显示、地面导向、编号查询和车站显示数据同步。兰州门不出现在创造模式页；不注册 KR 独有门款或线路色、标志方块。

旧 hibarirail:kr_main_* 注册保留，旧物品可转为新 mtr_* ID；NBT 键与世界数据文件名保持兼容。Forge 加载旧 Fabric 配方簿时只清理当前不存在的 extshape: 配方，并先备份受影响的玩家数据。字体兼容资源包仅修正 YMTR 的 legacy_unicode 提供器，字体和第三方许可随包保留。

Forge 与 Fabric 尚未达到所有交互和渲染行为完全一致：YMTR 编辑页面扩展、批量编号工具界面、原生站台箭头屏蔽、部分门扇材质替换和玻璃分层仍沿用 KR Forge 当前的移植进度。构建与包检查通过不代表已完成实机验收；首次切换加载器前备份世界并用副本测试。NeoForge 尚未接入。

## 产物与发布

根构建输出 fabric/build/libs/Hibari-Railworks-Fabric-1.20.1-<版本>.jar 与 forge/build/libs/Hibari-Railworks-Forge-1.20.1-<版本>.jar。推送及 PR 工作流构建并检查两端；发布工作流从 1.20.1-v<版本> 标签解析版本，只上传校验后的两份正式包，不上传 sources 或开发依赖。
