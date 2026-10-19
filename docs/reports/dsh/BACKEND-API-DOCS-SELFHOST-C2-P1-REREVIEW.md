# Bookkeeper 后端 API 文档自托管（C2）P1 修复 —— 定向独立复审报告

| 项 | 值 |
|---|---|
| 审查人 | DSH（独立 Reviewer 角色，本轮只读） |
| 复审日期 | 2026-10-19 |
| 复审性质 | **定向复审**：仅复核 C2 Review 的 P1-1 / P1-2 修复及其必要影响，不重做全量 Review |
| 共享依据 | `shared/agent-sync` HEAD = `ffd8b5e1431397f7d3226694f0abf59a6816e21e`（ANNOUNCE） |
| 共享内容提交 | `50ee34cfcbf05e7c2bec6055f2f4ef5b3b864338` |
| 被审修复提交 | `codex/work` @ `faecfb134bb2953719da78db75f9af88c8a1d871`（`fix(api): disable ReDoc telemetry`） |
| 复审基线 | 上轮 Review @ `f37be2d`（结论 Conditional Pass），被审基线 `52a055d8ea5dbef5a71bde03f5f7fa0fce4bee76` |
| 审查依据 | `docs/notes/REVIEW-RULE.md`；`docs/shared/AGENT-COLLABORATION.md` v1.2 |
| 审查范围 | 仅 `52a055d..faecfb1` 的 4 个文件 + `8916962..ffd8b5e` 的 2 个共享文件 |
| **结论** | **PASS** |

---

## 1. 结论摘要

上轮 Review 判定的两项 P1 **均已实质关闭**：

- **P1-1（ReDoc 遥测默认启用）→ 已关闭**。`/redoc` 的 `init()` 配置显式加入 `disableTelemetry: true`（`main.py` 净变更 **+1/−0**）。经**代码路径追踪**确认生效方式强于"发送时检查"：父类 `init()` 在 `e.disabled` 为真时**整段短路**，`config` 保持 `null`、OTEL 客户端**从不初始化**，随后 `send()` 首行即返回 —— 不存在可用的上报通道。
- **P1-2（"无残留外部依赖"过度声明）→ 已关闭**。删除了全部无限定表述，改为主动披露 `otel.cloud.redocly.com`、`cdn.redocly.com` 等条件性 URL 字符串，并明确"字符串存在 ≠ 运行时请求"；headless Chrome 验证亦补充"不等同于抓包级零外网证明"。

**回归测试经验证有效**（本 Reviewer 做了失败敏感性实测：删除该行、改为 `false` 两种篡改均使测试失败）。

**范围合规**：未越界处理任何已由 Owner 接受的 P2/P3 项（bundle 字节、`.gitattributes`、`favicon.svg` 均未改动），符合本轮"不扩大范围"的要求。

---

## 2. Git 协作规范核查（要求 1）

按 `AGENT-COLLABORATION.md` §10 开场漂移检查，**未假定当前分支位置**：

| 检查项 | 实测 |
|---|---|
| 开场本地状态 | `dsh/work` @ `175e81c…`，工作树 0 条目 |
| `remote.origin.fetch` | `+refs/heads/*:refs/remotes/origin/*`（全分支通配） |
| clone 形态 | shallow=true、sparse=`docs`、partial（`blob:none`） |
| `git fetch --prune` | `codex/work` `52a055d..faecfb1`；`shared/agent-sync` `8916962..ffd8b5e` |

### 2.1 远程权威值（`git ls-remote`）

| 引用 | 实测值 | 与任务给定 |
|---|---|---|
| `refs/heads/codex/work` | `faecfb134bb2953719da78db75f9af88c8a1d871` | ✅ 一致（且为远端 HEAD） |
| `refs/heads/shared/agent-sync` | `ffd8b5e1431397f7d3226694f0abf59a6816e21e` | ✅ 一致（ANNOUNCE） |
| `refs/heads/dsh/work` | `175e81c06a30bc48cab19919ff913236c6653497` | 未变 |
| `refs/heads/master` | `165604906a17317e4311c5c8b25623e7f718a83c` | 未变 |

### 2.2 祖先关系与提交链

