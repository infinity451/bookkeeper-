param(
    [string]$Root = 'D:\Learn\bookkeeper',
    [int]$CropX = 184,
    [int]$CropY = 240,
    [int]$CropSize = 1680
)

# Bookkeeper 品牌图标资源生成（可复跑、可审计；只用 Windows 自带 .NET System.Drawing，不新增项目依赖）
#
# 输入：项目根目录 bookkeeper.jpeg（用户最终选定品牌图标，2048x2048 JPEG）
# 输出：android/app/src/main/res 下的 Launcher Icon 资源 + 首页品牌图
#
# 处理口径（严格按用户裁决）：
#   1) 只裁掉展示稿留白（含右下角水印），不修改/重绘/修补 Logo 图形；
#   2) 底色保持原白底，不换成品牌色；
#   3) 白底是 Logo 的"负形"，因此把白色按亮度转成透明、墨色保留，
#      使"墨迹 + 白底"的合成结果与裁切图逐像素一致（脚本会打印最大像素差作为证据）。

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$sourceJpeg = Join-Path $Root 'bookkeeper.jpeg'
$resDir = Join-Path $Root 'android\app\src\main\res'
$auditDir = Join-Path $Root 'evidence\stage6-6.8\brand-icon'
New-Item -ItemType Directory -Force -Path $auditDir | Out-Null

function New-Graphics([System.Drawing.Bitmap]$bmp) {
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    return $g
}

function New-Canvas([int]$w, [int]$h) {
    return New-Object System.Drawing.Bitmap($w, $h, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
}

function Add-RoundedRect([System.Drawing.Drawing2D.GraphicsPath]$path, [int]$w, [int]$h, [int]$radius) {
    $d = $radius * 2
    $path.AddArc(0, 0, $d, $d, 180, 90)
    $path.AddArc($w - $d - 1, 0, $d, $d, 270, 90)
    $path.AddArc($w - $d - 1, $h - $d - 1, $d, $d, 0, 90)
    $path.AddArc(0, $h - $d - 1, $d, $d, 90, 90)
    $path.CloseFigure()
}

Write-Output '== 1. 裁切（去掉展示稿留白与水印） =='
$src = [System.Drawing.Bitmap]::FromFile($sourceJpeg)
$crop = New-Canvas $CropSize $CropSize
$gc = New-Graphics $crop
$gc.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceCopy
$dstRect = New-Object System.Drawing.Rectangle(0, 0, $CropSize, $CropSize)
$srcRect = New-Object System.Drawing.Rectangle($CropX, $CropY, $CropSize, $CropSize)
$gc.DrawImage($src, $dstRect, $srcRect, [System.Drawing.GraphicsUnit]::Pixel)
$gc.Dispose(); $src.Dispose()
$cropRetina = Join-Path $auditDir 'logo-crop-white.png'
$crop.Save($cropRetina, [System.Drawing.Imaging.ImageFormat]::Png)
Write-Output ("  裁切图: {0} ({1}x{2})" -f $cropRetina, $crop.Width, $crop.Height)

Write-Output '== 2. 白底转透明（保留墨色） =='
$base = 512
$cropSmall = New-Canvas $base $base
$gs = New-Graphics $cropSmall
$gs.Clear([System.Drawing.Color]::White)
$gs.DrawImage($crop, 0, 0, $base, $base)
$gs.Dispose()

$mark = New-Canvas $base $base
$kept = 0
for ($y = 0; $y -lt $base; $y++) {
    for ($x = 0; $x -lt $base; $x++) {
        $c = $cropSmall.GetPixel($x, $y)
        $lum = 0.2126 * $c.R + 0.7152 * $c.G + 0.0722 * $c.B
        $a = [int][Math]::Round(255.0 - $lum)
        if ($a -lt 12) { $a = 0 } else { $kept++ }
        $mark.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, 0, 0, 0))
    }
}
$markPath = Join-Path $auditDir 'logo-mark-alpha.png'
$mark.Save($markPath, [System.Drawing.Imaging.ImageFormat]::Png)
Write-Output ("  透明版: {0} (保留墨迹像素 {1})" -f $markPath, $kept)

