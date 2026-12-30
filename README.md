# Furry Game Hub 兽游聚集

原生 Android 应用（Java 主体 + 一个 Kotlin 纯函数模块），全部界面用 framework 手写自绘，不依赖 AndroidX / Material。

- 包名：`com.clearblue.furrygamehub`
- 版本：**1.7.0895（versionCode 899）**
- minSdk 21 / targetSdk 35 / compileSdk 35
- 应用名：简体中文「Furry Game Hub 兽游聚集」、繁體中文「Furry Game Hub 獸遊聚集」、English「Furry Game Hub」
- 模块：`app/`（业务与界面）、`ktext/`（Kotlin 纯函数：折行、按码点安全截断、等级曲线）

## 1.7.0895（899）· 用户列表按 ID 去重

- 索引是 32 个分片，同一人改名重发或早期分桶规则变动会在多个分片各留一条，列表于是出现重复。
- `CloudCard.listFrom` 读完分片后按 ID 归并，留上传时间最新的那条；`PageUsers.dedupeById` 画表前再兜一层，
  老版本存下的重复缓存也不再显示；人数统计跟去重结果走。
- 三条来源、上传顺序、加密与插件链接均未动，可直接覆盖安装。

## 1.7.0894（898）· 用户页与云名片页：三条来源各读各的，Gitee 成为独立通道

- 用户页右上角来源三枚：**Gitee / GitHub / 云端**，Gitee 排最前并作默认；三枚各读各的源，不再互相掺混
  （新增 `CloudCard.gtListUsers`，`listFrom(c, want, gitee, cb)` 拆路）。
- 云名片页新增 `CloudCard.loadThree` / `gtCard` / `ghCard`：同一 ID 三条通道分别读一次，
  顶部来源条有几条画几个、各带发布年月日时分，点一下切换；默认取最新那份，同时间按 Gitee → 云端 → GitHub。
- 来源条套横向滑动，三条带时间的标签在窄屏/横屏不会挤压；三条全无才显示离线副本，文案改为「这次三条通道都没取到」。
- 修自查问题：Gitee 同步写入若在主线程会 ANR —— 主线程只把镜像丢后台；读兜底同样跳过主线程；
  Gitee 写失败加 2 分钟失败去重，不再逐台 broker 反复重试同一主题。
- 上传顺序（Gitee 优先 → 云端 → GitHub）、五层凭据加密、本机个人信息加密、插件链接均未动。

## 1.7.0893（897）· 第二批：注册凭据五层加密 + 统计索引

- 新增 `data/AuthBlob.java`：名片里的 `auth` 不再带明文盐和哈希，改成
  `{"v":3,"a":"pbkdf2+hmac+aesgcm+xor+hmac","b":"<base64(magic|ver|tag16|body)>"}`。
- 五层：① PBKDF2-HMAC-SHA256 60000 轮（密码单向，从不上传）；② 与 ID 焊死的 HMAC 摘要头；
  ③ AES-256-GCM（密钥 `SHA-256("FGH|auth3|"+ID)`）；④ XOR 流 + 前后对插洗牌；
  ⑤ 头部 HMAC 校验，改一个字节即判「凭据无效」。
- 兼容：老 `{"v":2,"s":…,"h":…}` 照旧能读，发布/登录成功时自动重发成 v3；
  换机登录遇到解不开的 v3 会明确提示「凭据校验没过，请原机重新发布」，不再误报「没设过密码」。
- 统计索引：发布统计时维护 `s/_index.json`（≤200 条）；云端一台都拿不到时按索引读 `s/<ID>.json`（最多 30 个）。
- 自检（JVM，同一套代码）：置换可逆 0～300 长度全通过；封包往返一致；改一字符 / 换 ID 均 `TAG_FAIL`；
  封好的包里搜不到盐与哈希。

## 1.7.0892（896）· 第一批：所有上传口统一「Gitee 优先 → 云端 → GitHub」

- 新增 `data/Mirrors.java`：挂在 `Mq.publishRetained` / `Mq.fetchRetained` 上的镜像层。
  任何模块只要发保留消息，就会先落一份到 Gitee 的 `r/` 目录，再发云端；
  填了 GitHub token 时后台再镜像一份（失败只记日志）。
