# Bookkeeper 账号 API · 协作者只读接口说明

| 字段 | 值 |
|---|---|
| 文档版本 | v1（2026-10-19） |
| 数据来源 | **生产部署代码 `5e725d1`** 的 `app.openapi()` 实际生成结果 |
| 生成环境 | VM `D:\bookkeeper-backend\server`（生产运行目录） |
| 生成时间 | **2026-10-19 00:26:36（UTC+08:00）** |
| OpenAPI 版本 | `3.1.0` |
| 应用标识 | `bookkeeper-backend` / `0.1.0-foundation` |
| **过滤后接口数** | **3 个**（原 10 个路径 / 12 个操作，已裁剪） |
| OpenAPI JSON | `bookkeeper-account-api.openapi.json`（8108 B / SHA-256 `F77F2F57A0E93B18076D3E492E68A0ABBBF46A0E8FE5E7872AA15B5F256B1826`，仓库 CRLF 版本） |
| 原始未过滤 JSON | 32,085 B / SHA-256 `FE03C7C9F74862E5623EBE3EC6B2EBD205A255BA1852FC0EC29ADDBC9671BAC8`（LF 版本，**不对外发布**） |

> **本文件为离线导出的只读文档数据。生产环境不提供 Swagger UI / `/docs` / `/openapi.json`（均为 404），不含 Try-it-out 能力。**

---

## 0. 基础信息

| 项 | 值 |
|---|---|
| **Base URL** | `https://bookkeeper.windts.com` |
| **路径前缀** | `/api/v1` |
| 传输 | HTTPS（TLS 1.2 / 1.3，证书 `*.windts.com`） |
| 请求体格式 | `application/json`（UTF-8） |
| 响应体格式 | `application/json` |
| 认证方式 | 仅 `GET /api/v1/users/me` 需要 `Authorization: Bearer <token>` |

> ⚠️ **不要使用** `:8001`、`:8443` 等显式端口拼接地址。生产入口是标准 HTTPS 443，使用同域相对路径。
> ⚠️ 本域名**不支持跨域（CORS）**，浏览器直连需自行处理；建议用 Postman / curl / 服务端脚本调用。

---

## 1. `POST /api/v1/auth/register` — 注册

**无需认证。**

### 请求体（`RegisterRequest`，required）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `email` | `string` | ✅ 是 | 邮箱地址 |
| `password` | `string` | ✅ 是 | 密码，最少 8 位 |

```json
{
  "email": "collab-test@example.com",
  "password": "<8位以上密码>"
}
```

### 成功响应 `201`

**`RegisterResponse`**

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `id` | `string` | ✅ 是 | 用户 ID |
| `email` | `string` | ✅ 是 | 邮箱 |
| `created_at` | `string`（`date-time`） | ✅ 是 | 创建时间（ISO 8601） |

```json
{
  "id": "2b6f9c1e-...",
  "email": "collab-test@example.com",
  "created_at": "2026-10-19T00:30:00Z"
}
```

### 错误响应

| 状态码 | 触发条件 | 响应体示例 |
|---|---|---|
| `422` | 字段缺失 / 格式非法（如邮箱格式错、密码 < 8 位） | `{"detail":[{"type":"missing","loc":["body","email"],"msg":"Field required","input":{}}]}` |
| **`409`** | **邮箱已注册**（OpenAPI 未声明，实测存在） | `{"detail":"email_taken"}` |
| **`429`** | **注册频率超限**（OpenAPI 未声明，实测存在） | 见 §4 限流说明 |

> ⚠️ **`409` / `429` 未包含在 OpenAPI 自动生成结果中**，是依据既有后端实现与实测记录补充的。

---

## 2. `POST /api/v1/auth/login` — 登录

**无需认证。**

### 请求体（`LoginRequest`，required）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `email` | `string` | ✅ 是 | 邮箱地址 |
| `password` | `string` | ✅ 是 | 密码 |

```json
{
  "email": "collab-test@example.com",
  "password": "<密码>"
}
```

### 成功响应 `200`