```
shared/agent-sync:
ffd8b5e  docs(shared): ANNOUNCE ReDoc telemetry P1-1 fix    ← ANNOUNCE（远端 HEAD）
50ee34c  docs(shared): record ReDoc telemetry P1-1 fix       ← 内容提交（parent=8916962）
8916962  docs(shared): ANNOUNCE C2 独立 Review 结果（上一轮 DSH 发布）

codex/work:
faecfb1  fix(api): disable ReDoc telemetry                   ← 父提交 = 52a055d
52a055d  feat(api): self-host Swagger UI and ReDoc assets     ← 上一轮被审基线
```

- `git merge-base --is-ancestor 50ee34c ffd8b5e` → **真** ✅
- `git merge-base --is-ancestor 8916962 50ee34c` → **真** ✅（新内容提交正确建立在上一轮 ANNOUNCE 之上，未改写历史）
- `faecfb1^` = `52a055d` ✅（修复为**单提交**增量，未夹带其他改动）
- `50ee34c` 仅改 1 个文件（`BACKEND-API-DOCS-ENABLEMENT.md`，+29/−8）✅
- `ffd8b5e` 仅改 1 个文件（`SYNC-LOG.md`，+2）✅ ⇒ **两步发布合规**
- 作者均为 `Bookkeeper Dev <dev@localhost>`，时间连续（11:21:11 / 11:22:16）

**未发现**：force-push 痕迹、历史改写、跨分支污染、`master` 变动。

---

## 3. P1-1 关闭验证（要求 2）

### 3.1 代码差异（全部改动）

```
server/README.md                  | 11 +++++++----
server/app/main.py                |  1 +
server/app/static-docs/SOURCES.md | 12 ++++++++++++
server/tests/test_docs.py         |  5 ++++-
4 files changed, 24 insertions(+), 5 deletions(-)
```

`server/app/main.py` 的**全部**代码改动：

```diff
     init(
       "/openapi.json",
       {{
+        disableTelemetry: true,
         apiLogo: {{
```

**净变更 +1/−0**，无其他逻辑改动 ✅

### 3.2 渲染输出实测（独立运行，非引用报告）

以 `git archive` 导出 `faecfb1` 整仓（`core.autocrlf=false`，不含 `.env`），在 scratch 内 `TestClient(enable_api_docs=True)` 取 `/redoc`：

```html
<script type="module">
    import { init } from "/static-docs/redoc.standalone.js";

    init(
      "/openapi.json",
      {
        disableTelemetry: true,
        apiLogo: {
          url: "/static-docs/favicon.svg",
          altText: "Bookkeeper",
          href: "/docs"
        }
      },
      document.getElementById("redoc-container")
    );
</script>
```

| 断言 | 实测 |
|---|---|
| `disableTelemetry` 出现次数 | **1** |
| `"disableTelemetry: true"` 存在 | **True** |
| `"disableTelemetry: false"` 存在 | **False** |
| Python f-string 转义（`{{` → `{`） | 正确 ✅ |
| `/redoc` 状态码 | 200 |
| `/docs` 是否含 `disableTelemetry` | **False**（正确：Swagger UI 无遥测，不应出现） |

### 3.3 **代码路径验证**：`disableTelemetry: true` 是否真的阻断上报

这是本轮最关键的技术核查 —— 仅"选项被传入"不等于"遥测被禁用"，必须确认 ReDoc 内部的实际处理路径。

**（a）选项门控**（`redoc.standalone.js` 内，三处一致）

```js
// 路径 1：R1 组件
s = y1(e.options?.disableTelemetry);
c = Sj({ ...i, ...(s ? {disabled:!0} : {}) })

// 路径 2：RedocStandalone 组件
f = y1(n?.disableTelemetry);
m = useMemo(() => ({ ...(f ? {typeOfUsage:f} : {}), ...(p ? {disabled:!0} : {}) }), [f, p])

// 路径 3：init() 入口
telemetryConfig: { typeOfUsage: a, ...(y1(o.options?.disableTelemetry) ? {disabled:!0} : {}) }
```

传入 `disableTelemetry: true` ⇒ `disabled: !0` ✅

**（b）`disabled` 的实际生效方式（决定性证据）**

收集器类 `mj` 的构造把 `disabled` 交给父类 `sce.init()`：

