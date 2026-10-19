# Bookkeeper 后端交互式 API 文档启用说明（测试期）

| 字段 | 值 |
|---|---|
| 文档路径 | `docs/shared/BACKEND-API-DOCS-ENABLEMENT.md` |
| 来源分支 | `codex/work` |
| 来源提交 | `faecfb134bb2953719da78db75f9af88c8a1d871`（P1-1：禁用 ReDoc 遥测） |
| 基础实现提交 | `52a055d8ea5dbef5a71bde03f5f7fa0fce4bee76`；`f3dca1e8b8af22ae5ea99f19d8d6461601a47985`；`59f873e0cbaa275aef1a934522c2b7d8fa9b267e` |
| 目标 | 通过现有 HTTPS 域名 443 使用页面渲染资源自托管的 Swagger UI、ReDoc 与 OpenAPI |
| Review 跟进 | 处理 DSH C2 Review P1-1；遥测禁用有代码和回归测试证据 |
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
| `/docs` | Swagger UI，可点击 Authorize 填入 Bearer JWT；脚本、样式、favicon 均从本地加载 |
| `/redoc` | ReDoc；standalone ES Module 与图标均从本地加载，并显式禁用遥测 |
| `/openapi.json` | 完整 OpenAPI schema |
| `/static-docs/swagger-ui-bundle.js` | 本地 Swagger UI bundle |
| `/static-docs/swagger-ui.css` | 本地 Swagger UI 样式 |
| `/static-docs/redoc.standalone.js` | 本地 ReDoc bundle |
| `/static-docs/favicon.svg` | 本地页面图标 / ReDoc logo |

关闭时上述页面、schema 和四个静态资源路径均不存在（404），不会返回旧
schema 或重定向到文档。`/static-docs/` 不是目录挂载，只注册了四个精确文件
路由；许可证和来源说明不会经 HTTP 提供。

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

## 3. 自托管资源与校验

Swagger UI：

| 字段 | 值 |
|---|---|
| 固定版本 | `swagger-ui-dist@5.33.3` |
| 许可证 | Apache-2.0 |
| 上游 | `https://github.com/swagger-api/swagger-ui` |
| `swagger-ui-bundle.js` | 1,587,262 B；SHA-256 `3861EC4CC8E7B9FA9F250280DA9350436E418137788282C753B9A2AC5FB7BD2F` |
| `swagger-ui.css` | 186,154 B；SHA-256 `1AC324F7DCD27E4B9386B4BD6421271EC147E922A22C05BA24B11515E9AA6321` |

ReDoc：

| 字段 | 值 |
|---|---|
| 固定版本 | `redoc@3.0.1` |
| 许可证 | MIT |
| 上游 | `https://github.com/Redocly/redoc` |
| 上游 standalone | 2,290,276 B；SHA-256 `8C70C2DE83D33E33A75B225E573D6D9FE851F066F824B44B1637D831D52D7543` |
| 仓内 standalone | 2,290,239 B；SHA-256 `3F6AA8B19C9A90D28C8DA32E2A10E3A77BAD737E4DEB778ADC34CB613CE398B6` |

ReDoc 本地化补丁仅替换上游 bundle 内两个 `https://cdn.redoc.ly/...` logo
回退地址为 `/static-docs/favicon.svg`，其余代码未改。完整 npm 来源、tar
校验、许可证和补丁说明见 `server/app/static-docs/SOURCES.md`。

ReDoc 页面初始化配置已显式包含：

```javascript
disableTelemetry: true
```

该选项关闭 ReDoc 3.0.1 内置的 OpenTelemetry 遥测；相关配置由文档测试锁定。

`.gitattributes` 对 `server/app/static-docs/**` 使用 `-text`，防止 Windows
`core.autocrlf` 改变厂商文件字节或哈希。

外部依赖口径：

- 页面渲染所需脚本、样式和图标均已自托管；
- ReDoc 遥测已通过 `disableTelemetry: true` 明确禁用；
- 上游 bundle 内仍存在条件性外部 URL 字符串，例如
  `otel.cloud.redocly.com`、`cdn.redocly.com`、文档链接和示例域名。字符串存在
  不等于运行时一定发起请求，但不能据此声称 bundle 内没有任何外部 URL；
- 现有静态资源测试只守护已登记的不期望 CDN/字体标记，不再使用“无残留外部
  依赖”的无限定表述。

## 4. 测试证据

执行：

```text
cd server
.\.venv\Scripts\python.exe -m pytest -q
```

结果：**100 passed，1 条既有 Starlette/httpx 弃用警告**。

