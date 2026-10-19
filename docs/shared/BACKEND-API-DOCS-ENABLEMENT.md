# Bookkeeper 后端交互式 API 文档启用说明（测试期）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/BACKEND-API-DOCS-ENABLEMENT.md` |
| 来源分支 | `codex/work` |
| 来源提交 | `59f873e0cbaa275aef1a934522c2b7d8fa9b267e` |
| 基础实现提交 | `f3dca1e8b8af22ae5ea99f19d8d6461601a47985` |
| 目标 | 通过现有 HTTPS 域名 443 使用 FastAPI 原生 Swagger/ReDoc/OpenAPI |
| 默认状态 | **关闭** |
| 生产部署 | **未部署、未操作服务器、未修改外部 nginx** |

## 1. 配置开关

唯一开关：

```dotenv
BK_ENABLE_API_DOCS=true
```

默认值为 `false`。支持 `true/false/1/0/yes/no/on/off`（大小写不敏感）；非法值会在配置加载时失败。

启用后：

| 路径 | 行为 |
|---|---|
| `/docs` | FastAPI 原生 Swagger UI，可点击 Authorize 填入 Bearer JWT |
| `/redoc` | FastAPI 原生 ReDoc |
| `/openapi.json` | 完整 OpenAPI schema |
| `/docs/oauth2-redirect` | FastAPI 自动生成的 Swagger OAuth 重定向占位路径 |

关闭时上述三个主路径均不存在（404），不会返回旧 schema 或重定向到文档。

## 2. 接口完整性

native schema 包含当前 FastAPI 的全部已注册路径（10 个路径，不再只保留三个账号接口），包括：

- `/health`
- `/api/v1/auth/register`
- `/api/v1/auth/login`
- `/api/v1/users/me`
- `/api/v1/transactions` / `/{transaction_id}`
- `/api/v1/candidates` / `/{candidate_id}`
- `/api/v1/import-tasks` / `/{task_id}`

文档元数据补齐：

- `BearerAuth`：`type=http`、`scheme=bearer`、`bearerFormat=JWT`
- 所有使用 `get_current_user` 的操作声明 `security: [{"BearerAuth": []}]`
- 移除 FastAPI 自动生成的重复、可选的 `authorization` header 参数
- 增加 401；注册 409/429、登录 401/429、候选冲突 409、按 ID 查询 404 等响应说明
- 请求/成功响应 schema 仍由真实 Pydantic/FastAPI 路由生成

> 注：DSH 之前发布的 `docs/api/bookkeeper-account-api.*` 是 **5e725d1 生产代码的离线三接口子集**，仍是历史证据；本变更不覆盖它。

## 3. 测试证据

执行：

```text
cd server
.\.venv\Scripts\python.exe -m pytest -q
```

结果：**99 passed，1 条既有 Starlette/httpx 弃用警告**。

新增测试覆盖：

- 默认关闭时 `/docs`、`/redoc`、`/openapi.json` 全部 404；
- 显式开启时三个路径可用，schema 包含完整接口集合；
- OpenAPI 声明 BearerAuth，受保护操作有 security 和 401，且不重复生成 authorization header；
- 注册/登录成功响应 schema 分别引用 `RegisterResponse` / `TokenResponse`；
- 配置真值/假值与非法值解析。

## 4. DSH 网关路由要求（仅要求，未修改）

TLS 继续在现有外部 HTTPS 入口终止；**不得开放公网 8001**。在 `BK_ENABLE_API_DOCS=true` 时，外部 nginx 需要在静态站点/通配路由之前增加精确路由：

```text
/docs
/docs/oauth2-redirect
/redoc
/openapi.json
```

要求：

1. 只把这些精确路径转发到 VM 的后端上游（最终 FastAPI 8001）；不要使用 `/api/*` 或 `/docs*` 通配把其他路径暴露出去。
2. 保留 `Host`、`X-Forwarded-For`、`X-Forwarded-Proto`；不要改写为公网 8001。
3. 文档和 `openapi.json` 建议设置 `Cache-Control: no-store`，避免关闭开关后仍从缓存看到旧文档。
4. `/docs` 的 Swagger UI 静态资源使用 FastAPI 默认 CDN；浏览器需要能访问相应 CDN。
5. 关闭 `BK_ENABLE_API_DOCS` 后，后端三个主路径返回 404；网关也应返回 404 或移除路由，并清理缓存。
6. 外部 nginx 不应把 `/docs` 落到静态网站 8000；需要显式路由到 FastAPI。

外部 nginx 的真实源 IP、TLS 终止点和代理链仍未确认；本文件不授权 DSH 修改生产网关。

## 5. 与当前生产版本的差异

- VM 实际运行后端仍为 `5e725d1`；该版本的 `main.py` 将 `docs_url`、`redoc_url`、`openapi_url` 硬编码为 `None`。
- 当前 `codex/work` 已加入开关和 factory；**尚未部署到 VM**。
- 因此当前生产 `/docs` 预期仍为 404，不能把本文件的测试结果当成公网已启用。
- 是否启用测试期文档、在哪个网关暴露、由谁执行，需 Owner 决定后由 DSH 操作。

## 6. 后续关闭或访问控制

测试完成后，优先级从高到低：

1. 将 `BK_ENABLE_API_DOCS` 恢复为 `false` 并重启服务；
2. 外部 nginx 移除四个文档精确路由（或固定返回 404），清理 `/docs`、`/openapi.json` 缓存；
3. 如需长期保留文档，先增加外部访问控制：VPN/内网限制、网关 Basic/OIDC/mTLS、固定 IP allowlist 或独立内部域名；
4. 不建议把完整 schema 长期无认证暴露在公网；不要把公网 8001 作为替代入口。

## 7. 边界

- 未修改注册、登录、JWT、数据库、限流或任何业务路由行为；
- 未关闭 HTTPS 校验，未增加明文 HTTP 入口；
- 未部署、未重启服务、未修改外部 nginx；
- 未执行真实注册/登录 POST；
- 外部网关切换仍需 Owner 批准和 DSH 执行。
