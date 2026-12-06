#requires -Version 5.1
<#
.SYNOPSIS
    CHMSTS 快捷方式工具：创建桌面快捷方式 / 安装或取消开机自启 / 打开项目目录。

.DESCRIPTION
    目标程序统一为一键启动脚本 启动CHMSTS.bat。
    图标由 src/main/resources/static/img/logo.svg 用 Microsoft Edge 无头渲染后
    包装成 PNG 格式的 .ico（Windows Vista 及以上原生支持）。

.PARAMETER Action
    menu（默认，交互式菜单）/ desktop / startup / remove / open。

.PARAMETER Destination
    仅用于调试：指定快捷方式输出目录，默认使用真实的桌面或启动目录。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\shortcut-menu.ps1
    powershell -ExecutionPolicy Bypass -File scripts\shortcut-menu.ps1 -Action desktop
#>
param(
    [ValidateSet('menu', 'desktop', 'startup', 'remove', 'open')]
    [string]$Action = 'menu',
    [string]$Destination = ''
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$batPath = Join-Path $root '启动CHMSTS.bat'
$svgPath = Join-Path $root 'src\main\resources\static\img\logo.svg'
$icoPath = Join-Path $root 'artifacts\brand\chmsts.ico'
$edgeCandidates = @(
    'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe',
    'C:\Program Files\Microsoft\Edge\Application\msedge.exe'
)

function Write-Head($text) { Write-Host $text -ForegroundColor Cyan }
function Write-Ok($text) { Write-Host $text -ForegroundColor Green }
function Write-Note($text) { Write-Host $text -ForegroundColor Yellow }

# ---------------------------------------------------------------- 图标

function New-IcoFromPng {
    param([string]$PngPath, [string]$IcoPath)

    $png = [System.IO.File]::ReadAllBytes($PngPath)
    $dir = Split-Path -Parent $IcoPath
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }

    $fs = [System.IO.File]::Open($IcoPath, [System.IO.FileMode]::Create)
    $bw = New-Object System.IO.BinaryWriter($fs)
    try {
        $bw.Write([UInt16]0)          # reserved
        $bw.Write([UInt16]1)          # type = 1 (icon)
        $bw.Write([UInt16]1)          # image count
        $bw.Write([Byte]0)            # width  (0 = 256)
        $bw.Write([Byte]0)            # height (0 = 256)
        $bw.Write([Byte]0)            # palette size
        $bw.Write([Byte]0)            # reserved
        $bw.Write([UInt16]1)          # color planes
        $bw.Write([UInt16]32)         # bits per pixel
        $bw.Write([UInt32]$png.Length)
        $bw.Write([UInt32]22)         # payload offset
        $bw.Write($png)
    } finally {
        $bw.Close()
        $fs.Close()
    }
}

