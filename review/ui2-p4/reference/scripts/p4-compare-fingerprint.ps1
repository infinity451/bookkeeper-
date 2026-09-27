param([Parameter(Mandatory=$true)][string]$CurFile)
$ErrorActionPreference = 'Stop'
$basePath = 'D:\Learn\bookkeeper\review\ui2-p3\evidence\PENPOT-BOARD-TEXT-FINGERPRINTS.json'
$base = [System.IO.File]::ReadAllText($basePath, [System.Text.Encoding]::UTF8) | ConvertFrom-Json
$raw = [System.IO.File]::ReadAllText($CurFile, [System.Text.Encoding]::UTF8)
$start = $raw.IndexOf('{"result"')
$outer = $raw.Substring($start) | ConvertFrom-Json
$innerText = $outer.result.content[0].text
$cur = ($innerText | ConvertFrom-Json).result.boards

function Dec([string]$s) { return [regex]::Replace($s, '\\u([0-9a-fA-F]{4})', { param($m) [string][char][int]("0x" + $m.Groups[1].Value) }) }
function UnMojibake([string]$s) {
  $bytes = [System.Text.Encoding]::GetEncoding(28591).GetBytes($s)
  return [System.Text.Encoding]::UTF8.GetString($bytes)
}
$map = @{}
foreach ($b in $base.boards) { $map[(UnMojibake $b.name)] = $b }

$changed = 0; $same = 0; $unknown = 0
foreach ($c in $cur) {
  $n = Dec $c.name
  $b = $map[$n]
  if ($null -eq $b) { $unknown++; Write-Output ("NOTFOUND`t{0}" -f $n); continue }
  $bTxt = [int]$b.textObjects; $cTxt = [int]$c.textObjects
  $bFp = [string]$b.textFnv; $cFp = [string]$c.textFnv
  $isSame = ($bTxt -eq $cTxt) -and ($bFp -eq $cFp)
  if ($isSame) { $same++ } else { $changed++ }
  Write-Output ("{0}`t{1}`ttext {2}->{3}`tfp {4}->{5}" -f $(if ($isSame) { 'SAME   ' } else { 'CHANGED' }), $n, $bTxt, $cTxt, $bFp, $cFp)
}
Write-Output ("--- total: same={0} changed={1} notfound={2} (current boards={3}, baseline boards={4})" -f $same, $changed, $unknown, $cur.Count, $base.boards.Count)
