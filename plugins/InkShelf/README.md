# 墨阁 InkShelf

当前源码版本：**1.0.0019 / versionCode 25**。  
包名 `com.inkshelf.reader`，应用名「墨阁」。**不声明 LAUNCHER**：桌面不显示图标，只能由主软件 `com.clearblue.furrygamehub` 的插件页显式启动。

## 模块

- `app`：Activity、仓库/安装、阅读器、下载、备份等业务流程。
- `core-data`：`Store`，SharedPreferences + JSON 单机数据。
- `source-api`：`MangaDexSource`，源码移植的在线源与 API 访问。
- `core-ui`：`Palette`、`Ui`、`ImageLoader`，以及 Compose `InkTheme` / `InkColors`。
- `feature-about`：Compose 关于页。
- `feature-stats`：Compose 统计页。
- `feature-settings`：Compose 设置页，Java 保留 Store/弹窗。
- `feature-detail`：Compose 详情页，封面用 AndroidView 桥接。
- `feature-history`：Compose 阅读历史。
- `feature-bookmarks`：Compose 书签列表。
- `feature-online`：Compose 在线搜索页。
- `feature-extensions`：Compose 扩展宿主页。
- `extension-loader`：eu.kanade.tachiyomi 宿主 API、DexClassLoader、SourceFactory、Injekt/Jsoup/OkHttp 兼容。

## 当前已实现

- 本地 SAF 文件夹导入，子文件夹=章节，自然数字排序，ComicInfo.xml 标题/作者/Volume/Year。
- 四种阅读模式、缩放、双页、页码、跨章、书签、进度、白边裁切、点击区 20/30/40%。
- MangaDex 在线搜索/热门/最新/详情/章节/图片地址，加入书架后可按需阅读、缓存、检查更新。
- 后台下载队列、页级断点续传、失败重排、通知栏进度、手动暂停/恢复。
- 仓库列表/详情、启用与置顶、多选批量安装、语言/18+ 筛选、错误分类、JSON 导入导出。
- 分类、书架筛选、历史、书签、统计、每日与本机 + SAF 外部自动备份、`.tachibk` 元数据导入。
- AniList 追踪：按书名绑定作品，粘贴 Token 后同步状态/评分/进度；仅 AniList。
- Compose 关于、统计、设置、详情、历史、书签、在线搜索、扩展宿主八页；13 模块结构；predictive back 兼容。

## 明确未实现

- 没有完整 Mihon/Tachiyomi 二进制扩展 ABI，没有 `eu.kanade.tachiyomi.source.*` 宿主 API、`DexClassLoader` 加载与扩展崩溃隔离；其他扩展仍需逐个源码移植。
- 未全量迁移 Compose，未引入 Room / WorkManager / Coil / DataStore / Koin/Hilt。
- 未做 MyAnimeList / Shikimori 追踪、OAuth 登录。
- 未做网络/DoH、扩展安装器选择、edge-to-edge 完整 inset 改造、无障碍专项。
- 未做真机启动/阅读验证；当前只有编译、签名与静态校验。

## 构建

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew clean assembleRelease --offline
```

Compose 依赖首次构建需要联网下载；缓存后可用 `--offline`。产物 `app/build/outputs/apk/release/app-release.apk`，复制为 `InkShelf-v1.0.0019-universal.apk`。

## 签名

`keystore/inkshelf-release.jks`，alias `inkshelf`，密码 `inkshelf2026`。  
证书 SHA-256：`bc53dfb83f4c4f348d094139734b22dd28f6a8dd246bbb0e68cfd0c93d7e288b`

主软件 `PluginWare` 必须登记同一个指纹，否则下载会被拒绝。
