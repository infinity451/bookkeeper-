param([Parameter(Mandatory=$true)][string]$OutDir, [int]$Skip = 0, [int]$First = 8)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir -Force | Out-Null }
$code = 'const pg = penpotUtils.getPageByName("02 · Screens · Light + Dark"); const esc = s => String(s).replace(/[^\x20-\x7E]/g, ch => "\\u" + ch.charCodeAt(0).toString(16).padStart(4, "0")); const P = ["\u5bfc\u5165 / \u5bfc\u51fa","\u9690\u79c1\u4e0e\u5b89\u5168","\u8d26\u53f7 / \u4e2a\u4eba\u4fe1\u606f","\u4fe1\u606f\u9875 \u00b7","\u5b89\u5168\u9501"]; return pg.root.children.filter(c => c.type === "board" && P.some(p => c.name.indexOf(p) === 0)).map((c,i) => i + "||" + esc(c.name) + "||" + c.id);'
$a1 = @{ code = $code } | ConvertTo-Json -Compress
$t1 = Join-Path $env:TEMP 'penpot-p5b-ids.json'
[System.IO.File]::WriteAllText($t1, $a1, (New-Object System.Text.UTF8Encoding($false)))
$r1 = & (Join-Path $PSScriptRoot 'penpot.ps1') -Tool 'execute_code' -ArgsFile $t1 -Id 15000 2>&1 | Out-String
function Unescape([string]$s) { return [regex]::Replace($s, '\\+u([0-9a-fA-F]{4})', { param($m) [string][char][Convert]::ToInt32($m.Groups[1].Value, 16) }) }
$re = [regex]'(\d+)\|\|([^|]+)\|\|([0-9a-f\-]{36})'
$all = $re.Matches($r1)
Write-Output ("matched total = " + $all.Count)
$slice = $all | Select-Object -Skip $Skip -First $First
$i = 0; $ok = 0; $fail = 0
foreach ($m in $slice) {
  $i++
  $name = (Unescape $m.Groups[2].Value).Replace('/', [char]0xFF0F); $id = $m.Groups[3].Value
  $file = Join-Path $OutDir ($name + '.png')
  $good = $false
  for ($k = 1; $k -le 3; $k++) {
    $a2 = @{ shapeId = $id; format = 'png' } | ConvertTo-Json -Compress
    $t2 = Join-Path $env:TEMP 'penpot-p5b-exp.json'
    [System.IO.File]::WriteAllText($t2, $a2, (New-Object System.Text.UTF8Encoding($false)))
    $r2 = & (Join-Path $PSScriptRoot 'penpot.ps1') -Tool 'export_shape' -ArgsFile $t2 -Id (15100 + $Skip + $i * 7 + $k) -NewSession 2>&1 | Out-String
    $mm = [regex]::Match($r2, '"data":"([A-Za-z0-9+/=]+)"')
    if ($mm.Success) { [System.IO.File]::WriteAllBytes($file, [Convert]::FromBase64String($mm.Groups[1].Value)); $good = $true; break }
    Start-Sleep -Seconds 4
  }
  if ($good) { $ok++; Write-Output ("OK   " + $name) } else { $fail++; Write-Output ("FAIL " + $name) }
}
Write-Output ("chunk skip=$Skip first=$First -> OK=$ok FAIL=$fail")
