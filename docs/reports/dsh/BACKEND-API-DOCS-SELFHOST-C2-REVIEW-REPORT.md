# Bookkeeper 后端 API 文档自托管（C2）独立 Review 报告

| 项 | 值 |
|---|---|
| 审查人 | DSH（独立 Reviewer 角色，本轮只读） |
| 审查日期 | 2026-10-19 |
| 共享分支依据 | `shared/agent-sync` HEAD = `27fcb3549d54c1bd06e947270a90f9364d99cacc`（ANNOUNCE） |
| 内容提交 | `65969859bd0153889e385a3bf4ffe909ee13f6b5`（`docs/shared/BACKEND-API-DOCS-ENABLEMENT.md`） |
| 被审实现 | `codex/work` @ `52a055d8ea5dbef5a71bde03f5f7fa0fce4bee76`（`feat(api): self-host Swagger UI and ReDoc assets`） |
| 上一轮基线 | `59f873e0cbaa275aef1a934522c2b7d8fa9b267e` |
| 审查依据 | `docs/notes/REVIEW-RULE.md`；`docs/shared/AGENT-COLLABORATION.md` v1.2 |
| 审查范围 | 仅 `59f873e..52a055d` 的 13 个文件 + 内容提交的文档差异；不含历史阶段回溯 |
| **结论** | **Conditional Pass** |

---

## 1. 结论摘要

**核心成果真实存在且质量较高**：默认关闭行为、四个静态资源路由、`/docs`/`/redoc`/`/openapi.json`、资源来源与许可证、字节级哈希校验、目录不泄漏、业务零影响，**均已独立验证通过**；完整测试套件由本 Reviewer 用生产同一 venv **独立复跑为 `100 passed`**。

**但存在 1 项 P1（功能性目标未完全达成 + 文档不实陈述）**，因此不能判 Pass：

> `/redoc` 使用的 `redoc@3.0.1` standalone bundle **默认启用 ReDoc 遥测**，会在页面加载后向 `https://otel.cloud.redocly.com/v1/traces` 发起外网上报；而本次变更的核心目标是"消除运行时外网依赖"，`SOURCES.md`、`README.md`、共享 enablement 文档与新增测试**均未覆盖此项**，且文档作出了"页面运行时不依赖…ReDoc CDN"的**过度声明**。

该问题**不影响 `/docs`（Swagger UI 无遥测）**，**不影响默认关闭状态**（关闭时 `/redoc` 路由不存在），也**不涉及凭据泄漏**；属"目标达成不完整 + 声明不准确"，有明确的最小修复路径。

---

## 2. Git 协作规范核查（要求 1）

按 `AGENT-COLLABORATION.md` §10 开场漂移检查执行，**未假定当前分支位置**：

| 检查项 | 实测 | 结论 |
|---|---|---|
| 仓库路径 | `D:\git-work\mini-clone` | 正常 |
| 开场本地分支 | `dsh/work` @ `175e81c06a30bc48cab19919ff913236c6653497`，工作树 0 条目 | 未假定，已核对 |
| `remote.origin.fetch` | `+refs/heads/*:refs/remotes/origin/*`（全分支通配） | 正常 |
| clone 形态 | shallow = true、sparse = `docs`、partial（`blob:none`） | 已知限制，见 §8 |
| `git fetch --prune` | `shared/agent-sync` `9952c26..27fcb35`；`codex/work` `59f873e..52a055d` | 已获取最新 |
| **`ls-remote` 权威值** | `shared/agent-sync` = `27fcb3549d54c1bd06e947270a90f9364d99cacc` | **与任务给定 ANNOUNCE 完全一致** |
| | `codex/work` = `52a055d8ea5dbef5a71bde03f5f7fa0fce4bee76` | 与内容提交声明一致 |
| | `dsh/work` = `175e81c…`（未变） | 本轮未推送该分支 |

### 2.1 提交身份与两步发布结构

```
27fcb35  docs(shared): ANNOUNCE self-hosted API docs            ← ANNOUNCE（shared HEAD）
6596985  docs(shared): publish self-hosted API docs enablement  ← 内容提交（parent = 9952c26）
9952c26  docs(shared): ANNOUNCE FastAPI docs enablement e1c8cd7 ← 上一轮 ANNOUNCE
e1c8cd7  docs(shared): publish FastAPI docs enablement and ...  ← 上一轮内容提交
```

- `git merge-base --is-ancestor 6596985 27fcb35` → **真**（内容提交确为 ANNOUNCE 祖先）✅
- 内容提交 `6596985` 的 parent = `9952c26`，仅修改 **1 个文件** `docs/shared/BACKEND-API-DOCS-ENABLEMENT.md`（`+?/−?`，纯文档）✅ 符合"内容提交"性质
- ANNOUNCE `27fcb35` 独立成提交 ✅ 符合**两步发布**规范
- 作者身份：`Bookkeeper Dev <dev@localhost>`，时间 `2026-10-19 10:45:12 +0800`，与项目既有提交一致

