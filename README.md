# 震枢 QuakeHub

一个把**世界地图当主界面**的 Android 地震监测台：底图铺满整块画布，其余内容收进左侧一块可调宽的悬浮侧栏。固定 PC / 桌面横向布局，不做手机抽屉分支。

Compose Multiplatform + Material 3（Material You 动态取色）· Kotlin 2.0 · minSdk 26 / targetSdk 35 / compileSdk 35。

![震枢桌面窗口化布局](docs/screenshot.png)

> 截图：2560×1440，Android 15 大屏自由形态窗口。标题栏由应用自绘——左侧品牌徽标 + 字标，中间居中的导航标签药丸，右侧留给系统最小化 / 最大化 / 关闭控件；地图上铺的是「陆地受灾着色」，按震度色阶推算，不是台站实测。

## 它做什么

- **地震速报**：多源并行轮询 → 跨源合并去重 → 侧栏顶部一张「最新监测卡」（震级、地名、深度、距你公里数、震度色块、P/S 到着倒计时）
- **推定受灾**：以震中为中心按衰减式逐格推算震度，裁在陆地轮廓内上色，形成 JMA 风格的受灾地区图
- **挂机值守**：前台服务常驻，命中阈值走系统通知推送，支持开机自恢复与后台不冻结
- **历史与推测**：SQLite 归档 1–90 天、时间/震级筛选、24 h 活动带、Gutenberg–Richter 拟合、改进大森余震推演、活动指数

所有震度、走时、概率都是**模型推算**，界面上一律标注「推定 / 非实测台站」，不做地震预报。

## 桌面窗口化标题栏（Android 15 / API 35）

在大屏平板 / 折叠屏的自由形态（freeform / desktop windowing）窗口下，应用把导航标签画进系统 caption 标题栏，形态对齐 Chrome 标签条：

- 先用 `APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND` 把系统 caption 背景置透明，标题栏高度跟随 `WindowInsets.Type.captionBar()` 真实边衬；
- 品牌区靠左，导航药丸在剩余空间内水平居中；标签逐枚登记窗口坐标矩形，通过 `setSystemGestureExclusionRects()` 排除出系统拖窗手势，保证点击不被吞；
- caption 可见时左侧 M3 `NavigationRail` 自动隐藏，不再两条导航并存；浮层、侧栏、收起态卡片按标题栏高度让出空间；
- caption 前景色跟随主题翻转：浅色背景用深色控件，深色背景清除该标志。

手机 / 普通窗口下仍走左侧 rail 布局，标题栏不渲染。

## 边衬与沉浸

- 地图整幅铺到状态栏、导航栏与打孔屏挖孔下方；浮层（HUD、图例、行动卡、筛选、活动带、时间轴、秒表）整体按 `safeDrawing` 避让系统栏与输入法。
- 左侧 rail 与悬浮侧栏单独成一层 edge-to-edge：背景铺满整高、伸到状态栏 / 导航栏底下，仅内容按状态栏、`displayCutout` 挖孔与导航栏边衬内缩；打孔屏上标题与卡片不会压进挖孔区域。

## 功能

| 模块 | 内容 |
| --- | --- |
| 实时观测 | 8 个数据源并行轮询、±90 s / ≤120 km 合并、震级筛选、按时间/震级/距离排序 |
| 主地图 | 离线矢量底图（无瓦片、无 WebView、无 API key）、震中按震级着色、1–16× 缩放、点选详情、时间窗 1 h–7 d |
| 陆地受灾着色 | 震度场 `clipPath` 到陆地、JMA 官方色阶分档实色，M6.5 以下 1200 km / 以上 1800 km |
| 事件回放 | 震前 30 s 起、1/2/4/8× 播放；24 h 归档回放带扫掠轨迹与游标 |
| 自动跟随 | M2.0 以上新事件自动把镜头推到震中，24 h 内补拉事件同样触发；手动平移只关自动缩放，不打断跟随 |
| 震度行动卡 | 按推定震度给出「继续观察 / 确认安全 / 立即避险」等对应动作；本地 M≥3 时全屏闪烁告警 |
| 气象预警 | 中国气象局预警（双源：nmc.cn REST + weather.com.cn）、本地预警条与浮窗 |
| 后台挂机 | 前台服务 + 三条通知通道 + 开机恢复；震级阈值、响铃次数、音量增强、TTS 播报、震动均可调 |
| 历史与统计 | SQLite 归档、每日频次、深度直方图、密度表、b 值 / Mc / 能量释放、CSV 导出 |
| 外观 | 深色 / 纯黑 / 浅色 / 跟随系统、Material You 动态取色、85–200% 界面缩放、圆角三档（8/12/16）、可关的启动动画、顶部 iOS 式细进度条、「激进 MD3」开关（药丸筛选片 + 可选地图圆角） |

