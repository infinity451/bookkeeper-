# Bookkeeper 网站 · 部署快照基线清单

| 字段 | 值 |
|---|---|
| 快照来源 | VM DESKTOP-7I6UMLR / 192.168.5.121 的 `C:\bookkeeper-site` |
| 快照时间 | 2026-10-17 17:24:18 (+08) |
| 文件总数 | 21（20 入 Git + 1 个 APK 因 `.gitignore` 未入库） |
| 总大小 | 4.777 MB |
| 采集方式 | 只读复制 + 逐文件 SHA-256 校验（20/20 一致） |
| 线上文件是否改动 | **否**（未增删改任何文件，未重启服务，未部署） |

## 重要声明：这是什么、不是什么

**这是「网站部署快照」** —— 某一时刻 `C:\bookkeeper-site` 目录的实际文件集合。

**它不是：**

- 完整的原始开发源码（本目录**不含**构建脚本、源工程配置、依赖清单、版本控制历史）
- 网站的开发仓库（该站点在此 VM 上**没有 Git 版本控制**，`C:\bookkeeper-site` 无 `.git` 目录）
- 可追溯的官方基线（无 commit 历史、无 tag、无发布记录，仅为单一时间点的文件集合）

**它的价值**：一旦线上站点被误改或误删，可用本快照**逐字节恢复**到采集时刻状态。

## 文件清单（相对路径 / 大小 / SHA-256 / 修改时间）

| # | 相对路径 | 大小(B) | SHA-256 | 修改时间 |
|---|---|---|---|---|
| 1 | `assets/logo/bookkeeper-logo.png` | 180582 | `9FA7D0BC0EEB246FC0E6F8D1A3E2F8DEA3641E3003AEFE1A29996FB886682704` | 2026-10-14 08:53:18 |
| 2 | `assets/logo/favicon-64.png` | 5897 | `242A5D63A5CD416436DEDE9E6A0D0C8D0300F55A918A86AC132D8F3BEA37F256` | 2026-10-14 08:53:18 |
| 3 | `assets/screenshots/ai-dark.png` | 126888 | `DDE311F6925FBF3F896176F86D468077A91B43292D049884E03A55AF98F0A914` | 2026-10-14 08:53:16 |
| 4 | `assets/screenshots/ai-light.png` | 122681 | `0417E2614D8B4A646425621FE0F9BCF24CCD4EF3AFA394E8E2BA413F4E9AAD9B` | 2026-10-14 08:53:14 |
| 5 | `assets/screenshots/budget-dark.png` | 154570 | `068D31712AC868D06D197194D88BD059315EDD103A5659E43034B592B9EE8835` | 2026-10-14 08:53:16 |
| 6 | `assets/screenshots/budget-light.png` | 154878 | `DCEC8513DE829E32D37276DFF9996A922287F230F9D68F0BFF8DEDE8B5D6967C` | 2026-10-14 08:53:14 |
| 7 | `assets/screenshots/home-dark.png` | 137909 | `8BBFEE1774C71579E08D9D2F0129C441644F2B4E8AB490E0F6A88DF3054C5032` | 2026-10-14 08:53:14 |
| 8 | `assets/screenshots/home-light.png` | 136792 | `3B7163837577A6D1118FE7A6243D6A8939A396937B74C994365DFE8CCE598E4B` | 2026-10-14 08:53:12 |
| 9 | `assets/screenshots/ledger-dark.png` | 144921 | `0CFBDE27435C16BE808EF1EB1F980332ADAE92DA69D9698AAC5363A756E994E2` | 2026-10-14 08:53:16 |
| 10 | `assets/screenshots/ledger-light.png` | 141833 | `B09D971397BC53E7FC2775806D93FE5E4349C3AFE41E159DF325384F464EE2AF` | 2026-10-14 08:53:12 |
| 11 | `assets/screenshots/profile-dark.png` | 153156 | `48A15CF0C1F4D4E705AD82569DBA1BE8A5DF2F2901E65301DD9F9B07A5079346` | 2026-10-14 08:53:16 |
| 12 | `assets/screenshots/profile-light.png` | 149820 | `EA9BE215F35FFA346FDD37446483D6B71AD56655A584C84935B6688BE230BBD3` | 2026-10-14 08:53:14 |
| 13 | `assets/screenshots/report-dark.png` | 125730 | `1ED0F128C504989674245EC54DF0B348E953E4E9A5F09EBD78561D077087E9EF` | 2026-10-14 08:53:14 |
| 14 | `assets/screenshots/report-light.png` | 220214 | `E86693733D3A32B06EE3E88D7FA90978066107768418F5E8CB2E451DBAB670FC` | 2026-10-14 08:53:12 |
| 15 | `config/server-config.bat` | 843 | `5662468BD869B1E87C66B7297BFA35E5A140FF055A6D2CDDE68AE4EC3534D506` | 2026-10-14 23:46:39 |
| 16 | `downloads/bookkeeper-latest.apk` | 3010332 | `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D` | 2026-10-14 12:00:00 |
| 17 | `index.html` | 26451 | `CCFE8481FAE9D85C259E0B8EFFB8ACCDE1B7EB1B2EEE8F91ADB2B47E75461791` | 2026-10-14 15:01:56 |
| 18 | `README.md` | 10574 | `8B9F9719727AF218C9802D204564E439D1C664D076F3895599D15DC01FA7DF49` | 2026-10-14 11:37:44 |
| 19 | `start-server.bat` | 2761 | `C6334D0C06379DC904D67D44B19E5C7CCC88555B03A69ADC00659839A51F3AAF` | 2026-10-14 11:17:16 |
| 20 | `versions/changelog.md` | 2479 | `346F1673625277B5268EDDE2B4C307DAC34DD14AAC3E47A5340B46FF38FBCBEC` | 2026-10-14 15:03:14 |

