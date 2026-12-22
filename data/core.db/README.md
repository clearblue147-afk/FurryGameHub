# core.db —— 应用索引库（应用、图标、标签全在这一个文件里）

FurryGameHub 的软件库不是散在 `assets` 里的一堆 JSON，而是压缩成一个 SQLite 数据库文件 `core.db`，随 APK 一起分发。库里的每一条应用、每一张图标、每一套标签都在这个文件内，所以体积大、也就单独拆出来放在这里。

- 当前库版本：随主软件 **1.7.0599（versionCode 603）**
- 内容规模：应用 **120,862** 条、图标 **115,283** 张（20×20 WebP）、标签组合 7,000+ 套
- 文件形态：`core.db.xz`（xz 压缩的 SQLite 3 数据库），压缩前 **112,574,464** 字节，压缩后 **47,433,692** 字节

## 为什么要拆

GitHub 对单个文件有大小限制，47 MB 的库直接推上去容易被拒、也不好下载。所以这里按 **12 MB** 切成 4 卷：

```
core.db.xz.part-0   12 MB
core.db.xz.part-1   12 MB
core.db.xz.part-2   12 MB
core.db.xz.part-3   9.2 MB
SHA256SUMS          分卷校验值
```

## 一、把分卷合并回一个文件

四卷必须按 0→3 的顺序拼接，缺一卷或顺序错了都解不开。

Linux / macOS：

```bash
cat core.db.xz.part-0 core.db.xz.part-1 core.db.xz.part-2 core.db.xz.part-3 > core.db.xz
```

Windows CMD：

```bat
copy /b core.db.xz.part-0+core.db.xz.part-1+core.db.xz.part-2+core.db.xz.part-3 core.db.xz
```

Windows PowerShell：

```powershell
Get-Content core.db.xz.part-0,core.db.xz.part-1,core.db.xz.part-2,core.db.xz.part-3 -Encoding Byte -ReadCount 0 | Set-Content core.db.xz -Encoding Byte
```

## 二、校验

分卷校验：

```bash
sha256sum -c SHA256SUMS
```

合并后的 `core.db.xz` 应该是：

```
1106ee18bfe88c2cd677599f4e15439b8540d5e1692febdce9d77c4071df0775  core.db.xz
```

## 三、解压

```bash
xz -d core.db.xz        # 得到 core.db，112,574,464 字节
```

Windows 上用 7-Zip 右键解压同样可以。解压后是标准 SQLite 3 文件，任何 SQLite 工具都能打开。

## 四、怎么用

### 1）只想查数据

用 DB Browser for SQLite、Navicat、DBeaver，或者手机上任意 SQLite 查看器打开 `core.db` 即可。常用查询：

```sql
-- 总数
SELECT (SELECT count(*) FROM apps) AS apps, (SELECT count(*) FROM icons) AS icons;

-- 按名字找
SELECT name, category, platforms, link FROM apps WHERE name LIKE '%furry%' LIMIT 20;

-- 找某个标签下的条目（tags 没有首尾逗号，必须用逗号边界匹配）
SELECT a.name FROM apps a JOIN tagsets s ON s.id = a.tagset
WHERE (','||s.tags||',') LIKE '%,theme-doujin,%' LIMIT 20;

-- 标签榜单
SELECT tag, n FROM tag_count ORDER BY n DESC LIMIT 30;
```

### 2）装回软件里

软件启动时会把内置库解压到私有目录再用，所以要放回这三个文件，缺一个都不会重建：

| 文件 | 放到 | 内容 |
|---|---|---|
| `core.db.xz` | `app/src/main/assets/data/library/core.db.xz` | 压缩后的库 |
| `size.txt` | 同目录 | 解压后 `core.db` 的字节数，纯数字 |
| `version.txt` | 同目录 | 库版本号，取 `当前 Unix 时间戳 − 1700000000` 的整数 |

本次对应的值：

```
size.txt     112574464
version.txt  97946570
```

`version.txt` 比手机上已装的旧值大，软件才会认为库更新并重新解压；只换 `core.db.xz` 而不改它，打开还是旧数据。

### 3）自己改库再打回去

```bash
xz -d core.db.xz
sqlite3 core.db "……你的改动……"     # 或任意 SQLite 工具
sqlite3 core.db "VACUUM;"
xz -9 -k core.db
stat -c %s core.db > size.txt       # 解压后字节数
python3 -c "import time;print(int(time.time())-1700000000)" > version.txt
```

## 表结构

| 表 | 作用 | 关键字段 |
|---|---|---|
| `apps` | 每个应用一行 | `id`、`name`、`name_key`（归一化名，用来去重）、`category`/`cat_key`（游戏/应用/工具等）、`link`、`backup_link`、`desc_zh`/`desc_tw`/`desc_en`、`icon`（形如 `@d:123`，指向 `icons.id`）、`tagset`（指向 `tagsets.id`）、`platforms`、`reviewed` |
| `icons` | 图标二进制 | `id`、`data`（20×20 WebP） |
| `tagsets` | 标签组合去重表 | `id`、`tags`（逗号分隔，**没有首尾逗号**） |
| `tag_count` | 标签计数缓存 | `tag`、`n` |
| `cat_count` | 分类计数缓存 | `cat`、`n` |
| `stats` | 全局统计 | `k`/`v`：`total`、`reviewed`、`pending`、`vpn`、`latest_batch` |

几个容易踩的点：

- `tagsets.tags` 是 `furry,game,platform-android` 这种形式，做标签过滤要写 `(','||tags||',') LIKE '%,game,%'`，直接写 `LIKE '%,game,%'` 会漏掉第一个和最后一个标签。
- `apps.icon` 为空表示这条落默认占位图，不是数据缺失。
- `apps.link` 里可能是多个链接用逗号拼的，`links_json` 存备用平台链接的 JSON。
- 改完数据记得 `VACUUM` 再压，否则文件里会留空洞。

## 数据来源

库内条目来自 Steam、VNDB、BOOTH、App Store、itch.io、F-Droid、GitHub、Flathub、Game Jolt、GOG、Roblox、Modrinth、GameBanana、SideQuest、Kongregate、Google Play、TapTap、Kemono、ふりーむ！、应用宝、豌豆荚等渠道，每条用 `source-*` 标签标注来源，`platform-*` 标签标注平台。

数据版权归属各原作者与平台，此处仅作索引与跳转，软件内不转载资源本体。
