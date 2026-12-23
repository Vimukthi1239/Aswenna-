<#
.SYNOPSIS
  Safe Git auto-sync & live watcher for Aswenna (https://github.com/Vimukthi1239/Aswenna-.git).

.USAGE
  One-time sync now:
    .\git-sync.ps1
    .\git-sync.ps1 -Message "Updated marketplace UI"

  Continuous auto-update mode (watches for saved changes and auto-pushes to GitHub):
    .\git-sync.ps1 -Watch
    .\git-sync.ps1 -Watch -IntervalSeconds 45
#>
param(
  [string]$Message = "",
  [switch]$Watch,
  [int]$IntervalSeconds = 45,
  [string]$RemoteUrl = "https://github.com/Vimukthi1239/Aswenna-.git",
  [string]$Branch = "main"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

function Ensure-PreCommitHook {
  $hookDir = Join-Path $root ".git\hooks"
  if (-not (Test-Path $hookDir)) { return }
  $hookPath = Join-Path $hookDir "pre-commit"
  $hookContent = @'
#!/bin/sh
# Block sensitive files or accidental secret tokens from ever being committed
FORBIDDEN_FILES=$(git diff --cached --name-only | grep -E '(^|/)\.env($|\.)|\.(pem|key|p12|jks|mv\.db|trace\.db)$' | grep -v '\.env\.example$' || true)
if [ -n "$FORBIDDEN_FILES" ]; then
  echo "ERROR: Refusing to commit sensitive/database files:"
  echo "$FORBIDDEN_FILES"
  exit 1
fi

SECRET_HITS=$(git diff --cached -U0 | grep -E '^\+[^+].*(-----BEGIN [A-Z ]+PRIVATE KEY-----|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AIza[0-9A-Za-z_-]{30,}|AQ\.[A-Za-z0-9_-]{25,}|sk_live_[A-Za-z0-9]{20,})' || true)
if [ -n "$SECRET_HITS" ]; then
  echo "ERROR: Potential secret/API key detected in staged diff. Aborting commit."
  exit 1
fi
exit 0
'@
  [System.IO.File]::WriteAllText($hookPath, ($hookContent -replace "`r`n", "`n"))
}

function Initialize-RepoIfNeeded {
  if (-not (Test-Path (Join-Path $root ".git"))) {
    Write-Host "Initializing Git repository on branch '$Branch'..." -ForegroundColor Cyan
    git init -b $Branch | Out-Null
  }
  Ensure-PreCommitHook
  git config --local http.sslBackend openssl 2>$null

  $existingRemote = ""
  try { $existingRemote = (git remote get-url origin 2>$null) } catch {}
  if (-not $existingRemote) {
    git remote add origin $RemoteUrl
  } elseif ($existingRemote.Trim() -ne $RemoteUrl) {
    git remote set-url origin $RemoteUrl
  }
}

function Test-StagedSafety {
  $staged = git diff --cached --name-only
  foreach ($f in $staged) {
    if ($f -match '(^|/)\.env($|\.(?!example$))' -or $f -match '\.(pem|key|p12|jks|mv\.db|trace\.db)$') {
      throw "Security guard blocked sensitive file from being committed: $f"
    }
  }
  $addedLines = git diff --cached -U0 | Where-Object { $_ -match '^\+[^+]' }
  foreach ($line in $addedLines) {
    if ($line -match '(-----BEGIN [A-Z ]+PRIVATE KEY-----|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AIza[0-9A-Za-z_-]{30,}|AQ\.[A-Za-z0-9_-]{25,}|sk_live_[A-Za-z0-9]{20,})') {
      throw "Security guard detected a potential API key or private key in staged changes. Commit aborted."
    }
  }
}

function Invoke-Git([string[]]$GitArgs) {
  $prev = $ErrorActionPreference
  $ErrorActionPreference = "Continue"
  try {
    & git @GitArgs | Out-Host
    return [int]$LASTEXITCODE
  } finally {
    $ErrorActionPreference = $prev
  }
}

function Sync-Once([string]$CommitMsg) {
  Initialize-RepoIfNeeded

  $status = git status --porcelain
  if ($status) {
    [void](Invoke-Git @("add", "-A"))
    Test-StagedSafety

    $changedFiles = @(git diff --cached --name-only)
    if ($changedFiles.Count -gt 0) {
      if ([string]::IsNullOrWhiteSpace($CommitMsg)) {
        $preview = ($changedFiles | Select-Object -First 3) -join ", "
        if ($changedFiles.Count -gt 3) { $preview += " (+" + ($changedFiles.Count - 3) + " more)" }
        $timestamp = (Get-Date).ToString("yyyy-MM-dd HH:mm")
        $CommitMsg = "chore(sync): auto-update $timestamp - $preview"
      }
      Write-Host "Committing $($changedFiles.Count) file(s): $CommitMsg" -ForegroundColor Green
      $cCode = Invoke-Git @("commit", "-m", $CommitMsg)
      if ($cCode -ne 0) { throw "git commit failed." }
    }
  } else {
    Write-Host "Working tree clean — checking if local commits need pushing..." -ForegroundColor DarkGray
  }

  # Sync with remote branch safely before pushing (if remote branch already exists)
  $prev = $ErrorActionPreference
  $ErrorActionPreference = "Continue"
  $remoteHeads = & git ls-remote --heads origin $Branch 2>$null
  $lsCode = $LASTEXITCODE
  $ErrorActionPreference = $prev

  if ($lsCode -eq 0 -and -not [string]::IsNullOrWhiteSpace(($remoteHeads -join ""))) {
    [void](Invoke-Git @("fetch", "origin", $Branch))
    $mergeBase = ""
    $prev2 = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $mergeBase = & git merge-base HEAD "origin/$Branch" 2>$null
    $ErrorActionPreference = $prev2
    if ([string]::IsNullOrWhiteSpace(($mergeBase -join ""))) {
      # First-time link with an initialized GitHub repo (e.g. default README/LICENSE): merge keeping our project files on conflict
      $mCode = Invoke-Git @("merge", "origin/$Branch", "--allow-unrelated-histories", "-X", "ours", "--no-edit")
      if ($mCode -ne 0) {
        throw "Initial merge with remote '$Branch' had a conflict. Resolve manually before auto-pushing."
      }
    } else {
      $pullCode = Invoke-Git @("pull", "--rebase", "--autostash", "origin", $Branch)
      if ($pullCode -ne 0) {
        throw "Rebase conflict with remote '$Branch'. Resolve conflicts manually before auto-pushing."
      }
    }
  }

  Write-Host "Pushing to $RemoteUrl ($Branch)..." -ForegroundColor Cyan
  $pushCode = Invoke-Git @("push", "-u", "origin", $Branch)
  if ($pushCode -ne 0) {
    throw "git push failed. Ensure you are signed in to GitHub (Git Credential Manager)."
  }
  Write-Host "Synced with GitHub ($Branch) at $(Get-Date -Format 'HH:mm:ss')." -ForegroundColor Green
}

if (-not $Watch) {
  Sync-Once -CommitMsg $Message
} else {
  Write-Host "=== Aswenna Git Auto-Update Watcher Active ===" -ForegroundColor Green
  Write-Host "Remote : $RemoteUrl ($Branch)" -ForegroundColor Cyan
  Write-Host "Check  : Every $IntervalSeconds seconds (Press Ctrl+C to stop)" -ForegroundColor Cyan
  Sync-Once -CommitMsg $Message
  while ($true) {
    Start-Sleep -Seconds $IntervalSeconds
    $dirty = git status --porcelain
    if ($dirty) {
      try {
        Sync-Once -CommitMsg ""
      } catch {
        Write-Host "[Auto-Sync Warning] $($_.Exception.Message)" -ForegroundColor Yellow
      }
    }
  }
}
