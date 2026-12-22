# FurryGameHub

Furry Game Hub（兽游聚集）的完整源码仓库：主软件、精简版和 26 个独立插件。

## 当前状态（2026-12-22）

| 模块 | 版本 | 说明 |
|---|---|---|
| 主软件 `main-app/` | **1.7.0599 / 603** | 应用索引、链接体检、插件中心、三语条款、开源信息 |
| 精简版 `lite/` | **1.0.0002** | 结构相同、体积更小的精简构建 |
| 插件 `plugins/` | **26 个（EXE 兼容分 ARM64 / x86_64 两个包）** | 均独立签名、独立安装、独立卸载 |

插件清单与当前版本：

| 分类 | 插件 | 目录 | 版本 |
|---|---|---|---|
| 桌面与系统 | 独立桌面 | `HomeDeck` | 1.5.0036 |
| 桌面与系统 | 多窗工坊 | `MultiWindow` | 1.5.0008 |
| 桌面与系统 | 强制赋予权限 | `PermissionForce` | 1.5.0009 |
| 桌面与系统 | 关闭应用 | `CloseApp` | 1.5.0016 |
| 桌面与系统 | 性能提升 | `Performance` | 1.5.0026 |
| 网络与隐私 | 开屏广告拦截 | `AdSkip` | 1.5.0017 |
| 网络与隐私 | 关闭 WIFI 权限 | `WifiBlock` | 1.5.0010 |
| 网络与隐私 | WIFI 共享屏幕 | `WifiScreen` | 1.5.0008 |
| 媒体与创作 | 视频音频提取器 | `VideoAudioExtractor` | 1.5.0012 |
| 媒体与创作 | 视频水印 | `VideoWatermark` | 1.5.0023 |
| 媒体与创作 | MC 皮肤工坊 | `MCSkinStudio` | 1.5.0012 |
| 媒体与创作 | SVG 工坊 | `SvgStudio` | 1.5.0015 |
| 媒体与创作 | 动态壁纸 | `FurryWall` | 1.5.0020 |
| 阅读与资料 | 墨阁 | `InkShelf` | 1.5.0037 |
| 阅读与资料 | 墨卷 | `NovelReader` | 1.5.0021 |
| 阅读与资料 | 字海 | `ZiHai` | 1.5.0017 |
| 辅助与自动化 | 灵动岛 | `DynamicIsland` | 1.5.0040 |
| 辅助与自动化 | 假来电 | `FakeCall` | 1.5.0017 |
| 辅助与自动化 | 真“闹”钟 | `LoudAlarm` | 1.5.0011 |
| 辅助与自动化 | 火花续期 | `SparkGuard` | 1.5.0015 |
| 辅助与自动化 | 翻译 | `Translator` | 1.5.0032 |
| 辅助与自动化 | 文件管理 | `FileManager` | 1.5.0017 |
| 辅助与自动化 | 小功能 | `MiniTools` | 1.5.0012 |
| 辅助与自动化 | 金属探测 | `MetalDetect` | 1.5.0012 |
| 存储与设备 | 存储管理 | `StorageLab` | 1.5.0009 |
| 兼容层 | EXE 兼容 | `ExeCompat` | 1.5.0079（ARM64 / x86_64 双包） |

主软件内置应用库当前为 **120,862 条**：已审 84 条、未审 120,778 条，内置图标 115,283 张。库以 `data/core.db/` 下的分卷形式单独提供，合并与装回方法见该目录 README。收录不等于完成安全、版权或分级审核。

1.7.0599 补进 888 条新条目，重点做同链接去重与同软件合并，简介一律保留原文；新增 GameBanana、Modrinth、SideQuest、Kongregate 四个来源标签与 Quest 平台标签。完整公告见 [`docs/update-1.7.0599.txt`](docs/update-1.7.0599.txt)。

1.7.0559 是 2027 新年风格版本：主软件新增 9 种新年动画，除 EXE 兼容和最新插件外均做了新春风格；修复更新后概率崩溃；EXE 兼容拆成 ARM64 / x86_64 两个按需下载的包，Linux 子系统升级为满血版（资源需自行下载）；链接体检改为手动触发，支持精准 / 均衡 / 极速三种检测方式、白到绿到红的颜色分级、失败分类、暂停、历史轮次、导出并分享；新增「存储管理」插件。完整公告见 [`docs/update-1.7.0559.txt`](docs/update-1.7.0559.txt)。

