param([Parameter(Mandatory=$true)][string]$File, [string]$Mode = "all")

$raw = Get-Content -Path $File -Raw -Encoding UTF8
$start = $raw.IndexOf('{"result"')
if ($start -lt 0) { $start = $raw.IndexOf('{'); }
$outer = $raw.Substring($start) | ConvertFrom-Json
$innerText = $outer.result.content[0].text
$inner = $innerText | ConvertFrom-Json
$R = $inner.result

$out = New-Object System.Collections.Generic.List[string]

function Dec([string]$s) {
  if ($null -eq $s) { return "" }
  return [regex]::Replace($s, '\\u([0-9a-fA-F]{4})', { param($m) [string][char][int]("0x" + $m.Groups[1].Value) })
}

if ($R.boards) {
  $out.Add("=== BOARDS ($($R.boards.Count)) ===")
  foreach ($b in $R.boards) { $out.Add((Dec $b)) }
}
if ($R.components) {
  $out.Add("")
  $out.Add("=== COMPONENTS ($($R.components.Count)) ===")
  foreach ($c in $R.components) { $out.Add((Dec $c)) }
}
if ($R.typographies) {
  $out.Add("")
  $out.Add("=== TYPOGRAPHIES ($($R.typographies.Count)) ===")
  foreach ($t in $R.typographies) { $out.Add((Dec $t)) }
}
if ($R.tokenSets) {
  $out.Add("")
  $out.Add("=== TOKEN SETS ===")
  foreach ($s in $R.tokenSets) {
    $out.Add("[SET] $(Dec $s.name) active=$($s.active) n=$($s.tokens.Count)")
    foreach ($t in $s.tokens) { $out.Add("   $(Dec $t)") }
  }
}
if ($R.boardTrees) {
  foreach ($t in $R.boardTrees) {
    $out.Add("")
    $out.Add("=== TREE: $(Dec $t.board)  clip=$($t.clip)  n=$($t.count) ===")
    foreach ($r in $t.rows) {
      $pad = "  " * [int]$r.d
      $line = "$pad$($r.t) | $(Dec $r.n) | $($r.x),$($r.y) $($r.w)x$($r.h)"
      if ($r.fill) { $line += " | fill=$($r.fill)" }
      if ($r.txt) { $line += " | '$(Dec $r.txt)'" }
      $out.Add($line)
    }
  }
}

function Fmt($obj, [int]$indent, [string]$key) {
  $pad = "  " * $indent
  if ($null -eq $obj) { return @("$pad$(Dec $key) = <null>") }
  if ($obj -is [string] -or $obj -is [int] -or $obj -is [long] -or $obj -is [double] -or $obj -is [bool]) { return @("$pad$(Dec $key) = $obj") }
  if ($obj -is [System.Collections.IEnumerable] -and -not ($obj -is [string])) {
    $lines = @("$pad$(Dec $key):")
    foreach ($item in $obj) { $lines += Fmt $item ($indent + 1) "" }
    return $lines
  }
  $lines = @()
  if ($key -ne "") { $lines += "$pad$(Dec $key):" }
  foreach ($p in $obj.PSObject.Properties) {
    $lines += Fmt $p.Value ($indent + 1) $p.Name
  }
  return $lines
}

$handled = @('boards','components','typographies','tokenSets','boardTrees')
$other = $R.PSObject.Properties | Where-Object { $handled -notcontains $_.Name }
foreach ($p in $other) {
  $out.Add("")
  $out.Add("=== $($p.Name) ===")
  foreach ($line in (Fmt $p.Value 0 "")) { if ($line -ne "") { $out.Add($line) } }
}
$out -join "`n"
