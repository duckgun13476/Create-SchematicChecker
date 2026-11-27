param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet('1.14.4', '1.15.2', '1.16.5')]
    [string]$MinecraftVersion,
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$GradleArguments
)

$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$wrapper = Join-Path $root 'gradlew.bat'
. (Join-Path $PSScriptRoot 'csc-gradle-toolchains.ps1')

$gradleHome = Join-Path ([Environment]::GetFolderPath('UserProfile')) '.gradle'
$toolchains = @(Get-CscGradleToolchainPaths -GradleHome $gradleHome)
$arguments = @('--configure-on-demand', '--gradle-user-home', $gradleHome)
if ($toolchains.Count -gt 0 -and -not ($GradleArguments -match '^(?:-P)?org\.gradle\.java\.installations\.paths=')) {
    $arguments += "-Porg.gradle.java.installations.paths=$($toolchains -join ',')"
}

$arguments += switch ($MinecraftVersion) {
    '1.14.4' { @('--project-dir', (Join-Path $root 'project/forge/1.14.4-0.2.3'), ':runClient') }
    '1.15.2' { @('--project-dir', $root, ':forge-1.15.2-0.3.1:runClient') }
    '1.16.5' { @('--project-dir', $root, ':forge-1.16.5-0.3.2g:runClient') }
}
& $wrapper @arguments @GradleArguments
exit $LASTEXITCODE