- 覆盖范围：报错上报、公告、公告回执、管理层操作审计、留言、合集、合集订阅、等级经验、
  封禁、清号账本、更新锁、最低版本、在线心跳（心跳与版本频道显式跳过）。
- 数据隔离：镜像只在 `r/`，路径由主题转写（`fgh/col/v1/<ID>` → `r/fgh_col_v1_<ID>.json`）；
  `u/`、`i/`、`t/`、`s/`、`wm.json`、`v/` 原有目录与读写路径完全不改。
- 成功判定：Gitee 已落下时，云端失败不再算失败——这才是「Gitee 优先」的实际意义。
- 读兜底：云端读不到时读 `r/` 镜像；命中缓存 60 秒、查空 5 分钟。
- 限流保护：同主题同内容 90 秒内只写一次；>200KB 不镜像；空载荷存墓碑 `{"d":1}` 并还原成「已清空」。
- 云名片页更多设置里加了一行上传顺序说明。
- 实测：Gitee 写 `r/_ping.json` → 201，读回正确；写前后根目录 `i/u/v` 不变，只多出 `r/`。

## 1.7.0891（895）· 本机个人信息加密（AES-256-GCM 落盘）

- 新增 `data/SafeFile.java`：本机敏感文件的统一读写口，`readText` / `writeText` 自动识别密文与老明文，
  明文读一次即回写成密文；原子写（`.tmp` 再换名），加密失败按原样写明文，绝不丢数据。
- `data/SecretBox.java` 补 `sealBytes` / `openBytes`：同一把 Keystore 密钥，整段字节加密，
  密文头 `FGB1` + 12 字节 IV + GCM 密文（自带完整性校验，改一字节即解不开）。
- 接入点：本机用户名单快照 `user_cache.json`、自己的名片快照 `cloud_card_<ID>.json`、
  名片离线副本 `cardcache/*.json`（`CardCache`）、待发队列 `cloud_pending.json` 与草稿 `cloud_drafts.json`（`Drafts`）。
- 名字与简介（`ProfileStore` 的 `name` / `bio`，含「别的账号在本机存的那份」）改为 `SecretBox` 加密存取，老明文自动迁移。
- 设置 → 存储占用新增一行，直接写明这四类数据已加密存放、密钥在系统 Keystore。
- 格式自检（JVM）：写入→解回原样、明文老文件兼容、篡改一字节即 `AEADBadTagException`。

## 1.7.0890（894）· 称号 / 统计 / 全局开关也走「Gitee 优先 → 云端 → GitHub」

- 之前只有名片与四栏走 Gitee，称号（含等级）、下载统计、水印开关仍是「只有云端」，
  在 GitHub 与公共 broker 都不通的网络里等于没法验证。这一版全部补齐。
- 新增 `gtWriteQuiet(c, path, bytes, msg)`：静默写一份小文件到 Gitee，成功返回 null、失败返回原因，从不抛。
- `publishTitle`：先写 `t/<id>.json`（payload 与云端那条完全一致、含签名），再发各台 broker；
  任一路成功即算发布，回调文案直接说清「先落 Gitee，云端也在同步 / 云端暂未通」。
- `publishStats`：先写 `s/<id>.json`，再发云端；Gitee 成了就 `ok("已同步（Gitee 优先 + 云端 …）")`。
- `publishWm`：先写 `wm.json`（`{v, at, sg}`），再逐台发保留消息；`ok` 判定改为「云端或 Gitee 任一成功」。
- 读取侧同步改成 Gitee 优先：`fetchTitle` 先读 `t/<id>.json`（验签通过才用，读不到再走八台 broker）；
  `applyWm` 先读 `wm.json`，读不到再退回保留消息。
- `publishGitee` 末尾补第三路：填了 GitHub token 时另起线程把 `all.json` / `card.json` 镜像到 GitHub，
  慢或失败都不影响本次发布结果。

## 1.7.0889（893）· 内置令牌改成加密文件，被改过就拒绝使用

