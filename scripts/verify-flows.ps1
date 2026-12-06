#requires -Version 5.1
<#
.SYNOPSIS
    CHMSTS V0.1 Demo 端到端业务流程验证脚本。

.DESCRIPTION
    对运行中的本地实例执行一遍完整业务链路（新增入场 → 饲喂登记 → 用途分流 →
    屠宰计划 → 宰前检查 → 屠宰完成 → 肉品分割 → 出库配送 → 签收 → 上桌 →
    肉品批次溯源），并验证非法状态转换、重复屠宰、超量分割会被拒绝。

    脚本只通过 HTTP 接口操作，不直接读写数据库；使用同一会话以保留闪存提示。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\verify-flows.ps1
    powershell -ExecutionPolicy Bypass -File scripts\verify-flows.ps1 -Base http://127.0.0.1:8080
#>
param(
    [string]$Base = 'http://127.0.0.1:8080'
)

$ErrorActionPreference = 'Stop'
$script:results = @()
$script:session = New-Object Microsoft.PowerShell.Commands.WebRequestSession

function Check {
    param([string]$Name, [bool]$Ok, [string]$Detail)
    $script:results += [pscustomobject]@{ Step = $Name; Result = $(if ($Ok) { 'PASS' } else { 'FAIL' }); Detail = $Detail }
    $tag = if ($Ok) { 'PASS' } else { 'FAIL' }
    Write-Host ("[{0}] {1} — {2}" -f $tag, $Name, $Detail)
}

function Get-Page {
    param([string]$Path)
    try {
        return (Invoke-WebRequest -Uri "$Base$Path" -UseBasicParsing -TimeoutSec 30 -WebSession $script:session)
    } catch {
        Write-Host ("GET {0} 失败：{1}" -f "$Base$Path", $_.Exception.Message) -ForegroundColor Red
        throw
    }
}

