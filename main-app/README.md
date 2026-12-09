# Furry Game Hub 兽游聚集 · 主软件

原生 Android 工程（Java + Gradle，纯 framework，不依赖 AndroidX / Material）。

- 包名：`com.clearblue.furrygamehub`
- 当前版本：`1.5.0495 / versionCode 499`
- `minSdk 21` / `targetSdk 34` / `compileSdk 34`
- 应用名：简中「Furry Game Hub 兽游聚集」、繁中「Furry Game Hub 獸遊聚集」、英文「Furry Game Hub」

## 构建

```bash
gradle :app:assembleRelease
```

需要 JDK 17 和 Android SDK 34。签名配置在 `app/build.gradle`，仓库不包含 `keystore/` 与 `local.properties`，编译前请换成自己的密钥。

## 代码入口

- `MainActivity.java`：应用外壳、导航、首帧后条款/公告、深链与分享
- `PageHome.java` / `PageApps.java` / `PagePlugins.java`：首页、软件库、插件中心
- `Legal.java` / `LegalTwData.java` / `LegalEnData.java`：12 组 92 份三语条款
- `TermsGate.java`：首次条款确认与 `terms_version` 门禁
- `UpdateNotice.java` / `LegalNotice.java`：当前版本更新公告
- `OpenSourceActivity.java`：开源信息页

完整文件与功能对照见仓库根目录 [`docs/CODE_MAP.md`](../docs/CODE_MAP.md)，仓库总览见 [`README.md`](../README.md)。