- 新增 `assets/gt.bin`（84 字节）与 `data/GtKey.java`：令牌不再写在源码里，改为四层文件——
  `XOR 流密钥 → 字节置换 → RC4 → HMAC-SHA256(前 16 字节)`；文件头 `FGHK` + 版本号 2。
- 每次使用前重新读一次并校验：任何字节被改（或换成别的文件），HMAC 对不上 →
  界面直接显示「内置令牌文件已被更改，请重新获取安装包」，且**不发任何网络请求**；
  `gtCheck` 与「测试连接」都走这条判定。
- 读取优先级：设置里手填的 → 内置加密文件 → 默认值。`gtTokenField` 仍然只显示手填内容，内置的不铺出来。
- `tools/make_gt_key.py`：生成/自检这份文件（`--owner/--repo/--token`，或 `--show` 解密查看）。
- `publish.sh` 不再硬编码令牌，改为从 `gt.bin` 解密取，仓库里没有明文。
- 真实验证：JVM 端解密同一份 `gt.bin` 得到 `clearbluefgh / furrygamehubyouju / a9c4…`；翻转第 30 字节后立刻 `DECODE_FAILED`。

### 分库（用这份源码做自己的版本）

- 直接构建也能跑，但内置令牌指向作者的仓库，你的用户数据会写进作者那份 `fgh-cards` 数据仓。
- 正式发布前请生成自己的文件，代码一行不用改：
  `python3 tools/make_gt_key.py --owner 你的用户名 --repo 你的仓库 --token 你的令牌`
- 只想自己填令牌、不要内置文件，把 `app/src/main/assets/gt.bin` 删掉即可：
  程序检测不到文件不会报错，只会在设置页提示「需要自己填一份」。

## 1.7.0888（892）· 云端换成 Gitee 数据仓库（国内直连）

- `CloudCard` 新增 Gitee 通道：读走 `gitee.com/<owner>/<repo>/raw/master/<path>`（302 跳 `raw.giteeusercontent.com`，
  由 `HttpURLConnection` 自动跟随），失败回落 `api/v5/.../contents`（base64）；写走 `POST/PUT contents`，
  带 sha 冲突重取、429/403 退避重试。
- `publish()` 默认分派到新的 `publishGitee()`：校验仓库 → 云端（MQTT，给老版本）→ 四栏 → 名片 → 快照 → 索引；
  70 秒守卫，写不完就停下并说明已写好的部分保留。`publishSection()` 走 Gitee 时改为整份重发（共 6 份小文件）。
- 读取顺序改为 **Gitee 优先**：`mirrors()` 首位插 `@gitee:<owner>/<repo>`，`rewrite()` 支持把 GitHub raw 相对路径搬到 Gitee；
  `readJson` 的「上次成功镜像」判断从「下标 0」改为「地址相等」，不再假设首位是缓存。
- 设置页「更多设置」新增：通道选择（Gitee / GitHub）、Gitee 用户名、仓库名、令牌、**测试连接**（`gtProbe`）、去生成令牌。
- `Updater` 的 lint 镜像表首位加 Gitee：`gitee.com/clearbluefgh/furrygamehubyouju/raw/master/v/latest.json`。
- `publish.sh` 增加 Gitee 一段：同一份 `v/latest.json` 同时写 GitHub 与 Gitee，再发 MQTT 保留消息并回读核对。
- 踩到的坑：Gitee 对**不存在的路径**不回 404，而是 200 + 空数组（列目录）；`gtResult` 只认 `{` 开头的对象，其余按「还没这个文件」处理。
- 实测（对真实仓库）：建 6 份文件 19.3s、更新 1 份 200、匿名 raw 读回 200 且内容正确。

## 1.7.0887（891）· 弹窗宽度加「屏宽地板」，横屏不再压成一条

- `GlassSheet.create` / `Sheet.create`：`width` 在原有上限（620dp / 560dp）与下限之外，
  增加 `floorW = min(320dp, 屏宽 × 0.72)`，低于它就抬到 floorW。
