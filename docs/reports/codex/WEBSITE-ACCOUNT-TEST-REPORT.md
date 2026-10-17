# 网站账号测试页 · 实施报告

| 字段 | 值 |
|---|---|
| 日期 | 2026-10-17 (+08) |
| 开发分支 | `codex/work` |
| 网站基线来源 | `dsh/work@175e81c06a30bc48cab19919ff913236c6653497` |
| 基线性质 | **网站部署快照**，不是原始开发工程 |
| 共享基线内容提交 | `e2511ff38eb8d124ea3fe7a8ac1ed0f4ba5e7b8d` |
| 共享基线 ANNOUNCE | `06fb80771571939db4845fc99ea28852060860e4` |
| 页面内容提交 | 见本轮最终汇报的 `codex/work` 与 `shared/agent-sync` commit |
| 生产部署 | **未执行** |

## 1. 新增内容

- `website/account-test.html`
- `website/assets/account-test.css`
- `website/assets/account-test.js`
- `website/ACCOUNT-TEST-README.md`
- `tests/website/account_test_static.py`
- `tests/website/account_test_harness.html`
- `tests/website/run_account_test_checks.py`
- `.gitattributes` 增加 `website/** -text`，防止 Windows CRLF 改写网站快照字节

原有 `website/` 20 个 Git 管理文件未修改；`downloads/bookkeeper-latest.apk` 未入库、未替换。原始 20 个文件的 Git blob 与 `dsh/work@175e81c` 逐项一致。

## 2. 页面行为

- 注册：`POST /api/v1/auth/register`，成功后只把邮箱回填到登录区，不自动登录。
- 登录：`POST /api/v1/auth/login`，成功后 Token 只保存在页面闭包内存，并自动读取 `/api/v1/users/me`。
- 当前用户：展示 ID、邮箱、状态、创建时间和 `expires_in`，不展示 Token。
- 退出：清空闭包中的 Token、用户信息和页面登录态；不调用服务端退出接口。
- 刷新/离开：不恢复 Token；`pagehide` 清空内存，`pageshow` 的 bfcache 恢复要求重新登录。
- 错误：覆盖前端校验、网络失败、超时、401、409、422、429（含 `Retry-After`）、5xx 和缺失 Token。
- 安全：没有 `localStorage`、`sessionStorage`、Cookie、URL Token 或日志输出；API 使用同域相对路径。

## 3. 测试结果

实际执行：

```text
python tests\website\account_test_static.py
python tests\website\run_account_test_checks.py
node --check website\assets\account-test.js
```

结果：

- 静态检查：**PASS**；20 个基线清单文件核对，原快照哈希无变化，页面资源与安全边界检查通过。
- Headless Edge 交互测试：**12/12 PASS**；使用本机回环静态服务器和 fake fetch，不访问真实 API。
- JavaScript 语法检查：**PASS**。
- HTML 解析检查：**PASS**。
- 视觉检查：1280px 桌面截图和 500px 窄屏截图已检查，布局可读、表单可用。

未覆盖：

- 真实浏览器到公网 443 的注册/登录。
- 生产数据库、真实账号、真实 TLS 路径。
- Android 真机流程。
- 外部 nginx 的最终 `account-test.html` 路由和缓存行为。

## 4. 本地测试边界

Headless 测试中的所有 API 响应均为 fake response；未发送生产注册/登录 POST，未创建生产账号，未使用真实凭据。页面本地预览可以打开，但没有后端时只显示静态布局和网络失败提示。

## 5. 后续

DSH 按 `docs/shared/WEBSITE-ACCOUNT-TEST-DEPLOYMENT.md` 执行部署前，需要 Owner 授权；完成部署后再由 Owner 批准的专用测试账号执行外部浏览器验收。自动化测试通过不等于公网真实注册登录通过。