```js
mj = class extends sce {
  constructor(e) {
    super(), ...
    this.init({
      otel: { isProd:!0, ..., collectorTraceUrl: e.collectorUrl || lce, ... },
      disabled: e.disabled ?? !1
    }), ...
  }
}

// 父类核心防线：
sce = class {
  init(e) {
    e.disabled || this.initialized || (
      this.config = e,
      this.initialized = !0,
      this.otelClient.init({ ... collectorTraceUrl: e.otel.collectorTraceUrl, ... })
    )
  }
}
```

**关键**：`e.disabled || ...` 为真时**整段短路** ⇒
- `this.config` 保持构造函数里的 `null`
- `this.initialized` 保持 `false`
- **`this.otelClient.init(...)` 从不执行** ⇒ OTEL 客户端（exporter/tracer provider）**根本未被创建**

**（c）后续调用链全部失效**

```js
// 唯一的发送入口：
send(e, t, n) {
  try {
    if (!this.config?.otel.isProd) return;     // config === null ⇒ !undefined === true ⇒ 立即返回
    ...
    this.sendToOtelService(r)
  } catch(e) { ... }
}

startSpan(e,t,n){ if(this.config?.disabled) return; ... }
forceFlush(){ return this.config?.disabled ? Promise.resolve() : this.otelClient.forceFlush() }
shutdown(){ return this.config?.disabled ? Promise.resolve() : this.otelClient.shutdown() }
```

**结论**：`disableTelemetry: true` ⇒ 上报器未初始化 ⇒ `send()` 首行即返回 ⇒ **不会产生任何遥测网络请求**。该实现比"发送时检查 `disabled`"更强健（后者仍可能在建连后发现配置错误；前者从源头不存在 exporter）。

**（d）修复未改动 vendor 字节**

| 文件 | BASE blob | FIX blob | 是否相同 |
|---|---|---|---|
| `redoc.standalone.js` | `53fe963bf5d2f782bfd3a931e033151471476a8f` | 同左 | ✅ **相同** |
| `swagger-ui-bundle.js` | `a1bbd0b8dcccff23ca2d904b30311bac0acd42be` | 同左 | ✅ **相同** |
| `swagger-ui.css` | `85943ae6a4d439347bc1e5595d073e3c3555a5c5` | 同左 | ✅ **相同** |
| 4 个 licenses / `favicon.svg` | — | — | ✅ **全部相同** |

⇒ 上轮已验证的字节一致性（`redoc.standalone.js` 2,290,239 B / `3F6AA8B1…98B6` 等）**依然成立**，修复未破坏溯源证据。仅 `SOURCES.md` 变更（2,690 → 3,328 B，新增可读章节）。

**✓ P1-1 判定：已关闭，证据充分。**

---

## 4. 回归测试有效性（要求 3）

### 4.1 新增断言

```python
assert "disableTelemetry: true" in redoc.text
assert redoc.text.count("disableTelemetry") == 1
```

### 4.2 失败敏感性实测（本 Reviewer 独立执行）

按 `REVIEW-RULE.md` §10「失败敏感性」要求，在**scratch 导出副本**（非 `codex/work`）上做两次篡改，验证测试确实会失败：

| 场景 | 篡改内容 | 测试结果 |
|---|---|---|
| **A** | 删除 `disableTelemetry: true,` 整行 | **`1 failed, 3 passed`** —— `FAILED tests/test_docs.py::test_docs_are_enabled_by_config - assert 'disableT...` ✅ |
| **B** | 改为 `disableTelemetry: false` | **`1 failed, 3 passed`** —— 同上断言失败 ✅ |
| 恢复 | 还原原文件 | 恢复正常（`disableTelemetry: true` 存在） |

**✓ 回归测试有效**：任何导致该配置消失或被改为 `false` 的未来修改都会被 CI/本地测试拦截。篡改仅在 scratch 副本进行，`codex/work` **未被触碰**。

### 4.3 测试边界（如实说明）

该断言属**HTML 字面量契约测试**，其防护范围是"渲染输出必须包含 `disableTelemetry: true`"。它**不能**证明"上游 ReDoc 真的响应该选项"——后者由 §3.3 的代码路径分析覆盖，而代码路径分析依赖于当前 `redoc@3.0.1` 的实现。若未来升级 ReDoc 且选项语义变更，测试仍会通过（字面量未变）。此为**上游耦合风险**，见 §8-R1，不属本次修复缺陷。

---

## 5. 文档准确性（要求 4）

