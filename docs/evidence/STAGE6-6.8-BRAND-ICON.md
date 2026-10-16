# Stage 6.8 品牌图标接入（Launcher Icon + 首页品牌位）

**输入**：用户最终选定的品牌图标 `bookkeeper.jpeg`（2048×2048 JPEG，24bpp，**无透明通道**）。
**裁决依据（用户本轮明确）**：① 保留原始白底，不换品牌色；② 可以裁掉右下角水印，只允许裁展示稿留白、
不得修改/重绘/修补 Logo 图形；③ 本轮**不做**独立 Splash、不新增 SplashScreen 依赖；④ 正式接入 Launcher Icon、
不把 2048 原图直接用于所有尺寸；⑤ 深色下白色负形如需承托，只允许加必要浅色/白色承托；
⑥ Logo 接入现有首页品牌位，不重新设计首页、不改 Home V1 布局；⑦ 不改任何业务逻辑。

---

## 一、只读分析（决定裁切范围）

| 项 | 实测值 |
|---|---|
| 图形本体（墨色）包围盒 | x 284–1764，y 448–1712（约 1480×1264） |
| 水印「豆包AI生成」包围盒 | x 1691–2015，y **1936**–2008（完全在图形本体下方） |
| 白色负形与页面底色 | 同一种白（角上 #FFFFFF，图形内脸颊处亦为 255,255,255） |

结论：水印与图形不重叠 → **可以只靠裁切去掉水印**；而"白底是负形"意味着不能按颜色把背景抠掉
（那会把脸颊一起挖空），正确做法是把白底作为**背景层**保留、只把墨迹提取为前景层。

**裁切矩形**：`(184, 240, 1680, 1680)`（正方形，含图形本体上下左右留白；底边 1920 < 水印上沿 1936）。

## 二、处理方式（不改图形，只做格式转换）

1. 裁切 → `logo-crop-white.png`（1680×1680，与参考图同样的白底 + 墨迹）；
2. 白→透明：`alpha = 255 − 亮度`（亮度 < 12 的 JPEG 噪声归零），颜色保持纯黑 → `logo-mark-alpha.png`；
   这样"墨迹 + 白底"的合成结果与裁切图逐像素一致。
3. **逐像素校验**（脚本自动打印）：
   - 全图：`maxDiff=14 / 255，avgDiff=2.03 / 255`（差异全部来自被归零的近白噪声像素）；
   - **墨迹像素**：`maxDiff=8 / 255，avgDiff=0.13 / 255` ⇒ **Logo 图形本身未被改动**。
4. 缩小时用 `HighQualityBicubic`；每一步都保持正方形，不拉伸、不变形。

生成脚本（可复跑、可审计）：`evidence/stage6-6.8/brand-icon/generate-brand-assets.ps1`
（仅用 Windows 自带 .NET System.Drawing，**不新增任何项目依赖**）。

## 三、生成的资源

| 资源 | 说明 |
|---|---|
| `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` | 方形做备用图（48/72/96/144/192 px，白底 + Logo，Logo 占 88%） |
| `mipmap-*/ic_launcher_round.png` | 圆形做备用图（同尺寸，白圆 + Logo，Logo 占 80%） |
| `mipmap-*/ic_launcher_foreground.png` | Adaptive Icon 前景层（108/162/216/288/432 px，透明底，Logo 占 66%，落在安全区内） |
| `mipmap-anydpi-v26/ic_launcher.xml`、`ic_launcher_round.xml` | Adaptive Icon：背景层 = `@color/ic_launcher_background`（**白**），前景层 = Logo |
| `values/colors.xml` | 新增 `ic_launcher_background = #FFFFFF`（保持 Logo 原有白底，深浅色都不改） |
| `drawable-nodpi/ic_brand_mark.png` | App 内品牌图（128 px：白色圆角承托 + Logo） |
| `AndroidManifest.xml` | `application` 增加 `android:icon` / `android:roundIcon`（此前**没有**声明任何 Launcher Icon） |

自适应图标尺寸核算：前景层放 66% → 图形本体约占画布 58%（水平极端墨迹 ±31.4dp < 安全圆半径 33dp），
因此圆形/方形遮罩都不会切到 Logo 核心（真机截图见下）。

## 四、App 内接入（不重新设计首页）

- 首页品牌位原来的占位图标（`ic_nav_budget` 圆环 + 绿色 tint）→ 换成 `@drawable/ic_brand_mark`，
  **尺寸、位置、文案、其它区块一律不变**（Home V1 布局零改动），仅 `android:tint` 去掉
  （Logo 不得被改色）。
- **深色承托**：品牌图自带白色圆角承托（用户允许的"必要浅色/白色承托"），所以深色背景下白底 + 黑图形依旧清晰；
  Logo 图形本身未改。
- **Splash**：按裁决本轮不做、不加依赖；`Theme.Bookkeeper` 的 `windowBackground` 未改，启动流程未改。
- **AI 账单小助手**：仍用原有线性图标（未换成品牌 Logo）——避免同一屏出现两个品牌标识、保持"UI 不臃肿"，
  AI 业务逻辑与任何 AI 文案均未改。如需换成 Logo 简化版，等你指示。
- 锁屏页/其它页面未加 Logo（不在用户点名的"现有品牌位"范围内）。

## 五、验证

### 1. 自动化测试

- Android 全量：**198 tests / 0 failures / 0 errors / 4 skipped**（42 个测试类）
  —— 上一轮 195，本轮 **+3**（新增 `ui/BrandIconTest`）。XML 见 `evidence/stage6-6.8/brand-icon/test-results/`。
- `BrandIconTest`（3 条）：manifest 声明 `android:icon`/`android:roundIcon`；
  `@mipmap/ic_launcher` 在 API 26+ 解析为 `AdaptiveIconDrawable` 且背景层颜色为纯白、前景层有实际尺寸；
  首页品牌位存在、挂了品牌图、且**没有被 tint 改色**。
- 未修改任何既有测试断言；未新增依赖。

### 2. 真机实测（雷电 Android 9 / API 28，1440×2560 @640dpi = 360×640dp）

| 证据 | 内容 |
|---|---|
| `01-light-home-brand.png` | 浅色首页：品牌位显示 Logo（白底承托），其余布局与 Home V1 完全一致 |
| `02-dark-home-brand.png` | 系统深色首页：品牌位在深色背景上清晰可读，无边缘消失/背景融合 |
| `03-launcher-icon.png` | 桌面图标：系统按 squircle 遮罩显示，白底 + Logo，**未变形、未裁到核心图形**、无模糊 |
| `asset-*.png` | 导出的成形资源（方形 192 / 圆形 192 / 前景 432 / 首页品牌 128）供直接查看 |
| `logo-crop-white.png`、`logo-mark-alpha.png` | 裁切图与透明版（审计用） |

未复现的项：本机桌面用的是方形遮罩，因此"圆形遮罩下的实际观感"只有 `ic_launcher_round.png` 资源与
Adaptive 解析断言（`AdaptiveIconDrawable`）为证，没有真机圆形遮罩截图。

## 六、风险

- **P0/P1：无。**
- P2（非阻塞）：
  1) 无 Splash（按用户裁决，非缺陷）；
  2) AI 卡片仍用原线性图标（品牌标识未统一到 AI 模块，等指示）；
  3) 26dp 的品牌位在极小尺寸下细节偏密（Logo 本身线条较细，观察项，非缺陷）。
