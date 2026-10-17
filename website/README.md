# Bookkeeper 官网（静态站点）

Bookkeeper 的官方介绍与 Android 安装包下载页面。

**纯静态**：只有 HTML / CSS / 原生 JavaScript，没有后端、没有数据库、没有第三方 SDK 或统计脚本。
整个目录可以直接复制到另一台 Windows 机器上运行，不需要 Node、不需要构建。

页面包含：产品介绍、功能展示、APK 下载、版本更新日志。

---

## 1. 网站目录在哪里

```
D:\Learn\bookkeeper-site\
├─ index.html                       # 唯一入口：结构 + 样式 + 脚本都在这一个文件里
├─ assets\
│  ├─ logo\
│  │  ├─ bookkeeper-logo.png        # 品牌 Logo（页面大图与站点图标）
│  │  └─ favicon-64.png             # 浏览器标签页小图标
│  └─ screenshots\
│     ├─ home-light.png             # 页面首页配图（唯一被页面引用的截图）
│     └─ 其它 11 张 PNG             # 月报 / 流水 / AI 记账 / 预算 / 我的（浅色 + 深色）备用素材，当前未被页面引用
├─ downloads\
│  └─ bookkeeper-latest.apk         # 下载按钮指向的安装包（固定文件名，不随版本变化）
├─ versions\
│  └─ changelog.md                  # 更新日志的唯一数据源，页面运行时读取并渲染
├─ config\
│  └─ server-config.bat             # 端口配置：set PORT=8000（换机器只改这一行）
├─ deploy-package\                  # 部署包：完整网站文件的副本，用于复制到 Windows 虚拟机
├─ deploy-package.zip               # 同一份部署包的压缩包（拷贝更方便）
├─ start-server.bat                 # 一键启动本地服务器（读取 config\server-config.bat 的端口）
└─ README.md                        # 本文件
```

以后要把网站复制到 Windows 虚拟机，**只复制 `deploy-package\` 目录里的内容**（或直接拷 `deploy-package.zip` 解压）即可，
里面就是一份完整的网站（含 `downloads\`、`assets\`、`versions\`）。

---

## 2. 如何启动网站

### 方式一：双击 start-server.bat（推荐）

1. 双击网站根目录下的 `start-server.bat`；
2. 脚本读取 `config\server-config.bat` 里的 `PORT`，启动静态服务器，并自动打开浏览器。

**端口只有一个修改点**——`config\server-config.bat`：

```bat
:: config\server-config.bat
set PORT=8000
```

把 `8000` 改成任意空闲端口（例如 `9000`）保存，重新运行 `start-server.bat` 即可，
**其它文件都不需要改**（部署到不同 Windows 虚拟机时只改这一行）。

脚本行为：

- 启动时打印 `Bookkeeper website starting...` 和 `Port: <端口>`（以及端口来源）；
- **端口被占用**时不会启动服务，并提示你修改 `config\server-config.bat` 里的 `PORT`；
- Python 因端口落在 Windows 保留段（例如 8080）启动失败时，给出同样的修改提示与排查命令；
- 临时换端口也可以命令行覆盖（不改配置）：`start-server.bat 9000`。

> `.bat` 里的提示文字是英文的，这是刻意的：cmd 解析含中文的批处理文件会因为系统代码页不同而报错，
> 所以脚本只保留 ASCII，中文说明都放在本 README 里。

### 方式二：手动执行 Python（不依赖脚本）

在网站目录下打开 PowerShell / CMD：

```powershell
cd D:\Learn\bookkeeper-site
python -m http.server 8000
```

然后浏览器访问 <http://localhost:8000> 。

停止服务：在该窗口按 `Ctrl + C`。

> **为什么不是 8080？** 本机（开发机）的 8080 落在 Windows 的 TCP 保留端口段里
> （`netsh interface ipv4 show excludedportrange protocol=tcp` 可见 `8080-8080`，通常是 Hyper-V / WSL 占用），
> 起服务会直接报 `WinError 10013`。实测 **8000 / 8899 / 9000 可用**。换任何空闲端口都行：
> `python -m http.server 8899`。

### 方式三：双击 index.html

直接双击 `index.html` 也能打开页面、也能点下载按钮，但**更新日志与安装包信息会显示不出来**：
浏览器出于安全策略禁止 `file://` 页面读取本地文件（`fetch` 被拦截）。
只看页面样式、或本机点一下下载，这种方式够用；要看完整版本记录，请用方式一。

### 方式四：任意静态服务器 / 托管平台

把网站目录作为站点根目录即可，无需构建命令、无需环境变量。例如 Nginx：

```nginx
server {
    listen 80;
    server_name bookkeeper.example.com;
    root /var/www/bookkeeper-site;
    index index.html;

    # 让 Android 浏览器把 .apk 识别为安装包（可选但推荐）
    types {
        application/vnd.android.package-archive apk;
    }
}
```

---

## 3. 如何替换 APK（发布新版本）

下载按钮的地址是**固定**的：

```
downloads/bookkeeper-latest.apk
```

所以发布新版本只需要一步：

1. 用新构建的 APK **覆盖** `downloads\bookkeeper-latest.apk`（文件名必须保持这个）。

页面上的「最新版本 / 文件大小 / 更新日期」会自动变化：

- **版本号**来自 `versions\changelog.md` 里的最新一条记录（见下一节），不需要改代码；
- **文件大小 / 更新日期**由浏览器读取该 APK 文件的响应头自动生成，同样不需要改代码。