**`TokenResponse`**

| 字段 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `access_token` | `string` | ✅ 是 | — | Bearer Token |
| `token_type` | `string` | 否 | `bearer` | 固定为 `bearer` |
| `expires_in` | `integer` | ✅ 是 | — | 有效期（**秒**），值 = `BK_TOKEN_TTL_MINUTES × 60`（**代码已核实**；具体数值见运行配置） |

```json
{
  "access_token": "<token>",
  "token_type": "bearer",
  "expires_in": "<秒数，见下方说明>"
}
```

> **`expires_in` 实际数值取决于服务端配置 `BK_TOKEN_TTL_MINUTES`**（计算方式已由代码核实：`expires_in = BK_TOKEN_TTL_MINUTES × 60`，单位**秒**）。该配置值属运行环境配置，**本轮未读取**，故不给出固定数字，请以实际响应为准。

### 错误响应

| 状态码 | 触发条件 | 响应体示例 |
|---|---|---|
| `422` | 字段缺失 / 格式非法 | `{"detail":[{"type":"missing","loc":["body","password"],"msg":"Field required"}]}` |
| **`401`** | **凭据错误（邮箱或密码不对）**（OpenAPI 未声明，实测存在） | `{"detail":"invalid_credentials"}` |
| **`429`** | **登录频率超限**（OpenAPI 未声明，实测存在） | 见 §4 限流说明 |

> ⚠️ **`401` / `429` 未包含在 OpenAPI 自动生成结果中**，是依据既有后端实现与实测记录补充的。

---

## 3. `GET /api/v1/users/me` — 当前用户信息

**需要 Bearer Token。**

### 请求头

| 头 | 值 | 必填 |
|---|---|---|
| `Authorization` | `Bearer <access_token>` | **✅ 实际必需** |

> ⚠️ **OpenAPI 自动生成结果中该参数标记为 `required=false`，但实测缺失时返回 `401 missing_token`。以实测为准：必须提供。**

### 成功响应 `200`

**`UserMeResponse`**

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `id` | `string` | ✅ 是 | 用户 ID |
| `email` | `string` | ✅ 是 | 邮箱 |
| `status` | `string` | ✅ 是 | 用户状态 |
| `created_at` | `string`（`date-time`） | ✅ 是 | 创建时间 |

```json
{
  "id": "2b6f9c1e-...",
  "email": "collab-test@example.com",
  "status": "active",
  "created_at": "2026-10-19T00:30:00Z"
}
```

### 错误响应

| 状态码 | 触发条件 | 响应体示例 |
|---|---|---|
| **`401`** | **未提供 token** | `{"detail":"missing_token"}` |
| **`401`** | **token 无效 / 过期** | `{"detail":"invalid_token"}` |
| `422` | 请求参数异常 | 标准校验错误 |

---

## 4. Bearer Token 使用方法

### 获取

调用 `POST /api/v1/auth/login`，从响应体取 `access_token`。

### 使用

在后续请求的 HTTP 头中携带：

```
Authorization: Bearer <access_token>
```

### curl 示例

```bash
# 1) 登录获取 token
curl -sS -X POST https://bookkeeper.windts.com/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"collab-test@example.com","password":"<密码>"}'

# 2) 用 token 查询当前用户
curl -sS https://bookkeeper.windts.com/api/v1/users/me \
  -H "Authorization: Bearer <access_token>"
```

### 有效期

由 `TokenResponse.expires_in`（秒）给出。过期后需重新登录。

### 安全提示

- Token 等同于登录凭据，**不要**写入公开代码仓库、日志、前端明文存储或聊天消息
- 调试结束后建议不再保留

---

## 5. 限流说明

账号接口有**按来源 IP 的滑动窗口限流**：

| 接口 | 默认限额 | 窗口 |
|---|---|---|
| `POST /api/v1/auth/login` | 10 次 | 60 秒 |
| `POST /api/v1/auth/register` | 5 次 | 60 秒 |

超限返回 **`429`**。

### 429 的响应头（**代码已核实**）

