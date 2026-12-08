# FurryGameHub

Furry Game Hub（兽游聚集）Android 客户端及其插件体系的完整源码仓库。

## 仓库结构

```
FurryGameHub/
├── main-app/     # 主软件 FurryGameHub 1.5 完整工程（app 模块，Java）
├── lite/         # 精简版 FurryGameHubLite
└── plugins/      # 插件工程，每个插件一个独立目录（各自的 Gradle 工程）
```

`plugins/` 下每个目录都是可单独编译的插件工程，编译产物为 APK，安装后在主软件插件中心生效。

## 编译

需要 JDK 17 + Android SDK（compileSdk 34 / minSdk 21 / targetSdk 34）。

```bash
# 主软件
cd main-app
./gradlew :app:assembleRelease

# 单个插件
cd plugins/<插件目录>
./gradlew :app:assembleRelease
```

签名配置不随仓库提供，请在 `app/build.gradle` 中换成自己的 keystore，否则 release 包无法直接安装。

## 大文件（超过 GitHub 100MB 限制）

EXE 兼容插件的 x86_64 rootfs `app/src/main/assets/rootfs-x86_64.txz`（约 221MB）超过 GitHub 单文件 100MB 上限，因此以分卷形式存放在 `plugins/ExeCompat/blobs/`，构建前先还原：

```bash
cd plugins/ExeCompat
bash restore-blobs.sh          # Linux / macOS
# Windows PowerShell：
# powershell -ExecutionPolicy Bypass -File restore-blobs.ps1
```

脚本会合并分卷到 `app/src/main/assets/rootfs-x86_64.txz`，并用 SHA-256 校验完整性：

```
898d21b47528fde3d846be79f6c70c5ea072756aef00a60c04c45b90a66cedb3
```

## 说明

- 版本号规则：主软件与插件只递增前两段主版本，末四位构建号每次 +1、不归零。
- 本仓库为源码归档，不含编译产物（`build/`）、签名密钥（`keystore/`）、`local.properties` 与已发布的 APK。
- EXE 兼容插件中未参与当前构建的遗留资源目录（`app/src/x8664/assets`、`app/src/arm64/assets`、`app/src/main/assets_core` 下的 `.tzst` 副本）已移除：当前 Gradle 配置没有 product flavor，实际打包进 APK 的只有 `app/src/main/assets` 下的 `.txz` 资源。
