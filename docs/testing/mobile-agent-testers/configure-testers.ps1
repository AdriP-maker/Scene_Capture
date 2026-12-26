<#
.SYNOPSIS
  Creates or updates a companion `scene-capture-agent-testers` repo from
  `pierridotite/mobile-agent-testers` and configures Scene Capture defaults.
  Run this script directly in YOUR PowerShell terminal (never paste secrets in chat).
#>
param(
  [string]$RepoName = "scene-capture-agent-testers",
  [string]$TargetDir = "",
  [string]$Ref = "v0.1.2"
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw "Install GitHub CLI: winget install --id GitHub.cli" }
if (-not (Get-Command git -ErrorAction SilentlyContinue)) { throw "Install Git: winget install --id Git.Git" }

gh auth status *> $null
if ($LASTEXITCODE -ne 0) { throw "Authenticate first: gh auth login" }

$PackDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$SceneCaptureRoot = Resolve-Path (Join-Path $PackDir "..\..\..")
if ([string]::IsNullOrWhiteSpace($TargetDir)) {
  $TargetDir = Join-Path (Split-Path -Parent $SceneCaptureRoot) $RepoName
}

if (-not (Test-Path $TargetDir)) {
  Write-Host "Creating public testers repo '$RepoName' at '$TargetDir'..."
  gh repo create $RepoName --public --template pierridotite/mobile-agent-testers --clone -- "$TargetDir"
  if ($LASTEXITCODE -ne 0) { throw "gh repo create failed" }
}

Push-Location $TargetDir
try {
  $pubKey = Join-Path $TargetDir "results_public.pem"
  $runSetup = $true
  if (Test-Path $pubKey) {
    $ans = Read-Host "results_public.pem already exists. Re-run .\setup.ps1? (y/N)"
    if ($ans -ne "y" -and $ans -ne "Y") { $runSetup = $false }
  }
  if ($runSetup) {
    Write-Host "Running interactive .\setup.ps1 (creates your local encryption key pair and Claude secret)..."
    powershell -ExecutionPolicy Bypass -File .\setup.ps1
    if ($LASTEXITCODE -ne 0) { throw "setup.ps1 failed" }
  }

  # Copy Scene Capture brief
  Copy-Item (Join-Path $PackDir "AGENT_BRIEF.md") (Join-Path $TargetDir "AGENT_BRIEF.md") -Force

  # Merge 6 Scene Capture Android personas into personas.json (deduplicated by id)
  $existingPath = Join-Path $TargetDir "personas.json"
  $existing = @()
  if (Test-Path $existingPath) {
    $existing = @(Get-Content $existingPath -Raw | ConvertFrom-Json)
  }
  $scPersonas = @(Get-Content (Join-Path $PackDir "personas-android.json") -Raw | ConvertFrom-Json)
  $scIds = @($scPersonas | ForEach-Object { $_.id })
  $merged = @($existing | Where-Object { $scIds -notcontains $_.id }) + $scPersonas
  $merged | ConvertTo-Json -Depth 10 | Set-Content $existingPath -Encoding UTF8

  # Update workflow defaults for Scene Capture
  $wfPath = Join-Path $TargetDir ".github\workflows\agent-testers.yml"
  if (Test-Path $wfPath) {
    $wf = Get-Content $wfPath -Raw
    $wf = $wf -replace '(android_personas:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"mateo_es_r100,elena_es_200pct,marcus_en_noperm,sofia_es_vintage,kenji_en_landscape,amina_ar_rtl"'
    $wf = $wf -replace '(ios_personas:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"none"'
    $wf = $wf -replace '(app_dir:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', '${1}.'
    $wf = $wf -replace '(app_id:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', '${1}io.scenecapture.app.foss'
    $wf = $wf -replace '(android_build:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"./gradlew :app:assembleFossDebug"'
    $wf = $wf -replace '(apk_path:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', '${1}app/build/outputs/apk/foss/debug/app-foss-debug.apk'
    $wf = $wf -replace '(source_repo:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"AdriP-maker/Scene_Capture"'
    $wf = $wf -replace '(ref:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', "`${1}`"$Ref`""
    Set-Content $wfPath $wf -Encoding UTF8
  }

  git add AGENT_BRIEF.md personas.json .github/workflows/agent-testers.yml
  $diff = git status --porcelain
  if ($diff) {
    git commit -m "chore: configure Scene Capture ($Ref) brief and 6 Android personas"
    git push
  } else {
    Write-Host "No changes to commit."
  }

  Write-Host ""
  Write-Host "Ready! Trigger a run against Scene Capture ($Ref) with:" -ForegroundColor Green
  Write-Host "  gh workflow run agent-testers.yml -f source_repo=AdriP-maker/Scene_Capture -f ref=$Ref -f app_dir=. -f app_id=io.scenecapture.app.foss -f android_build=`"./gradlew :app:assembleFossDebug`" -f apk_path=`"app/build/outputs/apk/foss/debug/app-foss-debug.apk`" -f android_personas=mateo_es_r100,elena_es_200pct,marcus_en_noperm,sofia_es_vintage,kenji_en_landscape,amina_ar_rtl -f ios_personas=none"
} finally {
  Pop-Location
}
