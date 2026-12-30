# Furry Game Hub 兽游聚集

原生 Android 应用（Java 主体 + 一个 Kotlin 纯函数模块），全部界面用 framework 手写自绘，不依赖 AndroidX / Material。

- 包名：`com.clearblue.furrygamehub`
- 版本：**1.7.0875（versionCode 879）**
- minSdk 21 / targetSdk 35 / compileSdk 35
- 应用名：简体中文「Furry Game Hub 兽游聚集」、繁體中文「Furry Game Hub 獸遊聚集」、English「Furry Game Hub」
- 模块：`app/`（业务与界面）、`ktext/`（Kotlin 纯函数：折行、按码点安全截断、等级曲线）

## 1.7.0875（879）· 只修看不见的开销

- **`Img` 缓存口径错了**：`LruCache(12)` 却按字节 `sizeOf`，第一张图进来就把自己挤掉，缓存等于没有、每次进页面重新解码。改成 12 MB。
- **列表图标降采样**：`Ui.icon` 的 `@d:`（库内 BLOB）与 `@a:`（assets）都不再整张解码——先量尺寸，按 2 的幂降到 160px 内，`RGB_565`，内存少一半以上。图标缓存从「420 条」改成「16 MB」，不被一两张大图挤光。
- **流光着色器复用**：`GlassSheenView` 每 125ms 画一次、每次都 `new LinearGradient`；改为按宽高/明暗建一份 + `setLocalMatrix` 平移，观感不变。
- **粗体字型复用**：`Ui.tv` 每个粗体标题都 `Typeface.create` 一遍，改为两种风格各缓存一份。
- 排版、颜色、动效节奏一律未改。

## 1.7.0874（878）· 合集分享码带云端补齐、剪贴板链接提示、输入码/链接页

- **分享合集时先确认云端**：新增 `Col.ensureCloud`——先 `fetch` 云端那份，`at` 不比本机旧就直接用，缺了才 `publish` 一次。以前链接给出去、对方扫到「没找到这条合集」，原因是作者从没点过「发到云端」；现在分享这一步顺手补上，且不会每次分享都刷公共 broker。
- **合集分享卡**：新建 `ui/ColShare`：二维码 + 实时云端状态行（正在确认 / 云端已有 / 已上传 / 发失败）+ 保存图片 / 分享图片 / 复制链接 / 先看看别人扫到的是什么。私密合集会明说「别人看不到，先点发到云端」。
- **`QrShow` 加保存/分享**：5 参重载带 id，用 `ui/QrShare` 写白底 PNG 并走系统分享；4 参版本行为不变，老调用点不用改。
- **剪贴板建议**：新建 `ui/ClipWatch`，`MainActivity.onResume` 1.4 秒后查一次；只认自家深链，同一段只提示一次，一分钟最多读一次（Android 12 起每次读剪贴板都会弹系统提示），已有弹层时不叠加。设置里「剪贴板链接提示」可关，弹层里「以后别再提示」也会关。
- **输入码 / 链接**：新建 `page/CodeInputActivity`，边输边判断类型（名片 / 合集 / 网页 / 软件内跳转 / 纯文本），给「打开」「粘贴」「扫一扫」；`DeepParse` 统一解析，顺手剥掉粘贴带来的引号句号括号，光秃秃的合集号也认。
- **解析统一**：`QrScanActivity.showResult` 改走 `DeepParse`，以后加一种码只改一处；扫一扫结果层新增「软件内跳转」类链接的处理。
- 入口：「用户」页「输入码 / 链接」一行；扫一扫底部「码看不清？手动输入」。lint 仍为 `No issues found.`。

## 1.7.0873（877）· 实况扫一扫、桌面快捷「扫一扫/我的二维码」、名片二维码独立页

- **扫一扫改成实况预览**：不再「拍一张再等缩略图解码」（很多人以为坏了）。新建 `ui/CameraScanView`，`android.hardware.Camera` 预览 + 四角取景框 + 来回扫描线；NV21 帧只拷一次甩给单线程 `fgh-scan`，**上一帧没解完直接丢这帧**，绝不排队；只解画面中间那块正方形（`PlanarYUVLuminanceSource` 中心裁剪），边缘的手与桌面全排除；预览尺寸优选 ≤1280 且尽量大那档；连续对焦 + 手电筒开关；相机打不开时回调一句人话而不是黑屏。
- **权限与兜底**：清单加 `CAMERA` 权限 + `camera/autofocus` 的 `uses-feature(required=false)`；无相机/未授权给说明页和「去授权」，仍可走相册（先 `inJustDecodeBounds` 再 2 的幂 `inSampleSize` 压到 ≤1600px 再解）。结果层保留打开合集/名片、复制、继续扫。
- **桌面长按图标多两项**：`shortcuts.xml` 加 `scan_qr`、`my_card`，`ShortcutLaunchActivity` 加 `scan`/`card` 分支；图标是新画的两枚 vector（取景框、名片+码），文案三套 strings 同改。
- **名片二维码独立页**：新建 `page/CardQrActivity`，大图为白底 + 48px 留白（贴边的码很多相机认不出），带保存图片/分享图片/复制深链/打开名片/右上角扫一扫；本机没注册时给提示不白屏。二维码出图与分享提成 `ui/QrShare`，名片页与独立页共用一份，别改一处忘一处。
- **入口**：「用户」页新增「我的二维码」「扫一扫」两行；`QrScanActivity.open(Activity)` 作统一入口，`Maintenance` 里原有的扫一扫入口行为变成直接开实况扫描。
- **系统栏**：扫码页顶部栏补 `SystemBars.left/right`，手电筒与提示让出 `SystemBars.bottom()`，横屏刘海不再压返回键。
- **`fitPreview()` 独立**：原来借 `surfaceChanged` 回调硬塞一个假的 `format=0`（lint `WrongConstant`），拆成独立方法后 lint 回到 `No issues found.`。