细到「图例怎么画、走时怎么算、底图怎么烘焙」的实现说明都在 [docs/DESIGN.md](docs/DESIGN.md)。

## 安装

从 Releases 下载 APK，直接安装（debug 签名，约 10.5 MB）：

<https://github.com/Anjang-Lira/quakehub/releases>

两个渠道，包名不同，可以同时装着互不干扰：

| 渠道 | 包名 | 页签 | 说明 |
| --- | --- | --- | --- |
| stable | `com.lira.quakehub` | 实时 · 历史 · 推测 · 设置 | 主用版本，功能收敛、布局固定 |
| beta | `com.lira.quakehub.beta` | 实时 · 数据 · 统计 · 推测 · 开发者 · 视图 · 设置 | 试验场：功能多、杂、可自定义项多，稳定性不保证 |

## 界面

普通窗口（rail 模式）：

```
┌──────────────────────────────────────────────────────┐
│ rail  侧栏（可拖宽 / 可收起）        世界底图铺满      │
│  ●    实时 · 历史 · 推测 · 设置      ＋ － ◎ ⟳ ⏱    │
│  ●    最新监测卡 + 波形窗                            │
│  ●    最新 / 历史 双框列表                           │
│                     时间 1h 6h 24h 7d  震级 图层     │
│                     24 h 活动带（按震级着色）         │
└──────────────────────────────────────────────────────┘
```

- 侧栏宽 = 屏宽 × 17%，夹在 320–440 dp；左缘握把拖动改宽
- 收 / 展只有一枚按钮：rail 顶部那枚药丸按钮；收起来时左上角留一张「最新地震」卡片，点它展开
- 地图内容会避让侧栏（`insetLeft = rail + 面板 + 12 dp`），缩放中心与点选命中也同步偏移
- 彩蛋：侧栏标题连点 7 次（第 4 下起有提示），只在侧栏内展示，左上角返回

## 数据源

| 源 | 接口 | 状态 |
| --- | --- | --- |
| CENC 中国地震台网 | `api.wolfx.jp/cenc_eqlist.json` | 可用（公开镜像） |
| JMA 日本气象厅 | `api.wolfx.jp/jma_eqlist.json` | 可用（公开镜像） |
| JMA 官方 XML | `data.jma.go.jp/developer/xml/feed/eqvol.xml` | 可用（官方 Atom） |
| USGS | `earthquake.usgs.gov/.../all_day.geojson` | 可用 |
| EMSC | `seismicportal.eu/fdsnws/event/1/query?format=json` | 可用 |
| GFZ | `geofon.gfz-potsdam.de/fdsnws/event/1/query?format=text` | 可用 |
| GeoNet 新西兰 | `api.geonet.org.nz/quake?MMI=-1` | 可用 |
| GlobalQuake | 本地/实验解算 | 默认关闭，开启需同意免责 |

CEIC / HKO / BMKG / CWA / AFAD / IRIS 实测在国内直连不可用，未接入。

## 工程结构

```
quakehub/
├── composeApp/src/androidMain/kotlin/com/lira/quakehub/
│   ├── data/       Model · Feeds · QuakeDb · QuakeRepository · Settings · WeatherAlerts · LocationProvider
│   ├── analysis/  Analysis（走时 / 强度 / G-R / 大森 / 活动指数）· ProAnalysis
│   ├── ui/        App · MapShell · Theme · Shindo · EasterEgg
│   │   ├── components/  Common · MagHero · ActionCard · WaveClock · ActivityRibbon · DesktopCaptionBar · Charts
│   │   ├── beta/        BetaApp · BetaShell（β 试验场壳）
│   │   └── screens/     Live · History · Inference · Settings · Dev
│   ├── map/       WorldMap · WorldMapData · IntensityField
│   ├── service/   QuakeWatchService · BootReceiver
│   └── util/      Geo · Fmt · Alerts
├── composeApp/src/androidMain/assets/map/world.bin   烘焙底图（637 KB）
└── tools/          convert_map.py + Natural Earth 1:50m 原始数据
```

## 构建

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk   # 需已安装 android-35 平台
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :composeApp:assembleStableDebug :composeApp:assembleBetaDebug
```

产物：`composeApp/build/outputs/apk/{stable,beta}/debug/`。4 GB 内存机器上务必保持 `kotlin.compiler.execution.strategy=in-process`，否则 Kotlin 编译会 OOM。

## 文档

- [CHANGELOG.md](CHANGELOG.md) —— 逐版本改动，当前 1.24.15
- [docs/DESIGN.md](docs/DESIGN.md) —— 界面元素、地图烘焙、走时与震度模型

## 致谢

底图来自 Natural Earth（公有领域）；震度配色与版式参考日本气象厅「推计震度分布图」与 SREV；数据源均为各机构公开接口的镜像或直连。
