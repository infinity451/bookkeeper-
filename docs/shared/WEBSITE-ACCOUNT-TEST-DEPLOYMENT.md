# 网站账号测试页 · DSH 部署与验收清单

| 字段 | 值 |
|---|---|
| 页面路径 | `/account-test.html` |
| 来源基线 | `website/` 快照来自 `dsh/work@175e81c06a30bc48cab19919ff913236c6653497` |
| 共享基线提交 | `e2511ff38eb8d124ea3fe7a8ac1ed0f4ba5e7b8d`；ANNOUNCE `06fb80771571939db4845fc99ea28852060860e4` |
| 页面内容提交 | 以 `docs/shared/SYNC-LOG.md` 中对应 ANNOUNCE 行为准 |
| 部署目标 | `C:\bookkeeper-site` |
| 对外入口 | `https://bookkeeper.windts.com/account-test.html`（HTTPS 443，同域相对 API） |
| 当前状态 | **仅完成开发、共享发布和本机隔离测试；未部署生产网站** |

## 1. 部署文件

只新增以下文件，不覆盖原有网站文件：

| 文件 | 大小(B) | SHA-256 |
|---|---:|---|
| `account-test.html` | 6620 | `EBB2915413BC1792966B61B855C7564E59F2D6C78129E3C16839DEAFCAA2B29C` |
| `assets/account-test.css` | 8514 | `19D770629504559A43F11D9C5C5BDBF76FF0ED525B747A964EA9AAF7F0EA5E1D` |
| `assets/account-test.js` | 13658 | `37BBD56B97893DF00E14FB62B7AA5A7F0843ECF3A91B2AAE15AABEA9DB3B162A` |
| `ACCOUNT-TEST-README.md`（可选说明） | 1682 | `D63E6F4A888703D4636AF286D45E1369990FF93308D4FAC07BA1F7C79C452CE4` |

不要部署 `tests/website/`（开发侧测试工具）。

原有 20 个网站快照文件保持不变。关键原件：

| 文件 | SHA-256 |
|---|---|
| `index.html` | `CCFE8481FAE9D85C259E0B8EFFB8ACCDE1B7EB1B2EEE8F91ADB2B47E75461791` |
| `versions/changelog.md` | `346F1673625277B5268EDDE2B4C307DAC34DD14AAC3E47A5340B46FF38FBCBEC` |
| `assets/logo/bookkeeper-logo.png` | `9FA7D0BC0EEB246FC0E6F8D1A3E2F8DEA3641E3003AEFE1A29996FB886682704` |
| `assets/screenshots/home-light.png` | `3B7163837577A6D1118FE7A6243D6A8939A396937B74C994365DFE8CCE598E4B` |
| `start-server.bat` | `C6334D0C06379DC904D67D44B19E5C7CCC88555B03A69ADC00659839A51F3AAF` |

`downloads/bookkeeper-latest.apk` 仍按 `.gitignore` 不入 Git，当前站点分发版 SHA-256 为 `AE43B417E76787A5298B3D0CDA7BECE7DF3F4C554114F18DEB6702DBCC8B4C8D`。不要替换或提交该 APK。

## 2. 部署前备份

由 DSH 在获得 Owner 授权后执行，先备份再复制：

```powershell
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
Copy-Item C:\bookkeeper-site "C:\bookkeeper-site.bak.$stamp" -Recurse
```

部署只新增文件；不要删除或覆盖 `index.html`、`downloads/`、`assets/` 中已有文件。静态文件复制不需要重启 FastAPI 或 PostgreSQL；如果 DSH 需要重启任何服务，按既有 Windows 服务纪律执行并单独记录。

## 3. 外部浏览器验收

1. 打开 `https://bookkeeper.windts.com/account-test.html`。
2. 确认页面样式、Logo、返回首页链接正常；浏览器 Console 无脚本错误。
3. 确认页面中没有 Token 输入框，也没有把 Token 写入 URL、localStorage、sessionStorage。
4. 使用 **Owner 批准的专用测试邮箱和一次性密码**，仅执行一轮：
   - 注册：期望 `201`；重复邮箱：期望 `409 email_taken`。
   - 登录错误密码：期望 `401 invalid_credentials`。
   - 登录成功：期望 `200` 并自动读取 `/api/v1/users/me`。
   - 退出：页面回到登录表单；刷新页面仍要求重新登录。
5. 需要验证 422/429 时，使用隔离测试环境或受控测试账号；不要用真实个人账号。
6. 复核 `/`、`/versions/changelog.md`、`/downloads/bookkeeper-latest.apk` 未因新增页面改变。

真实公网注册/登录属于生产验证，必须由 Owner 明确授权；本清单不授权 Codex 或 DSH 自行创建生产测试账号。

## 4. 网络与 API 前提

- 页面使用同域相对路径：
  - `POST /api/v1/auth/register`
  - `POST /api/v1/auth/login`
  - `GET /api/v1/users/me`
- 现有 HTTPS 443 入口必须把这三个路径转发到后端；不新增 CORS。
- 本页不依赖 8001 或 8443；不要把 API 地址改成固定端口。
- 现有 443/8443 探测到达 FastAPI，不等于浏览器真实注册/登录成功；TLS/边缘路径问题仍需单独验证。

## 5. 回滚

1. 如果只新增了本页文件：删除 `account-test.html`、`assets/account-test.css`、`assets/account-test.js` 和可选的 `ACCOUNT-TEST-README.md` 即可。
2. 如果误改了原有文件：从 `C:\bookkeeper-site.bak.<stamp>` 恢复对应文件；不要用 Git 中缺失的 APK 覆盖 `downloads/bookkeeper-latest.apk`。
3. 回滚后重新检查首页、更新日志、APK 下载和原资源哈希。

## 6. 已知未完成项

- 未执行公网真实注册/登录。
- 未部署生产网站。
- 未验证外部浏览器在目标网络下的 TLS 行为。
- 未完成 Android 真机联调。
- 未验证账号 429/422 的真实公网路径；本机用模拟响应覆盖了前端分支。