要求 4 的关键是**准确区分三类**：本地资源自托管 / 遥测禁用 / bundle 中残留的条件性外部 URL。逐份核查：

### 5.1 `server/app/static-docs/SOURCES.md` 新增章节

```markdown
## Runtime dependency boundary

- All resources required to render `/docs` and `/redoc` are served locally from
  the four explicit `/static-docs/` routes.
- The ReDoc page passes `disableTelemetry: true`, so ReDoc telemetry is
  explicitly disabled at initialization.
- The upstream bundles contain conditional external URL strings used for
  documentation links, examples, telemetry clients, or optional fallback
  branches. For example, ReDoc includes `https://otel.cloud.redocly.com/v1/traces`;
  the page explicitly passes `disableTelemetry: true`. A URL string in the
  bundle is not evidence that the page requests it at runtime.
```

✅ **三类清晰分离**：① 渲染资源本地自托管；② 遥测显式禁用；③ bundle 内条件性 URL 字符串（明确举例 `otel.cloud.redocly.com`），并指出"URL 字符串不等于运行时请求" —— **既未漏报也未过度声明**。

### 5.2 `server/README.md`

关键修正：

| 原表述（过度声明） | 现表述 |
|---|---|
| 「页面运行时不依赖 jsDelivr、unpkg、Google Fonts 或 ReDoc CDN」 | 「**页面渲染所需**的脚本、样式和图标由本仓库提供，不依赖 jsDelivr、unpkg、Google Fonts 或 ReDoc CDN；ReDoc 初始化时显式设置 `disableTelemetry: true`，不会发送遥测请求」 |
| （无） | 「**bundle 内仍包含上游代码携带的条件性外部 URL 字符串，例如 ReDoc 的遥测端点；这些字符串不等同于页面运行时会发起网络请求**」 |

✅ 精确限定为"渲染所需"；主动披露残留字符串；`disableTelemetry` 明确说明。

### 5.3 `docs/shared/BACKEND-API-DOCS-ENABLEMENT.md`

| 项 | 变更 |
|---|---|
| 来源提交 | 更新为 `faecfb1`（P1-1：禁用 ReDoc 遥测），基础实现链完整保留 |
| 目标措辞 | 「完全自托管」→「**页面渲染资源自托管**」 ✅ 精确限定 |
| `/redoc` 行 | 增加「并显式禁用遥测」 |
| §3 新增 | `disableTelemetry: true` 代码块 + 「该选项关闭 ReDoc 3.0.1 内置的 OpenTelemetry 遥测；相关配置由文档测试锁定」 |
| **删除** | 原「已知 CDN、Google Fonts、FastAPI 默认 favicon 地址在仓内资源中**均无残留**」—— **过度声明已彻底移除** ✅ |
| §3 新增「外部依赖口径」4 条 | ① 渲染资源已自托管；② 遥测已禁用；③ **bundle 内仍存在条件性 URL 字符串**（举例 `otel.cloud.redocly.com`、`cdn.redocly.com`、文档链接、示例域名），「字符串存在不等于运行时一定发起请求，**但不能据此声称 bundle 内没有任何外部 URL**」；④ 现有测试「只守护已登记的不期望 CDN/字体标记，**不再使用"无残留外部依赖"的无限定表述**」 |
| headless Chrome 段落 | 新增「**该方式验证本地渲染资源完整，不等同于抓包证明"运行时零外网请求"**」 ✅ 正是上轮 P2-2 的意见 |
| 测试证据 | 「ReDoc 初始化配置包含且仅包含一处 `disableTelemetry: true`」 |
| 边界章节 | 新增「未将 bundle 中的条件性 URL 字符串等同于运行时请求，也未声称抓包级零外网请求」 |
| 生产差异 | 更新为 `codex/work@faecfb1` |

✅ **全部 4 项要求达成**：三类区分准确、过度声明删除、残留 URL 主动披露、验证方法边界如实标注。

**✓ 要求 4 判定：达标。**

---

## 6. 测试结果（要求 5，实际执行）

### 6.1 文档专项测试

```
命令: cd D:\project\_rereview-c2-fix\server
      D:\bookkeeper-backend\.venv\Scripts\python.exe -m pytest tests/test_docs.py -v
```

```
platform win32 -- Python 3.12.10, pytest-8.4.2, pluggy-1.6.0
plugins: anyio-4.15.1
collected 4 items

