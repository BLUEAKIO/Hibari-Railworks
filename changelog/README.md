# Hibari Railworks 官网更新日志 · 格式 v1

官网首次导入使用 [changelog.json](changelog.json)，字段见 [changelog.schema.json](changelog.schema.json)。此文件是截至 v1.3.1 的历史快照，发布 v1.3.2 后使用新的导出构件。数据以 Tag 为唯一键，按发布时间倒序。导入时整体替换上一份数据，不要追加重复版本。

## Release 写法

标题只写 Tag。正文以「## 更新内容」开头，按「### 新增」「### 改进」「### 修复」「### 说明」分类，删去空分类。每项以 `- ` 开头；通用更新只写一次，特有更新用 `【1.20.1 / Forge】`、`【MTR4】` 等标注适用范围。安装包放在 Assets，正文末尾保留 Full Changelog 链接。

官网按 `targets` 筛选游戏版本、铁路分支和加载器。范围中同类条件取并集，不同条件取交集。官网应安全渲染条目中的 Markdown，不要直接注入 HTML。`type` 取 GitHub Release 的预发布标记，不能由安装包版本号推断。

## 生成与核对

发布、编辑、撤回或删除 Release 后，[Export website changelog](../.github/workflows/release-changelog.yml) 会导出全量 `hibari-website-changelog` 构件。工作流也可手动运行；不会自动部署或修改 Release。

本地运行 `python scripts/release_changelog.py --github` 导出线上全部已发布版本至 `build/changelog/changelog.json`。不传 `--github` 则从 [历史底稿](../scripts/release_history.json) 重建快照。底稿保留五个早期 Tag 的已审校中文正文、附件名和当时的支持组合；旧附件命名规则只通过底稿解析。历史附件改变时，导出会停止并要求复核。

修改底稿后，重新生成 `changelog/changelog.json` 并执行 `python -m unittest discover -s scripts -p "test_release*.py"`。不要手工编辑导出的 JSON。