- 起因：横屏下仅按 dp 卡上下限，宽度被夹到 280dp/240dp 附近，标题逐字换行成竖排。

## 1.7.0886（890）· 发布加总预算、token 预检

- `mqPublish(c, body, budgetMs)`：20 秒总预算、最多 6 台，`fetchRetained` 超时随剩余预算收紧。
- `postRelays(..., budgetMs)`：18 秒总预算，单次 `postOnce` 读超时 12 秒，超预算即收手。
- 直写路径新增 `checkToken`（一次 6 秒 GET）：401/403/404 直接给结论；整轮 45 秒上限。
- `CloudCardActivity` 发布中显示「正在发布：云端 / GitHub 那一路」与 `x/y` 进度。

## 1.7.0885（889）· 发布后回读校验，默认改用能存保留消息的 broker

- 实测结论：`broker.emqx.io`（1883/8883）收下 PUBLISH 却**不保存保留消息**，同连接订阅亦读不回；
  `broker.codenow.cn:1883` 正常（200B / 60KB 均可回读）。
- `mqPublish`：每台 `publishRetained` 后立刻 `fetchRetained` 回读校验，读不到即 `Mq.noteBad` 并跳过；
  两台校验通过即止（不再逐台白耗）。
- `MQ_DEFAULT`：`broker.codenow.cn:1883` 提到首位，emqx 两个口留作后备。
- `retryPending` 节流提示不再重复队列条数；`autoSync` 失败不再硬写「GitHub 没连上」。

## 1.7.0884（888）· 中转 503 不再拖住发布

- `postRelays`：5xx 归为「中转暂不可用（HTTP 5xx）」并 `noteRelayBad` 记录 10 分钟，同一地址不重试。
- `publish`：中转刚坏且填了 token 时改走直传（`relayRecentlyBad` + token 判定）。
- `publishRelay`：云端（MQTT）成功即 `Account.markUploaded` 并写「云端已更新」状态，且**不再入队**；
  只有云端也没通才 `savePending` + `armRetry`。
- `retryPending(c, done, force)`：进页面走节流（`KEY_RETRY_AT`），用户点「立刻重试」传 `force=true`。
- 云名片页三行状态（自动上传 / 上次上传 / 队列剩余）补发结束后一起 `refreshStateRows()` 刷新。

## 1.7.0883（887）· 云端默认入口国内优先

- `MQ_DEFAULT` 改为 `broker.emqx.io:1883` → `broker.codenow.cn:1883` → `broker.emqx.io:8883` → …，
  前两个国内入口匿名可连、支持保留消息（实测握手成功、保留消息可发可读）。
- 去掉 `mqtt.p2hp.com:1883` 与 `broker-cn.emqx.io`：两者实测 TCP 可连但 MQTT 握手被直接断开，已不提供服务。
- `mqServers` 的旧默认自动迁移扩展到八条版、六条版；用户自定义名单不动。

## 1.7.0882（886）· 云端接口逐台逐端口实测

- **不再固定 8883**：`CloudCard.candidateServers` 把配置里的 host:port 原样保留，再给前三台主机补上
  8883 / 1883 / 8886 / 1884 中没写到的端口（去重）。某台封了 8883 时还能走它的 1883。
- **实测改并发**：`probeServers` 从串行改为三台一波并发、单次预算 4.5s 握手 + 4.5s 读，
  十几个端口不再要两分钟；测完只把通的写回 `KEY_MQ`，最快的排第一并记为 `mq_good`。
- 读云端（名单 / 名片 / 版本 / 索引）统一走这份实测顺序，坏端口在 5 分钟 TTL 内被跳过。

## 1.7.0881（885）· 可清理本机用户名单快照

- 设置 → 存储占用新增「本机用户名单快照」一行：显示位数与占用，点一下清掉（清掉后断网没有名单，回用户页重新从云端读）。
- 存储清单补上该项；名片离线副本单独一行，互不影响。`CloudCard` 新增 `userCacheCount/userCacheBytes`。

## 1.7.0880（884）· 名片先存本机、自动上传可关