## 关键文件指纹

| 文件 | 大小 | SHA-256 |
|---|---|---|
| `index.html` | 26451 | `CCFE8481FAE9D85C259E0B8EFFB8ACCDE1B7EB1B2EEE8F91ADB2B47E75461791` |
| `downloads/bookkeeper-latest.apk` | 3010332 | `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D` |
| `versions/changelog.md` | 2479 | `346F1673625277B5268EDDE2B4C307DAC34DD14AAC3E47A5340B46FF38FBCBEC` |
| `assets/logo/bookkeeper-logo.png` | 180582 | `9FA7D0BC0EEB246FC0E6F8D1A3E2F8DEA3641E3003AEFE1A29996FB886682704` |
| `start-server.bat` | 2761 | `C6334D0C06379DC904D67D44B19E5C7CCC88555B03A69ADC00659839A51F3AAF` |
| `config/server-config.bat` | 843 | `5662468BD869B1E87C66B7297BFA35E5A140FF055A6D2CDDE68AE4EC3534D506` |

> APK 说明：`downloads/bookkeeper-latest.apk` 为 **0.1.2 站点分发版**（`AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D`，3,010,332 B），**不含账号模块**，不可用于注册/登录测试。本快照**未删除也未替换**该文件。

## ⚠️ APK 未纳入 Git 的说明（重要）

| 项 | 值 |
|---|---|
| 文件 | `downloads/bookkeeper-latest.apk` |
| 大小 | 3010332 B |
| SHA-256 | `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D` |
| **是否在 Git 中** | **否** —— 被仓库根 `.gitignore` 第 42 行规则 `*.apk` 有意忽略 |
| 忽略原因 | 仓库既有约定：`*.apk` / `*.aab` 等二进制构建产物**不入库**（体积大且非源码），参见 `.gitignore` 中「Stage 6 · Android 工具链与构建产物」段 |
| 是否删除或替换 | **否** —— 线上文件保持原样，本快照未做任何增删改 |
| **恢复来源** | **必须从独立备份目录取**：`D:\project\_site-backup-20261017-172117\downloads\bookkeeper-latest.apk`（SHA-256 已校验一致） |

> **恢复完整性提示**：仅从 Git 的 `website/` 目录恢复会**缺少这一个 APK**，站点「下载」按钮将 404。
> 完整恢复 = `website/`（Git）+ `downloads/bookkeeper-latest.apk`（独立备份）。
> 校验方法：恢复后比对上述 SHA-256。

## 页面资源引用核验

`index.html` 的本地资源引用共 4 项，均存在于本快照：

| 引用 | 状态 | 线上大小(B) |
|---|---|---|
| `assets/logo/bookkeeper-logo.png` | 存在 | 180582 |
| `assets/logo/favicon-64.png` | 存在 | 5897 |
| `assets/screenshots/home-light.png` | 存在 | 136792 |
| `downloads/bookkeeper-latest.apk` | 存在 | 3010332 |

> 引用解析中另出现 1 处 `$2` 匹配，经查为**误报**：它位于 `index.html` 内嵌 JavaScript 的正则替换表达式中（Markdown 转链接的逻辑，使用 $1 / $2 捕获组），**不是资源路径**。

## 恢复方法

### 方式一：从本仓库 website/ 恢复（推荐）

```powershell
# 1) 导出 website/ 到临时目录
git -C D:\git-work\mini-clone archive HEAD:website | tar -x -C <临时目录>

# 2) 逐文件校验 SHA-256，与 §文件清单 比对
Get-FileHash <临时目录>\index.html -Algorithm SHA256

# 3) 先备份线上目录，再覆盖（恢复动作需 Owner 授权）
Copy-Item C:\bookkeeper-site C:\bookkeeper-site.bak.<时间戳> -Recurse
```

### 方式二：从独立备份目录恢复（仓库外冗余）

| 项 | 值 |
|---|---|
| 路径 | `D:\project\_site-backup-20261017-172117` |
| 内容 | 20 文件 / 4.777 MB |
| 校验 | 逐文件 SHA-256 与线上一致（20/20） |

### 恢复后验证

```powershell
Get-ChildItem C:\bookkeeper-site -Recurse -File | ForEach-Object {
  (Get-FileHash $_.FullName -Algorithm SHA256).Hash + "  " + $_.FullName
}
# 输出应与 §文件清单 的 20 条 SHA-256 完全一致
```

## 部署环境说明（仅供恢复参考）

| 项 | 值 |
|---|---|
| 线上目录 | `C:\bookkeeper-site`（ACL：Authenticated Users 可 Modify） |
| 服务方式 | `python -m http.server 8000`，**手工前台进程**，PID 16468，启动 `2026-10-14 23:47:15` |
| 进程性质 | **孤儿进程**（父 PID 6492 已不存在）；**无服务注册、无自启动** |
| 访问入口 | 域名 `bookkeeper.windts.com`（443，经外部 nginx 转发到 VM 8000） |
| 启动脚本 | `start-server.bat`（读取 `config/server-config.bat` 中的 `PORT=8000`） |

> 恢复站点内容**不需要**改动该进程。但请注意：该进程为孤儿进程，**重启 VM 或结束进程后不会自动恢复**，需手工重跑 `start-server.bat`。

