<#
.SYNOPSIS
  Satu klik: cari zip terbaru Rr Pro EQ di Downloads, ekstrak, push ke GitHub.
  Skrip ini berhenti dengan pesan jelas pada tiap titik gagal.

  Yang dibutuhkan:
  1. Git for Windows terpasang (https://git-scm.com/download/win)
  2. Repo GitHub kosong: https://github.com/Stev303/RRproEQ2
  3. Personal Access Token dengan scope: repo + workflow
#>

# ===== Konfigurasi =====
$RepoOwner  = "Stev303"
$RepoName   = "RRproEQ2"
$Branch     = "main"
$ZipPattern = "rrpro-eq*.zip"
$CommitMsg  = "Initial Rr Pro EQ: Compose rack UI, native DSP skeleton, Listen AI flow"
# ======================

function Stop-AndWait($message) {
    Write-Host ""
    Write-Host "GAGAL: $message" -ForegroundColor Red
    Write-Host "Salin seluruh teks merah ini ke chat untuk bantuan lanjutan." -ForegroundColor Yellow
    Write-Host ""
    Read-Host "Tekan Enter untuk menutup jendela"
    exit 1
}

Write-Host "=== Rr Pro EQ push helper ===" -ForegroundColor Cyan
Write-Host "PowerShell $($PSVersionTable.PSVersion) | User: $env:USERNAME" -ForegroundColor DarkGray

# 1. Git terpasang?
if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    Stop-AndWait "Git tidak ditemukan. Instal Git for Windows dari https://git-scm.com/download/win , buka ulang PowerShell, lalu jalankan lagi."
}
Write-Host (git --version) -ForegroundColor DarkGray

# 2. Lokasi Downloads (lokal maupun OneDrive yang memindahkan folder)
$downloadsCandidates = @(
    "$env:USERPROFILE\Downloads",
    "$env:OneDrive\Downloads",
    "$env:OneDriveCommercial\Downloads",
    "$env:USERPROFILE\OneDrive\Downloads"
)
$downloads = $downloadsCandidates | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $downloads) { Stop-AndWait "Folder Downloads tidak ditemukan." }
Write-Host "Folder Downloads: $downloads" -ForegroundColor DarkGray

# 3. Cari zip terbaru
$ZipFile = Get-ChildItem $downloads -Filter $ZipPattern -File -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $ZipFile) {
    Stop-AndWait "Tidak ada file '$ZipPattern' di $downloads . Unduh zip proyek dari chat ini terlebih dahulu."
}
Write-Host "Zip ditemukan: $($ZipFile.FullName) ($([math]::Round($ZipFile.Length / 1KB)) KB)" -ForegroundColor Green

# 4. Token GitHub
$Token = (Read-Host "Tempel GitHub Token (scope: repo + workflow)").Trim()
if ([string]::IsNullOrWhiteSpace($Token)) { Stop-AndWait "Token kosong. Buat PAT di GitHub: Settings -> Developer settings -> Personal access tokens, centang repo dan workflow." }
if ($Token -notmatch '^(ghp_|gho_|ghu_|ghs_|github_pat_)') {
    Write-Host "Peringatan: format token tidak umum (harus diawali ghp_/github_pat_/gho_...). Pastikan ini Personal Access Token, bukan password akun." -ForegroundColor Yellow
}

# 5. Ekstrak ke folder bersih
$WorkDir = Join-Path $downloads "RrProEQ-Unified-Repo"
if (Test-Path $WorkDir) { Remove-Item -Recurse -Force $WorkDir }
New-Item -ItemType Directory -Path $WorkDir | Out-Null
try {
    Expand-Archive -Path $ZipFile.FullName -DestinationPath $WorkDir -Force
} catch {
    Stop-AndWait "Ekstrak zip gagal: $($_.Exception.Message)"
}

# 6. Temukan folder proyek (zip boleh punya folder pembungkus)
$ProjectDir = $null
$markers = @("app\build.gradle.kts", "settings.gradle.kts", "gradlew")
$dirs = New-Object System.Collections.Generic.List[object]
if ($markers | Where-Object { Test-Path (Join-Path $WorkDir $_) }) { $dirs.Add((Get-Item $WorkDir)) }
Get-ChildItem $WorkDir -Directory -Recurse -Depth 2 -ErrorAction SilentlyContinue | ForEach-Object { $dirs.Add($_) }
foreach ($dir in $dirs) {
    foreach ($marker in $markers) {
        if (Test-Path (Join-Path $dir.FullName $marker)) { $ProjectDir = $dir.FullName; break }
    }
    if ($ProjectDir) { break }
}
if (-not $ProjectDir) {
    Write-Host "Isi hasil ekstrak:" -ForegroundColor Yellow
    Get-ChildItem $WorkDir -Recurse -Depth 1 | Select-Object -ExpandProperty FullName | Out-Host
    Stop-AndWait "Penanda proyek (app/build.gradle.kts) tidak ditemukan di dalam zip."
}
Set-Location $ProjectDir
Write-Host "Folder proyek: $ProjectDir" -ForegroundColor Green

# 7. Init git + identitas lokal
& git init | Out-Host
if ($LASTEXITCODE -ne 0) { Stop-AndWait "git init gagal." }
& git branch -M $Branch
git config user.name  $RepoOwner
git config user.email "$RepoOwner@users.noreply.github.com"

# 8. Stage + commit
git add -A -f
$staged = @(git diff --cached --name-only)
if ($staged.Count -eq 0) { Stop-AndWait "Tidak ada berkas yang di-stage; kemungkinan isi zip kosong atau salah folder." }
Write-Host "$($staged.Count) berkas disiapkan untuk commit." -ForegroundColor DarkGray
git commit -m $CommitMsg | Out-Host
if ($LASTEXITCODE -ne 0) { Stop-AndWait "git commit gagal; lihat pesan git di atas." }

# 9. Remote (token di URL untuk push, dibersihkan di akhir)
$remoteClean = "https://github.com/$RepoOwner/$RepoName.git"
$remoteAuth  = "https://${RepoOwner}:$Token@github.com/$RepoOwner/$RepoName.git"
git remote remove origin 2>$null | Out-Null
git remote add origin $remoteAuth

# 10. Pre-flight: pastikan repo ada dan token berlaku sebelum push
Write-Host "Memeriksa akses ke repo..." -ForegroundColor DarkGray
& git ls-remote origin 2>&1 | Out-Host
if ($LASTEXITCODE -ne 0) {
    git remote set-url origin $remoteClean
    Stop-AndWait "Tidak bisa membaca $remoteClean . Penyebab: (a) repo belum dibuat di GitHub; (b) token kurang scope 'repo' dan 'workflow'; (c) nama repo salah (default: RRproEQ2); (d) jaringan/proksi."
}

# 11. Push paksa (repo latihan/kosong)
& git push -u origin "$Branch" --force 2>&1 | Out-Host
if ($LASTEXITCODE -ne 0) {
    git remote set-url origin $remoteClean
    Stop-AndWait "Push gagal. Pesan git di atas biasanya 403 (scope token), 404 (repo tidak ada), atau masalah jaringan."
}

# 12. Bersihkan token dari .git/config
git remote set-url origin $remoteClean

Write-Host ""
Write-Host "SUKSES -> https://github.com/$RepoOwner/$RepoName" -ForegroundColor Green
Write-Host "Build CI -> https://github.com/$RepoOwner/$RepoName/actions" -ForegroundColor Green
Write-Host "Branch: $Branch | berkas: $($staged.Count)" -ForegroundColor DarkGray
Write-Host ""
Read-Host "Tekan Enter untuk menutup jendela"
