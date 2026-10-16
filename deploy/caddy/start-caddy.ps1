# Bookkeeper · Caddy 启动脚本（前台运行；Ctrl+C 停止）
#
# 用法：
#   .\start-caddy.ps1 -SiteRoot C:\bookkeeper-site                 # 默认跑 staging（127.0.0.1:8899）
#   .\start-caddy.ps1 -SiteRoot C:\bookkeeper-site -Config Caddyfile.production
#
# 说明：
#   - 启动前强制校验站点根目录存在、配置可通过 caddy validate；
#   - 不修改任何仓库文件、不注册服务、不改防火墙（生产切换另行决策）。
param(
    [Parameter(Mandatory = $true)][string]$SiteRoot,
    [string]$Config = 'Caddyfile.staging',
    [string]$Caddy = 'caddy'
)

$ErrorActionPreference = 'Stop'
$configPath = Join-Path $PSScriptRoot $Config

if (-not (Test-Path -LiteralPath $SiteRoot -PathType Container)) {
    throw "站点根目录不存在：$SiteRoot"
}
if (-not (Test-Path -LiteralPath $configPath -PathType Leaf)) {
    throw "配置文件不存在：$configPath"
}

$env:BOOKKEEPER_SITE_ROOT = $SiteRoot
if (-not $env:BOOKKEEPER_API_UPSTREAM) { $env:BOOKKEEPER_API_UPSTREAM = '127.0.0.1:8001' }

Write-Host "站点根目录 : $SiteRoot"
Write-Host "配置文件   : $configPath"
Write-Host "后端上游   : $env:BOOKKEEPER_API_UPSTREAM"

& $Caddy validate --config $configPath --adapter caddyfile
if ($LASTEXITCODE -ne 0) { throw 'caddy validate 失败，已中止启动' }

& $Caddy run --config $configPath --adapter caddyfile