**未发现**：force-push 痕迹、历史改写、跨分支污染、`master` 变动（`master` 仍为 `1656049`，本轮未触碰）。

---

## 3. 默认关闭行为（要求 2）

### 3.1 实现方式

`app/main.py` 的 `create_app()`：

```python
docs_url=None,
redoc_url=None,
openapi_url="/openapi.json" if docs_enabled else None,
...
if docs_enabled:
    application.docs_url = "/docs"
    application.redoc_url = "/redoc"
    # 之后才注册 /docs、/redoc 与 4 条 /static-docs/* 精确路由
```

**关键设计**：构造器把 `docs_url`/`redoc_url` 恒设为 `None`，**所有文档相关路由（含 4 条静态资源）全部包在 `if docs_enabled:` 块内**。因此关闭时不仅页面不存在，静态资源路由也不存在。

### 3.2 独立实测（`TestClient`，`enable_api_docs=False`）

| 路径 | 状态 |
|---|---|
| `/docs` | **404** |
| `/redoc` | **404** |
| `/openapi.json` | **404** |
| `/docs/oauth2-redirect` | **404** |
| `/static-docs/swagger-ui-bundle.js` | **404** |
| `/static-docs/swagger-ui.css` | **404** |
| `/static-docs/redoc.standalone.js` | **404** |
| `/static-docs/favicon.svg` | **404** |
| `/static-docs/SOURCES.md` | **404** |
| `/health` | 200（业务不受影响） |

`app.docs_url = None`、`app.redoc_url = None`、`app.openapi_url = None` 均已核对。

### 3.3 配置开关

`_bool_value()` 未在本次变更中被修改（`app/core/config.py` 不在 13 文件内）。上一轮已确认：默认 `False`、非法值抛 `ConfigurationError`、生产 `.env` 无该键。**本次变更未改变该默认安全行为** ✅

**判定：PASS**

---

## 4. 四个静态资源路由（要求 2、3）

### 4.1 设计审查

采用**显式枚举 4 条精确路由**，而非 `app.mount(StaticFiles(directory=...))`：

```python
@application.get("/static-docs/swagger-ui-bundle.js", include_in_schema=False)
@application.get("/static-docs/swagger-ui.css",          include_in_schema=False)
@application.get("/static-docs/redoc.standalone.js",     include_in_schema=False)
@application.get("/static-docs/favicon.svg",             include_in_schema=False)
```

**这是优于目录挂载的方案**：`StaticFiles` 挂载会连带暴露 `SOURCES.md`、`licenses/` 与目录列表；精确路由从根本上消除了该攻击面。`include_in_schema=False` 保证不污染 OpenAPI schema。

### 4.2 独立实测（`enable_api_docs=True`）

| 路径 | 状态 | Content-Type |
|---|---|---|
| `/static-docs/swagger-ui-bundle.js` | 200 | `text/javascript` ✅ |
| `/static-docs/swagger-ui.css` | 200 | `text/css` ✅ |
| `/static-docs/redoc.standalone.js` | 200 | `text/javascript` ✅ |
| `/static-docs/favicon.svg` | 200 | `image/svg+xml` ✅ |
| `/docs` | 200 | `text/html` ✅ |
| `/redoc` | 200 | `text/html` ✅ |
| `/openapi.json` | 200 | `application/json` ✅ |

### 4.3 目录内容泄漏检查（要求 3 的核心）

**即使在文档启用状态下**，以下全部 **404**：

| 尝试路径 | 状态 |
|---|---|
| `/static-docs/SOURCES.md` | **404** |
| `/static-docs/licenses/SWAGGER-UI-LICENSE` | **404** |
| `/static-docs/licenses/REDOC-LICENSE` | **404** |
| `/static-docs/licenses/SWAGGER-UI-BUNDLE-THIRD-PARTY-LICENSES.txt` | **404** |
| `/static-docs/licenses/` | **404** |
| `/static-docs/` | **404** |
| `/static-docs`（无尾斜杠） | **404** |
| `/static-docs/../SOURCES.md` | **404** |
| `/static-docs/%2e%2e/SOURCES.md` | **404** |
| `/static-docs/./SOURCES.md` | **404** |

**判定：PASS** —— 静态资源路由不公开 `SOURCES.md`、许可证文件或任何目录内容，路径穿越尝试亦全部拒绝。

### 4.4 schema 未被污染

`GET /openapi.json` → `paths` 数量 **10**，且**不含**任何 `static-docs` 条目；`info.title` 仍为 `bookkeeper-backend`。**判定：PASS**

