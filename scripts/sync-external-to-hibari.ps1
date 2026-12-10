<#
.SYNOPSIS
Review or publish KR's external/1.20.1 branch to Hibari 1.20.1.

.DESCRIPTION
Run from the external branch worktree. The default mode is read-only. Publish
requires the full SHA of the local branch and the Hibari remote branch printed
by the review. Only fast-forward updates are allowed. The KR branch is pushed
first; the same exact commit is then pushed to Hibari. No history is rewritten.
#>
[CmdletBinding()]
param(
    [switch]$Publish,
    [string]$ExpectedExternalSha,
    [string]$ExpectedHibariSha
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$externalRef = 'refs/heads/external/1.20.1'
$hibariRef = 'refs/heads/1.20.1'

function Invoke-Git {
    param([string[]]$GitArgs)
    $ErrorActionPreference = 'Continue'
    $output = & git -C $repo @GitArgs 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "git $($GitArgs -join ' ') failed: $($output -join [Environment]::NewLine)"
    }
    return @($output)
}

function Get-RemoteSha {
    param([string]$Remote, [string]$Branch, [switch]$MayBeAbsent)
    $lines = @(Invoke-Git @('ls-remote', '--heads', $Remote, $Branch))
    if ($MayBeAbsent -and $lines.Count -eq 0) { return '' }
    if ($lines.Count -ne 1 -or $lines[0] -notmatch '^([0-9a-f]{40})\s+refs/heads/') {
        throw "Could not identify $Remote/$Branch"
    }
    $sha = $Matches[1]
    if ($lines[0] -ne ($sha + [char]9 + "refs/heads/$Branch")) {
        throw "Unexpected ref returned for $Remote/$Branch"
    }
    return $sha
}

$branch = @(Invoke-Git @('branch', '--show-current'))[0].Trim()
if ($branch -ne 'external/1.20.1') {
    throw "Run this script on external/1.20.1; current branch is $branch"
}
$status = @(Invoke-Git @('status', '--porcelain=v1', '--untracked-files=normal'))
if ($Publish -and $status.Count -gt 0) {
    throw "Commit or remove worktree changes before publishing: $($status -join ', ')"
}
$originUrl = @(Invoke-Git @('remote', 'get-url', '--push', 'origin'))[0].Trim()
$hibariUrl = @(Invoke-Git @('remote', 'get-url', '--push', 'hibari'))[0].Trim()
$krPattern = '^(?:https://github\.com/|git@github\.com:)KivotosRailway/KR-Mod(?:\.git)?$'
$hibariPattern = '^(?:https://github\.com/|git@github\.com:)BLUEAKIO/Hibari-Railworks(?:\.git)?$'
if ($originUrl -notmatch $krPattern -or $hibariUrl -notmatch $hibariPattern) {
    throw "Unexpected push remotes: origin=$originUrl; hibari=$hibariUrl"
}

$localSha = @(Invoke-Git @('rev-parse', 'HEAD'))[0].Trim()
$krSha = Get-RemoteSha 'origin' 'external/1.20.1' -MayBeAbsent
$hibariSha = Get-RemoteSha 'hibari' '1.20.1'
Invoke-Git @('fetch', '--no-tags', 'hibari', '1.20.1') | Out-Null
$fetchedSha = @(Invoke-Git @('rev-parse', 'FETCH_HEAD'))[0].Trim()
if ($fetchedSha -ne $hibariSha) { throw 'Hibari changed while checking its branch; retry.' }
& git -C $repo merge-base --is-ancestor $hibariSha $localSha 2>$null
if ($LASTEXITCODE -ne 0) {
    throw "External branch is not a fast-forward of Hibari $hibariSha"
}
if ($krSha) {
    Invoke-Git @('fetch', '--no-tags', 'origin', 'external/1.20.1') | Out-Null
    $fetchedKrSha = @(Invoke-Git @('rev-parse', 'FETCH_HEAD'))[0].Trim()
    if ($fetchedKrSha -ne $krSha) { throw 'KR external branch changed while checking; retry.' }
    & git -C $repo merge-base --is-ancestor $krSha $localSha 2>$null
    if ($LASTEXITCODE -ne 0) { throw "Local branch is not a fast-forward of KR external $krSha" }
}

$modJson = Get-Content -LiteralPath (Join-Path $repo 'src/main/resources/fabric.mod.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if ($modJson.id -ne 'hibarirail' -or $modJson.license -ne 'LGPL-3.0-or-later') {
    throw 'External branch must retain the Hibari mod ID and LGPL-3.0-or-later metadata.'
}
$tracked = @(Invoke-Git @('ls-tree', '-r', '--name-only', 'HEAD'))
$forbidden = @($tracked | Where-Object {
    $_ -match '^docs/' -or
    $_ -match '^src/main/java/(?:com/kivotosrailway|dev/hibari)/(?:Kr)?HoshinoPsd' -or
    $_ -match '^src/main/resources/assets/hibarirail/.*/(?:line_[^/]*|icon_[^/]*|kr_hoshino_psd_[^/]*)\.(?:json|png)$'
})
if ($forbidden.Count -gt 0) { throw "Excluded files are present: $($forbidden -join ', ')" }
$docsChanges = @(Invoke-Git @('log', '--format=', '--name-only', "$hibariSha..$localSha", '--', 'docs/'))
if ($docsChanges.Count -gt 0) {
    throw 'Commits to synchronize contain docs/ changes. Rewrite the preview history before publishing.'
}
$mergeCommits = @(Invoke-Git @('rev-list', '--min-parents=2', "$hibariSha..$localSha"))
if ($mergeCommits.Count -gt 0) { throw "Review merge commits separately: $($mergeCommits -join ', ')" }

Write-Output "KR external: $localSha"
Write-Output "KR remote: $(if ($krSha) { $krSha } else { '(branch absent)' })"
Write-Output "Hibari: $hibariSha"
Write-Output 'Commits to synchronize:'
Invoke-Git @('log', '--oneline', "$hibariSha..$localSha") | ForEach-Object { Write-Output $_ }
Invoke-Git @('diff', '--stat', $hibariSha, $localSha) | ForEach-Object { Write-Output $_ }

if (-not $Publish) {
    Write-Output 'Review only. No remote branch was changed.'
    return
}
if ($ExpectedExternalSha -ne $localSha -or $ExpectedHibariSha -ne $hibariSha -or
    $ExpectedExternalSha -notmatch '^[0-9a-f]{40}$' -or
    $ExpectedHibariSha -notmatch '^[0-9a-f]{40}$') {
    throw 'Pass the full KR external and Hibari SHAs printed above as -ExpectedExternalSha and -ExpectedHibariSha.'
}
if ($krSha -ne $localSha) {
    Invoke-Git @('push', 'origin', "HEAD:$externalRef") | Out-Null
    if ((Get-RemoteSha 'origin' 'external/1.20.1') -ne $localSha) {
        throw 'KR branch push could not be verified. Hibari was not updated.'
    }
}
if ($hibariSha -ne $localSha) {
    Invoke-Git @('push', 'hibari', "HEAD:$hibariRef") | Out-Null
}
if ((Get-RemoteSha 'hibari' '1.20.1') -ne $localSha) {
    throw 'Hibari branch push could not be verified.'
}
Write-Output "Both remote branches point to $localSha"