- **名片预取**：名单读完后顺手把每位的名片存进本机（一次最多 12 张、10 分钟内不重跑、12 小时内已存过就跳过），先走云端保留消息、取不到再走 GitHub `u/<id>/all.json`。
- **撤回/注销的明确交代**：本机副本在、云端已没有这号人 → 顶部写「云端已经没有这份名片了（对方注销或撤回），下面是本机留着的最后一份」；两边都没有时提示对方可能已注销，并把这条从本机目录摘掉，列表不再挂空条目。
- **自动上传开关**：设置新增「自动上传名片」，关掉后不自动发（含五秒自动上传与离线补发），只保留手动上传。

## 1.7.0879（883）· 云端目录以云端为准、上传冲突自动重试

- **旧数据不再复活**：云端这一轮读到的就是权威，名单并入后收掉本机快照里云端已经没有的条目（注销、撤回、当年开 VPN 传的旧条目），只留自己。
- **GitHub 索引按旧账本处理**：超过 60 天没上传、或已彻底清号的 ID 读到也不显示；默认读通道改为云端，设置里可切回 GitHub。
- **上传更硬**：读索引非 200/404 直接说明原因（token 失效 / 限流 / 服务端错误），写入遇 409/422 自动重取 sha 重试最多三次，失败写清路径、HTTP 码与服务器原话进发布日志。

## 1.7.0878（882）· 云端用户目录读得更快，读到一台就先出人

- **两台并发 + 单台短预算**：原来四台 broker 串行、每台握手 2.5s + 收包 2.5s，最坏二十秒才回一次名单。现在两台并发，单台压到握手 1.8s / 收包 1.6s。
- **增量回填**：任何一台先回来就并进本机快照立刻回一版（`cb.ok`），列表马上有人，状态行提示「已读到 N 位 · 还在核对剩下的云端目录…」，其余继续后台补齐。
- **兜底不变**：读不到云端仍回落本机快照，不空白；与统计类全表读共用 `HEAVY_LOCK`，仍是一轮一口，避免并发把主线程饿住。
- 新增 `CloudCard.fetchIndexOn`：单台目录读取（1.8s / 1.6s），供并发波次复用。

## 1.7.0877（881）· 应用库窄抽屉可滑、furry 网站页固定分页

- **应用库横屏抽屉**：五格分段（全部/已审/未审/VPN/星标）在三分之一的窄抽屉里每格只剩六十来 dp，计数被切成「107…」、末项几乎点不到。现在每格保底 92dp 并套横向滚动；窄抽屉计数改成整数「107万」。
- **按钮行不再被挤掉**：搜索框独占一行，「范围 / 名称 / 标签」另起一行并可左右滑，`标签` 不会再被挤出屏幕。
- **furry 网站页固定分页**：原先靠「滑到底自动追加 30 条」，一屏看不完就既看不出总量也翻不到后面。现在搜索框下钉一条分页（上一页 / 页码输入 / 共 N 页 / 下一页 / 跳），每页 30 条，国内、外国、搜索结果各自分页；切页回顶并重新入场。
- **顺带排查**：全工程只有这两处用 ListView 承载长列表，其余都是可滚动容器；插件页两条胶囊、设置行式选项、管理层顶部导航已有横向滚动，未改。

## 1.7.0876（880）· 冷启动不再重建整页、后台预读让路

- **不再为解压完成而 `recreate()`**：初次启动解压应用库完成后原来整页重建，开屏流程干两遍。现在 `onCreate` 尾段抽成 `enterMain()`，界面已建好就只补刷数据。
- **预读降优先级**：解析 33MB JSON、拷贝解压 60MB 库的线程降到后台最低优先级，两段重活之间停 280ms，不再与首屏抢 CPU。
- **杂活延后到首帧之后**：更新锁 / 云端卡片 / 统计同步 / 崩溃上报改为 1.2s–2.5s 延后执行，页面已关就不跑。
- **可观测**：新增 `core/Boot` 记冷启动分段（Application 起、界面挂上、首帧），`UiWatch` 启动 20 秒内门槛 2.5s→1.2s，日志区分「启动期卡住 / 界面卡住」。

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
