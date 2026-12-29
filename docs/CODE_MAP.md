# 代码与文件对照

本文件说明仓库里的文件分别对应软件中的哪部分功能或样式。路径均相对于仓库根目录，版本以 2026-12-30 的源码（1.7.0853 / 857）为准。
下面表格里的文件名是第二批（1.7.05xx 起）写法，统一省略了 `main-app/app/src/main/java/com/clearblue/furrygamehub/` 前缀。

## 1. 顶层目录

| 路径 | 对应内容 |
|---|---|
| `main-app/` | 主软件 FurryGameHub 1.7.0853 完整工程，包名 `com.clearblue.furrygamehub`（Java 主体 + Kotlin 模块 `ktext/`） |
| `lite/` | 精简版 FurryGameHubLite 1.0.0002 完整工程 |
| `plugins/<目录名>/` | 每个插件的独立 Gradle 工程；目录名就是英文名 |
| `docs/CODE_MAP.md` | 本文件，源码与功能的对照 |
| `README.md` | 仓库简介、当前版本、编译方式和大文件说明 |

## 2. 主软件：Java 文件与功能

| 文件 | 对应功能或样式 |
|---|---|
| `core/MainActivity.java` | 应用外壳：导航、页面容器、首次语言选择、首帧后条款/更新公告、深链与分享接收、桌面快捷方式 |
| `PageHome.java` | 首页卡片、分区入口、顶部状态与主页排版 |
| `PageApps.java` | 软件库列表、搜索、分类/平台/审核/标签筛选、筛选弹层 |
| `DetailActivity.java` | 条目详情、图标与截图、收藏、分享、下载/打开入口、举报 |
| `PageFurry.java` | Furry 站点列表、外国分区提醒与站点卡片 |
| `PageAi.java` | AI 官网列表与入口卡片 |
| `PagePlugins.java` | 插件中心：插件卡片、安装状态、版本检查、下载、专项协议入口 |
| `PluginWare.java` | 26 个插件的包名、入口 Activity、图标、下载地址、签名指纹与版本信息 |
| `PageSettings.java` | 设置页：语言、主题、排版比例、日志目录、存储权限、存储占用与私有安装包清理、关于/更新公告入口 |
| `PageAbout.java` | 关于页：作者信息、官方账号、群聊/频道、开源信息入口 |
| `OpenSourceActivity.java` | 开源信息整页：仓库入口、目录结构、主软件源码索引、26 个插件路径对照 |
| `Legal.java` | 简中条款数据：12 组 93 份，包含 26 个插件专项协议 |
| `LegalTwData.java` | 繁中条款数据，与简中逐份对应 |
| `LegalEnData.java` | 英文条款数据，与简中逐份对应 |
| `TermsGate.java` | 首次启动的完整条款确认页、勾选状态与 `terms_version` 写入 |
| `TermsGateText.java` | 首次确认页的摘要文案：三语标题、要点、按钮与协议入口 |
| `UpdateNotice.java` | 更新公告弹窗：标题、正文滚动区、知道了按钮 |
| `LegalNotice.java` | 当前版本公告正文与标题，三语各一份 |
| `Palette.java` | 主题配色：深色/浅色、主色、卡片、文字、分隔线等 |
| `Ui.java` | 通用控件构造：字号、圆角、ripple、间距、按钮与文本样式 |
| `LayoutCfg.java` | 排版参数：内容最大宽度、页边距、字号比例、导航位置 |
| `GlassStyle.java` | 玻璃材质开关、面板背景、圆角与透明度 |
| `GlassSheet.java` | 玻璃底部弹层、拖拽条、弹簧动画 |
| `GlassPageCapture.java` | 页面背景捕获，用于玻璃折射和模糊 |
| `GlassWallpaperView.java` | 玻璃模式下的壁纸背景层 |
| `Sheet.java` | 常规底部弹层容器与高度计算 |
| `SearchBox.java` / `SearchEditText.java` | 搜索框样式、清空按钮与输入法处理 |
| `DataStore.java` | 从 `assets` 读取应用、AI、Furry 数据并结构化 |
| `Storage.java` | 应用私有目录、导出目录、文件读写；多根目录安装包扫描、统计与清理 |
| `FavStore.java` | 应用/AI 官网/Furry 站点的本机收藏 |
| `SeenStore.java` | “新”角标与已打开记录 |
| `LinkHealth.java` | 链接体检：请求分类、超时/受限/反爬/证书/域名等状态判定、颜色分级、三种检测策略 |
| `LinkStore.java` | 链接结果 SQLite 存储：按状态建索引、分页读取、历史轮次归档 |
| `LinkHealthActivity.java` | 链接体检页面：手动开始/暂停/继续、分页展示、导出并分享、历史结果 |
| `LinkHealthExporter.java` | 链接体检结果导出为文本/JSON 并调用系统分享 |
| `LinkHealthService.java` | 链接体检后台服务与前台通知，避免退出页面后任务中断 |
| `Downloads.java` / `DownloadActivity.java` | 插件与文件下载任务、进度和本地保存；下载目录持久化、清理后任务校正 |
| `PluginInstaller.java` / `PluginBatchInstaller.java` | 插件 APK 校验、签名比对、安装与批量安装 |
| `PluginDoctor.java` | 插件状态检查与修复提示 |
| `WallpaperStore.java` / `OnlineWallpapers.java` | 本地壁纸、在线壁纸图源与下载 |
| `BrowserActivity.java` / `WebSheet.java` | 内置浏览器与网页弹层 |
| `QrScanActivity.java` / `QrShow.java` | 二维码扫描、生成与展示 |

