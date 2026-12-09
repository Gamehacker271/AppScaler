[CmdletBinding()]
param(
    [Parameter(Mandatory = $false)]
    [string]$ApkPath,

    [Parameter(Mandatory = $false)]
    [string]$OutDir
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
if ([string]::IsNullOrWhiteSpace($OutDir)) {
    $OutDir = Join-Path $repoRoot "dist"
}

if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $candidates = @(
        (Join-Path $repoRoot "app\build\outputs\apk\release\app-release.apk"),
        (Join-Path $repoRoot "app\build\outputs\apk\release\app-release-unsigned.apk"),
        (Join-Path $repoRoot "app\build\outputs\apk\debug\app-debug.apk")
    )
    $ApkPath = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
}

if ([string]::IsNullOrWhiteSpace($ApkPath) -or -not (Test-Path $ApkPath)) {
    throw "APK not found. Build the project first or pass -ApkPath <path-to-apk>."
}

$resolvedApk = (Resolve-Path $ApkPath).Path
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

function New-PosixZipFromStaging {
    param(
        [Parameter(Mandatory = $true)][string]$StagingDir,
        [Parameter(Mandatory = $true)][string]$ZipPath
    )

    if (Test-Path $ZipPath) {
        Remove-Item -Force $ZipPath
    }

    $stagingFull = (Resolve-Path $StagingDir).Path
    $zip = [System.IO.Compression.ZipFile]::Open($ZipPath, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        $files = Get-ChildItem -Path $stagingFull -Recurse -File
        foreach ($file in $files) {
            $relPath = $file.FullName.Substring($stagingFull.Length).TrimStart('\', '/')
            $posixEntry = $relPath.Replace('\', '/')
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
                $zip,
                $file.FullName,
                $posixEntry,
                [System.IO.Compression.CompressionLevel]::Optimal
            ) | Out-Null
        }
    }
    finally {
        $zip.Dispose()
    }
}

$tempStaging = Join-Path $OutDir "_staging_tmp"
if (Test-Path $tempStaging) {
    Remove-Item -Recurse -Force $tempStaging
}

try {
    # 1. AOSP / ROM Build Tree
    $aospOut = Join-Path $OutDir "aosp-tree"
    if (Test-Path $aospOut) {
        Remove-Item -Recurse -Force $aospOut
    }
    Copy-Item -Path (Join-Path $repoRoot "packaging\aosp-tree") -Destination $aospOut -Recurse -Force
    Copy-Item -Path $resolvedApk -Destination (Join-Path $aospOut "AppScaler.apk") -Force

    # 2. Android Kitchen: system/
    $kitchenSysStage = Join-Path $tempStaging "kitchen-system"
    New-Item -ItemType Directory -Force -Path (Join-Path $kitchenSysStage "system\priv-app\AppScaler") | Out-Null
    Copy-Item -Path (Join-Path $repoRoot "packaging\kitchen\system\*") -Destination (Join-Path $kitchenSysStage "system") -Recurse -Force
    Copy-Item -Path $resolvedApk -Destination (Join-Path $kitchenSysStage "system\priv-app\AppScaler\AppScaler.apk") -Force
    New-PosixZipFromStaging -StagingDir $kitchenSysStage -ZipPath (Join-Path $OutDir "AppScaler-kitchen-system.zip")

    # 3. Android Kitchen: product/
    $kitchenProdStage = Join-Path $tempStaging "kitchen-product"
    New-Item -ItemType Directory -Force -Path (Join-Path $kitchenProdStage "product\priv-app\AppScaler") | Out-Null
    Copy-Item -Path (Join-Path $repoRoot "packaging\kitchen\product\*") -Destination (Join-Path $kitchenProdStage "product") -Recurse -Force
    Copy-Item -Path $resolvedApk -Destination (Join-Path $kitchenProdStage "product\priv-app\AppScaler\AppScaler.apk") -Force
    New-PosixZipFromStaging -StagingDir $kitchenProdStage -ZipPath (Join-Path $OutDir "AppScaler-kitchen-product.zip")

    # 4. Magisk / KernelSU / APatch module
    $magiskStage = Join-Path $tempStaging "magisk-module"
    Copy-Item -Path (Join-Path $repoRoot "packaging\magisk-module") -Destination $magiskStage -Recurse -Force
    New-Item -ItemType Directory -Force -Path (Join-Path $magiskStage "system\priv-app\AppScaler") | Out-Null
    Copy-Item -Path $resolvedApk -Destination (Join-Path $magiskStage "system\priv-app\AppScaler\AppScaler.apk") -Force
    New-PosixZipFromStaging -StagingDir $magiskStage -ZipPath (Join-Path $OutDir "AppScaler-magisk-ksu.zip")
}
finally {
    if (Test-Path $tempStaging) {
        Remove-Item -Recurse -Force $tempStaging
    }
}

Write-Output "Packaged deliverables in ${OutDir}:"
Write-Output " - aosp-tree/"
Write-Output " - AppScaler-kitchen-system.zip"
Write-Output " - AppScaler-kitchen-product.zip"
Write-Output " - AppScaler-magisk-ksu.zip"
