#requires -Version 5.1
<#
.SYNOPSIS
    重置 CHMSTS 的 Demo 合成数据。

.DESCRIPTION
    调用运行中实例的 /demo/reset 接口：清空全部业务数据并重新生成。
    仅用于演示环境。默认种子 42、黄牛 100 头，与任务书要求一致。

.PARAMETER Seed
    随机种子，默认 42（相同种子得到相同数据集）。

.PARAMETER Count
    黄牛数量，默认 100。

.PARAMETER Force
    跳过交互确认。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\reset-demo.ps1
    powershell -ExecutionPolicy Bypass -File scripts\reset-demo.ps1 -Seed 2026 -Count 120 -Force
#>
param(
    [long]$Seed = 42,
    [int]$Count = 100,
    [string]$Base = 'http://127.0.0.1:8080',
    [switch]$Force
)

$ErrorActionPreference = 'Stop'

try {
    $probe = Invoke-WebRequest -Uri "$Base/" -UseBasicParsing -TimeoutSec 5
    if ($probe.StatusCode -ne 200) { throw '实例未就绪' }
} catch {
    Write-Host ("未检测到运行中的实例（{0}）。请先执行 scripts\start-demo.ps1" -f $Base) -ForegroundColor Red
    exit 1
}

if (-not $Force) {
    $answer = Read-Host ("将清空全部业务数据并重新生成 {0} 头黄牛（种子 {1}）。输入 RESET 继续" -f $Count, $Seed)
    if ($answer -ne 'RESET') {
        Write-Host '已取消。'
        exit 0
    }
}

$body = 'confirm=RESET&seed={0}&cattleCount={1}&export=true' -f $Seed, $Count
$response = Invoke-WebRequest -Uri "$Base/demo/reset" -Method Post -Body $body `
    -ContentType 'application/x-www-form-urlencoded' -UseBasicParsing -TimeoutSec 180

$flash = [regex]::Match($response.Content, 'alert alert-success[\s\S]{0,200}?<div[^>]*>([^<]{2,200})')
if ($flash.Success) {
    Write-Host $flash.Groups[1].Value.Trim() -ForegroundColor Green
} else {
    Write-Host '重置请求已提交，请打开 Demo 数据管理页确认结果。' -ForegroundColor Yellow
}

Write-Host ("数据导出目录：{0}\data\synthetic" -f (Split-Path -Parent $PSScriptRoot))