## 3. 主软件：资源与样式

| 路径 | 对应功能或样式 |
|---|---|
| `app/src/main/res/values/styles.xml` | `Theme_FGH_Light` / `Theme_FGH_Dark` 及基础窗口样式 |
| `app/src/main/res/values/colors.xml` | 系统层颜色、启动背景与默认色值 |
| `app/src/main/res/values/strings.xml` | 简中应用名、默认文案 |
| `app/src/main/res/values-zh-rTW/strings.xml` | 繁中应用名与默认文案 |
| `app/src/main/res/values-en/strings.xml` | 英文应用名与默认文案 |
| `app/src/main/res/drawable/ic_logo.xml` | 主软件图标 |
| `app/src/main/res/drawable/ic_plugin_*.xml` | 主软件插件中心使用的插件图标 |
| `app/src/main/res/drawable/ic_platform_*.xml` | 关于页 X、YouTube、微信、Instagram、Facebook 图标 |
| `app/src/main/res/drawable-nodpi/gm_*.webp` | 应用条目图标 |
| `app/src/main/res/drawable-nodpi/av_*.webp` | AI 站点图标 |
| `app/src/main/res/anim/detail_*.xml` | 详情页进出场动画 |
| `app/src/main/res/xml/shortcuts.xml` | 长按图标的动态快捷方式声明 |
| `app/src/main/res/xml/widget_fgh_info.xml` | 桌面小组件配置 |

## 4. 主软件：内置数据

| 文件 | 对应内容 |
|---|---|
| `app/src/main/assets/software.json` | 已审应用条目（84 条） |
| `app/src/main/assets/unreviewed.json` | 未审应用条目（18,478 条） |
| `app/src/main/assets/furry.json` | Furry 站点：国内、国外、提醒文案（三语） |
| `app/src/main/assets/aisites.json` | AI 官网条目 |
| `app/src/main/assets/about.json` | 关于页作者、账号、群聊与频道清单 |
| `app/src/main/assets/licenses/apache-2.0.txt` | 第三方 Apache 2.0 许可证文本 |

## 5. 26 个插件：入口与关键文件

所有插件都遵循同一套结构：`MainActivity` 是主界面，`Palette` 管配色，`Ui`/`Sheet`/`Anim` 管控件和动画，`LocaleHelper`/`Tr` 管三语。下表只列各插件最有辨识度的入口和功能文件。

