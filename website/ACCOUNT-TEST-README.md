# 账号接口测试页（内测）

本目录新增 `account-test.html`，用于在现有静态网站域名的 HTTPS 443 入口下，直接验证 Bookkeeper Backend API 的注册、登录、当前用户查询和退出流程。

## 页面边界

- 独立页面，不修改 `index.html`、下载链接、版本日志、图片或 APK。
- 不链接到首页导航，访问地址为 `/account-test.html`。
- 只调用三个相对路径：
  - `POST /api/v1/auth/register`
  - `POST /api/v1/auth/login`
  - `GET /api/v1/users/me`
- Token 只保存在当前页面 JavaScript 内存中；不写 URL、`localStorage`、`sessionStorage` 或日志。
- 刷新页面后需要重新登录。
- 这是接口联调页，不是完整用户中心，不包含邮箱验证、密码重置、第三方登录或云账本同步。

## 本地预览

在仓库根目录启动任意静态服务器，将 `website/` 作为站点根目录。例如：

```powershell
cd D:\Learn\bookkeeper\website
python -m http.server 8899
```

浏览器打开 `http://127.0.0.1:8899/account-test.html`。本地静态服务器没有真实 API，页面只用于查看布局和静态交互；真实接口由同域 nginx 转发，生产验证需在部署后用测试账号进行。

## 部署边界

- 新增文件：
  - `website/account-test.html`
  - `website/assets/account-test.css`
  - `website/assets/account-test.js`
  - `website/ACCOUNT-TEST-README.md`
- 原有 20 个网站快照文件保持不变。
- `downloads/bookkeeper-latest.apk` 仍按仓库 `.gitignore` 不纳入 Git；不要因为页面测试而替换或提交它。
- 生产部署、nginx 转发、TLS 和账号创建不在本页面的开发步骤内。
