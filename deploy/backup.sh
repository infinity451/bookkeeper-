#!/usr/bin/env bash
# Bookkeeper · 基础设施配置与数据卷备份（基础版）
#
# 备份内容：
#   1) 部署配置：deploy/.env、deploy/Caddyfile、deploy/docker-compose.yml
#   2) Docker 数据卷：<project>_caddy_data（含 TLS 证书 / ACME 账户）、<project>_caddy_config
#
# 输出：deploy/backups/bookkeeper-infra-<时间戳>.tar.gz（+ .sha256）
# 用法：在 deploy/ 目录下执行  ./backup.sh
#
# 说明：
# - 本阶段没有业务数据库；如未来启用 PostgreSQL，另行执行 pg_dump 并把 dump 放入同一
#   backups/ 目录（步骤见 deploy/README.md「数据库备选」）。
# - 备份文件包含 .env（可能含未来 Secret）：建议立即复制到服务器之外，勿提交 Git。

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

PROJECT_NAME="${COMPOSE_PROJECT_NAME:-bookkeeper}"
BACKUP_DIR="$SCRIPT_DIR/backups"
STAMP="$(date +%Y%m%d-%H%M%S)"
TMP_DIR="$(mktemp -d)"
WORK_NAME="bookkeeper-infra-$STAMP"
WORK="$TMP_DIR/$WORK_NAME"

cleanup() { rm -rf "$TMP_DIR"; }
trap cleanup EXIT

mkdir -p "$WORK/config" "$WORK/volumes" "$BACKUP_DIR"

echo "[1/3] 收集部署配置 ..."
for f in .env Caddyfile docker-compose.yml; do
	if [ -f "$SCRIPT_DIR/$f" ]; then
		cp -p "$SCRIPT_DIR/$f" "$WORK/config/$f"
		echo "  - $f"
	else
		echo "  - $f（不存在，跳过）"
	fi
done

echo "[2/3] 导出 Docker 数据卷 ..."
for vol in "${PROJECT_NAME}_caddy_data" "${PROJECT_NAME}_caddy_config"; do
	if docker volume inspect "$vol" >/dev/null 2>&1; then
		docker run --rm -v "$vol":/from:ro -v "$WORK/volumes":/to alpine \
			sh -c "mkdir -p /to/$vol && cp -a /from/. /to/$vol/"
		echo "  - $vol"
	else
		echo "  - $vol（不存在，跳过）"
	fi
done

echo "[3/3] 打包与校验 ..."
tar -czf "$BACKUP_DIR/$WORK_NAME.tar.gz" -C "$TMP_DIR" "$WORK_NAME"
(
	cd "$BACKUP_DIR"
	sha256sum "$WORK_NAME.tar.gz" > "$WORK_NAME.tar.gz.sha256"
)
echo "完成：$BACKUP_DIR/$WORK_NAME.tar.gz"
echo "建议：保留最近 N 份并复制到服务器之外；恢复步骤见 deploy/README.md / restore.sh"
