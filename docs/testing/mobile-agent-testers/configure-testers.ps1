<#
.SYNOPSIS
  Creates or updates a companion `scene-capture-agent-testers` repo from
  `pierridotite/mobile-agent-testers` and configures Scene Capture defaults.
  Run this script directly in YOUR PowerShell terminal (never paste secrets in chat).
#>
param(
  [string]$RepoName = "scene-capture-agent-testers",
  [string]$TargetDir = "",
  [string]$Ref = "v0.5.0",
  [string]$Model = "gemini:gemini-3.5-flash-lite"
)

$ErrorActionPreference = "Stop"

function Write-Utf8NoBom {
  param(
    [string]$Path,
    [string]$Content
  )
  $normalized = $Content -replace "`r`n", "`n"
  [System.IO.File]::WriteAllText($Path, $normalized, (New-Object System.Text.UTF8Encoding($false)))
}

function Invoke-NativeQuiet {
  param([scriptblock]$Command)
  $prev = $ErrorActionPreference
  $ErrorActionPreference = "Continue"
  try {
    & $Command 2>$null | Out-Null
    return ($LASTEXITCODE -eq 0)
  } finally {
    $ErrorActionPreference = $prev
  }
}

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
  $repoExists = Invoke-NativeQuiet { gh repo view $RepoName }
  if (-not $repoExists) {
    Write-Host "Creating public testers repo '$RepoName' from template..."
    gh repo create $RepoName --public --template pierridotite/mobile-agent-testers
    if ($LASTEXITCODE -ne 0) { throw "gh repo create failed" }
  } else {
    Write-Host "GitHub repo '$RepoName' already exists; cloning to '$TargetDir'..."
  }

  $cloned = $false
  for ($attempt = 1; $attempt -le 5; $attempt++) {
    if (Test-Path $TargetDir) {
      $cloned = $true
      break
    }
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
      gh repo clone $RepoName "$TargetDir"
      if ($LASTEXITCODE -eq 0 -and (Test-Path $TargetDir)) {
        $cloned = $true
        break
      }
    } finally {
      $ErrorActionPreference = $prev
    }
    if ($attempt -lt 5) {
      Write-Host "Waiting for template repo initialization (retry $attempt/5)..."
      Start-Sleep -Seconds 2
    }
  }
  if (-not $cloned) { throw "gh repo clone failed for '$RepoName'" }
}

