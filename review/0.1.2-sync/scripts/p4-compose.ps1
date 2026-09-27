param([Parameter(Mandatory=$true)][string]$FileList, [Parameter(Mandatory=$true)][string]$OutFile, [int]$Cols = 5, [double]$Scale = 0.55)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$imgs = @()
foreach ($f in ($FileList -split '\|')) { if (Test-Path $f) { $imgs += [System.Drawing.Image]::FromFile($f) } else { Write-Output "MISSING $f" } }
$cw = [int](390 * $Scale); $ch = [int](784 * $Scale)
$rows = [Math]::Ceiling($imgs.Count / $Cols)
$bmp = New-Object System.Drawing.Bitmap ($Cols * $cw), ($rows * $ch)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.InterpolationMode = 'HighQualityBicubic'
$g.Clear([System.Drawing.Color]::FromArgb(60,60,60))
$i = 0
foreach ($img in $imgs) {
  $r = [Math]::Floor($i / $Cols); $c = $i % $Cols
  $rect = New-Object System.Drawing.Rectangle ($c * $cw), ($r * $ch), $cw, $ch
  $g.DrawImage($img, $rect)
  $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(200,200,200)), 1
  $g.DrawRectangle($pen, $rect)
  $i++
}
$g.Dispose()
$bmp.Save($OutFile, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
foreach ($img in $imgs) { $img.Dispose() }
Write-Output "SAVED $OutFile ($($imgs.Count) boards, ${Cols}x${rows})"