---

## 5. 资源来源、许可证与字节校验（要求 2）

### 5.1 溯源文件质量

`server/app/static-docs/SOURCES.md`（blob `82758e63…`，2,690 B）记录了：包名与固定版本、许可证类型、上游项目 URL、**官方 npm tarball URL**、**下载所用镜像 URL**、**npm `dist.integrity`（sha512）**、**tarball SHA-256**、逐文件 Size + SHA-256、以及 ReDoc 补丁说明。**溯源完整性显著高于一般水平**。

### 5.2 独立字节复核（本 Reviewer 独立计算，非引用 Codex 数字）

方法：`git ls-tree -l` 取 blob 原始大小（不受行尾转换影响）+ `git -c core.autocrlf=false archive` 导出后计算 SHA-256。

| 文件 | blob 大小 | SOURCES 声称 | 实测 SHA-256 | SOURCES 声称 | 结论 |
|---|---:|---:|---|---|---|
| `swagger-ui-bundle.js` | 1,587,262 | 1,587,262 | `3861EC4CC8E7B9FA9F250280DA9350436E418137788282C753B9A2AC5FB7BD2F` | 同左 | ✅ **完全一致** |
| `swagger-ui.css` | 186,154 | 186,154 | `1AC324F7DCD27E4B9386B4BD6421271EC147E922A22C05BA24B11515E9AA6321` | 同左 | ✅ **完全一致** |
| `redoc.standalone.js` | 2,290,239 | 2,290,239 | `3F6AA8B19C9A90D28C8DA32E2A10E3A77BAD737E4DEB778ADC34CB613CE398B6` | 同左 | ✅ **完全一致** |
| `licenses/SWAGGER-UI-LICENSE` | 11,358 | 11,358 | — | "upstream Apache-2.0 text" | ✅ |
| `licenses/SWAGGER-UI-NOTICE` | 55 | 55 | — | "upstream NOTICE" | ✅ |
| `licenses/SWAGGER-UI-BUNDLE-THIRD-PARTY-LICENSES.txt` | 4,606 | 4,606 | — | "upstream bundle notices" | ✅ |
| `licenses/REDOC-LICENSE` | 1,130 | 1,130 | — | "upstream MIT text" | ✅ |
| `favicon.svg` | 402 | （未给大小） | — | "项目自有资产" | 内容确为简明 SVG，无第三方标记 ✅ |
| `redoc.standalone.js`（上游） | — | 2,290,276 | — | `8C70C2DE…` | 本地 = 上游 − 37 B，与补丁声明方向一致 |

### 5.3 ReDoc 本地化补丁核查

SOURCES.md 声明"替换两个 `cdn.redoc.ly/...` logo 回退地址为 `/static-docs/favicon.svg`，其余代码未改"。

独立验证：
- bundle 内 `cdn.redoc.ly` 出现 **0 次** ✅
- `/static-docs/favicon.svg` 出现 **2 次** ✅
- 两处均位于同一三元表达式：`src:e?\`/static-docs/favicon.svg\`:\`/static-docs/favicon.svg\`` —— 即原 `logo-mini-full` / `logo-mini` 两个分支均被替换 ✅
- 差值方向（本地小于上游）与"短路径替换长 URL"一致 ✅

**判定：PASS**（补丁披露充分、范围最小、可复核）

### 5.4 `.gitattributes` 保护

```gitattributes
# Vendored API documentation assets: preserve exact upstream bytes and hashes.
server/app/static-docs/** -text
```

`-text` 禁用行尾转换，防止 Windows `core.autocrlf=true` 改写厂商字节。**方向正确**。但其生效依赖 `.gitattributes` 被加载——见 **P2-3**（部署方式风险，本 Reviewer 实际踩到并复现）。

---

## 6. 残留外网依赖检查（要求 3）—— **本轮发现问题所在**

### 6.1 已消除项（独立验证）

对 3 个 JS/CSS 资源做全量 `https?://` 域名提取与计数：

| 标记 | `swagger-ui-bundle.js` | `swagger-ui.css` | `redoc.standalone.js` |
|---|---:|---:|---:|
| `cdn.jsdelivr.net` | 0 | 0 | 0 |
| `fonts.googleapis.com` | 0 | 0 | 0 |
| `fonts.gstatic.com` | 0 | 0 | 0 |
| `fastapi.tiangolo.com` | 0 | 0 | 0 |
| `unpkg.com` | 0 | 0 | 0 |
| `cdn.redoc.ly` | 0 | 0 | 0 |
| `cdnjs.cloudflare.com` | 0 | 0 | 0 |

上一轮发现的 4 类外部依赖（jsDelivr、Google Fonts、FastAPI favicon、`cdn.redoc.ly`）**确已全部消除** ✅

