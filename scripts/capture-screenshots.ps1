#requires -Version 5.1
<#
.SYNOPSIS
    使用本机 Microsoft Edge 无头模式对运行中的 CHMSTS 实例做真实页面截图。

.DESCRIPTION
    截图保存在 artifacts/screenshots/。脚本会先访问页面取得真实业务编号
    （黄牛 ID、屠宰记录 ID、肉品批次编号），因此截图内容与数据库一致。
    每个 PNG 都做一次像素多样性检查，避免保存空白页。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\capture-screenshots.ps1
#>
param(
    [string]$Base = 'http://127.0.0.1:8080',
    [string]$EdgePath = 'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe',
    [string]$OutDir = (Join-Path (Split-Path -Parent $PSScriptRoot) 'artifacts\screenshots')
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path $EdgePath)) { throw "未找到 Edge：$EdgePath" }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$profile = Join-Path $env:TEMP ('chmsts-edge-profile-' + [guid]::NewGuid().ToString('N').Substring(0, 8))

Add-Type -AssemblyName System.Drawing

function Get-Page { param($Path) (Invoke-WebRequest -Uri "$Base$Path" -UseBasicParsing -TimeoutSec 30) }

function Capture {
    param([string]$Name, [string]$Path, [int]$Height = 1500)

    $file = Join-Path $OutDir ($Name + '.png')
    if (Test-Path $file) { Remove-Item $file -Force }
    $args = @(
        '--headless=new', '--no-sandbox', '--disable-gpu', '--disable-dev-shm-usage', '--virtual-time-budget=4000',
        '--hide-scrollbars', '--force-device-scale-factor=1',
        "--user-data-dir=$profile", "--window-size=1680,$Height",
        "--screenshot=$file", "$Base$Path"
    )
    $started = Get-Date
    $proc = Start-Process -FilePath $EdgePath -ArgumentList $args -PassThru -WindowStyle Hidden
    $null = $proc | Wait-Process -Timeout 45 -ErrorAction SilentlyContinue
    if (-not $proc.HasExited) { try { Stop-Process -Id $proc.Id -Force -ErrorAction Stop } catch { } }
    Get-Process msedge -ErrorAction SilentlyContinue |
        Where-Object { $_.StartTime -ge $started } | Stop-Process -Force -ErrorAction SilentlyContinue
    if (-not (Test-Path $file)) {
        Write-Host ("[FAIL] {0} 未生成截图（exit {1}）" -f $Name, $proc.ExitCode) -ForegroundColor Red
        return
    }
    $size = (Get-Item $file).Length
    # 像素多样性检查：避免保存空白/纯色页面
    $bmp = [System.Drawing.Bitmap]::FromFile($file)
    $colors = @{}
    for ($x = 0; $x -lt $bmp.Width; $x += 37) {
        for ($y = 0; $y -lt $bmp.Height; $y += 37) {
            $colors[$bmp.GetPixel($x, $y).ToArgb()] = 1
        }
    }
    $distinct = $colors.Count
    $w = $bmp.Width; $h = $bmp.Height
    $bmp.Dispose()
    $ok = ($size -gt 15000) -and ($distinct -gt 12)
    $tag = if ($ok) { 'PASS' } else { 'FAIL' }
    Write-Host ("[{0}] {1,-22} {2,-34} {3}x{4} {5} bytes, {6} 种取样色" -f $tag, $Name, $Path, $w, $h, $size, $distinct)
}

Write-Host '--- 采集真实业务编号 ---'
$cattlePage = Get-Page '/cattle'
$cattleId = [regex]::Match($cattlePage.Content, '/cattle/(\d+)').Groups[1].Value
$meatPage = Get-Page '/meat'
$batchNo = [regex]::Match($meatPage.Content, '(MB-\d{8}-\d{4})').Groups[1].Value
$slaughterId = [regex]::Match($meatPage.Content, '/slaughter/(\d+)').Groups[1].Value
Write-Host ("cattleId={0} slaughterId={1} batchNo={2}" -f $cattleId, $slaughterId, $batchNo)

Write-Host '--- 开始截图 ---'
Capture '01-dashboard'          '/'                      2400
Capture '02-cattle-list'        '/cattle'                1700
Capture '03-cattle-detail'      "/cattle/$cattleId"      2000
Capture '04-holding'            '/holding'               2100
Capture '05-slaughter-list'     '/slaughter'             1700
Capture '06-slaughter-detail'   "/slaughter/$slaughterId" 1500
Capture '07-meat-list'          '/meat'                  1700
Capture '08-delivery-overdue'   '/delivery?filter=overdue' 1500
Capture '09-trace-result'       "/trace?keyword=$batchNo" 1900
Capture '10-demo'               '/demo'                  2100

Remove-Item $profile -Recurse -Force -ErrorAction SilentlyContinue
Write-Host '--- 截图完成 ---'
Get-ChildItem $OutDir -Filter *.png | Sort-Object Name | Select-Object Name, Length | Format-Table -AutoSize