| 插件 | applicationId | 源码入口 | 关键文件与对应功能 |
|---|---|---|---|
| 开屏广告跳过 `AdSkip` | `com.clearblue.adskip` | `com.clearblue.adskip.MainActivity` | `AdBlockVpnService` 本地 VPN/DNS 拦截；`AdGuardAccessibilityService` 辅助跳过；`AdLogDB` 拦截记录；`Prefs` 开关与规则 |
| 关闭应用 `CloseApp` | `com.clearblue.closeapp` | `com.clearblue.closeapp.MainActivity` | `Rules` 停用名单；`ProtectService` 保护名单；`AppDetailActivity` 单应用详情；`BootReceiver` 开机恢复 |
| 灵动岛 `DynamicIsland` | `com.clearblue.dynamicisland` | `com.clearblue.dynamicisland.MainActivity` | `IslandService` 悬浮胶囊服务；`IslandPill` / `MiniPill` 胶囊视图；`FloatingSheet` 展开面板；`AuthStore` 授权状态 |
| 存储管理 `StorageLab` | `com.clearblue.storagelab` | `com.clearblue.filemanager.DiskLabActivity` | `StorageProbe` 外接存储探测/容量/坏块/SMART；`StorageToolboxActivity` 54 项工具；`AnalyzerActivity` 空间分析；`Files` 文件操作与卷信息 |
| EXE 兼容 `ExeCompat` | `com.clearblue.execompat` | `com.winlator.MainActivity` | `XServerDisplayActivity` X11 显示；`ContainerDetailFragment` 容器；`InputControlsFragment` 虚拟按键；`assets/` 内 rootfs、Wine、JRE 与图形驱动 |
| 假来电 `FakeCall` | `com.clearblue.fakecall` | `com.clearblue.fakecall.MainActivity` | `FakeCallActivity` 来电界面；`FakeCallConnectionService` 系统 Telecom 自管来电；`CallAudio` 铃声/TTS；`CallLog` 通话记录 |
| 文件管理 `FileManager` | `com.clearblue.filemanager` | `com.clearblue.filemanager.MainActivity` | `Files` 文件操作；`DualPaneActivity` 双栏；`ArchiveActivity` 压缩解压；`EditorActivity` 文本编辑；`GalleryActivity` 图片浏览 |
| 独立桌面 `HomeDeck` | `com.clearblue.homedeck` | `com.clearblue.homedeck.DesktopActivity` | `CellLayout` 网格与 A–Z 分组；`DeskConfig` 布局/配色/壁纸；`AppPickerActivity` 系统应用选择；`DeskToolsActivity` 桌面功能；`SidebarView` 右侧栏 |
| 澄野壁纸 `FurryWall` | `com.clearblue.furrywall` | `com.clearblue.furrywall.MainActivity` | `FurryWallpaperService` 动态壁纸；`Depth3D` 3D 深度；`Catalog` 图源；`CropActivity` 裁剪；`Favorites` 收藏合集 |
| 墨阁 `InkShelf` | `com.inkshelf.reader` | `com.inkshelf.reader.MainActivity` | `ReaderActivity` 阅读器；`BookDetailActivity` 详情；`ExtensionActivity` 仓库扩展；`DownloadService` 下载；`Backup` 备份 |
| 真“闹”钟 `LoudAlarm` | `com.clearblue.loudalarm` | `com.clearblue.loudalarm.MainActivity` | `AlarmEditActivity` 编辑；`AlarmService` 响铃；`AlarmSounds` 音源；`AlarmScheduler` 调度；`BootReceiver` 重启恢复 |
| MC 皮肤工坊 `MCSkinStudio` | `com.clearblue.mcskin` | `com.clearblue.mcskin.MainActivity` | `EditorView` 像素编辑；`Preview3D` 3D 预览；`Skin` 64×64 模型；`ProjectStore` 草稿；`ProjectsPanel` 工程列表 |
| 金属探测 `MetalDetect` | `com.clearblue.metaldetect` | `com.clearblue.metaldetect.MainActivity` | 磁力计/加速度计/陀螺仪读数、仪表盘与记录；`Tr` / `TrViews` 三语文案 |
| 小功能 `MiniTools` | `com.clearblue.minitools` | `com.clearblue.minitools.MainActivity` | `ToolActivity` 工具页；`Bases` 基础换算；`Gen` 生成器；`Extra1–7` 分类工具；`FghProvider` 文件导入导出 |
| 多窗工坊 `MultiWindow` | `com.clearblue.multiwindow` | `com.clearblue.multiwindow.MainActivity` | `Shell` Shizuku/freeform 命令；`GridCell` / `GridPreview` 网格；`WindowChrome` 窗口标题条；`AppInfo` 应用清单 |
| 墨卷 `NovelReader` | `com.clearblue.novelreader` | `com.clearblue.novelreader.MainActivity` | `BookDetailActivity` 详情；`Importer` ZIP 导入；`Catalog` 在线书库；`Net` 下载；`Dzg` 正文解析 |
| 性能提升 `Performance` | `com.clearblue.perfboost` | `com.clearblue.perfboost.MainActivity` | `Perf` 调频/温控/刷新率；`PerfCatalog` 分类开关；`Shell` Shizuku/root 命令；`StatsService` 状态统计；`AppCleaner` 后台清理 |
| 强制赋予权限 `PermissionForce` | `com.clearblue.permforce` | `com.clearblue.permforce.MainActivity` | `AppDetailActivity` 单应用权限；`Sheet` 权限弹层；`TrViews` 三语控件 |
| 火花续期 `SparkGuard` | `com.clearblue.sparkguard` | `com.clearblue.sparkguard.MainActivity` | `SparkAccessibilityService` 页面控件识别；`SparkDb` 记录；`AppProfile` / `DeviceProfile` 配置；`SparkAlarmReceiver` 定时 |
| SVG 工坊 `SvgStudio` | `com.clearblue.svgstudio` | `com.clearblue.svgstudio.MainActivity` | `SvgCanvasView` 画布；`Project` / `ProjectStore` 工程；`ImageUtil` 导入；`ColorPickerDialog` 取色；`SvgGuideActivity` 指引 |
| 各种语言翻译 `Translator` | `com.clearblue.translator` | `com.clearblue.translator.MainActivity` | `LocalEngine` 本地翻译；`Endpoints` 在线服务；`Detect` 语言识别；`Jobs` / `JobService` 任务；`ScreenTranslateService` 屏幕翻译 |
| 视频音频提取器 `VideoAudioExtractor` | `com.clearblue.videoaudioextractor` | `com.clearblue.videoaudioextractor.MainActivity` | `AudioLoader` 解码；`AudioProcessor` 静音裁剪/缓入缓出；`AudioExporter` 导出；`Editor` 波形与关键帧；`Curve` 音量曲线 |
| 视频水印摩尔纹保护 `VideoWatermark` | `com.clearblue.videowatermark` | `com.clearblue.videowatermark.MainActivity` | `MediaProcessor` 重编码；`OverlayRenderer` 水印/摩尔纹；`ProtectionView` 预览；`ProtectSettings` 参数 |
| 关闭 WIFI 权限 `WifiBlock` | `com.clearblue.wifiblock` | `com.clearblue.wifiblock.MainActivity` | `BlockVpnService` 本地 VPN；`BlockVpn` 允许名单；`BlockStore` 名单存储；`AppDetailActivity` 单应用详情 |
| WIFI 共享屏幕 `WifiScreen` | `com.clearblue.wifiscreen` | `com.clearblue.wifiscreen.MainActivity` | `ShareService` 共享服务；`HttpApi` 局域网接口；`MjpegView` 画面；`OverlayViewerService` 观看悬浮层；`ControlAccessibilityService` 控制授权；`ScannerActivity` 扫码加入 |
| 字海 `ZiHai` | `com.clearblue.zihai` | `com.clearblue.zihai.MainActivity` | `HanziStore` 汉字/典籍数据；`Search` 本地搜索；`AuthorsActivity` 作家索引；`CharacterActivity` 字条详情；`Fonts` 字体 |

