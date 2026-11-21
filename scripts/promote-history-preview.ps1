<#
.SYNOPSIS
Review and promote a Hibari history preview to the 1.20.1 branch.

.DESCRIPTION
Without -Publish, prints the exact commits, trees and change summary. Publishing
requires both expected SHAs; a rewritten history additionally requires
-AllowHistoryRewrite. Before any push, the script verifies a bundle containing
the old branch. The remote update uses --force-with-lease with the exact old SHA.
This script does not decide whether the preview's contents or history are safe
to publish; review the preview branch before using -Publish.

.EXAMPLE
./scripts/promote-history-preview.ps1 -PreviewRef origin/demo/current-tree-transition

.EXAMPLE
After reviewing the output, run the same command with -Publish,
-ExpectedPreviewSha and -ExpectedTargetSha set to the full SHAs printed above.
Add -AllowHistoryRewrite only when replacing an unrelated branch history.
#>
[CmdletBinding()]
param(
    [string]$PreviewRef = 'origin/demo/current-tree-transition',
    [string]$TargetBranch = '1.20.1',
    [string]$Remote = 'origin',
    [switch]$Publish,
    [switch]$AllowHistoryRewrite,
    [string]$ExpectedPreviewSha,
    [string]$ExpectedTargetSha
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path

function Invoke-Git {
    param([string[]]$GitArgs)
    # Windows PowerShell treats successful native stderr output as an error
    # when ErrorActionPreference is Stop (git bundle verify uses stderr).
    $ErrorActionPreference = 'Continue'
    $output = & git -C $repo @GitArgs 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "git $($GitArgs -join ' ') failed: $($output -join [Environment]::NewLine)"
    }
    return @($output)
}

function Get-Sha {
    param([string]$Ref)
    $lines = @(Invoke-Git @('rev-parse', '--verify', "$Ref^{commit}"))
    return $lines[0].Trim()
}

if ($TargetBranch -notmatch '^[A-Za-z0-9][A-Za-z0-9._/-]*$' -or
    $Remote -notmatch '^[A-Za-z0-9][A-Za-z0-9._-]*$') {
    throw 'Invalid target branch or remote name.'
}
if ($TargetBranch -ne '1.20.1') {
    throw 'This script only promotes the Hibari 1.20.1 branch.'
}

$remoteUrl = @(Invoke-Git @('remote', 'get-url', $Remote))[0].Trim()
$pushUrl = @(Invoke-Git @('remote', 'get-url', '--push', $Remote))[0].Trim()
$hibariUrlPattern = '^(?:https://github\.com/|git@github\.com:)BLUEAKIO/Hibari-Railworks(?:\.git)?$'
if ($remoteUrl -notmatch $hibariUrlPattern -or $pushUrl -notmatch $hibariUrlPattern) {
    throw "Refusing to operate on an unexpected remote: fetch=$remoteUrl; push=$pushUrl"
}

$targetRef = "refs/heads/$TargetBranch"
$targetSha = Get-Sha $targetRef
$previewSha = Get-Sha $PreviewRef
if ($PreviewRef.StartsWith("$Remote/")) {
    $previewBranch = $PreviewRef.Substring($Remote.Length + 1)
    $previewLine = @(Invoke-Git @('ls-remote', '--heads', $Remote, $previewBranch))
    $expectedPreviewLine = $previewSha + [char]9 + "refs/heads/$previewBranch"
    if ($previewLine.Count -ne 1 -or $previewLine[0] -ne $expectedPreviewLine) {
        throw "Local $PreviewRef does not match its remote branch. Fetch and review the new preview first."
    }
}
$remoteLine = @(Invoke-Git @('ls-remote', '--heads', $Remote, $TargetBranch))
if ($remoteLine.Count -ne 1 -or $remoteLine[0] -notmatch '^([0-9a-f]{40})\s+refs/heads/') {
    throw "Could not identify the remote $TargetBranch branch."
}
$remoteSha = $Matches[1]
if ($remoteLine[0] -ne ($remoteSha + [char]9 + $targetRef)) {
    throw "Unexpected remote branch returned for $TargetBranch."
}
if ($targetSha -ne $remoteSha) {
    throw "Local and remote $TargetBranch differ. Local: $targetSha; remote: $remoteSha. Synchronize them before continuing."
}