## 1.7.0872（876）· 云端读写统一进任务池

- **不再每调一次 new Thread**：`data/CloudCard` 18 处、`Msg` 3 处、`Col` 3 处、`Stats` 1 处全部改走 `core/Bg`。点赞/留言/对账/名片同步以前一次点击能冒出七八条线程抢 TLS 握手，主线程被饿住就是「点着点着无响应」。
- **刻意留在池外的两类**：`data/Online` 的在线人数心跳（要走完一串 broker，占住工人会拖慢用户操作）、`CloudCard.loadBoth`（内部两条通道并行 + join，进同池会互等）。代码里已写明原因。
- **任务池**：工人 4 → 6（一次广播要挨台发 9 台，4 个会被全占死）；`Bg.ui/later` 共用一个 Handler，不再每次 new；超 600ms 记 `bg:slow:<名> <ms>`，队列 ≥12 记 `bg:backlog`（10s 内只记一次）；新增 `Bg.cancel(Runnable)`。
- **仓库补齐 data 层源码**：根 `.gitignore` 的 `data/` 误伤 `.../furrygamehub/data/`，导致此前上传一直缺这一层（53 个文件），已改成 `/data/`。

## 1.7.0871（875）· 横屏侧栏让出系统栏、正文左右留边可调

- **横屏侧栏压住状态栏（薄荷/新春）**：侧栏原来只有玻璃风格给容器加了上边距，另外两种风格里第一项「主页」直接画到状态栏时间底下、最后一项压进系统手势条。现在三种风格都让出 `SystemBars.top()/bottom()` 加一段呼吸位（玻璃留在容器上，另外两种加在条目容器内边距，面板底色照旧铺满整条）。
- **横屏正文贴边**：侧栏已经占了屏幕一侧，正文再贴边文字就全堆到左边。`shiftContentFor()` 新增横屏基础边距（紧凑 8 / 标准 18 / 宽松 30dp），竖屏为 0，观感不变。
- **设置里可调**：外观分组新增「横屏页边距」，三档即时生效（`LayoutCfg.landMarginPx`）。
- **唤出条闲置淡出**：抽屉把手没人碰 3.2 秒后淡到 45%（展开态 70%，仍点得到），手指一落立刻回原亮度，点过之后重新开始计时。

## 1.7.0870（874）· 抽屉唤出条挪到下沿正中，面板让出状态栏

- **唤出条位置**：原来贴在屏幕左边缘的一条竖向小条（26×76dp），正好压在软件自带「从左边滑出侧栏」的手势区上，两边互相抢触摸。改成 **84×28dp 的横向小胶囊，落在屏幕下沿正中**（`Gravity.CENTER_HORIZONTAL|BOTTOM`，离系统导航条留 8dp），左边缘完全让给侧栏手势。未展开显示 `▲`、展开后变 `▼`，点一下或上下划都能开合。
- **面板不再压状态栏**：横屏抽屉面板是新建的零内边距列，直接挂到页面上，标题「应用」被画到屏幕顶沿、盖住状态栏时间。新增 `EdgeDrawer.insetContent()`，对面板内容（若是滚动壳则往下钻一层，避免在滚动壳上加内边距造成顶部露底）抬到 `SystemBars.left()+10 / top+8 / 12 / bottom+12`。
- **分段计数不再被切**：抽屉里「全部/已审/未审/VPN」一格只有六十来 dp，六位数照原样写会被硬裁（`1073736` 显示成 `10737`）。横屏时改用「107.4万」短写（英文 k/M），计数与页码本身加单行 + 省略号兜底。

## 1.7.0869（873）· 只清理看不见的开销：常驻逐帧回调改成按需

- **`ui/Perf`**：常驻 `Choreographer` 自排队回调（进程活着就一直 60Hz 唤醒）→ 改为 `OnDrawListener`，且只在 `onActivityResumed` 挂、`onActivityPaused` 摘，视图引用用 `WeakReference`。
- **`ui/FrameWatch`**：同上，`begin(View, name)` 改签名，`end()` 先摘回调再结算。
- **`data/UiWatch`**：新增 `setForeground()`；后台停主线程 1s 心跳、线程 `LOCK.wait` park 住。
- **`core/MainActivity`**：被注销巡检 `killTick`（每 45 秒一次云端读 + 新线程）改为 `onResume` 挂、`onPause` 摘。
- **`link/LinkHealthService`**：通知只在 done/total/paused 变化时重建，不再每秒无条件 `notify()`。
- **`ui/Anim` / `ui/GlassAnim`**：`revealVisibleNow` 返回「是否已全部露出」，露完即 `removeOnScrollChangedListener`。
- **`ui/TinyBob`**：`onDetachedFromWindow` 里停掉无限位移动画。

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
