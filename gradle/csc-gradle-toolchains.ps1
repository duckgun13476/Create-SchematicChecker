function Get-CscGradleToolchainPaths {
    param([string]$GradleHome)

    if (-not $GradleHome) {
        $GradleHome = Join-Path ([Environment]::GetFolderPath('UserProfile')) '.gradle'
    }
    $jdkCache = Join-Path $GradleHome 'jdks'
    $cachedJdks = if (Test-Path -LiteralPath $jdkCache -PathType Container) {
        Get-ChildItem -LiteralPath $jdkCache -Directory -Recurse -Depth 1
    }
    $javac = if ([Environment]::OSVersion.Platform -eq [PlatformID]::Win32NT) { 'bin/javac.exe' } else { 'bin/javac' }
    (@($env:CSC_JAVA8_HOME, $env:CSC_JAVA11_HOME, $env:CSC_JAVA16_HOME) + @($cachedJdks.FullName)) |
        Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ $javac) -PathType Leaf) } |
        Sort-Object -Unique
}