> 「更新日期」= `downloads\bookkeeper-latest.apk` 这个**文件的修改时间**（服务器返回的 `Last-Modified`）。
> 本次交付的副本已把时间戳标为 **2026-10-14**（文件内容与哈希未变，仍是 0.1.2 的正式包）。
> 以后替换 APK 时，如果显示的日期不是你要的，用下面这条命令改一下文件时间即可，不用动网页：
>
> ```powershell
> (Get-Item .\downloads\bookkeeper-latest.apk).LastWriteTime = '2026-10-20 12:00:00'
> ```

想在 `downloads\` 下另存一份带版本号的归档（如 `bookkeeper-0.1.2.apk`）也可以，
只要不动 `bookkeeper-latest.apk` 这个副本，页面就仍然指向最新版。

> 网页代码 `index.html` 里没有写死任何版本号，正常发布流程**不需要**修改它。

---

## 4. 如何添加版本记录

编辑 `versions\changelog.md`，**在大标题与注释之后、旧版本记录之前插入一段新记录**，
页面会自动把它渲染成第一张卡片并标记「最新」：

```markdown
## 0.1.3 · 2026-10-20

### 新增
- **功能名**：一句话说明这个版本新增了什么

- 另一条不带小标题的改动
```

格式约定（页面里的解析器很小，按这个格式写最稳）：

| 写法 | 效果 |
| --- | --- |
| `## 标题` | 一个新版本卡片（最上面那条自动加「最新」标记） |
| `### 小节` | 卡片内的小标题，例如「新增」「修复」「优化」 |
| `- 文本` | 无序列表项（`*` 同样支持） |
| `1. 文本` | 有序列表项 |
| `**加粗**`、`` `代码` ``、`[文字](链接)` | 行内加粗 / 等宽 / 超链接 |
| `<!-- ... -->` | HTML 注释，页面不会显示（维护说明可以写在这里） |
| `---` | 分隔线，其后的内容不显示（用于文件末尾的维护备注） |

版本号建议写成 `主版本.次版本.修订号`（例如 `0.1.3`），页面会用第一条记录的版本号
填充首页与下载区顶部的「最新版本」。

---

## 5. 后续迁移到正式服务器的方法

本站就是一堆静态文件，迁移方式随意，选一种即可：

1. **IIS（Windows Server，最省事）**
   1. 安装「IIS + 静态内容」角色，把 `deploy-package\` 里的内容放到站点物理路径（例如 `C:\inetpub\wwwroot\bookkeeper-site`）；
   2. 在 IIS 管理器中为 `.apk` 添加 MIME 类型：扩展名 `.apk`，类型 `application/vnd.android.package-archive`；
   3. 默认文档设为 `index.html`（IIS 默认已包含）。

2. **Nginx / Apache**
   - 把 `deploy-package\` 内容复制到服务器目录（如 `/var/www/bookkeeper-site`），站点根目录指向它；
   - 可选：为 `.apk` 配置 `Content-Type: application/vnd.android.package-archive`。

3. **静态托管平台**（GitHub Pages / Cloudflare Pages / Netlify / Vercel / 对象存储 + CDN）
   - 把 `deploy-package\` 作为发布目录上传，构建命令留空，无需环境变量。

迁移时容易踩的几个点：

- **不要改 `index.html` 的文件名**，否则要额外配置默认文档；
- **保持 `downloads\bookkeeper-latest.apk` 的相对路径**（下载按钮写死了这个路径）；
- **端口在 `config\server-config.bat` 里改**：`deploy-package\` 已经带上这个目录；
  如果手动挑文件复制，`start-server.bat` 和 `config\` 要一起拷，否则脚本会提示找不到配置；
- **注意大小写**：Linux 服务器上 `Downloads/` 与 `downloads/` 是两个目录，复制时保持原大小写；
- 将来要上域名 / HTTPS，那是服务器侧配置，本站不需要改任何文件。

---

## 6. 内容与素材来源

| 内容 | 来源 |
| --- | --- |
| `downloads\bookkeeper-latest.apk` | 由 `bookkeeper\dist\bookkeeper-0.1.2.apk` 原样复制（3,010,332 字节，SHA-256 `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D`） |
| `assets\logo\bookkeeper-logo.png` | 项目已有 Logo 图（浣熊 + 书本），仅等比缩放到 512×512 |
| `assets\screenshots\home-light.png` | Android 实机截图（`bookkeeper\evidence\android-0.1.1\p4\screens\01-light-home.png`），页面首页配图，仅等比缩放 |
| 更新日志 | 依据 `bookkeeper\dist\apk-sha256.txt`（官方发布登记）、`bookkeeper\PROGRESS.md`、`bookkeeper\android\app\build.gradle.kts` 整理 |

素材说明：Logo 与截图只做了等比例缩放，没有重绘、改色或添加水印。

> **注意（素材一致性）**：现有截图来自 **0.1.1** 版本界面，而下载的安装包是 **0.1.2**。
> 因此页面刻意**不放截图墙**，只在首页放了一张示意配图；如果要重新做「界面预览」，
> 建议先用 0.1.2 的安装包重新截一轮图，避免截图与所发版本对不上。

---

## 7. 这个站「不做什么」

- 不做后端 API、数据库、用户系统、登录；
- 不收集访问统计（没有第三方统计 / 分析 SDK）；
- 不做自动更新、不做二维码、不做评论互动；
- 不改动 Android 工程，也不依赖 Android 构建环境。

页面里关于 AI 的表述遵循项目边界：AI 只做辅助整理，所有结果需用户确认后才会入账，
不宣传「完全自动记账」「100% 准确」「AI 替代用户确认」。
