#!/usr/bin/env bash
# Bookkeeper · 分层健康检查（DNS → TCP 443 → TLS → HTTP 跳转 → Backend /health）
#
# 目的：任何一层出问题都能立刻指出是「域名解析 / 网络 / 证书 / 反向代理 / 后端」哪一层。
#
# 用法：
#   ./health-check.sh api.example.com
#   DOMAIN=api.example.com ./health-check.sh
#
# 退出码：0 = 全部通过；非 0 = 在首个失败的层退出（并打印该层排查提示）。

set -uo pipefail

DOMAIN="${1:-${DOMAIN:-}}"
if [ -z "$DOMAIN" ]; then
	echo "用法: $0 <domain>   例: $0 api.example.com"
	exit 2
fi

step() { echo; echo "== $* =="; }
fail() { echo "FAIL[${1}] ${2}"; echo "排查提示：${3}"; exit 1; }

step "1/5 DNS 解析：$DOMAIN"
resolve_ips() {
	if command -v getent >/dev/null 2>&1; then
		getent ahostsv4 "$1" 2>/dev/null | awk '{print $1}' | sort -u
	elif command -v dig >/dev/null 2>&1; then
		dig +short A "$1" 2>/dev/null | grep -E '^[0-9]+\.'
	elif command -v host >/dev/null 2>&1; then
		host -t A "$1" 2>/dev/null | awk '/has address/{print $NF}'
	elif command -v python3 >/dev/null 2>&1 || command -v python >/dev/null 2>&1; then
		# 走系统解析栈（服务器上 python 几乎必然存在：后端本身即 Python）。
		# Windows 的 python3 可能是应用商店占位程序，因此逐个候选、无输出则继续尝试。
		for PY in python3 python; do
			command -v "$PY" >/dev/null 2>&1 || continue
			OUT="$("$PY" -c 'import socket,sys; print("\n".join(sorted({a[4][0] for a in socket.getaddrinfo(sys.argv[1], None, socket.AF_INET)})))' "$1" 2>/dev/null)"
			if [ -n "$OUT" ]; then
				echo "$OUT"
				return 0
			fi
		done
		echo ""
	else
		echo ""
	fi
}
IPS="$(resolve_ips "$DOMAIN")"
if [ -z "$IPS" ] && ! command -v getent >/dev/null 2>&1 && ! command -v dig >/dev/null 2>&1 \
	&& ! command -v host >/dev/null 2>&1 && ! command -v python3 >/dev/null 2>&1 \
	&& ! command -v python >/dev/null 2>&1; then
	echo "跳过：本机没有 getent / dig / host / python，无法验证 DNS 层"
elif [ -z "$IPS" ]; then
	fail "DNS" "无法解析 $DOMAIN" "检查 A 记录是否已指向服务器公网 IP、DNS 是否已生效（dig +short A $DOMAIN）"
else
	echo "解析结果："
	echo "$IPS" | sed 's/^/  - /'
fi

step "2/5 TCP 443 连通性"
if timeout 5 bash -c "exec 3<>/dev/tcp/$DOMAIN/443" 2>/dev/null; then
	echo "OK：$DOMAIN:443 可连接"
else
	fail "TCP" "$DOMAIN:443 不可连接" "检查服务器是否运行、安全组/防火墙是否放行 443、Caddy 是否已启动（docker compose ps）"
fi

step "3/5 TLS 证书"
if ! command -v openssl >/dev/null 2>&1; then
	echo "跳过：本机无 openssl（可选依赖）"
else
	CERT="$(echo | timeout 10 openssl s_client -servername "$DOMAIN" -connect "$DOMAIN:443" 2>/dev/null)"
	RC=$?
	if [ "$RC" -ne 0 ] || [ -z "$CERT" ]; then
		fail "TLS" "TLS 握手失败" "检查 Caddy 证书申请日志（docker compose logs caddy）"
	fi
	echo "$CERT" | openssl x509 -noout -subject -issuer -dates 2>/dev/null
	if ! echo "$CERT" | openssl x509 -noout -checkend 0 >/dev/null 2>&1; then
		fail "TLS" "证书已过期" "检查 Caddy 自动续期与 caddy_data 卷是否持久化"
	fi
	echo "OK：证书有效"
fi

step "4/5 HTTP → HTTPS 跳转"
REDIRECT="$(curl -sS -o /dev/null -w '%{http_code} %{redirect_url}' --max-time 10 "http://$DOMAIN/health" 2>&1)"
echo "  $REDIRECT"
case "$REDIRECT" in
	30*) echo "OK：HTTP 已跳转 HTTPS" ;;
	*) fail "REDIRECT" "HTTP 未按预期跳转（见上一行状态码）" "检查 Caddy 80 端口映射与 Caddyfile 配置" ;;
esac

step "5/5 Backend 响应：GET https://$DOMAIN/health"
if ! BODY="$(curl -fsS --max-time 10 "https://$DOMAIN/health" 2>&1)"; then
	fail "HTTP" "请求失败：$BODY" "检查反向代理与后端容器（docker compose ps / logs backend caddy）"
fi
echo "  $BODY"
if [ "$BODY" != '{"status":"ok"}' ]; then
	fail "BODY" "返回内容不是 {\"status\":\"ok\"}" "检查 backend 容器健康状态与代理路径"
fi

echo
echo "PASS：DNS → TCP → TLS → 跳转 → Backend 全链路正常"
