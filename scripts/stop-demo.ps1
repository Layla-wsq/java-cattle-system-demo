#requires -Version 5.1
<#
.SYNOPSIS
    停止正在运行的 CHMSTS 实例（释放 target\ 与 data\db\ 的文件占用）。

.DESCRIPTION
    识别顺序：
      1) logs\app.pid 中记录且命令行匹配本项目 jar 的进程；
      2) 兜底扫描命令行包含 chmsts-0.1.0-SNAPSHOT.jar 的 java 进程。
    不会误杀其他 Java 程序。停止后会等待进程退出并确认端口释放。

    说明：PowerShell 的 Stop-Process 是强制结束（TerminateProcess），
    H2 的 MVStore 具备崩溃恢复能力，下次启动会自动回放并正常打开数据库。
    如果对数据特别谨慎，可先在「Demo 数据管理」页导出，或运行：
        powershell -File scripts\reset-demo.ps1

.PARAMETER Port
    用于确认端口是否释放，默认 8080。

.PARAMETER Force
    15 秒内未退出时强制结束。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\stop-demo.ps1
#>
param(
    [int]$Port = 8080,
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$pidFile = Join-Path $root 'logs\app.pid'
$jarName = 'chmsts-0.1.0-SNAPSHOT.jar'

function Test-PortBusy {
    param([int]$P)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $client.Connect('127.0.0.1', $P)
        return $true
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

function Get-OurProcesses {
    $found = @()

    if (Test-Path $pidFile) {
        $raw = (Get-Content $pidFile -Raw -ErrorAction SilentlyContinue)
        if ($raw) { $raw = $raw.Trim() }
        if ($raw -match '^\d+$') {
            $proc = Get-CimInstance Win32_Process -Filter "ProcessId = $raw" -ErrorAction SilentlyContinue
            if ($proc -and $proc.Name -eq 'java.exe' -and $proc.CommandLine -like "*$jarName*") {
                $found += $proc
            }
        }
    }

    Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" -ErrorAction SilentlyContinue |
        Where-Object { $_.CommandLine -and $_.CommandLine -like "*$jarName*" } |
        ForEach-Object {
            if (-not ($found | Where-Object { $_.ProcessId -eq $PSItem.ProcessId })) { $found += $_ }
        }

    return $found
}

# ---------------------------------------------------------------- 主流程

$targets = @(Get-OurProcesses)

if ($targets.Count -eq 0) {
    if (Test-PortBusy $Port) {
        $owner = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
            Select-Object -First 1
        Write-Host ("端口 {0} 仍被占用，但占用者不是本项目实例（PID {1}）。" -f $Port, $owner.OwningProcess) -ForegroundColor Yellow
        Write-Host '请用「任务管理器」或以下命令确认：'
        Write-Host ("    Get-NetTCPConnection -LocalPort {0} -State Listen" -f $Port)
    } else {
        Write-Host '没有正在运行的 CHMSTS 实例，目录未被占用。' -ForegroundColor Green
    }
    Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
    exit 0
}

foreach ($target in $targets) {
    $procId = [int]$target.ProcessId
    Write-Host ("正在停止 CHMSTS（PID {0}）…" -f $procId) -ForegroundColor Cyan
    try {
        Stop-Process -Id $procId -ErrorAction Stop
    } catch {
        Write-Host ("无法结束 PID {0}：{1}" -f $procId, $_.Exception.Message) -ForegroundColor Yellow
    }

    $deadline = (Get-Date).AddSeconds(15)
    while ((Get-Date) -lt $deadline) {
        if (-not (Get-Process -Id $procId -ErrorAction SilentlyContinue)) { break }
        Start-Sleep -Milliseconds 300
    }

    if (Get-Process -Id $procId -ErrorAction SilentlyContinue) {
        if ($Force) {
            Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
            Start-Sleep -Seconds 2
            Write-Host ("已强制结束 PID {0}。" -f $procId) -ForegroundColor Yellow
        } else {
            Write-Host ("PID {0} 在 15 秒内未退出，可加 -Force 重试。" -f $procId) -ForegroundColor Red
            exit 1
        }
    } else {
        Write-Host ("PID {0} 已退出。" -f $procId) -ForegroundColor Green
    }
}

# ---------------------------------------------------------------- 收尾校验

Start-Sleep -Milliseconds 500
$stillBusy = Test-PortBusy $Port
if ($stillBusy) {
    Write-Host ("提示：端口 {0} 仍处于监听状态，可能有其他进程。" -f $Port) -ForegroundColor Yellow
} else {
    Write-Host ("端口 {0} 已释放。" -f $Port) -ForegroundColor Green
}

$jarPath = Join-Path $root 'target\chmsts-0.1.0-SNAPSHOT.jar'
if (Test-Path $jarPath) {
    try {
        $fs = [System.IO.File]::Open($jarPath, 'Open', 'Read', 'None')
        $fs.Close()
        Write-Host 'target 目录已解除占用（可重新构建 / 移动 / 删除）。' -ForegroundColor Green
    } catch {
        Write-Host 'target 目录仍被其他进程占用（可能不是本项目的 java 进程）。' -ForegroundColor Yellow
    }
}

Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
Write-Host '已停止。下次使用请双击 启动CHMSTS.bat。'
