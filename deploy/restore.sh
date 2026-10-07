#!/usr/bin/env bash
# Bookkeeper · 从备份恢复（部署配置 + Caddy 数据卷）
#
# 用法：
#   ./restore.sh backups/bookkeeper-infra-YYYYmmdd-HHMMSS.tar.gz [--yes]
#
# 行为：
#   1) 覆盖部署配置：.env / Caddyfile / docker-compose.yml
#      （覆盖前先把现有文件另存为 <文件名>.bak-<时间戳>）
#   2) 覆盖 Docker 卷：<project>_caddy_data / <project>_caddy_config
#   3) 结束后需手动执行 `docker compose up -d` 使配置生效
#
# 安全：
#   - 不带 --yes 时先打印内容预览并要求交互确认；
#   - 只覆盖备份中包含的条目；不会删除 backups/ 里的备份文件。

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

ARCHIVE="${1:-}"
CONFIRM="no"
for arg in "$@"; do
	if [ "$arg" = "--yes" ]; then CONFIRM="yes"; fi
done

if [ -z "$ARCHIVE" ] || [ ! -f "$ARCHIVE" ]; then
	echo "用法: $0 <备份文件.tar.gz> [--yes]"
	echo "  例: $0 backups/bookkeeper-infra-20261007-120000.tar.gz"
	exit 2
fi

PROJECT_NAME="${COMPOSE_PROJECT_NAME:-bookkeeper}"
STAMP="$(date +%Y%m%d-%H%M%S)"
TMP_DIR="$(mktemp -d)"
cleanup() { rm -rf "$TMP_DIR"; }
trap cleanup EXIT

echo "备份文件：$ARCHIVE"
echo "内容预览（最多 40 行）："
tar -tzf "$ARCHIVE" | sed -n '1,40p' | sed 's/^/  /'
echo

if [ "$CONFIRM" != "yes" ]; then
	read -r -p "确认执行恢复？(yes/no) " ans
	if [ "$ans" != "yes" ]; then
		echo "已取消（未做任何改动）"
		exit 1
	fi
fi

tar -xzf "$ARCHIVE" -C "$TMP_DIR"
SRC="$(find "$TMP_DIR" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
if [ -z "$SRC" ]; then
	echo "备份内容结构无法识别（缺少顶层目录）"
	exit 1
fi

echo "[1/2] 恢复部署配置 ..."
for f in .env Caddyfile docker-compose.yml; do
	if [ -f "$SRC/config/$f" ]; then
		if [ -f "$SCRIPT_DIR/$f" ]; then
			cp -p "$SCRIPT_DIR/$f" "$SCRIPT_DIR/$f.bak-$STAMP"
		fi
		cp -p "$SRC/config/$f" "$SCRIPT_DIR/$f"
		echo "  - $f 已恢复"
	fi
done

echo "[2/2] 恢复 Docker 数据卷 ..."
for vol_dir in "$SRC"/volumes/*/; do
	if [ ! -d "$vol_dir" ]; then continue; fi
	vol="$(basename "$vol_dir")"
	docker volume create "$vol" >/dev/null
	docker run --rm -v "$vol":/to -v "$vol_dir":/from:ro alpine \
		sh -c 'find /to -mindepth 1 -delete 2>/dev/null; cp -a /from/. /to/'
	echo "  - $vol 已恢复"
done

echo
echo "完成。请执行：docker compose up -d && ./health-check.sh \"\$DOMAIN\""
