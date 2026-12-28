#requires -Version 7.0
[CmdletBinding()]
param(
    [ValidateRange(1, 65535)][int] $Port = 18080,
    [switch] $WithAI,
    [string] $Model,
    # 先保留原始类型再检查，避免参数绑定异常把误传的明文写到终端。
    [object] $ApiKey
)

$ErrorActionPreference = 'Stop'
$backend = Join-Path $PSScriptRoot '../backend' -Resolve
$base = 'https://apifuli.com/v1'
$main = 'edu.hebut.equipment.TestBackendApplication'

function Get-AssistantModels([string] $Token) {
    $handler = [Net.Http.HttpClientHandler]::new()
    $handler.AllowAutoRedirect = $false
    $handler.UseCookies = $false
    $client = [Net.Http.HttpClient]::new($handler)
    $client.Timeout = [TimeSpan]::FromSeconds(10)
    $client.MaxResponseContentBufferSize = 524288
    try {
        $client.DefaultRequestHeaders.Authorization = [Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token)
        $response = $client.GetAsync("$base/models").GetAwaiter().GetResult()
        if ([int]$response.StatusCode -ne 200) { throw 'status' }
        $json = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult() | ConvertFrom-Json -AsHashtable -Depth 16
        if ($json -isnot [Collections.IDictionary] -or $json.error -or $json.data -isnot [array]) { throw 'format' }
        foreach ($entry in $json.data) {
            if ($entry -isnot [Collections.IDictionary]) { continue }
            $id = $entry.id
            # 只显示普通模型标识，不回显凭证、控制字符、URL 或响应中的其他字段。
            if ($id -is [string] -and $id.Length -le 128 -and !$id.Contains($Token) -and
                $id -cmatch '\A[A-Za-z0-9][A-Za-z0-9._-]*(?:/[A-Za-z0-9][A-Za-z0-9._-]*)*(?::[A-Za-z0-9._-]+)?\z' -and
                $id -notmatch '(^|[/:._-])(sk[-_]|bearer|api[-_]?key|token|secret)|[a-z0-9]{40}') {
                $id
            }
        }
    } finally {
        if ($response) { $response.Dispose() }
        $client.Dispose()
    }
}

function New-BackendProcess([string] $Program, [string[]] $Arguments) {
    $info = [Diagnostics.ProcessStartInfo]::new($Program)
    $info.WorkingDirectory = $backend
    $info.UseShellExecute = $false
    # 不继承现有 AI、数据库、Spring 或 JVM 覆盖配置。
    $info.Environment.Clear()
    foreach ($name in 'PATH','JAVA_HOME','SystemRoot','ComSpec','TEMP','TMP','HOME','USERPROFILE',
                        'APPDATA','LOCALAPPDATA','PATHEXT','CORS_ALLOWED_ORIGINS') {
        $value = [Environment]::GetEnvironmentVariable($name)
        if ($value) { $info.Environment[$name] = $value }
    }
    foreach ($arg in $Arguments) { $info.ArgumentList.Add($arg) }
    return $info
}

function Invoke-BackendProcess([Diagnostics.ProcessStartInfo] $Info) {
    $child = [Diagnostics.Process]::Start($Info)
    try {
        $Info.Environment.Clear()
        # 短等待让 PowerShell 能响应 Ctrl+C。
        while (!$child.WaitForExit(250)) { Start-Sleep -Milliseconds 20 }
        if ($child.ExitCode -ne 0) { throw 'process' }
    } finally {
        if (!$child.HasExited) { $child.Kill($true); $child.WaitForExit() }
        $child.Dispose()
    }
}

$stage = '检查参数（-Model 和 SecureString 类型的 -ApiKey 仅限 -WithAI）'
$token = $secure = $java = $null
try {
    $hasKey = $PSBoundParameters.ContainsKey('ApiKey')
    $hasModel = $PSBoundParameters.ContainsKey('Model')
    if (!$WithAI -and ($hasKey -or $hasModel)) { throw 'requires AI' }
    if ($hasKey -and ($ApiKey -isnot [Security.SecureString] -or !$ApiKey.Length)) { throw 'key type' }
    if ($hasModel -and [string]::IsNullOrWhiteSpace($Model)) { throw 'model' }
    if ($WithAI) {
        $stage = '读取模型列表'
        Write-Host '将向 https://apifuli.com/v1/models 发送一次带凭证的 GET 请求。'
        if ($hasKey) {
            $secure = $ApiKey.Copy()
        } else {
            $secure = Read-Host '请输入新密钥，留空取消' -AsSecureString
        }
        $token = [Net.NetworkCredential]::new('', $secure).Password
        if (![regex]::IsMatch($token, '\A[A-Za-z0-9._~+/-]{1,1024}={0,2}\z')) { throw 'key' }
        $models = @(Get-AssistantModels $token | Sort-Object -Unique -CaseSensitive)
        if (!$models.Count) { throw 'empty' }
        $stage = '选择模型或确认费用'
        if ($hasModel) {
            $index = [Array]::IndexOf($models, $Model)
            if ($index -lt 0) { throw 'not listed' }
        } else {
            for ($i = 0; $i -lt $models.Count; $i++) { Write-Host "[$($i + 1)] $($models[$i])" }
            $choice = Read-Host '输入模型编号，留空取消'
            if ($choice -notmatch '\A[1-9][0-9]{0,5}\z' -or [int]$choice -gt $models.Count) { throw 'choice' }
            $index = [int]$choice - 1
        }
        $selected = $models[$index]
        $confirm = Read-Host "使用 $selected 分类可能计费，免费额度未知。输入 YES 确认，其余取消"
        if ($confirm -cne 'YES') { throw 'cancel' }
    }

    # 用现有离线边界测试生成本次 Maven 测试类路径，密钥不交给构建工具。
    $stage = '编译与助手本地检查'
    Write-Host '正在编译并检查无密钥行为，首次运行可能需要下载 Maven 依赖。'
    $test = 'edu.hebut.equipment.service.AssistantModelTest'
    $maven = if ($IsWindows) {
        New-BackendProcess 'cmd.exe' @('/d', '/c', '.\mvnw.cmd', '-q', 'test', "-Dtest=$test")
    } else {
        New-BackendProcess 'sh' @('./mvnw', '-q', 'test', "-Dtest=$test")
    }
    Invoke-BackendProcess $maven
    $report = Join-Path $backend "target/surefire-reports/TEST-$test.xml"
    $xml = [xml](Get-Content -LiteralPath $report -Raw -Encoding utf8)
    $classpath = $xml.SelectSingleNode('//property[@name="java.class.path"]').value
    if (!$classpath) { throw 'classpath' }

    $stage = '启动隔离 H2 后端'
    $java = New-BackendProcess 'java' @('-cp', $classpath, $main)
    $java.Environment['TEST_SERVER_PORT'] = "$Port"
    if ($WithAI) {
        $java.Environment['AI_BASE_URL'] = $base
        $java.Environment['AI_MODEL'] = $selected
        $java.Environment['AI_API_KEY'] = $token
        $token = $null
        $secure.Dispose()
        $secure = $null
    }
    Write-Host "正在启动 http://127.0.0.1:$Port，按 Ctrl+C 停止。"
    Invoke-BackendProcess $java
} catch {
    [Console]::Error.WriteLine("$stage 失败或已取消。无密钥启动请运行 pwsh -File ""$PSCommandPath"" -Port $Port")
    exit 1
} finally {
    if ($secure) { $secure.Dispose() }
    if ($java) { $java.Environment.Clear() }
    $token = $null
}