| 项 | 值 | 证据 |
|---|---|---|
| 响应头 | **`Retry-After`** | `app/api/v1/auth.py` L30：`headers={"Retry-After": str(retry_after)}` |
| 单位 | **秒** | `app/core/rate_limit.py` L28：`返回 (是否放行, 建议的 Retry-After 秒数)` |
| 计算 | `int(window_seconds - (now - bucket[0])) + 1`，再取 `max(1, ...)` | `rate_limit.py` L35–36 |
| 语义 | **建议等待秒数**，最小 1 | 同上 |

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 37
Content-Type: application/json

{"detail":"rate_limited"}
```

> ⚠️ **重要**：当前所有外部请求经同一反向代理转发，后端看到的来源 IP **恒为 nginx 的地址**，因此**限流按代理聚合**——多用户共享同一配额。调试时请避免密集重试。

---

## 6. 错误码与证据来源对照

**每个状态码的证据强度不同，请勿混用：**

| 状态码 | 接口 | 证据来源 | 强度 |
|---|---|---|---|
| `201` | register 成功 | **OpenAPI 自动生成**（`RegisterResponse`） | 强（代码声明） |
| `200` | login 成功 | **OpenAPI 自动生成**（`TokenResponse`） | 强（代码声明） |
| `200` | users/me 成功 | **OpenAPI 自动生成**（`UserMeResponse`） | 强（代码声明） |
| `422` | 全部 | **OpenAPI 自动生成**（`HTTPValidationError`） | 强（代码声明） |
| `401` | login 凭据错误 | **代码核查 + 历史记录**（`invalid_credentials` 分支） | 中 |
| `401` | users/me 缺 token | **本轮实测**：`401 {"detail":"missing_token"}` | **强（实测）** |
| `409` | register 邮箱已注册 | **代码核查 + 历史记录**（`email_taken`） | 中 |
| `429` | login/register 限流 | **代码核查**（`auth.py` L23–30 + `rate_limit.py` L27–38）；`Retry-After` 头已由本轮代码核查确认 | 强（代码）/ 未实测触发 |

> **本轮未实测项**：`401 invalid_credentials`、`409 email_taken`、`429 rate_limited` 的实际响应体与响应头均未通过真实请求触发（按约束不发送生产 POST）。标注「代码核查」或「历史记录」者，**均非本轮实测**。

## 7. OpenAPI 与实际行为的差异清单（必须知悉）

以下三处是**自动生成结果与生产实际行为不一致**的地方，均以实测为准：

| # | 差异 | OpenAPI 声明 | 实测行为 |
|---|---|---|---|
| 1 | `GET /api/v1/users/me` 的 `authorization` 参数 | `required: false` | **缺失时返回 `401 missing_token`，实际必需** |
| 2 | 认证方案 | 全部 `security: (none)`，未声明 Bearer scheme | `/users/me` **实际要求 `Authorization: Bearer <token>`** |
| 3 | 错误码集合 | 仅 `201/200/422` | **另有 `401`（凭据错误/缺 token）、`409`（邮箱已注册）、`429`（限流）** |

---

## 8. 未包含的接口（已裁剪）

本次导出**仅保留 3 个账号接口**。原生产 OpenAPI 中另有以下 7 个路径，**未包含在本文件内**：

```
/api/v1/transactions
/api/v1/transactions/{transaction_id}
/api/v1/candidates
/api/v1/candidates/{candidate_id}
/api/v1/import-tasks
/api/v1/import-tasks/{task_id}
/health
```

> 如需这些接口的文档，请另行申请。

---

## 9. 安全声明

- 本文件**不含**任何密码、Token、数据库地址、密钥或内部凭据
- 示例中的 `email` 使用保留域名 `example.com`，`password`/`token` 均为占位符
- 生产 `/docs`、`/openapi.json`、`/redoc` **均为 404**（`docs_url`/`redoc_url`/`openapi_url` 在 `main.py` 中硬编码为 `None`）
- 本文件为**离线静态数据**，不具备发起真实请求的能力

---

**文档结束。**