## 6. 插件通用样式与数据层

| 文件/目录 | 对应内容 |
|---|---|
| `<插件>/app/src/main/java/<包名>/Palette.java` | 每个插件自己的深色/浅色配色 |
| `<插件>/.../Ui.java`、`Sheet.java`、`Anim.java` | 圆角、按钮、底部弹层、进出场动画 |
| `<插件>/.../LocaleHelper.java`、`Tr.java`、`TrViews.java` | 简中/繁中/英文切换与文案 |
| `<插件>/app/src/main/res/values/styles.xml` | 插件窗口主题与弹层样式 |
| `<插件>/app/src/main/res/drawable/` | 插件图标、背景、开关与装饰图形 |
| `<插件>/app/src/main/AndroidManifest.xml` | 权限、服务、Activity、Receiver 与入口声明 |
| `<插件>/app/build.gradle` | `applicationId`、`versionCode`/`versionName`、compileSdk、签名配置 |

## 7. 本次条款、下载地址与开源信息更新点

| 位置 | 当前状态 |
|---|---|
| `Legal.java` / `LegalTwData.java` / `LegalEnData.java` | 12 组 93 份，三语各 93 份；26 个插件专项协议，含「独立桌面」「存储管理」 |
| `TermsGate.java` | `TERMS_VERSION = "2026-12-11.2"` |
| `TermsGateText.java` | 首次确认页的插件数量改为 26；补充直链/网盘分流与“2 个及以上直链才显示一键更新”的说明 |
| `LegalNotice.java` | 更新公告改为 1.7 版本公告：2027 新年风格、概率崩溃修复、EXE 兼容双包与满血 Linux、链接体检三种检测方式、新增存储管理插件 |
| `OpenSourceActivity.java` | 主软件功能源码索引；26 个插件补源码入口与实际包名（EXE 兼容为 `com.winlator`） |
| `PluginWare.java` | 26 个插件的新下载页与提取码；`isDirect()` 区分直链/网盘；EXE 兼容为迅雷分享页，其余 25 个为蓝奏云 |
| `PagePlugins.java` | 一键更新只统计并展示直链更新；少于 2 个直链更新时整块隐藏 |
| `PluginBatchInstaller.java` | 批量更新只接收直链插件，网盘插件不进入下载队列 |