$currentBranch = @(Invoke-Git @('branch', '--show-current'))[0].Trim()
$status = @(Invoke-Git @('status', '--porcelain=v1', '--untracked-files=normal'))
if ($Publish -and ($currentBranch -ne $TargetBranch -or $status.Count -gt 0)) {
    throw "Publishing requires a clean working tree checked out on $TargetBranch. Current branch: $currentBranch; status: $($status -join ', ')"
}

& git -C $repo merge-base --is-ancestor $targetSha $previewSha 2>$null
$isFastForward = ($LASTEXITCODE -eq 0)
$oldTree = @(Invoke-Git @('rev-parse', "$targetSha^{tree}"))[0].Trim()
$newTree = @(Invoke-Git @('rev-parse', "$previewSha^{tree}"))[0].Trim()
$newCommits = @(Invoke-Git @('rev-list', '--count', $previewSha, "^$targetSha"))[0].Trim()
$lostCommits = @(Invoke-Git @('rev-list', '--count', $targetSha, "^$previewSha"))[0].Trim()

Write-Output "Repository: $repo"
Write-Output "Remote: $remoteUrl"
Write-Output "Target: $TargetBranch $targetSha"
Write-Output "Preview: $PreviewRef $previewSha"
Write-Output "Trees: target $oldTree; preview $newTree"
Write-Output "Commits exclusive to preview: $newCommits; exclusive to target: $lostCommits"
Write-Output "Fast-forward: $isFastForward"
if ([int]$newCommits -gt 0) {
    Write-Output 'Recent commits exclusive to preview:'
    Invoke-Git @('log', '--oneline', '--max-count=20', $previewSha, "^$targetSha") | ForEach-Object { Write-Output $_ }
}
if ([int]$lostCommits -gt 0) {
    Write-Output 'Recent commits exclusive to target:'
    Invoke-Git @('log', '--oneline', '--max-count=20', $targetSha, "^$previewSha") | ForEach-Object { Write-Output $_ }
}
Invoke-Git @('diff', '--stat', $targetSha, $previewSha) | ForEach-Object { Write-Output $_ }

if (-not $Publish) {
    Write-Output 'Review only. No branches were changed.'
    return
}
if ($ExpectedPreviewSha -notmatch '^[0-9a-f]{40}$' -or
    $ExpectedTargetSha -notmatch '^[0-9a-f]{40}$' -or
    $ExpectedPreviewSha -ne $previewSha -or
    $ExpectedTargetSha -ne $targetSha) {
    throw 'Expected SHAs must be the full 40-character SHAs printed above and must still match.'
}
if (-not $isFastForward -and -not $AllowHistoryRewrite) {
    throw 'This update rewrites history. Review it, then pass -AllowHistoryRewrite to publish.'
}
if ($targetSha -eq $previewSha) {
    Write-Output 'Target already points to the preview commit. Nothing to publish.'
    return
}

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backup = Join-Path (Split-Path $repo -Parent) "Hibari-Railworks-$TargetBranch-before-$($targetSha.Substring(0, 12))-$stamp.bundle"
if (Test-Path -LiteralPath $backup) { throw "Backup already exists: $backup" }
Invoke-Git @('bundle', 'create', $backup, $targetRef) | Out-Null
Invoke-Git @('bundle', 'verify', $backup) | Out-Null
$bundleHeads = @(Invoke-Git @('bundle', 'list-heads', $backup, $targetRef))
if ($bundleHeads.Count -ne 1 -or -not $bundleHeads[0].StartsWith("$targetSha ")) {
    throw "Backup verification failed: $backup"
}
Write-Output "Verified backup: $backup"

# The lease fails if another person moved the remote branch after the read above.
$leaseArg = '--force-with-lease={0}:{1}' -f $targetRef, $targetSha
$pushArg = '{0}:{1}' -f $previewSha, $targetRef
Invoke-Git @('push', $leaseArg, $Remote, $pushArg) | Out-Null
$publishedLine = @(Invoke-Git @('ls-remote', '--heads', $Remote, $TargetBranch))
if ($publishedLine.Count -ne 1 -or $publishedLine[0] -ne ($previewSha + [char]9 + $targetRef)) {
    throw 'Push returned, but remote verification failed. Local branch was not moved.'
}

Invoke-Git @('reset', '--hard', $previewSha) | Out-Null
Write-Output "Published and synchronized $TargetBranch at $previewSha"
