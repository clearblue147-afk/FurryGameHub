# core.db —— 应用库的全部内容，已经拆开摆在这里

`core.db` 是 FurryGameHub 唯一的内置数据库：12 万条应用、全部图标、标签与分类都在里面，随 APK 一起分发。这里把它的内容整体解出来，图片是图片、表格是表格，不用再拿 SQL 工具才能看。

- 对应版本：**1.7.0599 / versionCode 603**
- 条目：**120,862** 条 · 图标：**120,338 张**（去重后 115,283 张，20×20 WebP）

## 目录里有什么

| 文件 / 目录 | 内容 |
|---|---|
| `apps.csv` | 全部 120,862 条应用，一条一行，含名称、分类、平台、标签、链接、备用链接、三语简介、图标相对路径 |
| `icons/00` ~ `icons/99` | 全部 120,338 张图标，按应用 id 的后两位分 100 个目录，文件名就是 `应用id.webp` |
| `tags.csv` | 每个标签及其条目数（263 个标签） |
| `categories.csv` | 分类与子分类的条目数 |
| `tagsets.csv` | 7,000+ 套标签组合，`tagset_id` 与 `apps.csv` 的 tags 字段对应 |
| `schema.sql` | 原库的建表语句，想自己建库照着跑 |
| `core.db.xz` | 整库压缩包（47 MB），要直接替换进软件就用这个 |

## 怎么用

**只想看数据**：Excel / Numbers / WPS 直接打开 `apps.csv`（UTF-8 BOM，中文不乱码），按 `tags` 列筛 `furry`、`theme-doujin` 就是对应题材。

**只想看图**：进 `icons/`，任选一个子目录，文件名对应 `apps.csv` 的 `id` 列。图标是 20×20 WebP，和软件里显示的一致，没有放大过。

**想按标签统计**：`tags.csv` 有现成计数；要自己算就按 `apps.csv` 的 `tags` 列分组，注意标签是逗号分隔、可能含多个。

**想装回软件**：用 `core.db.xz`，同时改两个小文件，缺一个软件就不会重建库：

| 文件 | 放到 | 值 |
|---|---|---|
| `core.db.xz` | `main-app/app/src/main/assets/data/library/` | 本目录这份 |
| `size.txt` | 同目录 | `112574464`（解压后 core.db 的字节数） |
| `version.txt` | 同目录 | `97946570`（`Unix 时间戳 − 1700000000`），比手机上已装的旧值大才会重建 |

```bash
xz -d core.db.xz          # 需要单个 db 文件时
```

**想自己重建库**：照着 `schema.sql` 建表，`apps.csv` 灌进 `apps`，`icons/<id>.webp` 按 `apps.icon = '@d:<icons.id>'` 的关系写进 `icons` 表，再跑 `VACUUM` 后 `xz -9` 压回去。

## 几个容易踩的点

- `apps.csv` 的 `icon_file` 为空，表示这条落的是默认占位图，不是导出漏了。
- `tagsets.csv` 的 `tags` 没有首尾逗号，做 SQL 过滤要写 `(','||tags||',') LIKE '%,game,%'`。
- `link` 有时是多个地址用逗号拼的，备用平台链接另有 `backup_link` 列。
- 图标是 20×20，专门为列表行高做的，不要指望当封面用。

## 数据来源与版权

条目来自 Steam、VNDB、BOOTH、App Store、itch.io、F-Droid、GitHub、Flathub、Game Jolt、GOG、Roblox、Modrinth、GameBanana、SideQuest、Kongregate、Google Play、TapTap、Kemono、ふりーむ！、应用宝、豌豆荚等渠道，每条用 `source-*` 标来源、`platform-*` 标平台。资源本体不属于本项目，这里只做索引与跳转。