### 6.2 ⚠️ P1-1：ReDoc 遥测默认启用，仍会向 `otel.cloud.redocly.com` 上报

**证据（静态代码分析，非浏览器抓包）**：

1. `redoc.standalone.js` 内存在上报端点常量：
   ```js
   lce=`https://otel.cloud.redocly.com/v1/traces`
   ```
2. 收集器类 `mj` 构造时以**生产模式**初始化 OpenTelemetry：
   ```js
   this.init({otel:{isProd:!0, serviceVersion:...`${uj.name}@${uj.version}`, version:`1.0.0`, ...}})
   ```
3. 受管事件集合包含：
   ```js
   new Set([`com.redocly.page.viewed`,`com.redocly.page.time`,
            `com.redocly.performanceMetrics.collected`,`com.redocly.redoc.initialized`,
            `com.redocly.error.occurred`,`com.redocly.definition.loadFailed`])
   ```
4. **启用门控**（三处一致）：
   ```js
   f = y1(options?.disableTelemetry);
   Sj({ ...telemetryConfig, ...(f ? {disabled:!0} : {}) })
   ```
   即：**只有显式传入 `disableTelemetry` 为真才禁用**；未传 ⇒ 不注入 `disabled:!0` ⇒ 上报启用。
5. `disableTelemetry` 是 ReDoc 的**公开 option**（在配置白名单集合 `Wce` 中）。

**本次实现**：`/redoc` 页面调用

```js
init("/openapi.json", { apiLogo: { url: "/static-docs/favicon.svg", altText: "Bookkeeper", href: "/docs" } }, document.getElementById("redoc-container"))
```

**未传 `disableTelemetry: true`** ⇒ 上报启用。

**影响评估**：

| 维度 | 评估 |
|---|---|
| 功能性 | **不阻断**。上报为异步 best-effort，失败不影响页面渲染（DNS 失败/TLS 重置时静默失败） |
| 安全性 | **无凭据泄漏**。上报内容为 ReDoc 版本、`specType`、页面事件、性能指标、错误消息；不含 token/密码/schema 正文 |
| 目标达成 | **未完全达成**。本次变更的核心目标是消除运行时外网依赖；`/redoc` 仍会产生外网请求 |
| 当前网络 | 在大陆网络下该请求大概率失败（本机实测 `cdn.jsdelivr.net` 被 TLS 重置），会产生浏览器控制台网络错误 |
| 隐私面 | 存在非必要的第三方数据外发 |
| 默认状态 | **关闭时无影响**（`/redoc` 路由不存在，bundle 不会被加载） |

**为什么判 P1 而非 P2**：本次变更（C2）的**唯一目的**就是消除运行时外网依赖以解决 jsdelivr 不可达问题；该项意味着**核心目标未完全达成**，且**文档与测试均作出与之矛盾的声明**（见 P1-2）。属"影响阶段验收与重要交付物"。

**最小修复建议**（1 个键，1 行）：

```js
init(
  "/openapi.json",
  {
    apiLogo: { url: "/static-docs/favicon.svg", altText: "Bookkeeper", href: "/docs" },
    disableTelemetry: true,      // ← 新增
  },
  document.getElementById("redoc-container")
);
```

并在 `test_docs.py` 增加 1 条断言（`assert "disableTelemetry: true" in redoc.text` 或断言 `init` options 含该键），并把 `otel.cloud.redocly.com`、`cdn.redocly.com` 加入既有 `external_markers` 列表。

### 6.3 P2-1：`cdn.redocly.com` 图标基址仍在 bundle 内

```js
Zo={"font-awesome":`https://cdn.redocly.com/icons/fa/7.0.0`, code:`https://cdn.redocly.com/icons/code/5.24.0`}
```

出现 2 次（同一 chunk 的两份副本）。这是 ReDoc 的图标资源基址，仅在 schema 使用 `x-tagGroups` 图标等特性时加载。

**影响**：本项目当前 schema（10 路径，无 `x-tagGroups`）**不会触发**；但该地址与本轮被替换的 `cdn.redoc.ly` 是**不同域名**，说明上次清理未覆盖它。属"条件性外网依赖"，判 **P2**。

**建议**：不作为本次必修项；但若坚持"零外网引用"，可一并替换为本地路径，或在文档中如实列为"上游内置、本项目不触发的残留地址"。

### 6.4 P2-2：headless Chrome 验证方法论不足以证明"无外网请求"

enablement 文档 §4 声称：

> "另以 headless Chrome 在仅允许 `127.0.0.1`、其他主机名全部解析失败的条件下实际加载 `/docs` 与 `/redoc`；两页均完成渲染并显示完整接口列表，浏览器控制台无模块或资源加载错误。"

**该方法证明的是**："页面渲染不依赖任何外部资源"——这一点确实得到了验证，且是本轮重要的正面证据。

**该方法证明不了**："页面不发起任何外网请求"。因为 DNS 被阻断时请求会立即失败，既不影响渲染，也不会产生"模块或资源加载错误"。**遥测请求恰好属于此类**：在 DNS 阻断下完全隐形。

**建议**（仅供参考，不作为阻塞）：改用 CDP `Network.requestWillBeSent` / Playwright 拦截并列举全部出站请求，才能构成"零外网请求"的证据。

---

## 7. 业务影响面核查（要求 5）

### 7.1 变更文件范围

`59f873e..52a055d` 共 **13 个文件**：

```
M  .gitattributes
M  server/README.md
M  server/app/main.py
A  server/app/static-docs/SOURCES.md
A  server/app/static-docs/favicon.svg
A  server/app/static-docs/licenses/REDOC-LICENSE
A  server/app/static-docs/licenses/SWAGGER-UI-BUNDLE-THIRD-PARTY-LICENSES.txt
A  server/app/static-docs/licenses/SWAGGER-UI-LICENSE
A  server/app/static-docs/licenses/SWAGGER-UI-NOTICE
A  server/app/static-docs/redoc.standalone.js
A  server/app/static-docs/swagger-ui-bundle.js
A  server/app/static-docs/swagger-ui.css
M  server/tests/test_docs.py
```

### 7.2 敏感面零改动（逐项确认）

| 面 | 是否被改动 | 证据 |
|---|---|---|
| `app/api/**`（业务路由） | **否** | 文件列表零命中 |
| `app/core/security.py`（JWT） | **否** | 零命中 |
| `app/core/auth*` | **否** | 零命中 |
| `app/core/rate_limit.py`（限流） | **否** | 零命中 |
| `app/core/client_ip.py` | **否** | 零命中 |
| `app/core/config.py`（配置/默认值） | **否** | 零命中 |
| `app/database/**`、`app/models/**` | **否** | 零命中 |
| `migrations/**` | **否** | 零命中；**无 DB schema 变更** |
| `app/schemas/**`、`app/services/**` | **否** | 零命中 |
| `requirements*.txt` / `pyproject.toml` | **否** | **无新增第三方依赖** |

### 7.3 运行时行为实测（`enable_api_docs=True`，即最大暴露面）

| 探测 | 结果 | 与 `59f873e` 或生产 `5e725d1` 是否一致 |
|---|---|---|
| `GET /health` | 200 | ✅ 一致 |
| `GET /api/v1/users/me`（无 token） | 401 `{"detail":"missing_token"}` | ✅ 一致 |
| `GET /api/v1/auth/login` | 405 | ✅ 一致 |
| `GET /api/v1/transactions`（无 token） | 401 | ✅ 一致 |
| `GET /api/v1/candidates`（无 token） | 401 | ✅ 一致 |

**判定：PASS** —— 业务 API、认证、限流、数据库、默认安全行为**零影响**。

### 7.4 `main.py` 改动的两处需注意的写法

1. **`application.docs_url = "/docs"` 在构造器之后赋值**：FastAPI 的 `docs_url` 属性仅在 `setup()`（构造时）用于注册内置路由，构造后再赋值**不影响任何路由行为**，仅使 `app.docs_url` 可读（测试断言用）。属"为测试可读性而赋值"，不构成缺陷，但写法隐晦，记录为 **P3-3**。
2. **手工注册 `/docs` 导致 `/docs/oauth2-redirect` 不再存在**（原生 `docs_url` 会自动注册该路径）。实测 404。**这不是缺陷**：enablement 文档已明确"本实现未注册该路由"，网关要求也已相应从 4 条改为 7 条精确路径并移除该项。**文档与实现一致** ✅ 记录为信息项：若未来引入 OAuth2 implicit 流程需重新添加。

---

## 8. 独立测试复核（要求 4）

### 8.1 完整测试套件（**实际复测**，非引用报告）

```
python -m pytest -q   （生产同一 venv: D:\bookkeeper-backend\.venv\Scripts\python.exe，Python 3.12.10 / pytest 8.4.2）
```

结果：

```
........................................................................ [ 72%]
............................                                             [100%]
=============================== warnings summary ===============================
..\..\..\bookkeeper-backend\.venv\Lib\site-packages\fastapi\testclient.py:1
  StarletteDeprecationWarning: Using `httpx` with `starlette.testclient` is deprecated; install `httpx2` instead.

100 passed, 1 warning in 37.32s
```

- **`100 passed`** ✅ 与 enablement 文档声称的 "100 passed" **完全一致**
- 唯一 warning 是**既有**的 Starlette/httpx 弃用告警，非本次引入 ✅

### 8.2 测试隔离性核查

`tests/conftest.py` 未在本次变更中修改；既有隔离机制（`tmp_path/test.db` SQLite + `get_db` 依赖覆盖 + `BK_ENV=dev` pin）**确保不触碰生产 PostgreSQL** ✅

### 8.3 新增测试覆盖质量评估

新增断言质量**高于一般水平**，包含：4 个资源路由的 200 + MIME 类型、页面只引用 `/static-docs/`、ReDoc 使用 ES Module + `init` 命名导入、`/static-docs/SOURCES.md` 在**开启与关闭两种状态下均 404**、以及一个独立的"资源文件无已知外部标记"测试。

**但存在覆盖盲区（与 P1-1 直接相关）**：

```python
external_markers = [
    "fonts.googleapis.com", "fonts.gstatic.com", "cdn.jsdelivr.net",
    "cdn.redoc.ly", "unpkg.com", "fastapi.tiangolo.com",
]
```

**不含** `otel.cloud.redocly.com`、**不含** `cdn.redocly.com`。因此该测试**通过并不能证明"无运行时外网依赖"**——它只证明"不含已登记的 6 个标记"。这是"测试通过 ≠ 目标达成"的典型案例，也是本 Reviewer 必须独立核查而不能仅采信测试结果的原因。

### 8.4 正向/负向路径区分（按 REVIEW-RULE §10 失败敏感性）

| 路径类型 | 是否已验证 | 说明 |
|---|---|---|
| 正向：开启后 4 资源 + 3 页面可用 | ✅ 已验证 | 本 Reviewer 独立复测 |
| 负向：关闭后全部 404 | ✅ 已验证 | 本 Reviewer 独立复测 |
| 负向：`SOURCES.md`/`licenses`/目录/穿越 均 404 | ✅ 已验证 | 本 Reviewer 独立复测 |
| 负向：资源文件缺失时启动/请求行为 | ❌ **未验证** | 未测试删除 `static-docs` 文件后的表现（预期 `/docs` 200 但资源 404 → 页面白屏） |
| 负向：`.gitattributes` 失效时的字节漂移 | ✅ 已由本 Reviewer 意外复现（见 P2-3） | 见下 |

---

## 9. 问题清单

### P1-1（P1）`/redoc` 默认启用 ReDoc 遥测，违反"消除运行时外网依赖"目标

- **证据**：见 §6.2（端点常量 `https://otel.cloud.redocly.com/v1/traces`、`otel:{isProd:!0}`、事件集合、`disableTelemetry` 门控逻辑、`/redoc` 未传入该选项）
- **影响**：页面加载触发外网上报；数据外发（版本/specType/性能/错误）；当前网络下产生控制台错误；与本次变更目标及文档声明矛盾
- **不阻断**：默认关闭状态、`/docs`、业务功能、安全性（无凭据泄漏）
- **最小修复**：`/redoc` 的 `init()` options 中增加 `disableTelemetry: true`；并在 `test_docs.py` 增加对应断言、把 `otel.cloud.redocly.com` 加入 `external_markers`
- **责任**：执行者（Codex）修复；本 Reviewer 未修改 `codex/work`

### P1-2（P1）文档与测试作出"无残留外部依赖"的过度声明

- **证据**：
  - `docs/shared/BACKEND-API-DOCS-ENABLEMENT.md`：「已知 CDN、Google Fonts、FastAPI 默认 favicon 地址在仓内资源中均无残留」；「页面运行时不依赖 jsDelivr、unpkg、Google Fonts 或 ReDoc CDN」（后者在 `server/README.md`）
  - 实际 `redoc.standalone.js` 仍含 `otel.cloud.redocly.com`（默认触发）与 `cdn.redocly.com`（条件触发）
  - 新增测试的 `external_markers` 未覆盖这两项，故"测试通过"不构成该声明的证据
- **影响**：Owner 与后续轮次会基于"零外网依赖"作出错误判断
- **最小修复**（二选一）：
  - **方案 A（推荐）**：修复 P1-1 + 视需要替换 `cdn.redocly.com`，使声明成立
  - **方案 B**：把措辞改为精确列举"已消除的 6 个已知域名"，并**明确披露** ReDoc 内置遥测端点及"本项目通过 `disableTelemetry` 关闭"
- **说明**：按 REVIEW-RULE §8，问题只是文档错误时优先修正文档；但由于 P1-1 本身需要改代码，方案 A 成本更低且更彻底

### P2-1（P2）`cdn.redocly.com` 图标基址仍在上游 bundle 内（本项目不触发）

见 §6.3。建议记录或在文档中如实列为"条件性残留"。

### P2-2（P2）headless Chrome 验证方法不足以证明"无外网请求"

见 §6.4。渲染验证有效且是正面证据，但不能推导出"零外网请求"。

### P2-3（P2）部署方式风险：子目录归档会丢失根 `.gitattributes`，导致字节与哈希不符

**本 Reviewer 实际复现**：用 `git archive <commit>:server`（子目录 tree）导出后计算哈希，得到

| 文件 | 子目录归档导出 | SOURCES.md 声称 | 差值 |
|---|---:|---:|---|
| `swagger-ui-bundle.js` | 1,587,263 | 1,587,262 | +1（= 该文件 1 行被 CRLF 化） |
| `swagger-ui.css` | 186,156 | 186,154 | +2（= 2 行） |
| `redoc.standalone.js` | 2,304,107 | 2,290,239 | +13,868（= 13,868 行） |

**原因**：`-text` 规则位于**仓库根** `.gitattributes`；归档 `server` 子树时该文件不在 tree 内，规则未加载，退回 `core.autocrlf=true` 的转换。改用整仓归档或 `core.autocrlf=false` 后，三个文件的大小与 SHA-256 **全部与 SOURCES.md 精确一致**（见 §5.2）。

**影响**：若部署时用子目录 `git archive` 或某些 GUI 导出方式，静态资源会被 CRLF 污染。功能上通常仍可用（JS/CSS 对行尾不敏感），但**会破坏 SOURCES.md 承诺的字节一致性**，使"哈希可复核"失效。

**建议**：在部署清单中显式写明导出方式（整仓 `git archive` / `git checkout` / 直接复制 LF 文件），并**在部署后对 3 个资源做一次 SHA-256 复核**。

### P3-1（P3）ReDoc logo 的 `alt` 文本仍为 `redocly logo`

替换后源码为 `alt:"redocly logo"`。仅影响无障碍文本，非外网依赖，非品牌侵权实质问题。可顺手改为 `alt:"Bookkeeper"`，不作要求。

### P3-2（P3）`swagger-ui-bundle.js` 内含大量外部**超链接**（非资源加载）

全量扫描得 20 个域名，其中 `datatracker.ietf.org`(30)、`www.w3.org`(26)、`www.rfc-editor.org`(12)、`spec.openapis.org`(6)、`github.com`(6)、`validator.swagger.io`(3) 等，均为页面上**用户主动点击才访问**的链接或注释，**不构成运行时自动加载**。记录以备后续审查不重复误判。

### P3-3（P3）`application.docs_url = "/docs"` 为构造后赋值

不影响路由行为（FastAPI 仅在构造时用该属性注册内置路由），仅为使属性可读/可断言。写法隐晦，建议加注释说明"仅用于属性可读，路由为下方显式注册"。

### P3-4（P3）4 条静态资源路由未设置 `Cache-Control`

页面（`/docs`、`/redoc`）已设 `no-store` ✅，但静态资源路由未设置缓存头。`FileResponse` 自动带 `ETag`/`Last-Modified`，资源内容随版本固定，**不设置是可接受的**。仅提示：若希望"关闭开关后浏览器彻底不再复用"，可一并加 `no-store`（但会失去缓存收益，不建议）。

### 信息项（非问题）

- **`/docs/oauth2-redirect` 已不存在**（实测 404）：文档已如实说明"本实现未注册该路由"，网关要求已同步改为 7 条精确路径并移除该项 ⇒ **文档与实现一致**，不构成缺陷。
- **`favicon.svg` 为项目自有资产**（402 B，绿色书册图形），无第三方来源，符合项目许可证 ⇒ 合规。
- **许可证齐全**：Apache-2.0（Swagger UI）+ MIT（ReDoc）正文与 NOTICE、第三方声明均已入库，满足再分发要求 ✅

---

## 10. 需要领导决定

按 REVIEW-RULE §5，以下事项不替 Owner 决定，仅说明事实与选项：

### D1. P1-1 / P1-2 的处置方式

- **方案 A**：要求执行者做最小修复（`disableTelemetry: true` + 测试补充 + 文档措辞校正），修复后由本 Reviewer 复审，通过后判 Pass。
- **方案 B**：接受当前实现，但把文档声明改为如实披露（"`/redoc` 使用上游 ReDoc 3.0.1，其内置遥测默认开启；本项目未关闭，实际网络下该请求会失败且不影响渲染"）。
- **方案 C**：暂不使用 `/redoc`，对外只提供 `/docs` + `/openapi.json`（两者均无遥测），`/redoc` 路由保留但不列入网关转发清单。

> 本 Reviewer 倾向 A（成本最低、使"自托管"名实相符）；但**是否修复、按哪个方案，由 Owner 决定**。

### D2. 是否允许在 P1 修复前，先在 `BK_ENABLE_API_DOCS=false` 状态下部署代码

**事实**：默认关闭时 `/docs`、`/redoc`、`/openapi.json` 与 4 条静态资源路由**全部为 404**，bundle 不会被加载，遥测不可能触发；本次变更对业务 API/认证/限流/DB **零改动**（§7）。

因此"部署代码但保持关闭"在技术上不承担 P1-1 的风险。**是否批准该部署动作，属 Owner 决策**（部署本身需单独授权）。

### D3. 是否接受 P2-1（`cdn.redocly.com` 不做处理）

本项目 schema 不触发该路径，但严格意义上"零外网引用"不成立。

---

## 11. 允许下一步（基于本轮结论）

| 事项 | 是否允许 | 依据 |
|---|---|---|
| 保留 `52a055d` 在 `codex/work` | ✅ 允许 | 无 P0；业务零影响 |
| 在 `BK_ENABLE_API_DOCS=false` 下部署代码 | ⏸ **需 Owner 批准**（技术风险为零，见 D2） | 部署行为本身需授权 |
| 对外启用 `/docs` + `/openapi.json`（不启用 `/redoc`） | ⏸ 需 Owner 决定后执行 | P1-1 不涉及 `/docs` |
| 对外启用 `/redoc` | ❌ **暂不允许** | P1-1 未关闭 |
| 合并到 `master` | ❌ 本轮无授权 | 边界 |

---

## 12. 本轮未做的事与证据边界（宁缺勿错）

1. **未修改任何 `codex/*` 分支**、未修改测试、未提交修复 commit（遵守 REVIEW-RULE §1）。
2. **未修改生产环境**：未部署、未重启服务、未改 `.env`、未改防火墙/网关、未开放公网端口、未合并 `master`。核对：`BookkeeperAPI` Running / PID **12872** / `.env` 379 B mtime `2026-10-15 13:14:53`（未变）/ `D:\bookkeeper-backend\server\app\static-docs` **不存在**。
3. **P1-1 的证据性质**：来自 **bundle 静态代码分析**（端点常量、事件集合、`disableTelemetry` 门控逻辑）。**本 Reviewer 未在真实浏览器中抓包观察该请求**，也未运行 headless Chrome（本机无可用浏览器自动化工具链）。因此结论准确表述为：**"代码路径表明默认会启用上报；未做网络层实测确认"**。
4. **未验证**：3 个资源文件缺失时的降级行为；`.gitattributes` 在不同 Git 客户端/部署工具下的实际表现（仅复现了子目录归档这一种）；外部网关链路的任何环节（网关归属仍未确认）。
5. 本轮对 `swagger-ui-bundle.js` 与 `redoc.standalone.js` 的全部"域名计数"结论，均基于**正则文本匹配**，未做运行时网络行为验证。

---

## 13. 独立验证方法附录（可复现）

```powershell
# 1. 远程权威引用
git fetch --prune; git ls-remote origin | Select-String 'shared/agent-sync|codex/work'

# 2. 提交身份与两步发布结构
git merge-base --is-ancestor 6596985 27fcb35; $LASTEXITCODE   # 0 = 祖先
git log --oneline -3 27fcb35

# 3. 变更全集
git diff --name-status 59f873e 52a055d

# 4. 权威字节校验（blob 原始大小，不受行尾影响）
git ls-tree -r -l 52a055d -- server/app/static-docs/

# 5. 保留 LF 原字节导出后算 SHA-256
git -c core.autocrlf=false archive --format=zip -o repo.zip 52a055d
# 解压后 Get-FileHash -Algorithm SHA256 server/app/static-docs/<file>

# 6. 外网依赖计数
Select-String -Path <asset> -Pattern 'cdn\.jsdelivr\.net|fonts\.googleapis\.com|otel\.cloud\.redocly\.com|cdn\.redocly\.com' -AllMatches

# 7. 完整测试（生产同一 venv）
cd <scratch>\server; D:\bookkeeper-backend\.venv\Scripts\python.exe -m pytest -q
# => 100 passed, 1 warning in 37.32s

# 8. 路由行为（TestClient）
# docs_enabled=True/False 下探测 /docs /redoc /openapi.json /docs/oauth2-redirect
#   /static-docs/{4 文件} /static-docs/SOURCES.md /static-docs/licenses/* /static-docs/../SOURCES.md
```

---

## 14. 一句话结论

> **C2 自托管改造的主体验证通过**（默认关闭、4 路由、字节/许可证/溯源、目录不泄漏、业务零影响、100 passed 独立复现），**但 `/redoc` 默认启用 ReDoc 遥测且文档/测试均未覆盖，判 P1**；鉴于修复只需 1 个选项键，**结论为 Conditional Pass，不判 Fail**。修复后建议复审一次即可转 Pass。
