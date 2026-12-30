# FurryGameHub

Furry Game Hub（兽游聚集）是给兽圈（Furry）用的 Android 应用索引器：把散在各处的游戏、应用、模组、资源收进一个十二万条的库里，配链接体检、分类标签、插件中心和三语界面。全部界面用 framework 手写自绘，不引 AndroidX / Material。

**本仓库只放主软件本体的完整源码。** 应用库（`core.db` 及其图标）单独以压缩包分发，不进仓库；26 个插件各有独立工程，也不在这里。这样 clone 下来只有几 MB，不会因为几十万张图标变成几百 MB。

## 1.7.0869（873）· 只清理看不见的开销：常驻逐帧回调改成按需

- **`ui/Perf`**：常驻 `Choreographer` 自排队回调（进程活着就一直 60Hz 唤醒）→ 改为 `OnDrawListener`，且只在 `onActivityResumed` 挂、`onActivityPaused` 摘，视图引用用 `WeakReference`。
- **`ui/FrameWatch`**：同上，`begin(View, name)` 改签名，`end()` 先摘回调再结算。
- **`data/UiWatch`**：新增 `setForeground()`；后台停主线程 1s 心跳、线程 `LOCK.wait` park 住。
- **`core/MainActivity`**：被注销巡检 `killTick`（每 45 秒一次云端读 + 新线程）改为 `onResume` 挂、`onPause` 摘。
- **`link/LinkHealthService`**：通知只在 done/total/paused 变化时重建，不再每秒无条件 `notify()`。
- **`ui/Anim` / `ui/GlassAnim`**：`revealVisibleNow` 返回「是否已全部露出」，露完即 `removeOnScrollChangedListener`。
- **`ui/TinyBob`**：`onDetachedFromWindow` 里停掉无限位移动画。

## 1.7.0868（872）· 转盘内容扩到 8 条（仍 16 格）+ 功能一览九格可点 + 转盘逐帧减负

- **转盘**：内容 4 条 → 8 条，`GROUPS` 4 → 2，`TOTAL` 仍是 16；新增 个人中心 / 用户广场 / 等级签到 / 设置 四条，签到那条单独 `SignActivity.open`（`OPEN_SIGN=-1` 标记）。转速、22.5° 步进、620ms 过渡未改。
- **功能一览**：一行五格 → 三行三列九格，色块按行换行滑动、走完第九格右下出左上进；九格全部可点（签到 → 签到页、我的合集 → `ColActivity.open`、其余切页签）；玻璃与新春两套列表同步九条并可点。
- **流畅度**：`CardBoard.place()` 跳过 alpha≤0.02 的格子（每帧只处理 3–4 条）；`paint()` 颜色/字号先比对再写；`getChildDrawingOrder` 排序由「每子 View 一次」改成每帧一次；功能格描边 `Drawable` 缓存复用。

## 1.7.0867（871）· 首页文案只留名字与短功能 + 新组件三种风格适配

- **首页循环 / 功能一览**：`card_*_desc`、`feat_*` 全部改成「名字 + 一句短功能」，删掉 85 款 / 34 个 / 146 条这类会过期的数量；五格一览换入「横屏抽屉」「等级签到」两项新功能。中文 / 繁體 / English 同步。
- **薄荷 16 格转盘转动逻辑未改**（CardBoard 一行未动），只是引用的文案变短。
- **新组件适配三种风格**：`TinyBob`、`EdgeDrawer` 箭头按 新春 / 玻璃 / 薄荷 各配一套底与字色、字体。

## 1.7.0866（870）· 抽屉宽度按屏分档 + 设置项 + 标签贴侧 + 返回逐层

- **宽度分档**：`EdgeDrawer.widthFor` 按横屏宽度 <600 / 600–839 / ≥840dp 分三档（三分之一 / 约 32% 封顶 300dp / 固定 360dp），再叠 52%·440dp 护栏与用户「窄/宽」系数。
- **设置新增三项**（`data/DrawerCfg`）：抽屉宽度、展开后点任意处收回（关掉时浮层不吃触摸）、横屏标签面板贴左还是贴右。
- **标签与抽屉互斥**：开抽屉先收标签面板，开标签面板先收抽屉；贴侧由设置决定。
- **返回键逐层**：抽屉登记进 `ui/BackStack`，返回先收抽屉再退弹窗，不会退整页。

## 1.7.0865（869）· 横屏功能抽屉 + 小动画代替留空

