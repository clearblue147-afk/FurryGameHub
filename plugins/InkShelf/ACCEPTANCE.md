# 墨阁 1.0.0019 验收记录

## 已自测

- [x] 多模块 `assembleRelease` 零错误通过；APK 可解析，`versionCode 25 / versionName 1.0.0019`，包名 `com.inkshelf.reader`。
- [x] `apksigner verify` 通过；证书 SHA-256 `bc53dfb83f4c4f348d094139734b22dd28f6a8dd246bbb0e68cfd0c93d7e288b`。
- [x] `aapt dump badging` 无 `launchable-activity`：桌面不显示图标。
- [x] `app` / `core-data` / `source-api` / `core-ui` / `feature-about` / `feature-stats` 六个模块编译通过。
- [x] 关于页与统计页使用 Compose；Kotlin 1.9.22 + Compose BOM 2024.02.02 + compiler 1.5.8。
- [x] `Store`、`MangaDexSource`、`Palette`、`Ui`、`ImageLoader` 已从 app 移出到对应模块，app 仍能编译。

## 未通过 / 未实现（必须如实告知）

- [ ] 安装任意 Mihon/Tachiyomi 扩展 APK 后直接运行：未实现宿主 ABI、DexClassLoader 与隔离。
- [ ] 全量 Compose 迁移、Room/WorkManager/Coil/DataStore/Koin：未实现。
- [ ] MyAnimeList / Shikimori 追踪、OAuth 登录：未实现。
- [ ] DoH、安装器选择、edge-to-edge 完整 inset、无障碍专项：未实现。
- [ ] Android 8 / 12 / 15 真机或模拟器启动与阅读验证：当前环境无设备，未做。

## 结论

本轮完成的是 Compose + 多模块基础改造，并保持原有功能可编译；不是完整 Mihon 兼容客户端，也未完成全量 Compose 迁移。
