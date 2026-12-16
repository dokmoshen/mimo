<#
.SYNOPSIS
    Поднимает версию Mimo и отправляет коммит в main.
    GitHub Actions (.github/workflows/release.yml) сам собирает, подписывает
    и публикует GitHub Release v<Version> с APK mimo-release.apk, после чего
    обновляет docs/download/mimo-release.apk на сайте.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts/release.ps1 -Version 1.14.1 -Notes "Исправлен вылет ..."

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts/release.ps1 -Version 1.14.1 -NotesFile C:\notes.md
#>
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [string]$Notes = '',
    [string]$NotesFile = '',
    [switch]$NoPush
)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Find-Git {
    $cmd = Get-Command git -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    foreach ($path in 'C:\Program Files\Git\cmd\git.exe', 'C:\Program Files (x86)\Git\cmd\git.exe') {
        if (Test-Path $path) { return $path }
    }
    throw 'git не найден. Установите Git for Windows или добавьте его в PATH.'
}

function Find-RepoRoot {
    $root = Split-Path -Parent $PSScriptRoot
    if (-not (Test-Path (Join-Path $root 'app\build.gradle.kts'))) {
        throw "Не найден app\build.gradle.kts рядом со скриптом: $root"
    }
    return $root
}

if ($Version -notmatch '^\d+\.\d+\.\d+$') {
    throw "Версия должна быть в формате X.Y.Z, например 1.14.1 (получено: $Version)"
}

$git = Find-Git
$root = Find-RepoRoot
$gradleFile = Join-Path $root 'app\build.gradle.kts'
$releaseNotesFile = Join-Path $root 'release-notes.md'

$gradle = [System.IO.File]::ReadAllText($gradleFile)
$codeMatch = [regex]::Match($gradle, '(?m)^(\s*versionCode\s*=\s*)(\d+)(\s*)$')
$nameMatch = [regex]::Match($gradle, '(?m)^(\s*versionName\s*=\s*")([^"]+)("\s*)$')
if (-not $codeMatch.Success -or -not $nameMatch.Success) {
    throw 'Не удалось найти versionCode/versionName в app\build.gradle.kts'
}

$currentCode = [int]$codeMatch.Groups[2].Value
$currentName = $nameMatch.Groups[2].Value
$currentVersion = [version]$currentName
$newVersion = [version]$Version
if ($newVersion -le $currentVersion) {
    throw "Новая версия $Version должна быть больше текущей $currentName"
}
$newCode = $currentCode + 1

$notesText = $Notes
if ($NotesFile) {
    if (-not (Test-Path $NotesFile)) { throw "Файл с описанием релиза не найден: $NotesFile" }
    $notesText = [System.IO.File]::ReadAllText((Resolve-Path $NotesFile))
}
$notesText = $notesText.Trim()
if (-not $notesText) {
    throw 'Укажите описание релиза: -Notes "..." или -NotesFile путь. Оно попадёт в GitHub Release и в диалог обновления приложения.'
}

$utf8 = New-Object System.Text.UTF8Encoding($false)

$newGradle = $gradle
$newGradle = [regex]::Replace($newGradle, '(?m)^(\s*versionCode\s*=\s*)\d+(\s*)$', "`${1}$newCode`${2}")
$newGradle = [regex]::Replace($newGradle, '(?m)^(\s*versionName\s*=\s*")[^"]+("\s*)$', "`${1}$Version`${2}")
[System.IO.File]::WriteAllText($gradleFile, $newGradle, $utf8)
[System.IO.File]::WriteAllText($releaseNotesFile, $notesText + "`n", $utf8)

Write-Output "Версия: $currentName ($currentCode) -> $Version ($newCode)"

& $git -C $root add -- app/build.gradle.kts release-notes.md
if ($LASTEXITCODE -ne 0) { throw 'git add завершился с ошибкой' }

& $git -C $root commit -m "Release v$Version"
if ($LASTEXITCODE -ne 0) { throw 'git commit завершился с ошибкой' }

if ($NoPush) {
    Write-Output 'Коммит создан локально (-NoPush). Отправьте его вручную: git push origin main'
} else {
    & $git -C $root push origin main
    if ($LASTEXITCODE -ne 0) { throw 'git push завершился с ошибкой' }
    Write-Output 'Коммит отправлен в main. GitHub Actions запустит сборку, подпись и публикацию релиза:'
    Write-Output '  https://github.com/dokmoshen/mimo/actions/workflows/release.yml'
}
