# 代码与文件对照

本文件说明仓库里的文件分别对应软件中的哪部分功能或样式。版本以 **1.8.0917（versionCode 921）** 的源码为准（生成日 2027-01-01），Java/Kotlin 源文件共 229 个。路径均相对于仓库根目录；第 3 节起表格里的路径省略了 `main-app/app/src/main/java/com/clearblue/furrygamehub/` 前缀。

## 1. 顶层目录

| 路径 | 对应内容 |
|---|---|
| `main-app/` | 主软件 FurryGameHub 1.8.0917（versionCode 921） 完整工程，包名 `com.clearblue.furrygamehub`（Java 主体 + Kotlin 模块 `ktext/`；含 `gradlew`） |
| `main-app/ktext/` | Kotlin 纯函数模块：`TextFold.kt` 按句读折行、`Grapheme.kt` 按码点安全截断、`LevelMath.kt` 等级经验曲线 |
| `docs/` | 每版更新说明 `update-<版本>.txt`、全量排查报告、本文件、`set_backup.py`（写备用下载地址用） |
| `README.md` | 仓库简介、当前版本、编译方式、各版更新摘要 |
| `.gitignore` | 排除清单，见第 2 节 |
| （不在此仓库） | 精简版、26 个插件工程、应用库 `core.db` 分卷与图标包、打包好的 APK、签名密钥 —— 见第 2 节 |

## 2. 除外件：不放进本仓库的东西

本仓库**只放主软件完整源码**。下面这些都能单独拿到，但故意不进仓库（体积、密钥、分发渠道三类原因）。

| 除外件 | 本体在哪 | 为什么不在仓库 |
|---|---|---|
| 打包好的安装包 `FurryGameHub-<版本>.apk` | 更新清单 `v/latest.json` 的 CDN 地址、各云盘备用地址 | `.gitignore` 挡 `*.apk` / `*.aab`，仓库只留源码 |
| 精简版 FurryGameHub Lite 工程与安装包 | 本地 `lite/`、单独分发 | `.gitignore` 的 `lite/`；精简版是独立壳，不跟主软件同工程 |
| 26 个插件工程（源码 + APK） | 本地 `plugins/`、插件中心按 `PluginWare` 里的地址下载 | `.gitignore` 的 `plugins/`；主软件只需要包名、签名指纹和下载地址 |
| 应用库 `core.db` 分卷、图标包、索引 | 单独压缩包分发，运行时装到私有目录 | `app/src/main/assets/data/library/` 在仓库里是空目录，只有 `LibraryPack` 去下载与合并 |
| 签名密钥 `keystore/`、`local.properties` | 只在本机 | 泄露等于谁都能签同签名包 |
| 构建产物 `build/`、`.gradle/`、`mock/`、`*.log` | 本机 | 编译可再生成 |
| 运行时数据仓库 `fgh-cards`（GitHub）、`furrygamehubyouju`（Gitee） | 公开仓库，客户端直接读写 | 那是用户数据（名片、称号、公告、更新清单、更新锁），不是源码 |

`PluginWare.CERTS` 里登记了 27 个包名的签名指纹（26 个插件，ExeCompat 分 arm/x86 双包）。换签名必须同步改这张表，否则下载会被拒。

## 3. 主软件：各包文件与功能

### 3.1 `core/`（外壳与系统能力，26 个文件）