条款中应用库数量仍按当前数据核对为 18,562 条（84 已审 / 18,478 未审）；新增或下架条目后应同步更新 `Legal*.java` 与 `README.md` 中的数字。


## 6. 目录级职责（1.7.0852）

主软件 `main-app/app/src/main/java/com/clearblue/furrygamehub/` 下按职责分目录，新增文件先在这里找归属：

| 目录 | 职责 |
|---|---|
| `core/` | 应用外壳与通用设施：`MainActivity`、日志（`AppLog`/`CrashLog`/`CrashGate`）、备份（`BackupAll`）、快捷方式、小组件与磁贴、最近记录、维护、系统栏 |
| `page/` | 每一个页面或整页弹层一个类：主页、软件库、字海、兽库、插件、设置、个人、用户列表，以及管理层（`MgmtActivity`）、公告、合集、留言板、链接体检、库导入、备份、崩溃日志等 |
| `data/` | 数据层：本地库（`AppDb`/`DataStore`/`LibraryPack`）、账号与密码（`Account`）、等级与经验（`Xp`）、云端名片与目录（`CloudCard`）、MQTT 客户端（`Mq`）、公告（`Announce`/`AnnSched`）、合集（`Col`/`ColPub`/`ColSub`）、留言（`Msg`/`MsgWatch`）、称号（`TitleStore`）、统计（`Stats`）、更新与更新锁（`Updater`/`UpdateLock`/`MinVersion`）、注销与清号（`Kill`/`Wipe`）、管理层激活文件（`Mgmt`）、加密（`SecretBox`）、审计（`Audit`） |
| `ui/` | 纯自绘控件与皮肤：卡片、弹层（`Sheet`）、流动布局、玻璃与赏纸底（`SpringStyle`/`GlassStyle`/`GlassWallpaperView`/`GlassSheenView`）、下拉刷新、取色、指纹（`BioUnlock`）、页面快照（`GlassPageCapture`） |
| `link/` | 链接体检：检测引擎（`LinkHealth`）、整页（`LinkHealthActivity`）、报告导出（`LinkHealthExporter`） |
| `plugin/` | 插件中心支撑：插件清单（`PluginWare`）、批量安装、自检（`PluginDoctor`）、下载 |
| `legal/` | 条款与公告文本数据（三语） |
| `edition/`、`wallpaper/` | 精简版分支、壁纸引擎与在线壁纸源 |

`ktext/`（Kotlin，独立 android library 模块）：只放纯函数，`TextFold.kt` 按句读折行、`Grapheme.kt` 按码点安全截断/计数。app 侧通过 `implementation project(':ktext')` 引用。

主软件构建要点：签名口令与 `BuildConfig.MGMT_SALT` 都从 `main-app/local.properties` 注入，见根 README「编译」一节；`ktext/` 需要 Kotlin Gradle Plugin 2.2.20。