Push-Location $TargetDir
try {
  # Template populates asynchronously; wait briefly for setup.ps1 if missing
  for ($attempt = 1; $attempt -le 5; $attempt++) {
    if (Test-Path (Join-Path $TargetDir "setup.ps1")) { break }
    Write-Host "Waiting for template files (pull attempt $attempt/5)..."
    Start-Sleep -Seconds 2
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try { git pull --ff-only 2>$null | Out-Null } finally { $ErrorActionPreference = $prev }
  }

  # Check secret names only (never read secret values or ~/.mobile-agent-testers/)
  $secretNames = @()
  $prev = $ErrorActionPreference
  $ErrorActionPreference = "Continue"
  try {
    $rawSecrets = gh secret list --json name -q ".[].name" 2>$null
    if ($LASTEXITCODE -eq 0 -and $rawSecrets) {
      $secretNames = @($rawSecrets | ForEach-Object { "$_".Trim() } | Where-Object { $_ })
    }
  } finally {
    $ErrorActionPreference = $prev
  }

  if ($Model -like "gemini*") {
    $openssl = (Get-Command openssl -ErrorAction SilentlyContinue).Source
    if (-not $openssl) {
      $gitDir = Split-Path (Split-Path (Get-Command git).Source)
      $openssl = @("$gitDir\usr\bin\openssl.exe", "$env:ProgramFiles\Git\usr\bin\openssl.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
    }
    if (-not $openssl) { throw "openssl not found: install Git for Windows (winget install --id Git.Git)" }

    $repo = (gh repo view --json nameWithOwner -q .nameWithOwner).Trim()
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($repo)) { throw "Could not determine GitHub repository nameWithOwner" }

    $keyDir = Join-Path $HOME ".mobile-agent-testers"
    New-Item -ItemType Directory -Force -Path $keyDir | Out-Null
    $priv = Join-Path $keyDir (($repo -replace "/", "_") + ".pem")
    if (-not (Test-Path $priv)) {
      & $openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:4096 -out $priv
      if ($LASTEXITCODE -ne 0) { throw "openssl genpkey failed" }
      Write-Host "Private key created: $priv (keep it safe, never commit it)"
    }
    & $openssl pkey -in $priv -pubout -out (Join-Path $TargetDir "results_public.pem")
    if ($LASTEXITCODE -ne 0) { throw "openssl pkey export failed" }

    if ($secretNames -notcontains "ARTIFACT_PASSPHRASE") {
      $bytes = New-Object byte[] 32
      [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
      $passphrase = ($bytes | ForEach-Object { $_.ToString("x2") }) -join ""
      $passphrase | gh secret set ARTIFACT_PASSPHRASE
      if ($LASTEXITCODE -ne 0) { throw "gh secret set ARTIFACT_PASSPHRASE failed" }
      Remove-Variable passphrase
      Write-Host "Secret ARTIFACT_PASSPHRASE set"
    }

    $setGeminiKey = $true
    if ($secretNames -contains "GEMINI_API_KEY") {
      $ans = Read-Host "Secret GEMINI_API_KEY already exists. Replace it? (y/N)"
      if ($ans -ne "y" -and $ans -ne "Y") { $setGeminiKey = $false }
    }
    if ($setGeminiKey) {
      [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
      while ($true) {
        $secure = Read-Host "Paste your Google AI Studio API key for GEMINI_API_KEY (hidden)" -AsSecureString
        $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
        try { $plain = ([Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)).Trim() }
        finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
        if (-not $plain) { Write-Host "Nothing pasted, try again."; continue }

        $status = 0
        try {
          $status = [int](Invoke-WebRequest -Uri "https://generativelanguage.googleapis.com/v1beta/models?pageSize=1" -Headers @{ "x-goog-api-key" = $plain } -TimeoutSec 15 -UseBasicParsing -ErrorAction Stop).StatusCode
        } catch {
          if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
        }
        if ($status -in @(400, 401, 403)) {
          Write-Host "Google AI Studio refused this key (HTTP $status): paste another one."
          continue
        }
        if ($status -eq 200) {
          Write-Host "Key verified with Google AI Studio."
        } elseif ($status -eq 0) {
          Write-Host "Warning: could not verify key due to network timeout/error; saving anyway."
        }
        break
      }
      $plain | gh secret set GEMINI_API_KEY
      if ($LASTEXITCODE -ne 0) { throw "gh secret set GEMINI_API_KEY failed" }
      Remove-Variable plain
      Write-Host "Secret GEMINI_API_KEY set"
    }
  } else {
    $runSetup = $true
    if ($secretNames -contains "ARTIFACT_PASSPHRASE") {
      $ans = Read-Host "Secret ARTIFACT_PASSPHRASE already exists. Re-run .\setup.ps1? (y/N)"
      if ($ans -ne "y" -and $ans -ne "Y") { $runSetup = $false }
    }
    if ($runSetup) {
      Write-Host "Running interactive .\setup.ps1 (creates your local encryption key pair and Claude secret)..."
      powershell -ExecutionPolicy Bypass -File .\setup.ps1
      if ($LASTEXITCODE -ne 0) { throw "setup.ps1 failed" }
    }
  }

  # Copy Scene Capture brief
  Copy-Item (Join-Path $PackDir "AGENT_BRIEF.md") (Join-Path $TargetDir "AGENT_BRIEF.md") -Force

  # Merge 6 Scene Capture Android personas into personas.json (deduplicated by id)
  $existingPath = Join-Path $TargetDir "personas.json"
  $existing = @()
  if (Test-Path $existingPath) {
    $parsedExisting = Get-Content $existingPath -Raw -Encoding UTF8 | ConvertFrom-Json
    foreach ($item in $parsedExisting) {
      if ($null -ne $item.PSObject.Properties['value'] -and $null -eq $item.PSObject.Properties['id']) {
        foreach ($sub in $item.value) { $existing += $sub }
      } else {
        $existing += $item
      }
    }
  }
  $scPersonas = @()
  foreach ($item in (Get-Content (Join-Path $PackDir "personas-android.json") -Raw -Encoding UTF8 | ConvertFrom-Json)) {
    $scPersonas += $item
  }
  $scIds = @($scPersonas | ForEach-Object { $_.id })
  $merged = @($existing | Where-Object { $scIds -notcontains $_.id }) + $scPersonas
  $mergedJson = $merged | ConvertTo-Json -Depth 10
  if ($merged.Count -eq 1 -and -not $mergedJson.TrimStart().StartsWith("[")) { $mergedJson = "[$mergedJson]" }
  Write-Utf8NoBom -Path $existingPath -Content $mergedJson

  # Update workflow defaults for Scene Capture
  $wfPath = Join-Path $TargetDir ".github\workflows\agent-testers.yml"
  if (Test-Path $wfPath) {
    $wf = Get-Content $wfPath -Raw -Encoding UTF8
    $wf = $wf -replace '(android_personas:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"mateo_es_r100,elena_es_200pct,marcus_en_noperm,sofia_es_vintage,kenji_en_landscape,amina_ar_rtl"'
    $wf = $wf -replace '(ios_personas:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"none"'
    $wf = $wf -replace '(app_dir:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', '${1}.'
    $wf = $wf -replace '(app_id:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', '${1}io.scenecapture.app.foss'
    $wf = $wf -replace '(android_build:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"./gradlew :app:assembleFossDebug"'
    $wf = $wf -replace '(apk_path:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', '${1}app/build/outputs/apk/foss/debug/app-foss-debug.apk'
    $wf = $wf -replace '(source_repo:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', '${1}"AdriP-maker/Scene_Capture"'
    $wf = $wf -replace '(ref:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)"[^"]*"', "`${1}`"$Ref`""
    $wf = $wf -replace '(model:\r?\n\s+description:[^\r\n]+\r?\n\s+default:\s*)[^\r\n]+', "`${1}$Model"
    if ($wf -notmatch 'platforms;android-36') {
      $wf = $wf -replace '(uses:\s*actions/setup-java@v4\r?\n\s+with:\s*\{\s*distribution:\s*temurin,\s*java-version:\s*)"17"(\s*\}\r?\n)(\s*- uses:\s*gradle/actions/setup-gradle@v4)', "`${1}`"21`"`${2}      - name: Accept Android SDK licenses and ensure API 36 is installed`n        run: |`n          SDK_MANAGER=`"`${ANDROID_SDK_ROOT:-`$ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager`"`n          yes | `"`$SDK_MANAGER`" --licenses >/dev/null 2>&1 || true`n          `"`$SDK_MANAGER`" `"platforms;android-36`" `"build-tools;36.0.0`" >/dev/null`n`${3}"
    }
    if ($wf -notmatch '-camera-back emulated') {
      $wf = $wf -replace '(\s+disable-animations:\s*true\r?\n)(\s+emulator-options:\s*)([^\r\n]+)', "`${1}          emulator-boot-timeout: 300`n`${2}-no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim -camera-back emulated -dns-server 127.0.0.1"
    }
    $wf = $wf -replace '(android:\r?\n\s+needs:\s*\[plan,\s*build-android\][\s\S]*?strategy:\r?\n\s+fail-fast:\s*false\r?\n\s+max-parallel:\s*)10', '${1}1'
    Write-Utf8NoBom -Path $wfPath -Content $wf
  }

  git add results_public.pem AGENT_BRIEF.md personas.json .github/workflows/agent-testers.yml
  $diff = git status --porcelain
  if ($diff) {
    git commit -m "chore: configure Scene Capture ($Ref) brief and 6 Android personas"
    git push
  } else {
    Write-Host "No changes to commit."
  }

  Write-Host ""
  Write-Host "Ready! Trigger a run against Scene Capture ($Ref) with:" -ForegroundColor Green
  Write-Host "  gh workflow run agent-testers.yml -f source_repo=AdriP-maker/Scene_Capture -f ref=$Ref -f model=$Model -f app_dir=. -f app_id=io.scenecapture.app.foss -f android_build=`"./gradlew :app:assembleFossDebug`" -f apk_path=`"app/build/outputs/apk/foss/debug/app-foss-debug.apk`" -f android_personas=mateo_es_r100,elena_es_200pct,marcus_en_noperm,sofia_es_vintage,kenji_en_landscape,amina_ar_rtl -f ios_personas=none"
} finally {
  Pop-Location
}