| 文件 | 对应功能 |
|---|---|
| `AppLog.java` | 轻量运行日志：记录启动、打开插件、网页、下载、自检等关键动作，便于出问题时导出。 |
| `BackupAll.java` | 全量备份：一个 zip，里面是 - prefs.txt：所有 SharedPreferences，值的类型与 Base64 都在，行内用 \u0001 分隔 - profile/**：头像、背景、精选图片这些图片文件… |
| `Bg.java` | 后台任务的统一入口。 |
| `Boot.java` | 冷启动分段打点：只记时间，不改任何流程。 |
| `CrashGate.java` | 上次异常退出后的安全启动提示；只读崩溃目录，不自动删除用户日志。 |
| `CrashLog.java` | 全局崩溃捕获：未处理异常写成文件放进「崩溃日志」目录（一个崩溃一个文件）， 然后交回系统原有处理器，应用照常退出，不会静默卡住。 |
| `Err.java` | 空 catch 的收口。 |
| `FghApp.java` | Application：语言/主题初始化、Activity 生命周期回调（装防连点）、崩溃与 ANR 捕获 |
| `FghTileService.java` | 下拉快捷设置里的入口：直接打开下载中心。 |
| `FghWidget.java` | 桌面 2x1 小组件：只做入口，不往主页面加卡片。 |
| `FghWidgetConfig.java` | 添加桌面小组件时选择点击后打开哪里。 |
| `MainActivity.java` | 应用外壳：底部/侧边导航、页面容器、首次语言选择、条款与新手引导入口、深链与分享接收、快捷方式 |
| `Maintenance.java` | 维护中心：搜索、最近使用、网络预检、资产库、日志、冲突、批量检查。 |
| `MaintenanceActivity.java` | 维护中心：独立整页 + 可滚动内容，按玻璃主题、安全区、横屏和大屏一起适配。 |
| `NoteStore.java` | 内容条目的本地标签与备注，只存在本机。 |
| `Notifier.java` | 下载与安装结果通知；渠道统一，避免每个功能各自弹一条。 |
| `PermissionAdmin.java` | 权限管理：列出本软件申请到的权限，以及附属插件申请的权限。 |
| `Perms.java` | 运行时权限只在这里申请一次，避免下载页和链接体检页各自弹一遍。 |
| `Recent.java` | 最近打开：软件、AI、Furry 站点、插件、网页、页面入口；本地保存，最多 10 条，不上传。 |
| `SeenStore.java` | 记录某条目是否打开过，用于列表里的“新”角标。 |
| `ShortcutLaunchActivity.java` | 桌面长按图标后的快捷方式入口；不在主页面里直接展示这些入口。 |
| `SmartSearch.java` | 统一搜索：先连续命中，再按“隔开但顺序对得上”命中。 例如输入 go：goi（g-o 连续）排在 gio（g…o 中间隔一个 i）前面。 中文同理：输入“汉字”，“汉字”优先，“汉…字”其次。 |
| `Snapshots.java` | 网页离线快照：打开网页时手动存一份 HTML，断网时优先显示这一份。 |
| `Storage.java` | 专属存储目录树： |
| `SystemBars.java` | 当前窗口的系统栏安全区缓存。 |
| `UpdateNotice.java` | 唯一的“更新公告”组件。 |

### 3.2 `data/`（数据、网络与云端，54 个文件）

| 文件 | 对应功能 |
|---|---|
| `Account.java` | 账号：注册（五层加密凭据）、登录、激活文件 v3、等级经验与每日签到 |
| `AgeCheck.java` | 年龄验证：只在本机算、只存"已满 18"这个结论和年份，出生信息一个字都不上云。 |
| `AnnSched.java` | 公告定时：把「要推的公告」先存在本机，到点才真的推上去。 |
| `Announce.java` | 公告推送：管理层推一条公告，所有人打开软件就看到；看过的回一条已读， 管理层那边能看到多少人读了。 |
| `ApkCheck.java` | APK 校验：包名、版本、签名指纹比对 |
| `ApkProvider.java` | 只读内容提供者：把「插件安装包目录」里已经释放出来的安装包以 content:// 形式交给系统安装器。 |
| `AppDb.java` | 应用库的存储层：所有条目放在随包发布的 SQLite（assets/data/library/core.db）里， 首启时整库拷到私有目录，之后只做索引查询与分页，不再把几万条 JSON 全量解析进内存。 |
| `Audit.java` | 管理层操作审计：发称号、撤称号、注销账号、彻底清账，每做一次都留一条。 |
| `AuthBlob.java` | 注册凭据上传前的五层封装：名片里那段 auth 不再出现盐和哈希原文。 |
| `Backup.java` | 本机备份与恢复：把本机偏好里的东西整包成一个 JSON，能存下来、也能整包放回去。 |
| `CardCache.java` | 名片离线副本：打开过的名片在本机留一份，断网或两条通道都取不到时还能看。 |
| `CloudCard.java` | 名片云端读写：Gitee 仓库优先、多 broker 兜底、写通道闸门与本地缓存 |
| `Col.java` | 公开合集：把一组收藏打成一个可分享的清单。 |
| `ColPub.java` | 公开合集的索引：把云端所有公开合集扫一遍，在本机留一份缓存。 |
| `ColSub.java` | 合集订阅：把别人的公开合集标成「关注」，下次有新条目或改动时在这台手机上标出来。 |
| `CrashReport.java` | 崩溃共享：自己这边崩了，把一份精简记录发到云端，管理层（以及带「官方」称号的人） 在「崩溃日志」页里能看到是谁、什么设备、什么时候、装的是哪版、崩在哪一行。 |
| `CustomTags.java` | 用户自建标签。 |
| `DataStore.java` | 素材清单 → 应用内结构化数据（一次性从 assets 载入）。 |
| `DownloadActionReceiver.java` | 通知里的“安装/暂停”动作，不进入主软件也能处理。 |
| `Downloads.java` | 下载中心的后台任务表。 |
| `Drafts.java` | 离线草稿队列：上传没成功的那份名片按账号排队存在手机上。 |
| `DrawerCfg.java` | 横屏抽屉的本地选项。 |
| `ExportProvider.java` | 只读导出文件提供器。链接体检结果写在应用缓存目录，通过 content:// 交给系统分享， 不申请存储权限，也不会把 file:// 直接暴露给别的应用。 |
| `FavStore.java` | 应用、AI 官网、Furry 站点的本机收藏；按类型+序号定位，不依赖网址是否失效。 |
| `GtKey.java` | 从 assets/gt.bin 多层解密出 Gitee 令牌，并做 HMAC 篡改校验（分库者可替换自己的令牌） |
| `HiddenTags.java` | 用户自定义“不显示”的标签：命中任意一个隐藏标签的条目在列表、搜索、筛选中都不再出现。 |
| `ImageSlim.java` | 个人资料图片瘦身：头像、背景图、精选图存久了会变成几 MB 的大图， 上传云端和画界面都吃力。这里只做一件事——超过阈值的图缩到长边 1600 再按原格式重压， 压完比原来小才替换，绝不把图弄糊还更占地方。 |
| `Kill.java` | 管理层注销账号。 |
| `LibraryPack.java` | 应用库分包：core.db 分卷的下载、校验、合并与安装 |
| `LinkHealth.java` | 链接体检。四万条不再用 SharedPreferences 的单个 JSON，结果落 SQLite； 检测走 OkHttp 连接池、短超时、快扫 + 异常慢复查，只有确认 404/410 或平台明确提示文件不存在才判… |
| `LinkStore.java` | 链接结果库。四万条结果如果继续塞 SharedPreferences 的单个 JSON，读写都会整包解析； 这里用 SQLite 分页查询、按状态建索引，检测时逐条写入。 |
| `Mgmt.java` | 管理层开关与激活文件解析。 |
| `MinVersion.java` | 强制最低版本：管理层定一个版本号，低于它的手机进软件就被挡住，只能更新或退出。 |
| `Mirrors.java` | 上传通道统一入口：Gitee 优先 → 云端 → GitHub，挂在 Mq 的 publish/fetch 上，所有上传口自动同优先级 |
| `Mq.java` | MQTT 保留消息收发：内置公共 broker 池、逐台逐端口实测、超时与并发控制 |
| `Msg.java` | 留言板与点赞。 |
| `MsgWatch.java` | 留言提醒：本机记一个「上次看到的时间」，下次打开软件时比一比， 只有别人的新留言才算「新」，自己发的不提醒。 |
| `Online.java` | 在线状态：每五分钟（北京时间 00:00、00:05 …… 整点格）往自己的主题上发一条心跳， 同时把别人的心跳读一遍。五分钟内收到过就算在线（绿点），超过就是离线（灰点）。 |
| `PhotoStore.java` | 个人页的「精选图片」：最多 5 张，每张压到 1 MB 以内。 |
| `ProfileStore.java` | 本机个人资料：ID、名称、简介、标签、头像/背景文件，全部加密落盘 |
| `Rev.java` | 本机数据版本号，按「改了哪一块」分开记。 |
| `SafeFile.java` | 本机敏感文件的加解密落盘：名单快照、待发队列、名片副本、自己的名片快照全走这里。 |
| `Scope.java` | 按账号分开的本机数据文件。 |
| `SecretBox.java` | 本地敏感字段加密：token 这类东西不再以明文躺在 SharedPreferences 里。 |
| `Sig.java` | 云端消息签名：称号、公告、水印策略这类「只有管理层该发」的消息都带一段签名， 客户端读到签名不对就直接丢掉，防止任何人在公共 broker 上伪造。 |
| `Stats.java` | 主软件自身的下载与安装记录，只算「软件里的检测更新」这一条通道。 |
| `TitleStore.java` | 称号：按用户 ID 存一份，管理层授予。 |
| `UiWatch.java` | 界面卡死看门狗：主线程每秒回一次话，超过阈值没回就把「卡在哪儿」写进日志。 |
| `UpdateLock.java` | 更新锁：全员放开 / 只放名单 / 锁到指定版本上限，附备用下载地址与云盘提取码，四个 HMAC 签名段 |
| `Updater.java` | 更新检测：latest.json 三源（Gitee / GitHub 直连 / jsDelivr）、历史版本、备用云盘地址、断点续传与签名比对 |
| `WebStore.java` | 本机网页收藏与最近打开；不联网同步。 |
| `When.java` | 时间显示统一入口：一律带年月日。 |
| `Wipe.java` | 注销（自己注销自己）与「已注销用户」账本。 |
| `Xp.java` | 等级与经验。 |

### 3.3 `page/`（页面与面板，49 个文件）

| 文件 | 对应功能 |
|---|---|
| `AboutActivity.java` | 关于：从「个人 → 关于 FurryGameHub」进来的独立页。 底部导航最后一项改成「个人」以后，关于不再是栏目，而是一层可返回的子页。 |
| `AnnounceLogActivity.java` | 公告记录：本机收到过的公告都留在这里（新的在前），没读过的那条标「未读」。 |
| `AnnounceReadActivity.java` | 已读记录（管理层）：挑一条公告，看是谁读的、什么时候读的、回执原文长什么样； 每条记录能单独「重发」（补推那份回执）或「删除」（清掉这个人的已读）。 |
| `BackupActivity.java` | 本机备份：把设置、资料、收藏、合集、留言账本、审计这些整包存成一个 JSON 文件， 换机或重装之后整包放回去。 |
| `CardQrActivity.java` | 名片二维码独立页：大图 + 保存 + 分享 + 复制深链，还能顺手开扫一扫。 |
| `CloudCardActivity.java` | 云名片：把自己的个人页发布到一个公开 GitHub 仓库，别人按 ID 就能打开。 |
| `CodeInputActivity.java` | 「输入码 / 链接」：手打、粘贴、从扫一扫转过来，都在这一个地方看结果再决定跳不跳。 |
| `ColActivity.java` | 我的合集：把一组条目打成一个可以分享出去的小清单。 |
| `ColDiscoverActivity.java` | 发现公开合集：把云端所有标成公开的合集列出来，点一条就能读。 |
| `CrashLogsActivity.java` | 崩溃日志：同一个人装过的软件崩了，会把一份精简记录发到云端； 管理层（或带「官方」称号的人）在这里能看到是谁、什么设备、什么时候、哪一版、崩在哪。 |
| `DetailActivity.java` | 条目详情页：应用 / AI 站点 / furry 站点 / 作品四类各自成页，每个条目进入自己的页面实例。 简介以页面呈现、不再使用弹窗；页面顶部有返回，底部按类型给出「访问入口」与「复制链接」等操作。 |
| `FavSheet.java` | 收藏总页：应用、AI 官网、Furry 站点与网页收藏统一在这里看。 入口只放在左侧侧栏和软件库顶栏的最右一栏，维护中心不再单独放收藏页。 |
| `LibraryDataActivity.java` | 应用库数据管理：把已经导入到私有目录的那份库「取出来 / 删掉 / 换掉」。 |
| `LibraryImportActivity.java` | 应用库的导入页：主软件不再随包带库，这里给三条路—— 浏览器下载库包、从本地文件导入、以及导入后自动替换旧库。 |
| `MgmtAccountPanel.java` | 管理层「本机账号」与「按 ID 发称号」两块：账号行、当前账号标记、发称号入口。 |
| `MgmtActivity.java` | 管理层总入口：概览、用户、等级经验、称号、合集、公告、审计、更新锁、体检、外观、页脚等面板 |
| `MgmtAnnouncePanel.java` | 管理层「公告」：写一条推上云端，带推送范围与展示时间段，下面显示已读情况，另有本机常用模板。 |
| `MgmtAuditPanel.java` | 管理层「操作审计」：本机 300 条，按动作和时间筛。 |
| `MgmtCollectionsPanel.java` | 管理层「我的合集」这一块：改名、显示/隐藏、置顶换序、撤下云端、删除。 |
| `MgmtFooterPanel.java` | 管理层页脚：崩溃日志入口、经验盒、已注销用户入口、关闭管理层。 |
| `MgmtHealthPanel.java` | 管理层「数据健康」：只读本机库的几组计数，全部在后台线程算完再回主线程贴。 |
| `MgmtLookPanel.java` | 管理层「称号脚手架」：编辑/分发称号、五处配色、有效期，以及关掉管理层的确认条。 |
| `MgmtOverviewPanel.java` | 管理层「概况」：下载、安装、在线、注册人数与无法识别的旧条目数，只读本机库 + 云端目录。 |
| `MgmtTitlePanel.java` | 管理层「已发出的称号」与「称号体检」：谁被发了什么、对不对得上云端，可就地撤销。 |
| `MgmtUpdatePanel.java` | 管理层「更新与版本」这一块（更新锁、最低版本、邀请名单、手动查一次版本）。 |
| `MgmtUserDetail.java` | 管理层「用户详情」：本机看得到的东西整合成一张卡，进名片只是其中一个按钮； 注销账号与激活文件校验也在这里，激活文件不做缓存，每次都让管理层亲手点一次。 |
| `MgmtUsersPanel.java` | 管理层「用户」：名单、搜索、筛选、分批铺开与名片弹窗。 |
| `MgmtXpPanel.java` | 管理层「等级与经验」：直接改某个账号的等级或经验，改完按同一套曲线重算。 |
| `MsgBoardActivity.java` | 留言板：一处公开内容（合集或名片）的留言与点赞。 |
| `OnboardActivity.java` | 首次安装的四页引导：注册 / 头像背景 / 名称简介标签 / 自动上传，含登录变体与完成清单 |
| `PageAbout.java` | 关于页：官方账号 + 其他作品（按类别分组、默认收起，点标题展开），条目点击进入详情页。 |
| `PageAi.java` | AI 官网页：栏式列表（图标 + 名称 + 简介），点击进入该站点自己的详情页。 拟人立绘不再作为列表卡片背景，统一在详情页里作为插图展示。 |
| `PageApps.java` | 应用库（重做版）。 |
| `PageFurry.java` | furry 网站页：国内 / 外国两部分；外国部分每次启动后首次进入先弹访问提醒（关闭按钮 2 秒后出现）。 条目点击进入该站点自己的详情页，简介、访问入口与复制链接都在详情页内。 |
| `PageHome.java` | 主页：只做导航入口与软件说明—— 顶部是标志与副标题，下面是一圈 16 个纯文字入口（4 组 × 4 条，1.5 秒转一格）， 再往下是「软件详情」三条说明卡与「功能一览」五格卡片（高亮格同样 1.5 秒换一格）。 |
| `PageMe.java` | 个人：本机账号的主页。 |
| `PageMemory.java` | 每个页面滚到哪儿都记着：切到别的页面再回来，还停在原来的位置。 用静态数组按 tab 存，页面重建后恢复——主页、应用、设置等所有页面共用。 |
| `PagePlugins.java` | 插件页：列出当前提供的全部附属插件（视频音频提取器、文件管理），每个插件一张卡。 |
| `PageSettings.java` | 设置页：语言、主题/风格、排版与密度、横屏抽屉、剪贴板提示、自动上传、新手引导重看、条款、存储占用 |
| `PageUsers.java` | 用户页：Gitee / GitHub / 云端 三来源切换、推荐用户随机批次、筛选与分页、按 ID 直接找人 |
| `PhotoPicks.java` | 个人页的「精选图片」：一块卡片，最多 5 格。 空格点一下从相册挑图（压到 1 MB 以内，带幂等水印）； 有图的格子点开能看大图、改描述、换一张、用作名片背景、删掉； 长按能调顺序。 |
| `ProfileEdit.java` | 个人资料编辑：名称、简介、自定义标签、头像、背景图。 |
| `ProfileGuestActivity.java` | 他人视角：别人打开你的个人页时看到的那一屏。 |
| `ProfileRecActivity.java` | 我的推荐：把自己觉得好用的条目挑出来，配一句推荐语。 |
| `RegSheet.java` | 注册表 / 补密码 / 登录 / 账号管理。 |
| `SignActivity.java` | 签到页：一屏看一个月，签到只认手动按按钮。 |
| `TombActivity.java` | 管理层专用：已注销用户。 |
| `UpdateLockActivity.java` | 更新锁（管理层）：默认锁着——谁点检测更新都只会看到「已经是最新版本」。 |
| `WipeActivity.java` | 注销账号（自己注销自己）：单独一页，先把「会删掉什么、会留下什么」摆清楚， 勾选「我已知晓」才能点注销，再弹一次「是否真的要注销」，最后才真删。 |

### 3.4 `ui/`（自绘控件与材质，72 个文件）

| 文件 | 对应功能 |
|---|---|
| `Anim.java` | 入场与过渡动画。速度统一由「设置 → 动画速度」控制：factor 为 0 表示关闭动画（直接显示）。 |
| `BackStack.java` | 返回键的统一收口。 |
| `BackdropDrawable.java` | 整页图片背景：把一张图按「铺满并居中裁切」的方式画满整块区域， 用于把 AI 站点的拟人立绘直接当页面背景（而不是当作简介里的插图）。 |
| `Bars.java` | 系统栏（顶部时间电量、底部手势条/导航键）的明暗与页面铺满方式。 |
| `BioUnlock.java` | 指纹快速登录。 |
| `BounceScrollView.java` | 带边缘回弹的滚动容器：滑到顶/底之后继续拖动，内容跟随手指做阻尼位移，松手后弹回。 自绘实现，不依赖系统版本，三键导航机型与手势导航机型表现一致； 回弹速度受「设置 → 动画速度」控制，关闭动画时直接归位。 |
| `Breadcrumb.java` | 最近走过哪些页面的面包屑。 |
| `CameraScanView.java` | 实况扫码：相机预览 + 连续解码，不用再「先拍一张再看能不能认出来」。 |
| `CardBoard.java` | 主页入口：16 条文字沿一个大圈顺时针转。 |
| `Clicks.java` | 全局防连点：反射替换整页按钮的 OnClickListener，同控件 620ms 只放行一次，被挡时提示一句 |
| `ClipWatch.java` | 粘进剪贴板里的自家链接，进软件时问一句要不要打开。 |
| `ColShare.java` | 合集分享卡：二维码 + 保存 / 分享 / 复制链接，外加一句「云端那边到底有没有」。 |
| `CopyAsk.java` | 长按要复制名称、ID 这类短文本时，先弹一层确认：上面一行是原文，下面一颗「复制」。 长按本身不会直接把东西塞进剪贴板，避免手滑复制到别的字段。 |
| `CopyHint.java` | 长按复制（不弹整屏对话框）：原地给文字套一个方框、底边加粗，再在文字上方（名称） 或下方（ID）浮出一颗「复制」。点它就复制，点别处或复制完自动收回。 |
| `DashedLineView.java` | 一条真正的虚线分隔，不用整块卡片包住列表项。 |
| `Deco.java` | 主页上的纯绘制装饰：斜纹底纹与淡淡的手机轮廓。 只用 framework 的 Canvas，不引入任何图片资源，深浅主题都靠传入的颜色自行适配。 |
| `DeepParse.java` | 一段文字到底是「名片链接」「合集链接」「普通网址」还是「一条合集号」，全在这一处判断。 |
| `DefaultAvatar.java` | 默认头像：微信那种「浅底 + 白色头肩剪影」，不是文字。 |
| `EdgeDrawer.java` | 横屏时从屏幕左下方往上划出来的「功能抽屉」。 |
| `EdgeFadeLayout.java` | 页面视口的固定上下渐隐：遮罩画在整个 content 上，不挂在 ScrollView 内容里， 所以翻页、回弹、上下滚动都不会把渐变带走。 |
| `EmptyStateView.java` | 空分类：随机显示一个文字表情，下面再写「暂无软件」；不再画固定图案。 |
| `FlowLayout.java` | 会自己换行的横向排列容器：给多少宽度就用多少，装不下就落到下一行。 筛选面板的标签用它，避免标签被横向滚动条藏到屏幕外面。 |
| `FrameWatch.java` | 掉帧统计：按页面记"这一屏有多少帧超时了"。 |
| `Fx.java` | 风格动画分派：只负责选引擎，不共享两套动画参数。 |
| `GlassAnim.java` | 液态玻璃专用动画引擎。 与薄荷的 Anim 完全分开：这里的时长、位移、缩放、缓动、弹簧参数只服务液态玻璃， 不读取也不修改薄荷的动画实现。 |
| `GlassBackdrop.java` | 玻璃的底层背景快照（Background）。 |
| `GlassBlur.java` | 只在「弹窗 / 底部抽屉」出现时，对下面的页面做轻微失焦，让层与层能分开。 卡片、页面、导航本身永远不模糊；这是液态玻璃里唯一使用模糊的地方。 Android 12 以下不强行做截图模糊，退回系统压暗，避免把背景弄脏。 |
| `GlassGpuLens.java` | AGSL 镜头入口。真正的 RuntimeShader 代码在 GlassGpuLens31，只有 API 33+ 才加载。 部分旧版 ART / 厂商 ROM 会在类校验阶段因 RuntimeShader 引用直接… |
| `GlassGpuLens31.java` | Android 13+ 的 AGSL 镜头快路径。 |
| `GlassLayer.java` | 液态玻璃的「壁纸底层」通用挂件。 |
| `GlassOpticsDrawable.java` | 液态玻璃材质（按六步光学稿重建的 CPU 版本）。 |
| `GlassPageCapture.java` | 页面层快照：把当前页面（去掉所有玻璃卡本身）真实绘制到一张位图，供玻璃镜头采样。 |
| `GlassPages.java` | 液态玻璃专用页面排版。与薄荷的 Pages 分开：边距、圆角、页头、区块、卡片、列表行全部独立。 |
| `GlassParallax.java` | 背景的轻微 3D 反馈：设备前后左右晃动时，壁纸只旋转极小的角度。 |
| `GlassQuality.java` | 液态玻璃画质档位：流畅 / 标准 / 极致 / 实验级。只影响玻璃材质，不改薄荷。 |
| `GlassSegment.java` | 液态玻璃分段选择：选中胶囊像底部导航一样滑过去， 长按后可以沿分段横向拖动，松手落到最近一项；直接点击也会先播放移动动画再回调。 |
| `GlassSheenView.java` | 液态玻璃背景上的单向流光：一条很淡的斜向高光从屏幕右侧外进入，匀速向左移动， 完全离开左边后瞬间回到右侧外，再重新进入。不做左右往返，也不在屏幕中间折返。 只画低透明度光带，不模糊、不遮挡内容、不接收触摸。 |
| `GlassSheet.java` | 液态玻璃专用弹层：底部贴边、拖拽条、弹簧上浮；不经过薄荷 Sheet 的居中布局。 |
| `GlassStyle.java` | 液态玻璃视觉令牌（iOS 26 方向）： 半透明材质、白色高光边、顶部偏亮的镜面渐变、较大的连续圆角。 不是只换颜色：卡片、弹窗、导航、按钮、标签和按压反馈都走这里。 |
| `GlassTouch.java` | 玻璃卡片的触摸层： |
| `GlassWallpaperView.java` | 液态玻璃背景层：照片按 CENTER_CROP 等比裁切，绝不拉伸；没有照片时用光斑兜底。 预览只替换这一层，不重建活动；取消时恢复已保存的壁纸。 |
| `HumanCheck.java` | 人机滑块校验控件 |
| `Img.java` | 统一的图片解码口：先量尺寸再按需采样，别把整张图直接塞进内存。 精选图限制的是文件大小（1 MB），不是像素——4000×3000 压到 1 MB 解出来照样几十兆。 |
| `IslandProgress.java` | 下载插件包时把进度丢给灵动岛；没装岛就没人接，不影响下载。 |
| `LayoutCfg.java` | 排版配置：自动按窗口宽度判定，也可由用户在设置中强制指定。 |
| `LevelLook.java` | 等级的颜色与色块：1 级绿，100 级紫，中间按色相从绿经青蓝过渡到紫。 |
| `LightPage.java` | 能「只刷新被改过的那一块」的页面。 |
| `LinePullRefresh.java` | 下拉刷新：不用系统圆形转圈，也不抄大厂那套。 顶部是一排会随手指拉伸、回弹、跑动的彩色细线；松手达到阈值才刷新。 |
| `LoadingGate.java` | 统一的"正在加载"浮层。 |
| `MgmtKit.java` | 管理层的通用小部件。 |
| `NavCarousel.java` | 小屏手机用的底栏：一屏正好 5 格，左右都能一直滑、滑到头绕回另一端。 |
| `Pages.java` | 页面分发与共用组件（标题、卡片、列表行、筛选片、网格、按钮、分类名）。 |
| `Palette.java` | 配色：浅色为淡青薄荷底 + 薄荷主色 + 黑字；深色为深色底 + 白字（文字随主题同步变色）。 字体颜色还可在设置中额外指定：跟随主题 / 黑色 / 白色 / 薄荷色。 |
| `Perf.java` | 性能自保：盯着每一帧花了多久，跟不上就一级一级往下退。 |
| `QrCode.java` | 二维码生成（自绘，无第三方库） |
| `QrDecode.java` | 二维码识别（相机 NV21 帧解码） |
| `QrScanActivity.java` | 扫一扫。 |
| `QrShare.java` | 名片二维码的「存图 / 分享」：白底 + 一圈留白 + 写进缓存目录 + 交给 ExportProvider。 |
| `QrShow.java` | 把链接生成二维码，方便另一台设备直接扫码打开；不调用相机。 |
| `Refreshable.java` | 页面的「下拉刷新」真正要做的事：重载这一页的数据。 任何 Activity 实现它，页面里的 LinePullRefresh 就会在松手后调到这里。 |
| `SearchBox.java` | 搜索框的键盘兜底。 |
| `SearchEditText.java` | 搜索输入框：右侧固定一个叉号，点一下清空；同时兜底处理 IME 的退格， 避免液态玻璃主题下键盘把删除事件吞掉。 |
| `Sheet.java` | 统一的弹窗容器。 |
| `Spin.java` | 统一的等待转圈：一圈淡底 + 一段高亮弧，0.9 秒转一圈。 |
| `SpringPages.java` | 新春风格的独立版式。 |
| `SpringStyle.java` | 新春风格（2027）：宣纸、松烟墨、朱砂、鎏金与青绿山水。 |
| `TagIconView.java` | 标签图标：不是简单 emoji，也不是随便拿一个符号凑数。 |
| `TinyBob.java` | 「等一下子」的小动画：一颗小小的圆角条里面一行字，慢慢上下浮 3dp，0.15s 一个来回。 |
| `TitleLook.java` | 称号的外观：一枚圆角色块（称号文字）＋头像右下角的小圆标＋头像外框那一圈。 |
| `Ui.java` | 纯 framework 的 UI 构造工具（8dp 基准网格、圆角、ripple、最大内容宽度）。 |
| `WebSheet.java` | 条目点击行为：应用内打开（内置网页视图）/ 用系统打开 / 复制链接。 一个条目有多个链接时先让用户选择要打开的那个。 |
| `ZoomImageView.java` | 能捏合放大、双击回正的大图；缩到最小时左右一划就翻页。 |

### 3.5 `legal/`（条款与协议，7 个文件）

| 文件 | 对应功能 |
|---|---|
| `Legal.java` | 协议与条款：十二组，三语数据一一对应。本版按 1.7 版本线重新适配： 补齐 26 个插件专项（含独立桌面）、校正应用库数量、开源仓库信息与更新时间；旧版本公告不再随包保留。 |
| `LegalEnData.java` | English translations of the in-app terms. The Simplified Chinese text controls if wording differs. |
| `LegalNotice.java` | 版本公告（首次打开问一次「知道了」）：三语齐全，不写 AI 腔，也不许漏版本号。 |
| `LegalTwData.java` | 繁體中文條款資料；由簡體資料轉換，內容與簡體版一一對應。 |
| `OpenSourceActivity.java` | 开源信息页：仓库入口 + 目录结构说明 + 主软件/精简版/插件的命名与完整路径对照。 单独整页，从关于页「开源信息」进入。 |
| `TermsGate.java` | 条款确认页：三语要点、逐份协议入口，写 terms_ok / terms_version / terms_agreed_at |
| `TermsGateText.java` | 首次使用说明的三语文案，随主软件语言切换。 |

### 3.6 `plugin/`（插件中心，7 个文件）

| 文件 | 对应功能 |
|---|---|
| `PluginBatchInstaller.java` | 插件一键更新：先把所有更新包下载完，再依次打开系统安装界面。 每次从安装界面回到主软件时检查当前插件是否真的升级成功；成功才继续下一个。 |
| `PluginCleanupReceiver.java` | 系统确认插件安装/更新完成后，清理对应的下载 APK 和旧版本安装包。 |
| `PluginDoctor.java` | 插件自检与修复。不是“再弹一个失败提示”，而是把安装、签名、入口、权限、 安装包和下载链接逐项查清楚，并给出可以直接处理的入口。 |
| `PluginInstaller.java` | 附属插件「视频音频提取器」的快捷入口（历史入口，保留同名方法）。 两个插件真正的实现都在 PluginWare 里：这里只是把老调用点转到第一个插件， 免得别处的代码和自检要跟着改一遍。 |
| `PluginPerms.java` | 插件权限总览：这里只列「插件自己声明的权限」，用于让用户一眼看清装了什么、 要了什么；不替用户授权，也不引导开启任何权限。 |
| `PluginWare.java` | 附属插件清单：每个插件都是**独立的分发包**，主软件只做三件事——进去、装上、卸掉， 外加在权限管理里列出它申请了哪些权限。插件自己的数据、设置与主软件完全分开，互不读写。 |
| `Plugins.java` | 小工具：复制文本（插件页与日志目录共用）。 |

### 3.7 `link/`（链接自检，3 个文件）

| 文件 | 对应功能 |
|---|---|
| `LinkHealthActivity.java` | 链接体检页：所有入口按状态排序，失效项可直接跳回原详情页。 |
| `LinkHealthExporter.java` | 把 LinkStore 里的全部结果流式写成 CSV + JSON，避免四万条一次性进内存。 CSV 给表格软件，JSON 给脚本或创作者做二次处理。 |
| `LinkHealthService.java` | 链接体检的前台服务：只负责保活和通知栏进度，真正的检测仍在 LinkHealth 的线程里跑。 |

### 3.8 `wallpaper/`（壁纸，5 个文件）

| 文件 | 对应功能 |
|---|---|
| `OnlineWallpaperPicker.java` | 在线壁纸库：顶部分类 + 每页固定 20 张分页。 分类来自免 Key 的公开图源；图片点击先看大图，下载完成后回到背景选择器。 |
| `OnlineWallpapers.java` | 免 Key 的公开壁纸源，按分类分页。 |
| `WallpaperPicker.java` | 液态玻璃背景选择器：12 张内置照片 + 随机 + 自定义上传。 点缩略图只换当前页面背景做临时预览，按「应用」才写入偏好； 列表放在固定高度的滚动区里，横屏也不会把「应用 / 取消」挤出屏幕。 |
| `WallpaperPreview.java` | 单张壁纸大图预览：在线图先看大图再决定下载；已下载图可预览或直接应用。 |
| `WallpaperStore.java` | 壁纸库：本地与在线壁纸的存取、缩略图、占用统计 |

### 3.9 `edition/`（版本区分，2 个文件）

| 文件 | 对应功能 |
|---|---|
| `CeInfo.java` | CE 版（社区版）的固定信息：主页和关于页共用同一份地址与文案。 |
| `Editions.java` | 改版（CE 版、兽聊版）的固定信息与「改版下载」卡片。 |

### 3.10 根包（4 个文件）

| 文件 | 对应功能 |
|---|---|
| `BrowserActivity.java` | 简易多标签浏览器页：标签只保存在本次打开期间，关闭即清空。 |
| `DownloadActivity.java` | 下载中心：任务、直链、插件三段，不做一堆重复的大白卡。 |
| `L10n.java` | 页面里无法用资源文件覆盖的短文案，按当前语言返回。 |
| `LocaleHelper.java` | 语言 / 主题 / 排版比例 的偏好存取与 Context 语言包装。 |

## 4. 资源、配置与脚本

| 路径（相对 `main-app/`） | 对应内容 |
|---|---|
| `app/src/main/AndroidManifest.xml` | 权限、全部 Activity/Service/Receiver/Widget 声明、深链 intent-filter |
| `app/src/main/assets/gt.bin` | 多层加密后的 Gitee 令牌文件（含 HMAC 校验），被改即拒用并提示重新获取安装包 |
| `app/src/main/assets/catalog/*.json` | 关于页、AI 站点、Furry 站点的静态清单 |
| `app/src/main/assets/legal/licenses/*.txt` | 第三方许可原文（见仓库根 `THIRD_PARTY_NOTICES.md`） |
| `app/src/main/assets/data/library/` | 应用库分卷的落点，仓库里留空，运行时由 `LibraryPack` 下载填充 |
| `app/src/main/res/values/{strings,colors,styles,ids,bools}.xml` | 字符串三语、配色、主题样式、控件 id、开关默认值 |
| `app/src/main/res/layout/widget_fgh.xml` | 桌面小组件的唯一 XML 布局（其余界面全部 framework 手写自绘） |
| `app/src/main/res/{mipmap-*,drawable*,anim}/` | 应用图标、图片素材、动画资源 |
| `app/build.gradle` | `compileSdk 35 / minSdk 21 / targetSdk 35`，版本号与签名配置 |
| `ktext/` | Kotlin 纯函数模块，`implementation project(':ktext')` 引用 |
| `tools/make_gt_key.py` | 生成/查看 `gt.bin`（`--show` 打印令牌），分库者用自己的令牌重跑一次即可 |
| `gradlew` / `gradle/` / `settings.gradle` | 标准 Gradle 包装器与模块声明 |
| `THIRD_PARTY_NOTICES.md` | 第三方组件与许可汇总 |

## 5. 运行时数据结构（不在本仓库）

客户端读写的两个数据仓库，路径约定如下（Gitee 侧 `furrygamehubyouju`，GitHub 侧 `fgh-cards`）：

| 路径 | 内容 |
|---|---|
| `v/latest.json` | 当前版本：`code` / `name` / `url`（CDN 直链）/ `note` / `at` |
| `v/hist.json` | 历史版本清单，管理层「全部更新到指定版本」从这里列版本 |
| `v/backup.json` | 备用云盘地址：`url` / `name` / `code` / `pwd`，换链接不用重新打包 |
| `r/<主题转写>.json` | MQTT 保留消息的 Gitee 镜像，如 `fgh/ulock/v1` → `r/fgh_ulock_v1.json` |
| `u/<id>/{rec,fav,web,history,card,all}.json` | 单个用户的名片、收藏、浏览、历史等 |
| `i/<bb>.json`、`s/<id>.json`、`s/_index.json` | 用户索引分片、签到、索引总表 |
| `t/<id>.json`、`wm.json` | 称号、公告 |

上传一律按 **Gitee → 云端 MQTT → GitHub** 的顺序，任一通道成功即算成功，读侧三源合并取最新。