新增测试覆盖：

- 默认关闭时 `/docs`、`/redoc`、`/openapi.json` 全部 404；
- 默认关闭时文档静态资源也全部 404；
- 显式开启时页面、schema 和四个本地资源均可用，且 MIME 类型正确；
- Swagger/ReDoc 页面只引用 `/static-docs/`，ReDoc 使用 ES Module `init`；
- ReDoc 初始化配置包含且仅包含一处 `disableTelemetry: true`；
- `/static-docs/SOURCES.md` 等非公开文件返回 404；
- 仓内三个主要 JS/CSS 资源不含已登记的不期望 CDN、Google Fonts 标记；
- OpenAPI 声明 BearerAuth，受保护操作有 security 和 401，且不重复生成 authorization header；
- 注册/登录成功响应 schema 分别引用 `RegisterResponse` / `TokenResponse`；
- 配置真值/假值与非法值解析。

文档专项测试：`4 passed`。另以 headless Chrome 在仅允许
`127.0.0.1`、其他主机名全部解析失败的条件下实际加载 `/docs` 与 `/redoc`；
两页均完成渲染并显示完整接口列表，浏览器控制台无模块或资源加载错误。
该方式验证本地渲染资源完整，不等同于抓包证明“运行时零外网请求”。

## 5. DSH 网关路由要求（仅要求，未修改）

TLS 继续在现有外部 HTTPS 入口终止；**不得开放公网 8001**。在 `BK_ENABLE_API_DOCS=true` 时，外部 nginx 需要在静态站点/通配路由之前增加精确路由：

```text
/docs
/redoc
/openapi.json
/static-docs/swagger-ui-bundle.js
/static-docs/swagger-ui.css
/static-docs/redoc.standalone.js
/static-docs/favicon.svg
```

要求：

1. 只把这些精确路径转发到 VM 的后端上游（最终 FastAPI 8001）；不要使用 `/api/*` 或 `/docs*` 通配把其他路径暴露出去。
2. 保留 `Host`、`X-Forwarded-For`、`X-Forwarded-Proto`；不要改写为公网 8001。
3. 文档和 `openapi.json` 建议设置 `Cache-Control: no-store`，避免关闭开关后仍从缓存看到旧文档。
4. 不再需要 `/docs/oauth2-redirect`；本实现未注册该路由。不要使用 `/docs*` 或 `/static-docs/*` 宽泛放行，按上述七个精确路径转发。
5. 关闭 `BK_ENABLE_API_DOCS` 后，后端三个页面/schema 路径和四个静态资源路径均返回 404；网关也应返回 404 或移除路由，并清理缓存。
6. 外部 nginx 不应把 `/docs` 落到静态网站 8000；需要显式路由到 FastAPI。

外部 nginx 的真实源 IP、TLS 终止点和代理链仍未确认；本文件不授权 DSH 修改生产网关。

## 6. 与当前生产版本的差异

- VM 实际运行后端仍为 `5e725d1`；该版本的 `main.py` 将 `docs_url`、`redoc_url`、`openapi_url` 硬编码为 `None`。
- 当前 `codex/work@faecfb1` 已加入开关、完整 schema、自托管资源与遥测禁用；**尚未部署到 VM**。
- 因此当前生产 `/docs` 预期仍为 404，不能把本文件的测试结果当成公网已启用。
- 是否启用测试期文档、在哪个网关暴露、由谁执行，需 Owner 决定后由 DSH 操作。

## 7. 后续关闭或访问控制

测试完成后，优先级从高到低：

1. 将 `BK_ENABLE_API_DOCS` 恢复为 `false` 并重启服务；
2. 外部 nginx 移除七个文档精确路由（或固定返回 404），清理页面、schema 和静态资源缓存；
3. 如需长期保留文档，先增加外部访问控制：VPN/内网限制、网关 Basic/OIDC/mTLS、固定 IP allowlist 或独立内部域名；
4. 不建议把完整 schema 长期无认证暴露在公网；不要把公网 8001 作为替代入口。

## 8. 边界

- 未修改注册、登录、JWT、数据库、限流或任何业务路由行为；
- 未关闭 HTTPS 校验，未增加明文 HTTP 入口；
- 未部署、未重启服务、未修改外部 nginx；
- 未执行真实注册/登录 POST；
- 未将 bundle 中的条件性 URL 字符串等同于运行时请求，也未声称抓包级零外网请求；
- 自托管验证仅在本机回环地址完成，不代表公网 443 网关链路已验证；
- 外部网关切换仍需 Owner 批准和 DSH 执行。