## 仓库结构

```text
FurryGameHub/
├── main-app/     # 主软件 FurryGameHub（Java，app 模块）
├── lite/         # 精简版 FurryGameHubLite
├── plugins/      # 26 个插件，每个目录都是可单独编译的 Gradle 工程
├── data/core.db/ # 内置应用库 core.db 的分卷与使用说明
├── docs/
│   ├── CODE_MAP.md          # 文件、目录与功能的逐项对照
│   ├── update-1.7.0599.txt  # 当前版本更新公告
│   └── update-1.7.0559.txt  # 上一版公告
└── README.md
```

每个插件目录的标准结构：

```text
plugins/<英文名>/
├── app/build.gradle              # applicationId、版本号、签名引用
├── app/src/main/AndroidManifest.xml
├── app/src/main/java/<源码包>/   # Java 源码
├── app/src/main/res/             # 布局、图标、主题、字符串
└── app/src/main/assets/          # 随包数据（仅部分插件）
```

`ExeCompat` 的源码包名是 `com.winlator`，安装包 applicationId 是 `com.clearblue.execompat`；其余插件的源码包名与 applicationId 基本一致。

## 编译

需要 JDK 17、Android SDK 34 和 Gradle 8.x：

```bash
# 主软件
cd main-app
gradle :app:assembleRelease

# 单个插件
cd plugins/<目录名>
gradle :app:assembleRelease
```

本仓库不包含 `keystore/`、`local.properties`、`build/` 和已发布 APK。编译前请把 `app/build.gradle` 里的签名配置换成自己的 keystore，否则 release 包无法直接安装。

## 大文件

`ExeCompat` 的 x86_64 rootfs 约 221 MB，超过 GitHub 单文件 100 MB 限制，以分卷存放在 `plugins/ExeCompat/blobs/`。构建前先还原：

```bash
cd plugins/ExeCompat
bash restore-blobs.sh
```

脚本会合并分卷、写回 `app/src/main/assets/rootfs-x86_64.txz` 并校验 SHA-256：

```text
898d21b47528fde3d846be79f6c70c5ea072756aef00a60c04c45b90a66cedb3
```

## 应用库 core.db

软件里的应用、图标、标签全在一个 SQLite 文件里，压缩后 47 MB，超过 GitHub 单文件限制，所以按 12 MB 切成 4 卷放在 `data/core.db/`：

```bash
cd data/core.db
bash restore.sh        # 合并 + 校验 + 解压，一条命令搞定
```

手动合并也行：

```bash
cat core.db.xz.part-0 core.db.xz.part-1 core.db.xz.part-2 core.db.xz.part-3 > core.db.xz
xz -d core.db.xz
```

装回软件要同时放三个文件到 `main-app/app/src/main/assets/data/library/`：`core.db.xz`、`size.txt`（解压后字节数）、`version.txt`（`Unix 时间戳 − 1700000000`），只换库不改这两个小文件，软件不会重建。表结构与查询示例见 [`data/core.db/README.md`](data/core.db/README.md)。

## 协议与开源信息

- 主软件内「协议与条款」共 93 份、12 组，简中 / 繁中 / 英文三套数据一一对应。
- 插件下载页为 25 个蓝奏云分享页 + EXE 兼容的迅雷分享页，直链与网盘页由主软件分别处理。
- 一键更新只对直链更新生效；检测到少于 2 个直链更新时，整块入口隐藏。
- 26 个插件各有独立专项协议；`TermsGate` 当前版本为 `2026-12-11.2`。
- 主软件、精简版与 26 个插件的作者自有源码都在本仓库公开；第三方组件与许可证见各模块的 `THIRD_PARTY_NOTICES.md`。
- 文件与功能的对应关系见 [`docs/CODE_MAP.md`](docs/CODE_MAP.md)。

## 版本规则

主软件和插件只递增前两位主版本，末四位构建号每次 +1、不归零；插件版本号不要求与主软件相同。