$maxDiff = 0
$sumDiff = 0
$inkMaxDiff = 0
$inkSumDiff = 0
$inkCount = 0
for ($y = 0; $y -lt $base; $y++) {
    for ($x = 0; $x -lt $base; $x++) {
        $wp = $cropSmall.GetPixel($x, $y)
        $mk = $mark.GetPixel($x, $y)
        $alpha = $mk.A / 255.0
        $comp = [int][Math]::Round(255 * (1 - $alpha))
        foreach ($pair in @(@($wp.R, $comp), @($wp.G, $comp), @($wp.B, $comp))) {
            $d = [Math]::Abs($pair[0] - $pair[1])
            if ($d -gt $maxDiff) { $maxDiff = $d }
            $sumDiff += $d
            if ($alpha -gt 0.17) {
                if ($d -gt $inkMaxDiff) { $inkMaxDiff = $d }
                $inkSumDiff += $d
                $inkCount++
            }
        }
    }
}
Write-Output ("  合成校验（透明版叠白底 vs 裁切图）: maxDiff={0} avgDiff={1:F4}" -f $maxDiff, ($sumDiff / ($base * $base * 3)))
Write-Output ("  其中墨迹像素（非白底）: maxDiff={0} avgDiff={1:F4} 采样通道数={2}" -f $inkMaxDiff, ($inkSumDiff / [Math]::Max(1, $inkCount)), $inkCount)

function Export-Mark([System.Drawing.Bitmap]$canvas, [string]$path) {
    $canvas.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $canvas.Dispose()
}

function New-LegacySquare([int]$size, [double]$fraction, [string]$path) {
    $bmp = New-Canvas $size $size
    $g = New-Graphics $bmp
    $g.Clear([System.Drawing.Color]::White)
    $side = [int][Math]::Round($size * $fraction)
    $offset = [int](($size - $side) / 2)
    $g.DrawImage($mark, $offset, $offset, $side, $side)
    $g.Dispose()
    Export-Mark $bmp $path
}

function New-LegacyRound([int]$size, [double]$fraction, [string]$path) {
    $bmp = New-Canvas $size $size
    $g = New-Graphics $bmp
    $g.Clear([System.Drawing.Color]::Transparent)
    $brush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
    $g.FillEllipse($brush, 0, 0, $size - 1, $size - 1)
    $brush.Dispose()
    $side = [int][Math]::Round($size * $fraction)
    $offset = [int](($size - $side) / 2)
    $g.DrawImage($mark, $offset, $offset, $side, $side)
    $g.Dispose()
    Export-Mark $bmp $path
}

function New-AdaptiveForeground([int]$size, [double]$fraction, [string]$path) {
    $bmp = New-Canvas $size $size
    $g = New-Graphics $bmp
    $g.Clear([System.Drawing.Color]::Transparent)
    $side = [int][Math]::Round($size * $fraction)
    $offset = [int](($size - $side) / 2)
    $g.DrawImage($mark, $offset, $offset, $side, $side)
    $g.Dispose()
    Export-Mark $bmp $path
}

Write-Output '== 3. Launcher Icon（方形 / 圆形 / Adaptive 前景） =='
$densities = [ordered]@{ mdpi = 1.0; hdpi = 1.5; xhdpi = 2.0; xxhdpi = 3.0; xxxhdpi = 4.0 }
foreach ($name in $densities.Keys) {
    $d = $densities[$name]
    $dir = Join-Path $resDir ("mipmap-" + $name)
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $legacy = [int](48 * $d)
    $adaptive = [int](108 * $d)
    New-LegacySquare $legacy 0.88 (Join-Path $dir 'ic_launcher.png')
    New-LegacyRound $legacy 0.80 (Join-Path $dir 'ic_launcher_round.png')
    New-AdaptiveForeground $adaptive 0.66 (Join-Path $dir 'ic_launcher_foreground.png')
    Write-Output ("  mipmap-{0}: legacy {1}px, foreground {2}px" -f $name, $legacy, $adaptive)
}

Write-Output '== 4. App 内品牌图（首页品牌位，白色承托 + Logo） =='
$nodpiDir = Join-Path $resDir 'drawable-nodpi'
New-Item -ItemType Directory -Force -Path $nodpiDir | Out-Null
$plateSize = 128
$plate = New-Canvas $plateSize $plateSize
$gp = New-Graphics $plate
$gp.Clear([System.Drawing.Color]::Transparent)
$path2 = New-Object System.Drawing.Drawing2D.GraphicsPath
Add-RoundedRect $path2 $plateSize $plateSize 38
$brush2 = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
$gp.FillPath($brush2, $path2)
$brush2.Dispose(); $path2.Dispose()
$inner = [int][Math]::Round($plateSize * 0.78)
$innerOffset = [int](($plateSize - $inner) / 2)
$gp.DrawImage($mark, $innerOffset, $innerOffset, $inner, $inner)
$gp.Dispose()
Export-Mark $plate (Join-Path $nodpiDir 'ic_brand_mark.png')
Write-Output ("  drawable-nodpi/ic_brand_mark.png ({0}px)" -f $plateSize)

$mark.Dispose(); $crop.Dispose(); $cropSmall.Dispose()
Write-Output '完成。'
