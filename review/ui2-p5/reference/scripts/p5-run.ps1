param(
  [Parameter(Mandatory=$true)][string]$File,
  [Parameter(Mandatory=$false)][int]$Id = 12000,
  [switch]$Reuse
)
$ErrorActionPreference = 'Stop'
$common = Get-Content -Path (Join-Path $PSScriptRoot 'js\_common.js') -Raw -Encoding UTF8
$p5h = Get-Content -Path (Join-Path $PSScriptRoot 'js\p5-helpers.js') -Raw -Encoding UTF8
$body = Get-Content -Path $File -Raw -Encoding UTF8
$code = $common + "`n" + $p5h + "`n" + $body
$args = @{ code = $code } | ConvertTo-Json -Depth 5 -Compress
$tmp = Join-Path $env:TEMP 'penpot-p5-args.json'
[System.IO.File]::WriteAllText($tmp, $args, (New-Object System.Text.UTF8Encoding($false)))
$maxAttempts = 5
for ($attempt = 1; $attempt -le $maxAttempts; $attempt++) {
  Start-Sleep -Seconds ([Math]::Min(6 * $attempt, 20))
  if ($Reuse) { $r = & (Join-Path $PSScriptRoot 'penpot.ps1') -Tool 'execute_code' -ArgsFile $tmp -Id ($Id + $attempt - 1) -NewSession 2>&1 | Out-String }
  else { $r = & (Join-Path $PSScriptRoot 'penpot.ps1') -Tool 'execute_code' -ArgsFile $tmp -Id ($Id + $attempt - 1) 2>&1 | Out-String }
  if ($r -match 'suspended by the browser' -or $r -match 'No Penpot instance connected') {
    Write-Output ("[attempt $attempt/$maxAttempts] not ready")
    continue
  }
  Write-Output $r
  break
}
