<#
.SYNOPSIS
  Push repository Rr Pro EQ ke GitHub dari Windows PowerShell.

.DESCRIPTION
  Menginisialisasi git (jika belum ada), commit seluruh berkas, lalu push ke branch
  utama memakai Personal Access Token (PAT) GitHub. Token tidak disimpan di
  .git/config pada akhir script.

.PARAMETER RepoUrl
  HTTPS URL repo, default: https://github.com/Stev303/RRproEQ2.git

.PARAMETER Token
  GitHub PAT. Classic token: scope "repo". Fine-grained token: permission Contents = Read and write.

.PARAMETER GitUser
  Nama author commit pada repo ini (tanpa perlu akun Git global).

.PARAMETER GitEmail
  Email author commit pada repo ini.

.PARAMETER Branch
  Nama branch utama, default: main.

.PARAMETER CommitMessage
  Pesan commit.

.PARAMETER Force
  Tambahkan --force pada push (hati-hati bila repo sudah berisi commit).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\push-to-github.ps1 -Token "ghp_xxxxxxxx"

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\push-to-github.ps1 `
    -RepoUrl "https://github.com/Stev303/RRproEQ2.git" `
    -Token "ghp_xxxxxxxx"
#>

param(
    [string]$RepoUrl = "https://github.com/Stev303/RRproEQ2.git",

    [Parameter(Mandatory = $true)]
    [string]$Token,

    [string]$GitUser = "rrpro-dev",
    [string]$GitEmail = "rrpro-dev@users.noreply.github.com",

    [string]$Branch = "main",
    [string]$CommitMessage = "Initial Rr Pro EQ: Compose rack UI, native DSP skeleton, Listen AI flow",

    [switch]$Force
)

$ErrorActionPreference = "Stop"

# Lokasi folder script: PSScriptRoot (mode -File), fallback ke working directory
# (dipakai bila script di-dot-source / dijalankan dari editor).
$ProjectRoot = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($ProjectRoot)) {
    $ProjectRoot = (Get-Location).ProviderPath
}
Set-Location $ProjectRoot

function Invoke-Git {
    param([string[]]$Arguments)
    & git @Arguments
    if ($LASTEXITCODE -ne 0) {
        Write-Host "[GAGAL] git $($Arguments -join ' ')" -ForegroundColor Red
        exit 1
    }
}

Write-Host "== Rr Pro EQ -> GitHub ==" -ForegroundColor Cyan
Write-Host "Folder kerja: $ProjectRoot" -ForegroundColor DarkGray

# 0. Sanity check: file proyek harus ada di folder ini
if (-not (Test-Path "gradlew") -and -not (Test-Path "app/build.gradle.kts")) {
    Write-Host "Peringatan: file proyek (gradlew / app/build.gradle.kts) tidak ditemukan di folder ini." -ForegroundColor Yellow
    Write-Host "Jalankan script dari dalam folder hasil ekstraksi zip (rrpro-eq)." -ForegroundColor Yellow
}

# 1. Prasyarat: Git terpasang
if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    Write-Host "Git tidak ditemukan. Instal Git for Windows: https://git-scm.com/download/win" -ForegroundColor Red
    exit 1
}

# 2. Validasi URL
if ($RepoUrl -notmatch "^https://github\.com/.+\.git$") {
    Write-Host "RepoUrl harus HTTPS URL GitHub yang diakhiri .git, contoh: https://github.com/Stev303/RRproEQ2.git" -ForegroundColor Red
    exit 1
}

# 3. URL terautentikasi: https://<token>@github.com/owner/repo.git
$AuthUrl = "https://" + $Token + "@" + $RepoUrl.Substring("https://".Length)

# 4. Init repo (tanpa -b agar kompatibel Git lama), lalu rename branch
if (-not (Test-Path .git)) {
    & git init
    if ($LASTEXITCODE -ne 0) { Write-Host "[GAGAL] git init" -ForegroundColor Red; exit 1 }
}
Invoke-Git @("branch", "-M", $Branch)

# 5. Identitas lokal (hanya untuk repo ini)
git config user.name  $GitUser
git config user.email $GitEmail

# 6. Remote: ganti bila sudah ada
git remote remove origin 2>$null | Out-Null
Invoke-Git @("remote", "add", "origin", $AuthUrl)

# 7. Add + commit
Invoke-Git @("add", ".")
$porcelain = git status --porcelain
if ($porcelain) {
    Invoke-Git @("commit", "-m", $CommitMessage)
} else {
    Write-Host "Tidak ada perubahan baru; langsung push." -ForegroundColor Yellow
}

# 8. Push
if ($Force) {
    Invoke-Git @("push", "-u", "origin", $Branch, "--force")
} else {
    Invoke-Git @("push", "-u", "origin", $Branch)
}

# 9. Bersihkan token dari .git/config (remote kembali ke URL bersih)
git remote set-url origin $RepoUrl

Write-Host ""
Write-Host "Selesai. Branch '$Branch' ter-push ke $RepoUrl" -ForegroundColor Green
Write-Host "Pantau build CI di tab Actions repo Anda." -ForegroundColor Green
Write-Host "Bila Git Credential Manager sempat menyimpan token, hapus dengan:" -ForegroundColor DarkGray
Write-Host "  git credential-manager erase https://github.com" -ForegroundColor DarkGray
