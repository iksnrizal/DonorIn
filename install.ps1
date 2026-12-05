[CmdletBinding()]
param(
    [ValidatePattern('^v\d+(\.\d+){0,2}$')]
    [string]$Version = 'v1.0.1'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$repository = 'iksnrizal/DonorIn'
$assetName = "DonorIn-$Version-windows-x64.jar"
$apiBase = "https://api.github.com/repos/$repository"
$headers = @{
    Accept = 'application/vnd.github+json'
    'X-GitHub-Api-Version' = '2022-11-28'
}
$token = $env:GH_TOKEN
if (-not $token) {
    $token = $env:GITHUB_TOKEN
}
if (-not $token) {
    $gh = Get-Command gh.exe -ErrorAction SilentlyContinue
    if ($gh) {
        $token = (& $gh.Source auth token 2>$null | Out-String).Trim()
        if ($LASTEXITCODE -ne 0) {
            $token = $null
        }
    }
}
if ($token) {
    $headers.Authorization = "Bearer $token"
}
$javaHomeCandidates = @()

function Add-JavaHomeCandidate {
    param([string]$Path)

    if ($Path -and (Test-Path (Join-Path $Path 'bin\java.exe'))) {
        $script:javaHomeCandidates += (Resolve-Path $Path).Path
    }
}

function Find-Java25 {
    $script:javaHomeCandidates = @()

    Add-JavaHomeCandidate $env:JAVA_HOME
    Add-JavaHomeCandidate ([Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine'))

    $javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($javaCommand) {
        Add-JavaHomeCandidate (Split-Path (Split-Path $javaCommand.Source -Parent) -Parent)
    }

    foreach ($directory in @(
        "$env:ProgramFiles\Microsoft",
        "$env:ProgramFiles\Eclipse Adoptium",
        "$env:ProgramFiles\Java"
    )) {
        if (Test-Path $directory) {
            Get-ChildItem $directory -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match '25' } |
                ForEach-Object { Add-JavaHomeCandidate $_.FullName }
        }
    }

    foreach ($javaHome in ($script:javaHomeCandidates | Select-Object -Unique)) {
        $javaExe = Join-Path $javaHome 'bin\java.exe'
        $previousErrorActionPreference = $ErrorActionPreference
        try {
            $ErrorActionPreference = 'Continue'
            $versionOutput = (& $javaExe -version 2>&1 | Out-String)
        }
        finally {
            $ErrorActionPreference = $previousErrorActionPreference
        }
        if ($versionOutput -match 'version "25(?:\.|")') {
            return $javaHome
        }
    }

    return $null
}

if (-not $IsWindows -and $env:OS -ne 'Windows_NT') {
    throw 'Installer ini hanya mendukung Windows x64.'
}
if (-not [Environment]::Is64BitOperatingSystem) {
    throw "DonorIn $Version hanya tersedia untuk Windows x64."
}

$javaHome = Find-Java25
if (-not $javaHome) {
    $winget = Get-Command winget.exe -ErrorAction SilentlyContinue
    if (-not $winget) {
        throw 'JDK 25 tidak ditemukan dan winget tidak tersedia. Pasang JDK 25 x64 dari https://learn.microsoft.com/java/openjdk/download terlebih dahulu.'
    }

    Write-Host 'JDK 25 belum ditemukan. Memasang Microsoft OpenJDK 25...'
    & $winget.Source install --id Microsoft.OpenJDK.25 --exact --source winget --accept-package-agreements --accept-source-agreements
    if ($LASTEXITCODE -ne 0) {
        throw "Pemasangan JDK 25 gagal dengan kode keluar $LASTEXITCODE."
    }
    $javaHome = Find-Java25
}
if (-not $javaHome) {
    throw 'JDK 25 tidak ditemukan setelah pemasangan. Tutup dan buka kembali PowerShell, lalu jalankan installer lagi.'
}

$installDirectory = Join-Path $env:LOCALAPPDATA 'Programs\DonorIn'
$jarPath = Join-Path $installDirectory $assetName
$checksumPath = Join-Path $installDirectory "$assetName.sha256"
New-Item -ItemType Directory -Path $installDirectory -Force | Out-Null

try {
    $release = Invoke-RestMethod -Uri "$apiBase/releases/tags/$Version" -Headers $headers -UseBasicParsing
    $jarAsset = $release.assets | Where-Object { $_.name -eq $assetName } | Select-Object -First 1
    $checksumAsset = $release.assets | Where-Object { $_.name -eq "$assetName.sha256" } | Select-Object -First 1
    if (-not $jarAsset -or -not $checksumAsset) {
        throw "Aset JAR atau checksum tidak ditemukan pada rilis $Version."
    }

    $downloadHeaders = $headers.Clone()
    $downloadHeaders.Accept = 'application/octet-stream'
    Invoke-WebRequest -Uri "$apiBase/releases/assets/$($jarAsset.id)" -Headers $downloadHeaders -OutFile $jarPath -UseBasicParsing
    Invoke-WebRequest -Uri "$apiBase/releases/assets/$($checksumAsset.id)" -Headers $downloadHeaders -OutFile $checksumPath -UseBasicParsing
}
catch {
    throw "Gagal mengunduh aset rilis $Version. Pastikan rilis dapat diakses. Untuk repositori privat, autentikasi GitHub CLI atau atur GH_TOKEN/GITHUB_TOKEN dengan izin baca konten. Detail: $($_.Exception.Message)"
}

$expectedHash = (Get-Content $checksumPath -Raw).Trim().Split(' ')[0]
$actualHash = (Get-FileHash -Path $jarPath -Algorithm SHA256).Hash
if ($actualHash -ne $expectedHash) {
    Remove-Item $jarPath -Force
    throw 'Checksum JAR tidak cocok. File unduhan dihapus; silakan coba lagi.'
}

$javawPath = Join-Path $javaHome 'bin\javaw.exe'
if (-not (Test-Path $javawPath)) {
    $javawPath = Join-Path $javaHome 'bin\java.exe'
}

$startMenuDirectory = Join-Path ([Environment]::GetFolderPath('Programs')) 'DonorIn'
New-Item -ItemType Directory -Path $startMenuDirectory -Force | Out-Null
$shortcutPath = Join-Path $startMenuDirectory 'DonorIn.lnk'
$shell = New-Object -ComObject WScript.Shell
$shortcut = $shell.CreateShortcut($shortcutPath)
$shortcut.TargetPath = $javawPath
$shortcut.Arguments = "-jar `"$jarPath`""
$shortcut.WorkingDirectory = $installDirectory
$shortcut.Description = 'Jalankan aplikasi DonorIn'
$shortcut.Save()

Write-Host "DonorIn $Version berhasil dipasang di: $installDirectory"
Write-Host 'Jalankan melalui Start Menu > DonorIn.'
