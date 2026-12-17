param(
    [string]$Target = 'All',
    [ValidateSet('Compile', 'Package')]
    [string]$Phase = 'Compile',
    [string[]]$Skip = @(),
    [string]$SkipCsv = '',
    [switch]$Offline,
    [switch]$RefreshDependencies,
    [switch]$DirectRepositories,
    [string]$LogDirectory = (Join-Path $env:TEMP 'csc-version-verification')
)

$ErrorActionPreference = 'Stop'
$root = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$rootWrapper = Join-Path $root 'gradlew.bat'
$legacy114 = Join-Path $root 'project/forge/1.14.4-0.2.3'

$variants = @(
    @{ Name = 'forge-1.14.4-0.2.3'; Home = $legacy114; Wrapper = $rootWrapper; Task = ':compileJava'; Extra = @('--configure-on-demand'); Maintained = $false }
    @{ Name = 'forge-1.15.2-0.3.1'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.15.2-0.3.1:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'forge-1.16.5-0.3.2g'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.16.5-0.3.2g:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'forge-1.17.1-0.4'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.17.1-0.4:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'forge-1.18.2-0.5.1i'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.18.2-0.5.1i:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'forge-1.19.2-0.5.1i'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.19.2-0.5.1i:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'forge-1.20.1-0.5.1j'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.20.1-0.5.1j:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'forge-1.20.1-6.0.x'; Home = $root; Wrapper = $rootWrapper; Task = ':forge-1.20.1-6.0.x:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'fabric-1.18.2-0.5.1i'; Home = $root; Wrapper = $rootWrapper; Task = ':fabric-1.18.2-0.5.1i:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'fabric-1.19.2-0.5.1i'; Home = $root; Wrapper = $rootWrapper; Task = ':fabric-1.19.2-0.5.1i:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'fabric-1.20.1-6.0.x'; Home = $root; Wrapper = $rootWrapper; Task = ':fabric-1.20.1-6.0.x:compileJava'; Extra = @('--configure-on-demand') }
    @{ Name = 'neoforge-1.21.1-6.0.x'; Home = $root; Wrapper = $rootWrapper; Task = ':neoforge-1.21.1-6.0.x:compileJava'; Extra = @('--configure-on-demand') }
)

if (@($Skip | Where-Object { $_ -match '^@\(' }).Count -gt 0) {
    throw 'PowerShell array syntax was passed as a literal. Use -Command for -Skip @(...), or use -SkipCsv name1,name2.'
}
$skipNames = @($Skip) + @($SkipCsv.Split(',') | ForEach-Object { $_.Trim() } | Where-Object { $_ })
$selected = if ($Target -eq 'All') { @($variants | Where-Object { $_.Maintained -ne $false -and $_.Name -notin $skipNames }) } else { @($variants | Where-Object Name -eq $Target) }
if ($selected.Count -eq 0) {
    throw "Unknown target '$Target'. Valid targets: $($variants.Name -join ', ')"
}

$javaHomes = @($env:CSC_JAVA21_HOME, 'C:\Program Files\Java\jdk-21')
$java21 = $javaHomes | Where-Object {
    $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin/java.exe'))
} | Select-Object -First 1
$gradleHome = Join-Path $env:USERPROFILE '.gradle'
. (Join-Path $PSScriptRoot 'csc-gradle-toolchains.ps1')
$toolchainPaths = @(Get-CscGradleToolchainPaths -GradleHome $gradleHome)

$LogDirectory = [System.IO.Path]::GetFullPath($LogDirectory)
New-Item -ItemType Directory -Path $LogDirectory -Force | Out-Null
$previousJava = $env:JAVA_HOME
$previousPath = $env:PATH
$previousOnline = $env:MCSN_ALLOW_ONLINE_GRADLE
$previousGradleHome = $env:GRADLE_USER_HOME
$mirrorInit = Join-Path $root 'gradle/csc-verify-mirrors.init.gradle'
if (-not $DirectRepositories -and -not (Test-Path -LiteralPath $mirrorInit)) { throw "Missing verification mirror init script: $mirrorInit" }
$results = @()

try {
    foreach ($variant in $selected) {
        $name = $variant.Name
        $log = Join-Path $LogDirectory "$name-$($Phase.ToLowerInvariant()).log"
        if (-not $java21) {
            $results += [pscustomobject]@{ Version = $name; Result = 'MISSING_JDK'; Log = $log }
            Write-Host "[CSC verify] $name MISSING_JDK 21"
            continue
        }
        if (-not (Test-Path -LiteralPath $variant.Wrapper)) {
            $results += [pscustomobject]@{ Version = $name; Result = 'MISSING_WRAPPER'; Log = $log }
            Write-Host "[CSC verify] $name MISSING_WRAPPER $($variant.Wrapper)"
            continue
        }
        $env:JAVA_HOME = $java21
        $env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $previousPath
        $env:MCSN_ALLOW_ONLINE_GRADLE = if ($Offline) { $null } else { 'true' }
        $env:GRADLE_USER_HOME = $gradleHome
        $task = if ($Phase -eq 'Package') { $variant.Task -replace ':compileJava$', ':allworkJarJar' } else { $variant.Task }
        $arguments = @($task, '--console=plain', '--no-daemon') + $variant.Extra
        if (-not $DirectRepositories) { $arguments += @('-I', $mirrorInit) }
        if ($toolchainPaths.Count -gt 0) {
            $arguments += "-Porg.gradle.java.installations.paths=$($toolchainPaths -join ',')"
        }
        if ($name -eq 'forge-1.17.1-0.4') {
            # ForgeGradle has an additional hard-coded certificate fingerprint
            # probe for maven.minecraftforge.net outside Gradle repository routing.
            $arguments += '-Dnet.minecraftforge.gradle.check.certs=false'
        }
        $localMaven = 'C:\F\Codex\cache\csc-verification-maven'
        if (Test-Path -LiteralPath $localMaven) {
            $arguments += "-Pcsc_verification_maven_repo=$localMaven"
        }
        if ($Offline) { $arguments += '--offline' }
        if ($RefreshDependencies) { $arguments += '--refresh-dependencies' }

        Write-Host "[CSC verify] START $name phase=$Phase java=21 online=$(-not $Offline)"
        Push-Location -LiteralPath $variant.Home
        try {
            & $variant.Wrapper @arguments *> $log
            $code = $LASTEXITCODE
        } finally {
            Pop-Location
        }
        $result = if ($code -eq 0) { 'PASS' } else { "FAIL_$code" }
        $results += [pscustomobject]@{ Version = $name; Result = $result; Log = $log }
        Write-Host "[CSC verify] $result $name log=$log"
        if ($code -ne 0) {
            Get-Content -LiteralPath $log -Tail 35 | ForEach-Object { Write-Host $_ }
        }
    }
} finally {
    $env:JAVA_HOME = $previousJava
    $env:PATH = $previousPath
    $env:MCSN_ALLOW_ONLINE_GRADLE = $previousOnline
    $env:GRADLE_USER_HOME = $previousGradleHome
}

$results | Format-Table -AutoSize
if (@($results | Where-Object Result -ne 'PASS').Count -gt 0) { exit 1 }
