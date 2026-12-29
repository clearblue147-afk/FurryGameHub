# Furry Game Hub 兽游聚集

原生 Android 应用（Java 主体 + 一个 Kotlin 纯函数模块），全部界面用 framework 手写自绘，不依赖 AndroidX / Material。

- 包名：`com.clearblue.furrygamehub`
- 版本：**1.7.0855（versionCode 859）**
- minSdk 21 / targetSdk 35 / compileSdk 35
- 应用名：简体中文「Furry Game Hub 兽游聚集」、繁體中文「Furry Game Hub 獸遊聚集」、English「Furry Game Hub」
- 模块：`app/`（业务与界面）、`ktext/`（Kotlin 纯函数：折行、按码点安全截断、等级曲线）

## 编译

签名口令、keystore 与激活盐值都不入库。在根目录 `local.properties` 里配置：

```properties
sdk.dir=/path/to/android-sdk
FGH_STORE_PW=证书库口令
FGH_KEY_PW=证书口令
FGH_MGMT_SALT=管理层激活盐值
```

缺这三项时 release 构建跳过签名，管理层激活文件会被判无效；debug 不受影响。

```bash
./gradlew assembleRelease     # 产物 app/build/outputs/apk/release/
./gradlew :app:lintRelease    # 静态检查
```

## 1.7.0855 管理页拆块（当前）

管理页当初是一整块 4,927 行：刷新一次要重读上下文、改一处要通读全文、页面重建还把筛选状态一起丢掉。这一版只做「搬家」，行为不改。

| 新文件 | 原来在哪 | 行数 |
| --- | --- | --- |
| `page/MgmtUpdatePanel.java` | `buildUpdate` | 99 |
| `page/MgmtCollectionsPanel.java` | `buildCollections` + 搜索/筛选/行容器 | 269 |
| `page/MgmtHealthPanel.java` | `buildHealth` | 251 |
| `page/MgmtAuditPanel.java` | `buildAudit` | 226 |
| `page/MgmtUsersPanel.java` | `buildUsers` + `renderUsers`/分批铺开/名片弹窗 | 665 |
| `ui/MgmtKit.java` | 11 个通用控件（卡、分节标题、行、输入框…） | 183 |
| `core/Bg.java` | 裸线程收拢的后台池 | 72 |

- `MgmtActivity` 4,927 → 3,580 行；五块各自的筛选词、展开状态、分批游标跟着面板走，页面刷新不再丢。
- 定时器与「焦点回来」改成叫面板的 `refresh()/count()`，面板没建就跳过，不再整页重画。

## 1.7.0854 管理页卡顿治理


这一版只治「点进管理层、滑一会儿就弹无响应」，不加新入口、不改版面。

- 五分钟定时器原来在主线程直接读本机目录文件（几百个号时一次能卡近一秒），而且它进页面 5 分钟后才第一次触发 —— 和「刚点开没事、过一会卡住」的时间点完全对得上。现在文件读放后台，主线程只做计数与重画。
- 用户列表超过 40 人时分批挂行（每批 10 行、间隔 12ms），底部显示「正在铺开名单 30/300」，不再一次性往主线程塞三百个 View 加三百次头像解码。
- 管理页 14 处 `new Thread(...).start()` 全部收进 `core/Bg`（固定 4 线程 + 排队），点一下不会再同时开四五个线程抢 TLS 握手。
- 云端发布失败、统计合并失败的原因写进本机日志（`AppLog`），排查不用再靠猜。

## 1.7.0853 结构债清理

- 删掉 200 个零引用图标 `drawable-nodpi/vpnicon_000..199.webp`（按「名字是否出现在 assets JSON / 源码 / res XML」做白名单，102 个按名动态取的图标全部保留）；res 目录 800K → 332K。
- 等级曲线搬到 `ktext/LevelMath.kt`，类加载时把 1..99 级预算成表；口径未变（1 级 10 点、每级 ×1.25、个位抹成 5、满 100 级）。
- `Xp.total()` 去掉重复的整表 JSON 解析；`MAX_LEVEL` 只保留一份。
- 云端写路径「MQTT + GitHub(raw)」是兼容旧版本客户端的必要双写，已在 `CloudCard.relay()` 注释写明，不要再当重复路径删。

## 1.7.0852 全量体检

lint 的 340 个 error 压到 0。主要修复：指纹解锁从上线起就没生效（清单缺权限、调用异常被空 catch 吞掉）；5.0/6.0 上链接自检因 `Map.putIfAbsent` 必崩；5 个平台图标 pathData 非法；5.x/6.x TLS 实际没验域名；MQTT 重连绕过并发限流；赏纸底 42ms 全屏重绘改 100ms 且不可见停摆。

## 等级与留言

- 签到手动触发，一次 +5；注册当天送 5 点且当天不能签到，次日起可签。
- 1 级需 10 点，之后每级按原始值 ×1.25 重算、个位抹成 5（12→15、18→15、20→20），满 100 级。
- 留言需 10 级；点赞不看等级，随时可点；一个账号对同一合集最多留言 2 条。