function Ensure-Icon {
    if (Test-Path $icoPath) { return $icoPath }
    if (-not (Test-Path $svgPath)) { return $null }

    $edge = $edgeCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
    if (-not $edge) {
        Write-Note '未找到 Microsoft Edge，快捷方式将使用系统默认图标。'
        return $null
    }

    $tempDir = Join-Path $env:TEMP ('chmsts-icon-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
    New-Item -ItemType Directory -Force -Path $tempDir | Out-Null
    $pngPath = Join-Path $tempDir 'icon256.png'

    try {
        # SVG 必须用绝对 file:// URI：HTML 放在临时目录，相对路径会指向临时目录而不是项目根
        $svgUri = 'file:///' + ($svgPath -replace '\\', '/')
        $html = '<!DOCTYPE html><html><head><meta charset="utf-8"><style>' +
                'html,body{margin:0;padding:0;background:#1b2026;overflow:hidden}' +
                'img{display:block;width:256px;height:256px;object-fit:contain}' +
                '</style></head><body><img src="' + $svgUri + '"></body></html>'
        $htmlFile = Join-Path $tempDir 'icon.html'
        Set-Content -Path $htmlFile -Value $html -Encoding UTF8

        $pageUri = 'file:///' + ($htmlFile -replace '\\', '/')
        $edgeArgs = @(
            '--headless=new', '--no-sandbox', '--disable-gpu', '--hide-scrollbars',
            ('--user-data-dir=' + (Join-Path $tempDir 'profile')),
            '--window-size=256,256', '--virtual-time-budget=3000',
            ('--screenshot=' + $pngPath), $pageUri
        )
        $proc = Start-Process -FilePath $edge -ArgumentList $edgeArgs -PassThru -WindowStyle Hidden
        $null = $proc | Wait-Process -Timeout 45 -ErrorAction SilentlyContinue
        if (-not $proc.HasExited) { Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue }

        if (-not (Test-Path $pngPath)) {
            Write-Note '图标渲染失败，快捷方式将使用系统默认图标。'
            return $null
        }
        New-IcoFromPng -PngPath $pngPath -IcoPath $icoPath
        return $icoPath
    } finally {
        Remove-Item $tempDir -Recurse -Force -ErrorAction SilentlyContinue
        Get-Process msedge -ErrorAction SilentlyContinue |
            Where-Object { $_.StartTime -ge (Get-Date).AddMinutes(-2) } |
            Stop-Process -Force -ErrorAction SilentlyContinue
    }
}

# ---------------------------------------------------------------- 快捷方式

function New-Shortcut {
    param([string]$LinkPath, [string]$Description)

    if (-not (Test-Path $batPath)) { throw "未找到一键启动脚本：$batPath" }

    $parent = Split-Path -Parent $LinkPath
    if (-not (Test-Path $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
    if (Test-Path $LinkPath) { Remove-Item $LinkPath -Force }

    $shell = New-Object -ComObject WScript.Shell
    $shortcut = $shell.CreateShortcut($LinkPath)
    $shortcut.TargetPath = $batPath
    $shortcut.WorkingDirectory = $root
    $shortcut.WindowStyle = 7          # 最小化启动，避免控制台窗口挡住桌面
    $shortcut.Description = $Description
    $icon = Ensure-Icon
    if ($icon) { $shortcut.IconLocation = "$icon,0" }
    $shortcut.Save()
    return $LinkPath
}

function Get-DesktopDir {
    if ($Destination) { return $Destination }
    return [Environment]::GetFolderPath('Desktop')
}

function Get-StartupDir {
    if ($Destination) { return $Destination }
    return [Environment]::GetFolderPath('Startup')
}

function Install-Desktop {
    $link = New-Shortcut -LinkPath (Join-Path (Get-DesktopDir) '黄牛蓄养与屠宰溯源系统.lnk') `
        -Description '黄牛蓄养管理与屠宰溯源系统 V0.1 Demo'
    Write-Ok ('已创建桌面快捷方式：' + $link)
    Write-Host '双击即可启动，完成后会自动打开 http://127.0.0.1:8080'
}

function Install-Startup {
    $link = New-Shortcut -LinkPath (Join-Path (Get-StartupDir) 'CHMSTS-Demo.lnk') `
        -Description '登录 Windows 后自动启动 CHMSTS 演示系统'
    Write-Ok ('已安装开机自启：' + $link)
    Write-Host '下次登录 Windows 会自动启动服务并打开浏览器。'
    Write-Host '取消自启：运行 快捷方式设置.bat 选择第 3 项。'
}

function Remove-Startup {
    $link = Join-Path (Get-StartupDir) 'CHMSTS-Demo.lnk'
    if (Test-Path $link) {
        Remove-Item $link -Force
        Write-Ok ('已取消开机自启：' + $link)
    } else {
        Write-Note '当前没有安装开机自启，无需取消。'
    }
}

function Stop-Running {
    $stopScript = Join-Path $PSScriptRoot 'stop-demo.ps1'
    if (Test-Path $stopScript) {
        & $stopScript
    } else {
        Write-Note '未找到 scripts\stop-demo.ps1'
    }
}

function Open-Folder {
    Start-Process explorer.exe $root
    Write-Ok ('已打开项目目录：' + $root)
}

# ---------------------------------------------------------------- 入口

function Show-Menu {
    while ($true) {
        Write-Host ''
        Write-Head '===== CHMSTS 快捷方式与启动设置 ====='
        Write-Host ('项目目录：' + $root)
        Write-Host '  1) 创建桌面快捷方式'
        Write-Host '  2) 安装开机自启（登录 Windows 后自动运行）'
        Write-Host '  3) 取消开机自启'
        Write-Host '  4) 打开项目文件夹'
        Write-Host '  5) 停止正在运行的实例'
        Write-Host '  0) 退出'
        $choice = Read-Host '请选择'
        switch ($choice) {
            '1' { Install-Desktop }
            '2' { Install-Startup }
            '3' { Remove-Startup }
            '4' { Open-Folder }
            '5' { Stop-Running }
            '0' { return }
            default { Write-Note '请输入 0—4 之间的序号。' }
        }
    }
}

switch ($Action) {
    'desktop' { Install-Desktop }
    'startup' { Install-Startup }
    'remove' { Remove-Startup }
    'open' { Open-Folder }
    default { Show-Menu }
}