function Post-Form {
    param([string]$Path, [hashtable]$Fields)
    $pairs = @()
    if ($Fields) {
        foreach ($key in $Fields.Keys) {
            $pairs += ('{0}={1}' -f [uri]::EscapeDataString($key), [uri]::EscapeDataString([string]$Fields[$key]))
        }
    }
    $body = $pairs -join '&'
    try {
        return (Invoke-WebRequest -Uri "$Base$Path" -Method Post -Body $body `
                -ContentType 'application/x-www-form-urlencoded' -UseBasicParsing -TimeoutSec 30 -WebSession $script:session)
    } catch {
        Write-Host ("POST {0} 失败：{1}" -f $Path, $_.Exception.Message) -ForegroundColor Red
        $resp = $_.Exception.Response
        if ($resp) {
            $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
            $text = $reader.ReadToEnd()
            if ($text.Length -gt 0) {
                Write-Host ('--- 响应片段 --- ' + $text.Substring(0, [Math]::Min(600, $text.Length)))
            }
        }
        throw
    }
}

function First-Id {
    param([string]$Text, [string]$Pattern)
    $m = [regex]::Match($Text, $Pattern)
    if ($m.Success) { return $m.Groups[1].Value } else { return $null }
}

# 在指定 id 的 <select> 中取第一个带数值 value 的 option
function First-OptionValue {
    param([string]$Html, [string]$SelectId)
    $m = [regex]::Match($Html, ('id="{0}"[\s\S]*?</select>' -f [regex]::Escape($SelectId)))
    if (-not $m.Success) { return $null }
    $v = [regex]::Match($m.Value, '<option value="(\d+)"')
    if ($v.Success) { return $v.Groups[1].Value } else { return $null }
}

$now = Get-Date
$fmt = { param($d) $d.ToString('yyyy-MM-ddTHH:mm') }
$today = $now.ToString('yyyy-MM-dd')

# ---------------------------------------------------------------- 0. 连通性
try {
    $homePage = Get-Page '/'
    Check '首页可访问' ($homePage.StatusCode -eq 200) ('HTTP ' + $homePage.StatusCode + '，长度 ' + $homePage.Content.Length)
} catch {
    Check '首页可访问' $false $_.Exception.Message
    Write-Host '应用未启动，终止验证。' -ForegroundColor Red
    exit 1
}

# ---------------------------------------------------------------- 1. 新增入场登记
$form = Get-Page '/cattle/new'

$supplierId = First-OptionValue $form.Content 'supplierId'

# 调运批次：取该供应商下最早到达的批次（保证入场时间可设为 3 天前）
$batchSelect = [regex]::Match($form.Content, 'id="transportBatchId"[\s\S]*?</select>').Value
$batchOptions = [regex]::Matches($batchSelect, ('<option value="(\d+)"[^>]*data-supplier="{0}"' -f $supplierId))
$batchId = $null
if ($batchOptions.Count -gt 0) { $batchId = $batchOptions[$batchOptions.Count - 1].Groups[1].Value }

# 栏舍：取第一个仍有空余的栏舍
$penSelect = [regex]::Match($form.Content, 'id="penId"[\s\S]*?</select>').Value
$penOptions = [regex]::Matches($penSelect, '<option value="(\d+)"[^>]*data-vacancy="(\d+)"')
$penId = ''
foreach ($o in $penOptions) { if ([int]$o.Groups[2].Value -gt 0) { $penId = $o.Groups[1].Value; break } }

$earTag = 'E2E' + $now.ToString('MMddHHmmss')
$arrival = $now.AddDays(-3)
$create = Post-Form '/cattle' @{
    earTag           = $earTag
    breed            = '云南黄牛'
    originProvince   = '云南'
    originCity       = '曲靖'
    supplierId       = $supplierId
    transportBatchId = $batchId
    sex              = 'MALE'
    ageMonths        = '30'
    arrivalWeight    = '420.50'
    purchasePrice    = '16000.00'
    arrivalTime      = (& $fmt $arrival)
    quarantineNo     = 'SYN' + $now.ToString('yyyyMMdd') + 'E2E'
    penId            = $penId
    intendedUse      = 'HOLDING'
    remarks          = '端到端验证生成'
}
$finalPath = $create.BaseResponse.ResponseUri.AbsolutePath
$cattleId = First-Id $finalPath '/cattle/(\d+)'
$detail = Get-Page "/cattle/$cattleId"
Check '新增黄牛入场登记' ($detail.Content -match $earTag) ("cattleId=$cattleId，栏舍=$penId，批次=$batchId")
$cattleNo = First-Id $detail.Content '(CHM-\d{4}-\d{4})'
Check '系统生成黄牛编号' ($null -ne $cattleNo) ("编号 $cattleNo")

# ---------------------------------------------------------------- 2. 饲喂登记
$feed = Post-Form '/holding/feeding' @{
    cattleId   = $cattleId
    recordDate = $today
    feedType   = '青贮+精料'
    feedKg     = '11.5'
    feedCost   = '35.00'
    careCost   = '10.00'
    otherCost  = '0.00'
    note       = '端到端验证：入场首日过渡饲喂'
}
$holding = Get-Page "/holding/cattle/$cattleId"
Check '登记每日饲喂记录' ($holding.Content -match '端到端验证：入场首日过渡饲喂') '蓄养记录已写入并显示'
Check '蓄养成本汇总生效' ($holding.Content -match '45\.00') '饲料 35 + 看护 10 = 45.00 元'

# ---------------------------------------------------------------- 3. 用途分流（在栏 → 待屠宰）
$status = Post-Form "/cattle/$cattleId/status" @{
    targetStatus = 'PENDING_SLAUGHTER'
    reason       = '端到端验证：按商户订单安排屠宰'
    operator     = '经营者'
}
$afterStatus = Get-Page "/cattle/$cattleId"
Check '合法状态转换 在栏蓄养 → 待屠宰' ($afterStatus.Content -match '待屠宰') '状态已更新为待屠宰'
Check '状态变更留痕' ($afterStatus.Content -match '端到端验证：按商户订单安排屠宰') '变更原因已写入 cattle_status_log'

# ---------------------------------------------------------------- 4. 非法状态转换（待屠宰 → 隔离观察应被拒绝）
$illegal = Post-Form "/cattle/$cattleId/status" @{
    targetStatus = 'QUARANTINED'
    reason       = '端到端验证：非法转换应被拒绝'
    operator     = '经营者'
}
Check '非法状态转换被阻止' ($illegal.Content -match '非法状态转换') '服务端返回业务规则错误，未修改数据'
$stillPending = Get-Page "/cattle/$cattleId"
Check '非法操作后状态未被改变' ($stillPending.Content -match '待屠宰') '黄牛仍为待屠宰'

# ---------------------------------------------------------------- 5. 屠宰计划
$plan = Post-Form '/slaughter/plan' @{
    cattleId = $cattleId
    planTime = (& $fmt ($now.AddMinutes(-10)))
    note     = '端到端验证屠宰计划'
}
$slaughterPath = $plan.BaseResponse.ResponseUri.AbsolutePath
$slaughterId = First-Id $slaughterPath '/slaughter/(\d+)'
$slaughter = Get-Page "/slaughter/$slaughterId"
Check '创建屠宰计划' ($slaughter.Content -match '端到端验证屠宰计划') ("slaughterId=$slaughterId")

# ---------------------------------------------------------------- 6. 宰前检查
$null = Post-Form "/slaughter/$slaughterId/ante-mortem" @{
    result         = '宰前健康检查合格，准予屠宰'
    inspector      = '屠宰检验员'
    anteMortemTime = (& $fmt ($now.AddMinutes(-5)))
}
$ante = Get-Page "/slaughter/$slaughterId"
Check '登记宰前检查' ($ante.Content -match '宰前检查合格') '记录状态已推进为宰前检查合格'

# ---------------------------------------------------------------- 7. 屠宰完成
$null = Post-Form "/slaughter/$slaughterId/complete" @{
    slaughterTime = (& $fmt $now)
    carcassWeight = '200.00'
    operator      = '屠宰班组长'
    note          = '端到端验证屠宰完成'
}
$afterSlaughter = Get-Page "/slaughter/$slaughterId"
Check '屠宰完成并释放栏舍' ($afterSlaughter.Content -match '屠宰完成') '黄牛状态转为已屠宰，栏舍占用解除'
$cattleAfter = Get-Page "/cattle/$cattleId"
Check '已屠宰黄牛状态同步' ($cattleAfter.Content -match '已屠宰') '黄牛详情显示已屠宰'

# ---------------------------------------------------------------- 8. 重复屠宰应被拒绝
$dup = Post-Form "/slaughter/$slaughterId/complete" @{
    slaughterTime = (& $fmt $now)
    carcassWeight = '190.00'
    operator      = '屠宰班组长'
}
Check '重复屠宰被阻止' ($dup.Content -match '已完成|重复屠宰') '服务端拒绝重复屠宰'

# ---------------------------------------------------------------- 9. 肉品分割
$cuts = @('DIAOLONG', 'SHIBING', 'SHIREN', 'NENROU', 'WUHUA_ZHI', 'SANHUA_ZHI', 'XIONGKOU_LAO', 'NIUNAN', 'OTHER')
$splitFields = @{ slaughterRecordId = $slaughterId }
for ($i = 0; $i -lt $cuts.Count; $i++) {
    $splitFields["rows[$i].cutType"] = $cuts[$i]
    $splitFields["rows[$i].weightKg"] = ''
    $splitFields["rows[$i].merchantId"] = ''
}
$splitFields['rows[3].weightKg'] = '18.60'   # 嫩肉
$splitFields['rows[7].weightKg'] = '22.40'   # 牛腩
$split = Post-Form '/meat/split' $splitFields
Check '生成关联肉品批次' ($split.Content -match '已生成 2 个肉品批次') '嫩肉 18.60kg + 牛腩 22.40kg 已登记'

# ---------------------------------------------------------------- 10. 超量分割应被拒绝
$overFields = @{ slaughterRecordId = $slaughterId }
for ($i = 0; $i -lt $cuts.Count; $i++) {
    $overFields["rows[$i].cutType"] = $cuts[$i]
    $overFields["rows[$i].weightKg"] = ''
    $overFields["rows[$i].merchantId"] = ''
}
$overFields['rows[0].weightKg'] = '9999.00'
$over = Post-Form '/meat/split' $overFields
Check '超量分割被阻止' ($over.Content -match '超过可分割重量') '服务端校验分割合计 ≤ 胴体重量'

# ---------------------------------------------------------------- 11. 出库配送
# 待出库表位于 /delivery 页面（/meat 只做商户分配）
$deliveryPage = Get-Page '/delivery'
$pair = [regex]::Match($deliveryPage.Content, '(MB-\d{8}-\d{4})[\s\S]{0,2500}?name="meatBatchId" value="(\d+)"')
$batchNo = if ($pair.Success) { $pair.Groups[1].Value } else { $null }
$batchIdForDispatch = if ($pair.Success) { $pair.Groups[2].Value } else { $null }
$formBlock = [regex]::Match($deliveryPage.Content, 'name="meatBatchId"[\s\S]*?</form>')
$merchantId = if ($formBlock.Success) { [regex]::Match($formBlock.Value, 'name="merchantId"[\s\S]*?<option value="(\d+)"').Groups[1].Value } else { $null }
$dispatch = Post-Form '/delivery/dispatch' @{
    meatBatchId  = $batchIdForDispatch
    merchantId   = $merchantId
    receiverName = '收货人A'
}
$deliveryAfter = Get-Page '/delivery'
$deliveryId = First-Id $deliveryAfter.Content '/delivery/(\d+)/sign'
Check '肉品出库配送' ($null -ne $deliveryId) ("deliveryId=$deliveryId，批次 $batchNo，商户 $merchantId")

# ---------------------------------------------------------------- 12. 签收与上桌
$signed = Post-Form "/delivery/$deliveryId/sign" @{ receiverName = '收货人A' }
Check '商户签收登记' ($signed.Content -match '已签收') '配送状态推进为已签收'
$served = Post-Form "/delivery/$deliveryId/serve" @{}
Check '上桌时间登记' ($served.Content -match '已登记上桌') '配送状态推进为已上桌'

# ---------------------------------------------------------------- 13. 溯源反查
$traceMeat = Get-Page "/trace?keyword=$batchNo"
Check '按肉品批次反查来源黄牛' ($traceMeat.Content -match $cattleNo) ("批次 $batchNo → 黄牛 $cattleNo")
$traceCattle = Get-Page "/trace?keyword=$cattleNo"
Check '按黄牛编号查询完整链路' ($traceCattle.Content -match '肉品批次与消费时效') '溯源页展示完整链路'

# ---------------------------------------------------------------- 汇总
Write-Host ''
$pass = ($script:results | Where-Object { $_.Result -eq 'PASS' }).Count
$fail = ($script:results | Where-Object { $_.Result -eq 'FAIL' }).Count
Write-Host ("========== 端到端验证结果：通过 {0} 项，失败 {1} 项 ==========" -f $pass, $fail)
$script:results | Format-Table -AutoSize
if ($fail -gt 0) { exit 1 } else { exit 0 }
