# Bookkeeper · 服务器基础设施部署手册（deploy/）

> 属于「自动化服务器基础设施准备」工作流。
> **当前状态：等待 Owner 提供 VPS 访问方式与 `api` 子域名的 DNS 解析后再执行本手册**（核查结论与阻塞见 `docs/plans/SERVER-INFRA-PLAN.md`）。

## 0. 目标链路

```text
已有主域名
   ↓  DNS 增加 api 子域名
api.<已有主域名>
   ↓
Bookkeeper Automation VPS → Caddy(HTTPS + 反向代理) → backend(GET /health)
```

只证明这一条链路稳定工作；**不部署任何自动化记账业务**（自动化开发仍为 PAUSED）。
本方案**使用已有主域名**，**不购买、不申请新的独立根域名**。

## 1. 前置条件（当前缺失，需 Owner 确认 / 决定）

- [ ] **已有主域名的具体值**（本方案在该域名下新增子域名，不申请新域名）
- [ ] 该主域名的 **DNS 托管位置**，以及**谁可以修改 DNS**
- [ ] DNS：新增 `api` 子域名解析，A 记录指向服务器公网 IP
- [ ] **独立 VPS / 服务器**：公网 IP、SSH 访问方式（建议仅密钥）、Linux（Debian/Ubuntu 优先）
- [ ] 中国大陆服务器：**主域名需已完成 ICP 备案**（子域名沿用主域名备案），否则 80/443 无法对外提供服务
- [ ] 网络：安全组/防火墙放行 `22`（建议限制来源）、`80`、`443`

## 2. 服务器初始化（一次性，在服务器上执行）

```bash
# 2.1 基础包
sudo apt-get update && sudo apt-get install -y ca-certificates curl

# 2.2 安装 Docker Engine + compose 插件
#     按 Docker 官方文档执行（https://docs.docker.com/engine/install/），
#     不要使用来源不明的安装脚本；装完确认：
sudo systemctl enable --now docker
docker version && docker compose version

# 2.3 部署目录（示例路径）
sudo mkdir -p /opt/bookkeeper && sudo chown "$USER":"$USER" /opt/bookkeeper
```

## 3. 部署最小骨架

```bash
# 3.1 获取代码（克隆仓库或上传本目录 + ../server/）
cd /opt/bookkeeper

# 3.2 填写环境变量（真实值只放服务器本机；勿提交 Git）
cd deploy
cp .env.example .env
chmod 600 .env
${EDITOR:-vi} .env        # DOMAIN 填 api.<已有主域名>；ACME_EMAIL 填证书通知邮箱

# 3.3 构建并启动
docker compose build
docker compose up -d
docker compose ps        # backend 应为 healthy，caddy 为 running

# 3.4 全链路验证（DNS → TCP → TLS → 跳转 → /health）
./health-check.sh "$(grep -E '^DOMAIN=' .env | cut -d= -f2)"
```

首次启动时 Caddy 会自动向 Let's Encrypt 申请证书（需 DNS 已解析、80/443 已放行）。

## 4. 日常操作

| 操作 | 命令 |
|---|---|
| 状态 | `docker compose ps` |
| 日志（容器） | `docker compose logs -f --tail=100 backend caddy` |
| 访问日志（文件） | `deploy/logs/caddy/access.log`（10 MiB × 5 轮转） |
| 更新发布 | `git pull && docker compose build && docker compose up -d` |
| 停止（保留数据卷） | `docker compose down` |
| 回滚 | 切换到上一个已验证 commit → `docker compose build && docker compose up -d`（卷不动） |

排障顺序与 `health-check.sh` 的五层一一对应：DNS → 网络/安全组 → 证书 → HTTP 跳转 → 后端响应。

## 5. 安全基线

- **SSH**：仅密钥登录；`PermitRootLogin prohibit-password`；建议修改默认端口或限制来源 IP。
- **防火墙**：只放行 `22`（限来源）、`80`、`443`；其余一律关闭。
- **Secret**：只放 `deploy/.env`（`chmod 600`）；不进 Git、不进镜像、不写日志。
  未来业务 Secret（Gateway Token / 第三方 Key）沿用同一规则。
- **容器**：backend 以非 root（uid 10001）运行；镜像使用固定版本；日志已配置轮转。
- **暴露面**：Caddyfile 当前只放行 `/health`，其他路径 404；
  未来放开业务路径前必须经 Owner 授权并单独评审。

## 6. 日志与监控（基础）

- 容器日志：Docker `json-file`（单文件 10 MiB × 5，防止无限增长）；
- 访问日志：Caddy 文件日志（`deploy/logs/caddy/`）；
- 健康检查：`GET /health` 返回 `{"status":"ok"}`，可被 Docker HEALTHCHECK、
  外部探针或 CI 直接复用；
- 三层定位：域名解析层（DNS）、代理层（Caddy 日志 / 状态码）、后端层（backend 日志）。

## 7. 备份与恢复

```bash
./backup.sh                                   # → backups/bookkeeper-infra-<时间戳>.tar.gz(+.sha256)
./restore.sh backups/<备份文件> --yes          # 恢复（覆盖前自动把现有配置存为 *.bak-<时间戳>）
docker compose up -d                          # 恢复后使配置生效
```

- 备份内容：部署配置（`.env` / `Caddyfile` / `docker-compose.yml`）+ Caddy 数据卷（证书、ACME 账户）；
- 备份含 `.env`：**立即复制到服务器之外**（异地/本机加密盘），不要提交 Git；
- 建议策略：变更前后各做一次 + 每周定期一次。

## 8. 数据库备选（本阶段未启用）

- 现状：**没有正式业务数据库**，compose 中不启用任何数据库服务；
- 建议方案（**待 Owner 确认后**再启用）：PostgreSQL 16，仅 Docker 内网可访问，独立数据卷，
  密码经 `deploy/.env` 注入；启用时同步加入：
  - `/health` 追加 DB connectivity 检查（可机器判读）；
  - 每日 `pg_dump` + 与 `backup.sh` 同目录存放；
  - 明确数据目录与持久化卷（`db_data`）。
- 示例片段（确认需要时再粘贴进 `docker-compose.yml`）：

```yaml
  db:
    image: postgres:16-alpine
    restart: unless-stopped
    environment:
      POSTGRES_DB: ${POSTGRES_DB:?}
      POSTGRES_USER: ${POSTGRES_USER:?}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:?}
    volumes:
      - db_data:/var/lib/postgresql/data
    networks: [web]          # 不映射端口：数据库不对公网暴露
```

## 9. 本阶段边界（明确不做）

- 只部署 `/health` 骨架，不放行任何业务 API（`/events`、`/parse`、`/candidate`、`/confirm` 等）；
- 不实现自动化记账（Notification / OCR / Dedup / Ledger 等仍为 PAUSED）；
- 不修改 Android / iOS / Web 业务代码与 UI。
