<#
.SYNOPSIS
  Otomatis: cari zip terbaru Rr Pro EQ di Downloads, ekstrak, init git, push ke GitHub.
  Pola untuk pemula: cukup tempel token, jalankan, selesai.

  Catatan penting:
  - Token GitHub classic wajib scope "repo" DAN "workflow" (file .github/workflows butuh scope workflow).
  - Push memakai --force; cocok untuk repo latihan/kosong.
  - URL remote dibersihkan dari token setelah push.
#>

$ErrorActionPreference = "Stop"

# ===== Konfigurasi (ubah di sini bila repo berbeda) =====
$RepoOwner      = "Stev303"
$RepoName       = "RRproEQ2"
$Branch         = "main"
$ZipPattern     = "rrpro-eq*.zip"
$CommitMessage  = "Initial Rr Pro EQ: Compose rack UI, native DSP skeleton, Listen AI flow"
# ========================================================

# 1. Cari zip terbaru di Downloads
$ZipFile = Get-ChildItem "$env:USERPROFILE\Downloads\$ZipPattern" -File -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if (-not $ZipFile) {
    Write-Error "Tidak ada file '$ZipPattern' di folder Downloads. Unduh/ekspor zip proyek dulu."
    exit 1
}
Write-Host "Zip ditemukan: $($ZipFile.FullName)" -ForegroundColor Cyan

# 2. Git terpasang?
if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    Write-Error "Git tidak ditemukan. Instal Git for Windows: https://git-scm.com/download/win"
    exit 1
}

# 3. Token GitHub (scope: repo + workflow)
$Token = Read-Host "Tempel Token GitHub (scope repo + workflow)"
if ([string]::IsNullOrWhiteSpace($Token)) {
    Write-Error "Token GitHub tidak boleh kosong."
    exit 1
}

# 4. Ekstrak ke folder kerja bersih
$WorkDir = "$env:USERPROFILE\Downloads\RrProEQ-Unified-Repo"
if (Test-Path $WorkDir) { Remove-Item -Recurse -Force $WorkDir }
New-Item -ItemType Directory -Path $WorkDir | Out-Null
Expand-Archive -Path $ZipFile.FullName -DestinationPath $WorkDir -Force

# 5. Temukan folder proyek (zip bisa berisi folder pembungkus)
$ProjectDir = $WorkDir
$candidates = Get-ChildItem $WorkDir -Directory
foreach ($dir in $candidates) {
    if ((Test-Path "$($dir.FullName)\app\build.gradle.kts") -or (Test-Path "$($dir.FullName)\gradlew")) {
        $ProjectDir = $dir.FullName
        break
    }
}
if (-not ((Test-Path "$ProjectDir\app\build.gradle.kts") -or (Test-Path "$ProjectDir\gradlew"))) {
    Write-Error "Struktur proyek tidak ditemukan di dalam zip (harus ada app/build.gradle.kts atau gradlew)."
    exit 1
}
Set-Location $ProjectDir
Write-Host "Folder proyek: $ProjectDir" -ForegroundColor DarkGray

# 6. Init git dan identitas
if (-not (Test-Path .git)) { & git init }
if ($LASTEXITCODE -ne 0) { Write-Error "git init gagal"; exit 1 }
& git branch -M $Branch
git config user.name  $RepoOwner
git config user.email "$RepoOwner@users.noreply.github.com"

# 7. Stage semua + commit
git add -A -f
$staged = git diff --cached --name-only
if (-not $staged) {
    Write-Warning "Tidak ada berkas baru untuk di-commit. Pastikan zip berisi proyek lengkap."
}
git commit -m $CommitMessage
if ($LASTEXITCODE -ne 0) {
    Write-Warning "Commit dilewati (mungkin tidak ada perubahan); tetap melanjutkan push."
}

# 8. Remote dengan token di URL, lalu push --force
$remoteClean = "https://github.com/$RepoOwner/$RepoName.git"
$remoteAuth  = "https://${RepoOwner}:$Token@github.com/$RepoOwner/$RepoName.git"
git remote remove origin 2>$null | Out-Null
git remote add origin $remoteAuth

& git push -u origin $Branch --force
if ($LASTEXITCODE -ne 0) {
    Write-Error "Push gagal. Cek: token scope (repo + workflow), nama repo, atau koneksi jaringan."
    git remote set-url origin $remoteClean
    exit 1
}

# 9. Bersihkan token dari .git/config
git remote set-url origin $remoteClean

Write-Host ""
Write-Host "Push berhasil ke https://github.com/$RepoOwner/$RepoName" -ForegroundColor Green
Write-Host "CI Actions : https://github.com/$RepoOwner/$RepoName/actions" -ForegroundColor Green
Write-Host "Branch     : $Branch" -ForegroundColor Green
Write-Host "Bila kredensial tersimpan di Windows, hapus dengan:" -ForegroundColor DarkGray
Write-Host "  git credential-manager erase https://github.com" -ForegroundColor DarkGray