- **横屏抽屉**：`ui/EdgeDrawer`，左栏收进屏幕左侧外，左下角箭头点一下开合、也可上划开下划合；拉出时列表右移让位，让位过程中条目淡出→原地浮 `TinyBob` 小胶囊→停在终点再淡回；点列表任意处收回。应用库页先接，竖屏不变。
- **小动画代替留空**：`ui/TinyBob` 0.15s 来回、上下浮 2.5dp 的「载入中…」胶囊，用在无法避免挤压的位置，不预留空位。

## 1.7.0864（868）· 长按不挤动布局 + 转屏适配 + furry 站点页刷新

- **长按复制改成浮窗框**：`CopyHint` 不再换背景/加内边距，框按文字实测宽高盖在文字上，长按前后布局不动；「复制」出屏幕会自动翻到上方。
- **横竖屏**：`Ui.rebuildOnConfigChange()`，转屏/改字号/切深浅色后延后 120ms 整页重建；已接 11 个声明了 `configChanges` 的 Activity（浏览器页故意保留不重建）。
- **搜索框最小宽度**：应用库 120dp、设置页 96dp、furry 站点页 120dp，同排按钮再多也不会把输入框压没。
- **furry 站点页**：新增搜索（名称/简介/英文名/链接）、分页 30 条滚动追加、点条目按站点全局序号定位详情、空结果文案。
- **展开收起**：管理层展开后把该块标题滚到可见处，收起不动位置。

## 1.7.0863（867）· 体验优先

- **全局防连点**：`Ui.once` / `Ui.onceTap`，已接留言「发出」「点赞」、注册/改密、名片、合集、详情、云端名片「保存」。留言每处只有 2 条额度，重一点就白吃一条。
- **弹窗键盘遮挡**：`Sheet` / `GlassSheet` 的 Dialog 窗口补 `SOFT_INPUT_ADJUST_RESIZE`（Dialog 不继承 Activity 的软键盘策略）。
- **空态说清原因**：留言页空态 +「只看回复我的」筛空给一键恢复；应用库搜索无结果文案分三种（原来两个分支同一个字符串）。
- **长名排版**：应用库/字海名字 2 行 + 省略号。

## 当前状态

| 模块 | 版本 | 说明 |
|---|---|---|
| 主软件 `main-app/` | **1.7.0854 / 858** | Java 主体 + Kotlin 模块 `ktext/`（纯函数：折行、字符安全截断、等级曲线） |

- 包名 `com.clearblue.furrygamehub`，minSdk 21 / targetSdk 35 / compileSdk 35
- 应用名：简体「Furry Game Hub 兽游聚集」、繁體「Furry Game Hub 獸遊聚集」、English「Furry Game Hub」
- 最新公告见 [`docs/update-1.7.0854.txt`](docs/update-1.7.0854.txt)

## 仓库结构

```text
FurryGameHub/
├── main-app/          # 主软件完整 Gradle 工程（含 gradlew 与 wrapper）
│   ├── app/           # 业务代码、res、assets（catalog / legal / data）
│   ├── ktext/         # Kotlin 纯函数模块
│   ├── build.gradle
│   └── gradlew
├── docs/
│   ├── CODE_MAP.md            # 文件、目录与功能的逐项对照
│   ├── update-1.7.0854.txt    # 当前版本公告
│   └── update-1.7.0853.txt    # 上一版公告
└── README.md
```

## 编译

需要 JDK 17 与 Android SDK 35。签名口令、keystore 与激活盐值都不进仓库，构建前在 `main-app/local.properties` 里自行配置：

```properties
sdk.dir=/path/to/android-sdk
FGH_STORE_PW=你的证书库口令
FGH_KEY_PW=你的证书口令
FGH_MGMT_SALT=你的管理层激活盐值
```

没有这三项时，`assembleRelease` 会跳过 release 签名（产出未签名包），管理层激活校验也会判文件无效；debug 构建不受影响。

```bash
cd main-app
./gradlew assembleRelease
```

## 应用库与插件

- 应用库：`core.db` 分卷与合并脚本单独打包发布，不在此仓库。
- 插件：26 个独立 Gradle 工程（桌面、多窗、性能、壁纸、字海、SVG 工坊、视频抽音轨、WIFI 管控、EXE 兼容等），各自独立签名与安装，另行分发。

收录不等于完成安全、版权或分级审核；库内条目均指向原作者发布页。