tests/test_docs.py::test_docs_are_disabled_by_default PASSED             [ 25%]
tests/test_docs.py::test_docs_are_enabled_by_config PASSED               [ 50%]
tests/test_docs.py::test_openapi_declares_bearer_security_without_duplicate_header PASSED [ 75%]
tests/test_docs.py::test_documentation_assets_have_no_unapproved_rendering_dependencies PASSED [100%]

======================== 4 passed, 1 warning in 0.52s =========================
```

**`4 passed`** ✅ 与 Codex ANNOUNCE 声称一致。

### 6.2 完整后端测试

```
命令: cd D:\project\_rereview-c2-fix\server
      D:\bookkeeper-backend\.venv\Scripts\python.exe -m pytest -q
```

```
........................................................................ [ 72%]
............................                                             [100%]
=============================== warnings summary ===============================
  StarletteDeprecationWarning: Using `httpx` with `starlette.testclient` is deprecated; install `httpx2` instead.

100 passed, 1 warning in 39.95s
```

**`100 passed`** ✅ 与 Codex ANNOUNCE 声称一致；唯一 warning 为**既有** Starlette/httpx 弃用告警（非本次引入）。

### 6.3 测试环境说明

- 解释器：`D:\bookkeeper-backend\.venv\Scripts\python.exe`（**生产同一 venv**）
- 测试树来源：`git -c core.autocrlf=false archive faecfb1` 整仓导出（**不含 `.env`**，无密钥）
- 隔离性：`conftest.py` 用 `tmp_path/test.db` SQLite + 依赖覆盖 + `BK_ENV=dev`，**未触碰生产 PostgreSQL**
- 本 Reviewer **未修改** `codex/work` 任何内容；§4.2 的篡改仅发生在 scratch 副本

---

## 7. 影响面与范围合规（要求 6）

### 7.1 变更文件（4 个）

```
server/README.md                  | 11 +++++++----
server/app/main.py                |  1 +
server/app/static-docs/SOURCES.md | 12 ++++++++++++
server/tests/test_docs.py         |  5 ++++-
```

### 7.2 敏感面零触及

| 面 | 是否改动 |
|---|---|
| `app/api/**`（业务路由） | **否** |
| `app/core/security.py`（JWT） | **否** |
| `app/core/rate_limit.py`（限流） | **否** |
| `app/core/client_ip.py` | **否** |
| `app/core/config.py`（配置/默认值） | **否** |
| `app/database/**`、`app/models/**`、`migrations/**` | **否**（**无 DB schema 变更**） |
| `app/schemas/**`、`app/services/**` | **否** |
| `requirements*.txt` / `pyproject.toml` | **否**（**无新增依赖**） |

⇒ 上轮已确认的"业务 API / 认证 / 限流 / DB / 默认安全行为零影响"**继续成立**。

### 7.3 未扩大范围（严格遵守要求 6）

| 上轮问题 | 等级 | 本轮是否被处理 | 判定 |
|---|---|---|---|
| P1-1 ReDoc 遥测 | P1 | ✅ **已修复** | 范围内 |
| P1-2 过度声明 | P1 | ✅ **已修复** | 范围内 |
| P2-1 `cdn.redocly.com` 条件性残留 | P2（Owner 已接受） | **未替换**（bundle blob 未变），仅文档如实披露 | ✅ **未越界** |
| P2-3 部署 `.gitattributes` 风险 | P2（Owner 已接受） | **未改动** `.gitattributes` | ✅ **未越界** |
| P3-1 `alt: "redocly logo"` | P3 | **未改动** `main.py` 其他行（净 +1/−0） | ✅ **未越界** |
| P3-3 / P3-4 | P3 | 未处理 | ✅ 符合 |

**✓ 要求 6 判定：完全合规 —— 修复严格限定在 P1 范围，未夹带任何额外改动。**

---

## 8. 剩余风险（不阻断）

| ID | 风险 | 等级 | 说明与建议 |
|---|---|---|---|
| **R1** | `disableTelemetry` 语义依赖当前 `redoc@3.0.1`。若未来升级 ReDoc 且选项改名/语义变更，**HTML 字面量测试仍会通过**，但遥测可能重新启用 | P2 | 升级 ReDoc 时须同步复核 §3.3 的代码路径（`sce.init()` 的 `e.disabled` 短路 + `send()` 首行 `!this.config?.otel.isProd`），并复算 bundle SHA-256。建议在 SOURCES.md 的升级说明中写入该检查项 |
| **R2** | `cdn.redocly.com` 图标基址仍在 bundle 内（条件触发，本项目 schema 不含 `x-tagGroups` 故不触发） | P2（已接受） | Owner 已接受；本轮文档已如实列为"条件性 URL 字符串"。若追求"零外部 URL 引用"，需另行决策 |
| **R3** | "遥测不发送"的结论基于**代码路径分析 + 渲染输出**，**未做浏览器抓包实测** | 信息 | 本轮仍未做网络层验证（本机无浏览器自动化工具链）。文档已如实标注"不等同于抓包证明"。如需闭环，建议后续用 CDP `Network.requestWillBeSent` 列举出站请求 |
| **R4** | 次级路径 `sce.startSpan()` 的短路条件是 `if(this.config?.disabled)`，当 `config === null` 时**不短路**，会继续调用 `this.otelClient.startSpan(...)` | P3 | 因 `otelClient` 从未 `init()`（无 provider），该调用应为安全 no-op，且**不产生网络请求**；主上报入口 `send()` 已在首行返回。记录以备将来 ReDoc 升级时复核 |
| **R5** | 部署时若用子目录 `git archive`，根 `.gitattributes` 不加载 ⇒ 资源被 CRLF 污染、SHA 不符 | P2（已接受） | 上轮已报告（P2-3），Owner 已接受；部署清单须写明导出方式，并在部署后复算 3 个资源 SHA-256 |
| **R6** | 公网 443 网关链路仍未验证（`www.windts.com` 为无关站点、`api.windts.com` 全 502） | 阻断（部署层） | 与代码质量无关；属上轮已上报的外部阻断项，需 Owner 协调网关所有者 |

---

## 9. 本轮未做的事与证据边界

1. **未修改 `codex/work`**：未改任何被审代码、未提交修复、未推送该分支（`ls-remote` 核对仍为 `faecfb1`，由 Codex 推送）。
2. **未扩大审查范围**：未重做上轮全量 Review，未重新评估已接受的 P2/P3，未新增审查项。
3. **未修改生产环境**：核对 —— `BookkeeperAPI` **Running**、PID **12872** 存活、`.env` **379 B / mtime `2026-10-15 13:14:53`（未变）**、`D:\bookkeeper-backend\server\app\static-docs` **不存在**（未部署）；未改防火墙/网关、未开放公网端口、未合并 `master`。
4. **§4.2 的失败敏感性篡改**仅在 scratch 导出副本（`D:\project\_rereview-c2-fix`）进行，操作后已还原并核对。
5. **证据边界**：`disableTelemetry` 生效性结论来自 **bundle 静态代码分析**（`sce.init()` 短路 + `send()` 首行），**未做浏览器网络抓包**；本 Reviewer 未运行 headless Chrome（本机无浏览器自动化工具链）。
6. **未验证**：ReDoc 升级后的行为（R1）；网页在实际浏览器中的最终渲染外观（仅验证 HTML 输出正确）。

---

## 10. 发布内容索引

| 提交 | 内容 |
|---|---|
| 本轮内容提交 | 本报告 + `docs/notes/Reviewer.md` 追加 `Re-review` 记录 |
| 本轮 ANNOUNCE 提交 | `docs/shared/SYNC-LOG.md` 追加 `READ-CONFIRMED`（复审结论） |

---

## 11. 一句话结论

> **P1-1 与 P1-2 均已实质关闭且证据充分**：`disableTelemetry: true` 不仅在渲染输出中存在（1 次、无 `false`），更经代码路径确认会**从源头阻止 OTEL 客户端初始化**；回归测试经失败敏感性实测，能拦截删除与改 `false` 两种回退；文档已准确区分「本地自托管 / 遥测禁用 / 条件性残留 URL」三类，过度声明彻底移除；`100 passed` 与 `4 passed` 均独立复现；修复严格限定在 P1 范围、未越界处理已接受的 P2。**判 PASS**。剩余风险集中在"上游版本升级后的语义漂移"（R1）与部署层网关/导出方式（R5/R6），均属已登记事项，不构成对本次修复的阻断。
