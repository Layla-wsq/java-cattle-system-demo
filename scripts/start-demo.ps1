#requires -Version 5.1
<#
.SYNOPSIS
    一键启动 CHMSTS（黄牛蓄养管理与屠宰溯源系统）V0.1 Demo。

.DESCRIPTION
    1. 检查 JDK（优先使用 JAVA_HOME，其次自动探测常见安装路径，要求 17+）；
    2. 使用项目内置 Maven（.tools/apache-maven-*）构建，若 jar 已存在则跳过；
    3. 后台启动应用并把日志写入 logs/；
    4. 轮询等待端口就绪，然后打开浏览器。

.PARAMETER Port
    HTTP 端口，默认 8080。

.PARAMETER Rebuild
    强制重新打包（会先停止正在运行的实例）。

.PARAMETER NoBrowser
    不自动打开浏览器。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1
    powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1 -Port 8081 -Rebuild
#>
param(
    [int]$Port = 8080,
    [switch]$Rebuild,
    [switch]$NoBrowser
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$jar = Join-Path $root 'target\chmsts-0.1.0-SNAPSHOT.jar'
$logDir = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

# ---------------------------------------------------------------- JDK
function Resolve-Jdk {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $candidates += 'C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot'
    $candidates += 'C:\Program Files\Java\jdk-17'
    $candidates += (Get-ChildItem 'C:\Program Files\Java' -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like 'jdk-*' } | Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)
    $candidates += (Get-ChildItem 'C:\Program Files\Microsoft' -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like 'jdk-*' } | Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)
    $candidates += (Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like 'jdk-*' } | Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)

    $found = @()
    $seen = @{}
    foreach ($dir in $candidates) {
        if (-not $dir) { continue }
        if ($seen.ContainsKey($dir)) { continue }
        $seen[$dir] = $true
        $javaBin = Join-Path $dir 'bin\java.exe'
        if (-not (Test-Path $javaBin)) { continue }

        # 优先读 JDK 自带的 release 文件：避免 java -version 把版本写到 stderr，
        # 在 $ErrorActionPreference='Stop' 下被当成 NativeCommandError 中断脚本。
        $major = 0
        $releaseFile = Join-Path $dir 'release'
        if (Test-Path $releaseFile) {
            $releaseText = Get-Content $releaseFile -Raw -ErrorAction SilentlyContinue
            if ($releaseText -match 'JAVA_VERSION="(\d+)') { $major = [int]$Matches[1] }
        }
        if ($major -eq 0) {
            $versionOutput = (cmd /c "`"$javaBin`" -version 2>&1" | Out-String)
            if ($versionOutput -match '"(\d+)') { $major = [int]$Matches[1] }
        }
        if ($major -ge 8) {
            $found += [pscustomobject]@{ Home = $dir; Major = $major }
        }
    }
    if ($found.Count -eq 0) {
        throw '未找到任何 JDK，请先安装 JDK 21 并设置 JAVA_HOME。'
    }

    # Spring Boot 3.3 的稳妥区间是 17—23；优先其中最高版本，避免误用过于超前的 JDK
    $preferred = $found | Where-Object { $_.Major -ge 17 -and $_.Major -le 23 } |
        Sort-Object Major -Descending | Select-Object -First 1
    if ($preferred) {
        $skipped = ($found | Where-Object { $_.Major -gt 23 } | ForEach-Object { "JDK $($_.Major)" }) -join '、'
        if ($skipped) {
            Write-Host ("提示：已跳过 {0}（超出 Spring Boot 3.3 的稳妥范围 17—23），改用 JDK {1}" -f $skipped, $preferred.Major) -ForegroundColor Yellow
        }
        return $preferred
    }

    $fallback = $found | Where-Object { $_.Major -ge 17 } | Sort-Object Major | Select-Object -First 1
    if ($fallback) {
        Write-Host ("警告：只找到 JDK {0}（低于推荐区间），启动可能失败。" -f $fallback.Major) -ForegroundColor Yellow
        return $fallback
    }
    throw '未找到 JDK 17 或更高版本，请先安装 JDK 21 并设置 JAVA_HOME。'
}

$jdk = Resolve-Jdk
$env:JAVA_HOME = $jdk.Home
$javaExe = Join-Path $jdk.Home 'bin\java.exe'
Write-Host ("JDK {0}（{1}）" -f $jdk.Major, $jdk.Home) -ForegroundColor Cyan

# ---------------------------------------------------------------- 端口检查
function Test-AppUp {
    param([int]$P)
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$P/" -UseBasicParsing -TimeoutSec 3
        return ($r.StatusCode -eq 200)
    } catch { return $false }
}

if (Test-AppUp $Port) {
    Write-Host ("端口 {0} 已有实例在运行，直接打开浏览器。" -f $Port) -ForegroundColor Yellow
    if (-not $NoBrowser) { Start-Process "http://127.0.0.1:$Port/" }
    exit 0
}

# ---------------------------------------------------------------- 构建
$mvn = Get-ChildItem (Join-Path $root '.tools') -Directory -Filter 'apache-maven-*' -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $Rebuild -and (Test-Path $jar)) {
    Write-Host '检测到已构建的 jar，跳过 Maven 构建（需要重新构建请加 -Rebuild）。' -ForegroundColor Cyan
} else {
    if ($mvn) {
        $mvnCmd = Join-Path $mvn.FullName 'bin\mvn.cmd'
    } elseif (Test-Path (Join-Path $root 'mvnw.cmd')) {
        # 克隆后没有 .tools/ 时，回退到仓库自带的 Maven Wrapper
        $mvnCmd = Join-Path $root 'mvnw.cmd'
        Write-Host '未找到 .tools/ 下的 Maven，改用仓库自带 Maven Wrapper。' -ForegroundColor Yellow
    } else {
        throw '未找到可用 Maven：既无 .tools/apache-maven-*，也无 mvnw.cmd。请先安装 Maven 3.9.x。'
    }
    Write-Host ('开始构建：' + $mvnCmd) -ForegroundColor Cyan
    $env:MAVEN_OPTS = '-Dfile.encoding=UTF-8'
    & $mvnCmd -B -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Maven 构建失败，请查看上方输出。' }
}

# ---------------------------------------------------------------- 启动
Get-Process java -ErrorAction SilentlyContinue | Where-Object {
    $_.Path -eq $javaExe -and $_.MainWindowTitle -eq ''
} | ForEach-Object {
    # 只停止本项目占用的实例：通过命令行匹配 jar 名
    $cmd = (Get-CimInstance Win32_Process -Filter "ProcessId = $($_.Id)" -ErrorAction SilentlyContinue).CommandLine
    if ($cmd -and $cmd -like '*chmsts-0.1.0-SNAPSHOT.jar*') { Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue }
}

$outLog = Join-Path $logDir 'app.out.log'
$errLog = Join-Path $logDir 'app.err.log'
if (Test-Path $outLog) { Remove-Item $outLog -Force -ErrorAction SilentlyContinue }
if (Test-Path $errLog) { Remove-Item $errLog -Force -ErrorAction SilentlyContinue }

# 用 WMI 启动：java 进程不再继承当前控制台，
# 这样双击 bat 后命令行窗口能正常关闭，不会留下一个挂着的黑框。
$cmdLine = 'cmd.exe /c ""{0}" -jar "{1}" --server.port={2} 1>"{3}" 2>"{4}""' -f $javaExe, $jar, $Port, $outLog, $errLog
$appPid = $null
try {
    $creation = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments @{
        CommandLine      = $cmdLine
        CurrentDirectory = $root
    }
    $wrapperPid = [int]$creation.ProcessId
    # 等 java 子进程出现，记录它自己的 PID
    $deadline = (Get-Date).AddSeconds(20)
    while ((Get-Date) -lt $deadline) {
        $child = Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" -ErrorAction SilentlyContinue |
            Where-Object { $_.ParentProcessId -eq $wrapperPid } |
            Select-Object -First 1
        if ($child) { $appPid = [int]$child.ProcessId; break }
        Start-Sleep -Milliseconds 300
    }
} catch {
    Write-Host ('WMI 启动不可用，回退到常规方式：' + $_.Exception.Message) -ForegroundColor Yellow
    $proc = Start-Process -FilePath $javaExe `
        -ArgumentList '-jar', $jar, "--server.port=$Port" `
        -WorkingDirectory $root `
        -RedirectStandardOutput $outLog `
        -RedirectStandardError $errLog `
        -WindowStyle Hidden -PassThru
    $appPid = $proc.Id
}

if ($appPid) {
    $appPid | Set-Content (Join-Path $logDir 'app.pid')
    Write-Host ("应用已启动，进程号 {0}，日志 {1}" -f $appPid, $outLog) -ForegroundColor Cyan
} else {
    Write-Host ("应用已启动（进程号稍后由停止脚本按命令行识别），日志 {0}" -f $outLog) -ForegroundColor Cyan
}

# ---------------------------------------------------------------- 等待就绪
$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    Start-Sleep -Seconds 1
    if (Test-AppUp $Port) { $ready = $true; break }
    if ($proc.HasExited) { break }
}
if (-not $ready) {
    Write-Host '启动失败，最后 30 行日志：' -ForegroundColor Red
    Get-Content $outLog -Tail 30 -Encoding UTF8 -ErrorAction SilentlyContinue
    exit 1
}

$url = "http://127.0.0.1:$Port/"
Write-Host ("启动完成：{0}" -f $url) -ForegroundColor Green
Write-Host '（首次启动会自动生成 100 头黄牛的演示数据，约需 1—3 秒）'
if (-not $NoBrowser) { Start-Process $url }
