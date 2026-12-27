<#
  Youtubly setup wizard (no Android Studio, no command line needed).
  Started by START-HERE.bat (menu) or Rebuild-APK.bat (rebuild).
  Everything is ASCII on purpose: Windows PowerShell 5.1 mangles other characters.
#>
param([ValidateSet('menu', 'rebuild', 'everything')][string]$Mode = 'menu')

# Native tools (git, gh) write progress to stderr; we check exit codes ourselves instead of letting PowerShell throw.
$ErrorActionPreference = 'Continue'
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root
$OutDir  = Join-Path $Root 'APK'
$ErrFile = Join-Path $Root 'build-error.txt'
$KeyDir  = Join-Path $env:USERPROFILE 'Youtubly-signing'
$script:Repo = $null
$script:User = $null
$script:ErrSaved = $false
$script:Failed = $false
$script:Result = ''

# ---------------------------------------------------------------- small helpers
function Say([string]$t, [string]$c = 'Gray') { Write-Host $t -ForegroundColor $c }
function Step([string]$t) { Write-Host ''; Write-Host "== $t" -ForegroundColor Cyan }
function Ok([string]$t) { Write-Host "   OK  $t" -ForegroundColor Green }

# SETUP_AUTO=1 (set by Remoty or any unattended caller): every question takes its default answer, nothing waits.
function IsAuto { return ($env:SETUP_AUTO -eq '1') }

# Tells git and gh never to stop and ask. A question nobody answers would leave the window hanging forever.
function Set-Quiet {
    if (-not (IsAuto)) { return }
    $env:GH_PROMPT_DISABLED = '1'
    $env:GIT_TERMINAL_PROMPT = '0'
    $env:GCM_INTERACTIVE = 'never'
    $env:GIT_EDITOR = 'true'
}

# Sends main to GitHub; a short network drop is retried.
function Push-Main([string]$failText) {
    for ($i = 1; $i -le 4; $i++) {
        & git push -u origin main
        if ($LASTEXITCODE -eq 0) { return }
        if ($i -lt 4) { Say "   Sending did not work, trying again ($i of 3)..." 'Yellow'; Start-Sleep (5 * $i); Sync-Remote }
    }
    throw $failText
}

# The question is printed as a complete line BEFORE waiting, so consoles that show output line by line
# (Remoty's live console, some terminals) display it. A bare prompt has no line break and stays invisible.
function Prompt([string]$text) {
    Write-Host $text -ForegroundColor White
    return (Read-Host '>')
}

# ---------------------------------------------------------------- automatic version and update notes
# Nothing is asked any more. The newest section of CHANGES.md ("## 2.0.3") is the single source:
#   - its heading is the visible version number (written into version.properties when it is newer),
#   - its top-level bullets, shortened, are the text shown in the app's update screen.
function Read-TopChange {
    $result = @{ Version = ''; Notes = '' }
    $f = Join-Path $Root 'CHANGES.md'
    if (-not (Test-Path $f)) { return $result }
    $inTop = $false
    $items = New-Object System.Collections.Generic.List[string]
    foreach ($line in (Get-Content $f -Encoding UTF8)) {
        if ($line -match '^##\s+v?(\d+(?:\.\d+)+)\s*$') {
            if ($inTop) { break }
            $inTop = $true
            $result.Version = $Matches[1]
            continue
        }
        if (-not $inTop) { continue }
        if ($line -match '^- (.+)$') { $items.Add($Matches[1].Trim()) }
        elseif ($line -match '^\s+\S' -and $items.Count -gt 0) { $items[$items.Count - 1] += ' ' + $line.Trim() }   # wrapped line
    }
    $bullets = New-Object System.Collections.Generic.List[string]
    foreach ($t in $items) {
        $t = $t -replace '\*\*', '' -replace '`', '' -replace '\[([^\]]+)\]\([^)]*\)', '$1' -replace '"', "'"
        $t = $t.Trim()
        # keep the first sentence (up to 140 characters) so the update screen stays short
        $m = [regex]::Match($t, '^(.{20,140}?[.!?])(\s|$)')
        if ($m.Success) { $t = $m.Groups[1].Value }
        elseif ($t.Length -gt 140) { $t = $t.Substring(0, 140).TrimEnd() + '...' }
        if ($t) { $bullets.Add("- $t") }
    }
    if ($bullets.Count -gt 0) { $result.Notes = (($bullets | Select-Object -First 6) -join "`n") }
    return $result
}

function Compare-Version([string]$a, [string]$b) {
    $pa = @($a.Split('.') | ForEach-Object { [int]$_ })
    $pb = @($b.Split('.') | ForEach-Object { [int]$_ })
    $n = [Math]::Max($pa.Count, $pb.Count)
    for ($i = 0; $i -lt $n; $i++) {
        $x = 0; $y = 0
        if ($i -lt $pa.Count) { $x = $pa[$i] }
        if ($i -lt $pb.Count) { $y = $pb[$i] }
        if ($x -ne $y) { return [Math]::Sign($x - $y) }
    }
    return 0
}

# Returns the update notes. Raises the visible version when CHANGES.md is ahead of version.properties.
function Apply-AutoRelease {
    $top = Read-TopChange
    $vp = Join-Path $Root 'version.properties'
    if ($top.Version -and (Test-Path $vp)) {
        $text = Get-Content $vp -Raw
        if ($text -match '(?m)^versionName=(.+)$') {
            $cur = $Matches[1].Trim()
            if ((Compare-Version $top.Version $cur) -gt 0) {
                Set-Content -Path $vp -Value ($text -replace '(?m)^versionName=.+$', "versionName=$($top.Version)") -NoNewline
                Ok "Version $cur -> $($top.Version) (from CHANGES.md)"
            } else {
                Ok "Version $cur"
            }
        }
    }
    if ($top.Notes) { return $top.Notes }
    return 'Improvements and fixes'
}

function Ask([string]$q, [string]$default = '') {
    $suffix = ''
    if ($default) { $suffix = " [$default]" }
    if (IsAuto) { Say "   $q$suffix -> $default (automatic)"; return $default }
    $a = Prompt "$q$suffix  (press Enter for the default)"
    if ([string]::IsNullOrWhiteSpace($a)) { return $default }
    return $a.Trim()
}

function YesNo([string]$q, [bool]$defaultYes = $true) {
    $hint = 'y/N'
    if ($defaultYes) { $hint = 'Y/n' }
    if (IsAuto) { Say "   $q -> automatic default"; return $defaultYes }
    $a = Prompt "$q ($hint)"
    if ([string]::IsNullOrWhiteSpace($a)) { return $defaultYes }
    return $a.Trim().ToLower().StartsWith('y')
}

function Refresh-Path {
    $m = [Environment]::GetEnvironmentVariable('Path', 'Machine')
    $u = [Environment]::GetEnvironmentVariable('Path', 'User')
    $env:Path = "$m;$u"
    foreach ($d in @("$env:ProgramFiles\Git\cmd", "$env:ProgramFiles\GitHub CLI")) {
        if ((Test-Path $d) -and ($env:Path -notlike "*$d*")) { $env:Path = "$env:Path;$d" }
    }
}

function Has([string]$cmd) { return [bool](Get-Command $cmd -ErrorAction SilentlyContinue) }

# Runs gh and returns its text output, or $null if it failed.
function GhOut {
    $o = & gh @args 2>$null
    if ($LASTEXITCODE -ne 0) { return $null }
    return (($o | Out-String).Trim())
}

# ---------------------------------------------------------------- tools
function Ensure-Tool([string]$cmd, [string]$wingetId, [string]$nice) {
    if (Has $cmd) { Ok "$nice is installed"; return }
    Say "   Installing $nice (about a minute, a permission window may appear)..."
    if (-not (Has 'winget')) {
        throw "Windows' installer 'winget' is missing. Open the Microsoft Store, install 'App Installer', then start this again. (Or install $nice by hand.)"
    }
    & winget install --id $wingetId -e --silent --accept-package-agreements --accept-source-agreements
    Refresh-Path
    if (-not (Has $cmd)) { throw "$nice was installed but Windows does not see it yet. Close this window and double-click START-HERE.bat again." }
    Ok "$nice installed"
}

function Ensure-Tools {
    Step 'Step 1 - tools (Git and the GitHub helper)'
    Refresh-Path
    Ensure-Tool 'git' 'Git.Git' 'Git'
    Ensure-Tool 'gh' 'GitHub.cli' 'GitHub CLI'
}

# ---------------------------------------------------------------- GitHub account
function Ensure-Login {
    Step 'Step 2 - sign in to GitHub'
    & gh auth status *> $null
    # No connection for a moment looks the same as 'not signed in': try a few times before asking for a sign-in.
    for ($i = 0; $i -lt 3 -and $LASTEXITCODE -ne 0 -and (IsAuto); $i++) { Start-Sleep 5; & gh auth status *> $null }
    if ($LASTEXITCODE -ne 0) {
        Say '   A web page opens. Sign in to GitHub there and type the short code that appears in this window.' 'Yellow'
        & gh auth login --hostname github.com --git-protocol https --web --scopes 'repo,workflow'
        if ($LASTEXITCODE -ne 0) { throw 'GitHub sign-in did not finish. Run this again.' }
    }
    & gh auth setup-git 2>$null
    Set-Quiet
    $script:User = GhOut api user --jq .login
    if (-not $script:User) { throw 'Could not read your GitHub name. Run this again.' }
    Ok "Signed in as $($script:User)"
}

function Ensure-GitIdentity {
    $n = (& git config user.name 2>$null)
    $e = (& git config user.email 2>$null)
    if (-not $n) { & git config --global user.name $script:User }
    if (-not $e) {
        $id = GhOut api user --jq .id
        & git config --global user.email "$id+$($script:User)@users.noreply.github.com"
    }
}

# ---------------------------------------------------------------- repository
function Read-RepoFromGit {
    $remote = (& git remote get-url origin 2>$null)
    if ($remote) {
        $script:Repo = ($remote -replace '^.*github\.com[:/]', '' -replace '\.git$', '').Trim()
        return $true
    }
    return $false
}

# Makes this folder's history fit on top of GitHub's. A freshly unzipped folder has its own unrelated history:
# keep its files, but base them on what GitHub already has, so the push is accepted without overwriting anything.
function Sync-Remote {
    & git fetch origin main 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { return }          # GitHub repository is still empty
    & git merge-base --is-ancestor origin/main HEAD 2>$null
    if ($LASTEXITCODE -eq 0) { return }          # already on top of GitHub's history
    & git merge-base HEAD origin/main *> $null
    if ($LASTEXITCODE -ne 0) {
        Say '   This folder is a new copy of the project: attaching it to the existing repository history.' 'Gray'
        & git reset --soft origin/main
    } else {
        $before = (& git rev-parse HEAD)
        & git pull --rebase --autostash origin main 2>$null | Out-Null
        if ($LASTEXITCODE -ne 0) {
            & git rebase --abort *> $null
            throw 'GitHub has changes that clash with this folder. Nothing was sent. Send this message to Claude.'
        }
        if (& git ls-files -u) {
            # Both sides changed the same lines. Put the folder back exactly as it was (git kept the changes in its stash).
            & git reset --hard $before *> $null
            & git stash pop *> $null
            throw 'GitHub has changes that clash with this folder. Nothing was sent. Send this message to Claude.'
        }
    }
}

function Commit-All([string]$message) {
    & git add -A
    & git update-index --chmod=+x gradlew 2>$null     # Windows cannot mark it executable; the build machine needs that
    & git diff --cached --quiet
    if ($LASTEXITCODE -ne 0) { & git commit -m $message | Out-Null; return $true }
    return $false
}

function Ensure-Repo {
    Step 'Step 3 - your GitHub repository (where the app is built)'
    if (-not (Test-Path (Join-Path $Root '.git'))) { & git init -b main | Out-Null }
    & git config core.autocrlf false          # no line-ending conversion (and no warning spam)
    Ensure-GitIdentity

    if (Read-RepoFromGit) {
        Ok "Repository: $($script:Repo)"
        Sync-Remote
        [void](Commit-All 'Youtubly')
        Push-Main 'Could not send the project to GitHub.'
        Ok 'Project is on GitHub'
        return
    }

    $name = Ask 'Name for the repository' 'Youtubly'
    Say '   Public: the app finds updates by itself (simplest, recommended).' 'Gray'
    Say '   Private: also works, but each phone then needs a read-only token in Settings > App updates > Advanced.' 'Gray'
    $private = YesNo 'Make it PRIVATE?' $false
    $full = "$($script:User)/$name"

    [void](Commit-All 'Youtubly')
    & git branch -M main

    & gh repo view $full *> $null
    if ($LASTEXITCODE -eq 0) {
        Say "   $full already exists - adding this version on top of it." 'Gray'
        & git remote add origin "https://github.com/$full.git"
        Sync-Remote
        [void](Commit-All 'Youtubly: new version')
        & git push -u origin main
    } else {
        $vis = '--public'
        if ($private) { $vis = '--private' }
        & gh repo create $full $vis --source . --remote origin --push
    }
    if ($LASTEXITCODE -ne 0) { throw 'Could not create or fill the repository on GitHub.' }
    [void](Read-RepoFromGit)
    Ok "Repository ready: $($script:Repo)"
}

# ---------------------------------------------------------------- signing key
function Find-Keytool {
    if (Has 'keytool') { return (Get-Command keytool).Source }
    $roots = @(
        "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java", "$env:ProgramFiles\Microsoft",
        "$env:ProgramFiles\Android\Android Studio\jbr"
    )
    foreach ($r in $roots) {
        if (Test-Path $r) {
            $k = Get-ChildItem $r -Recurse -Filter keytool.exe -ErrorAction SilentlyContinue | Select-Object -First 1
            if ($k) { return $k.FullName }
        }
    }
    return $null
}

function Set-Secret([string]$name, [string]$value) {
    & gh secret set $name --body $value --repo $script:Repo | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not save the secret $name on GitHub." }
}

function Save-Signing([string]$file, [string]$alias, [string]$storePw, [string]$keyPw) {
    $b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($file))
    Set-Secret 'KEYSTORE_BASE64' $b64
    Set-Secret 'KEYSTORE_PASSWORD' $storePw
    Set-Secret 'KEY_ALIAS' $alias
    Set-Secret 'KEY_PASSWORD' $keyPw
    Ok 'Signing key saved in GitHub (as secrets only you can read)'
}

function Ensure-Signing([bool]$force = $false) {
    Step 'Step 4 - signing key (lets the app update itself later)'
    $list = GhOut secret list --repo $script:Repo
    # Never guess here: replacing the saved key by mistake would stop every future update from installing.
    if ($null -eq $list) { throw 'Could not check the signing key on GitHub. Check the internet connection and run this again.' }
    if (($list -match 'KEYSTORE_BASE64') -and (-not $force)) { Ok 'A signing key is already saved'; return }

    Say '   Android only installs an update if it is signed with the SAME key as the app on your phone.' 'Gray'
    $debugKs = Join-Path $env:USERPROFILE '.android\debug.keystore'
    $hasDebug = Test-Path $debugKs
    Write-Host ''
    if ($hasDebug) { Write-Host '   1) Android Studio key found on this PC (keeps the app on your phone, no uninstall)  <- pick this if you ran the app from Android Studio' }
    else { Write-Host '   1) Android Studio key (not found on this PC)' }
    Write-Host '   2) I have my own key file (for example youtubly-release.jks from the old project)'
    Write-Host '   3) Make a brand new key (the old app must be uninstalled once first)'
    $def = '3'
    if ($hasDebug) { $def = '1' }
    $c = Ask '   Which one?' $def

    if ($c -eq '1') {
        if (-not $hasDebug) { throw 'No Android Studio key on this PC. Choose 2 or 3.' }
        Save-Signing $debugKs 'androiddebugkey' 'android' 'android'
    }
    elseif ($c -eq '2') {
        $f = (Ask '   Full path of the key file').Trim('"')
        if (-not (Test-Path $f)) { throw "File not found: $f" }
        $alias = Ask '   Key alias' 'youtubly'
        $sp = Prompt '   Key file password'
        $kp = Prompt '   Key password (Enter = same as the file password)'
        if ([string]::IsNullOrWhiteSpace($kp)) { $kp = $sp }
        $kt = Find-Keytool
        if ($kt) {
            & $kt -list -keystore $f -storepass $sp -alias $alias *> $null
            if ($LASTEXITCODE -ne 0) { throw 'That alias or password does not open the key file. Check them and try again.' }
        }
        Save-Signing $f $alias $sp $kp
    }
    else {
        $kt = Find-Keytool
        if (-not $kt) {
            Ensure-Tool 'keytool' 'EclipseAdoptium.Temurin.21.JDK' 'Java (only used once, to make the key)'
            $kt = Find-Keytool
        }
        if (-not $kt) { throw 'Java is installed but keytool was not found. Close this window and start again.' }
        New-Item -ItemType Directory -Force -Path $KeyDir | Out-Null
        $ks = Join-Path $KeyDir 'youtubly-release.jks'
        if (Test-Path $ks) { throw "$ks already exists. Use option 2 to use it." }
        $pw = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 24 | ForEach-Object { [char]$_ })
        & $kt -genkeypair -keystore $ks -alias youtubly -keyalg RSA -keysize 2048 -validity 10000 `
            -storepass $pw -keypass $pw -dname 'CN=Youtubly, O=Personal, C=AE' | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Could not create the key.' }
        Set-Content -Path (Join-Path $KeyDir 'READ-ME-youtubly-key.txt') -Value @(
            'Youtubly signing key - KEEP A COPY OF THIS FOLDER (cloud / USB).',
            'Without it, no future update can be installed over the app on your phone.',
            'File: youtubly-release.jks',
            'Alias: youtubly',
            "Password: $pw"
        )
        Save-Signing $ks 'youtubly' $pw $pw
        Say "   Key folder: $KeyDir  <- back it up now" 'Yellow'
        Start-Process explorer.exe $KeyDir
    }
}

# ---------------------------------------------------------------- build + download
function Show-BuildError([string]$runId) {
    $raw = & gh run view $runId --repo $script:Repo --log-failed 2>&1 | Out-String
    $all = $raw -split "`r?`n"
    # Drop the "job<TAB>step<TAB>timestamp" prefix and very long lines (licence texts), keep what matters.
    $short = $all | ForEach-Object { $_ -replace '^[^\t]*\t[^\t]*\t\d{4}-\d\d-\d\dT[\d:.]+Z ?', '' } | Where-Object { $_.Length -lt 300 -and $_.Trim().Length -gt 0 }
    $key  = @($short | Where-Object { $_ -match 'error|Error|ERROR|FAILED|What went wrong|Warning: Failed|^e: |Caused by' } | Select-Object -Last 40)
    $tail = @($short | Select-Object -Last 40)
    $out = @('=== KEY LINES ===') + $key + @('', '=== LAST LINES ===') + $tail
    Set-Content -Path $ErrFile -Value $out
    Write-Host ''
    Say '   The build failed. The error is saved here (short, ready to copy):' 'Red'
    Say "   $ErrFile" 'Yellow'
    Say '   Open it, copy everything, and send it to Claude - it will be fixed and you press Rebuild-APK.bat again.' 'Yellow'
    $script:ErrSaved = $true
    Start-Process notepad.exe $ErrFile
}

# Ids of the most recent Release runs, newest first (no clocks involved).
function Get-RunIds {
    $json = GhOut run list --repo $script:Repo --workflow release.yml --limit 20 --json databaseId
    $ids = @()
    if ($json) { foreach ($r in ($json | ConvertFrom-Json)) { $ids += "$($r.databaseId)" } }
    return $ids
}

# Waits until GitHub itself says the build is finished. 'gh run watch' also stops when this PC loses the internet
# for a moment, which must not be reported as a failed build.
function Wait-Run([string]$id) {
    $misses = 0
    while ($true) {
        & gh run watch $id --repo $script:Repo --interval 10
        $state = GhOut run view $id --repo $script:Repo --json conclusion --jq .conclusion     # empty while it is running
        if ($state) { $script:Result = $state; return }
        if ($null -eq $state) { $misses++ } else { $misses = 0 }
        if ($misses -ge 40) { throw 'No connection to GitHub for a long time. The build goes on there: run Rebuild-APK.bat again later.' }
        Start-Sleep 15
    }
}

# True when the build stopped because of the network, not because of the app's code.
function Test-NetworkFailure([string]$id) {
    $log = & gh run view $id --repo $script:Repo --log-failed 2>$null | Out-String
    if ($log -match '(?m)(^|\s)e: file:|There were failing tests') { return $false }
    return ($log -match 'Read timed out|Connection reset|Connection timed out|status code 5\d\d|lost communication with the server|Temporary failure in name resolution')
}

# Waits for a build to finish, then downloads its APK.
function Follow-Run([string]$id) {
    Say "   Build page: https://github.com/$($script:Repo)/actions/runs/$id" 'Gray'
    Wait-Run $id
    if ($script:Result -ne 'success' -and (Test-NetworkFailure $id)) {
        Say '   The build machine lost its connection. Starting that part again by itself...' 'Yellow'
        & gh run rerun $id --failed --repo $script:Repo | Out-Null
        if ($LASTEXITCODE -eq 0) { Start-Sleep 15; Wait-Run $id }
    }
    if ($script:Result -ne 'success') { Show-BuildError $id; throw 'Build failed (see above).' }

    Step 'Downloading the APK'
    New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
    # The previous APK is only removed once the new one is here.
    $new = Join-Path $OutDir 'new'
    $done = $false
    for ($i = 1; $i -le 4 -and -not $done; $i++) {
        if (Test-Path $new) { Remove-Item $new -Recurse -Force }
        New-Item -ItemType Directory -Force -Path $new | Out-Null
        & gh release download --repo $script:Repo --pattern '*.apk' --dir $new --clobber
        if ($LASTEXITCODE -eq 0) { $done = $true } elseif ($i -lt 4) { Say '   Download interrupted, trying again...' 'Yellow'; Start-Sleep (5 * $i) }
    }
    if ($done) {
        Get-ChildItem $OutDir -Filter *.apk -ErrorAction SilentlyContinue | Remove-Item -Force
        Get-ChildItem $new -Filter *.apk | Move-Item -Destination $OutDir -Force
        if (Test-Path $ErrFile) { Remove-Item $ErrFile -Force }       # an old error would only be confusing now
    }
    Remove-Item $new -Recurse -Force -ErrorAction SilentlyContinue
    if (-not $done) { throw 'The build worked but the download failed. Open the Releases page (menu 5) and download the APK there.' }
    $apk = Get-ChildItem $OutDir -Filter *.apk | Select-Object -First 1
    Ok "Your APK: $($apk.FullName)"
    Write-Host ''
    Say '   Put it on your phone (USB cable, Telegram "Saved messages", Google Drive...) and open it to install.' 'Green'
    Say "   Or open this page ON THE PHONE and tap the APK: https://github.com/$($script:Repo)/releases/latest" 'Green'
    Say '   After this first install, updates arrive inside the app: Settings > App updates.' 'Green'
    Start-Process explorer.exe $OutDir
}

function Run-Release([string]$notes) {
    Step 'Building the signed APK on GitHub (about 10 minutes - you can leave this window open)'
    $before = Get-RunIds

    $text = ''
    $started = $false
    for ($i = 0; $i -lt 8 -and -not $started; $i++) {
        $text = (& gh workflow run release.yml --repo $script:Repo --ref main -f "notes=$notes" 2>&1 | Out-String)
        if ($LASTEXITCODE -eq 0) { $started = $true } else { Say '   GitHub is still registering the build recipe, retrying...'; Start-Sleep 6 }
    }
    if (-not $started) { throw 'Could not start the build. Open the repository on github.com > Actions and check that Actions are enabled.' }

    # GitHub prints the address of the new run; otherwise take the first run that did not exist before.
    $id = $null
    if ($text -match 'actions/runs/(\d+)') { $id = $Matches[1] }
    for ($i = 0; $i -lt 30 -and -not $id; $i++) {
        Start-Sleep 3
        foreach ($x in (Get-RunIds)) { if ($before -notcontains $x) { $id = $x; break } }
    }
    if (-not $id) { throw 'The build was started but I could not find it. Choose 6 in the menu to follow the latest build.' }
    Follow-Run $id
}

# ---------------------------------------------------------------- the menu actions
# Source files that belong to another app (a project zip unpacked over the wrong folder) break the build: they use
# libraries and resources this app does not have. Anything outside this app's own package is moved (not deleted) to
# setup\_other-app-files, where it can be found again.
function Remove-ForeignSources {
    $gradle = Join-Path $Root 'app/build.gradle.kts'
    if (-not (Test-Path $gradle)) { return }
    if ((Get-Content $gradle -Raw) -notmatch 'namespace\s*=\s*"([^"]+)"') { return }
    $ns = $Matches[1]
    $moved = 0
    foreach ($set in @('main', 'test', 'androidTest')) {
        $javaRoot = Join-Path $Root "app/src/$set/java"
        if (-not (Test-Path $javaRoot)) { continue }
        $own = $javaRoot
        foreach ($seg in $ns.Split('.')) { $own = Join-Path $own $seg }
        $sep = [string][IO.Path]::DirectorySeparatorChar
        $files = @(Get-ChildItem -Path $javaRoot -Recurse -File -Include *.kt, *.java -ErrorAction SilentlyContinue |
            Where-Object { -not $_.FullName.StartsWith($own + $sep, [StringComparison]::OrdinalIgnoreCase) })
        if ($files.Count -eq 0) { continue }
        Step "Files from another app found in this folder ($set sources)"
        $files | Select-Object -First 5 | ForEach-Object { Say "     $($_.FullName.Substring($Root.Length).TrimStart('\', '/'))" 'Yellow' }
        if ($files.Count -gt 5) { Say "     ... and $($files.Count - 5) more" 'Yellow' }
        Say "   Only code in package '$ns' belongs to this app. The others would stop the build." 'Gray'
        if (-not (YesNo '   Move them out of the project (kept in setup/_other-app-files)?' $true)) { continue }
        foreach ($f in $files) {
            $rel = $f.FullName.Substring($Root.Length).TrimStart('\', '/')
            $dest = Join-Path (Join-Path $Root 'setup/_other-app-files') $rel
            New-Item -ItemType Directory -Force -Path (Split-Path $dest -Parent) | Out-Null
            Move-Item -Path $f.FullName -Destination $dest -Force
            $moved++
        }
        # tidy up folders that are now empty
        Get-ChildItem -Path $javaRoot -Recurse -Directory -ErrorAction SilentlyContinue |
            Sort-Object { $_.FullName.Length } -Descending |
            Where-Object { -not (Get-ChildItem -Path $_.FullName -Force -ErrorAction SilentlyContinue) } |
            ForEach-Object { Remove-Item -Path $_.FullName -Force -ErrorAction SilentlyContinue }
    }
    if ($moved -gt 0) { Ok "$moved file(s) from another app moved to setup/_other-app-files" }
    Remove-RemotyLeftovers
}

# Remoty was once unpacked over this folder. Its PC agent and its signing key have no business in this (public)
# repository. They are moved, not deleted: setup\_other-app-files stays on this PC and is never uploaded.
function Remove-RemotyLeftovers {
    $left = @('signing/remoty-debug.keystore', 'setup/Build-Remoty.ps1', 'make_android_logo.py',
              'app/src/main/res/drawable/ic_stat_remoty.xml', 'app/src/main/res/drawable/ic_logo.xml')
    if (Test-Path (Join-Path $Root 'agent/remoty_agent.py')) {
        $left += @(Get-ChildItem -Path (Join-Path $Root 'agent') -Recurse -File -Force |
            ForEach-Object { $_.FullName.Substring($Root.Length).TrimStart('\', '/') })
    }
    $moved = 0
    foreach ($rel in $left) {
        $from = Join-Path $Root $rel
        if (-not (Test-Path $from)) { continue }
        $dest = Join-Path (Join-Path $Root 'setup/_other-app-files') $rel
        New-Item -ItemType Directory -Force -Path (Split-Path $dest -Parent) | Out-Null
        Move-Item -Path $from -Destination $dest -Force
        $moved++
    }
    foreach ($d in @('agent', 'signing')) {
        $dir = Join-Path $Root $d
        if ((Test-Path $dir) -and -not (Get-ChildItem -Path $dir -Recurse -File -Force)) { Remove-Item $dir -Recurse -Force }
    }
    if ($moved -gt 0) { Ok "$moved Remoty file(s) moved to setup/_other-app-files" }
}

function Do-Everything {
    Ensure-Tools
    Ensure-Login
    Remove-ForeignSources
    Ensure-Repo
    Ensure-Signing $false
    $notes = Apply-AutoRelease
    if ($notes -eq 'Improvements and fixes') { $notes = 'First build from GitHub' }
    Run-Release $notes
}

function Do-Rebuild {
    Ensure-Tools
    Ensure-Login
    if ((IsAuto) -and -not (Read-RepoFromGit)) { Do-Everything; return }     # first time on this PC: set it all up
    if (-not (Read-RepoFromGit)) { throw 'No repository yet. Run START-HERE.bat and choose 1 first.' }
    Step "Sending your changes to GitHub ($($script:Repo))"
    Ensure-GitIdentity

    $autoNotes = Apply-AutoRelease

    Say "   Working folder: $Root" 'Gray'
    & git config core.autocrlf false
    Remove-ForeignSources
    Sync-Remote

    & git add -A
    $files = @(& git diff --cached --name-only)
    $changed = ($files.Count -gt 0)
    $notes = ''
    if ($changed) {
        Say "   $($files.Count) changed file(s) will be sent, for example:" 'Gray'
        $files | Select-Object -First 8 | ForEach-Object { Say "     $_" 'Gray' }
        $notes = $autoNotes
        [void](Commit-All $notes)
    } else {
        Say '   No changes found in this folder compared with GitHub.' 'Yellow'
        Say '   If you just unzipped a new version, make sure it was unzipped INTO THE FOLDER ABOVE (replace all files).' 'Yellow'
        $notes = $autoNotes
        if ($notes -eq 'Improvements and fixes') { $notes = 'Rebuild' }
    }
    Push-Main 'Could not send the changes to GitHub.'
    Ok 'Changes sent'
    Run-Release $notes
}

function Do-Signing {
    Ensure-Tools
    Ensure-Login
    if (-not (Read-RepoFromGit)) { throw 'No repository yet. Choose 1 first.' }
    Ensure-Signing $true
}

function Do-Follow {
    Ensure-Tools
    Ensure-Login
    if (-not (Read-RepoFromGit)) { throw 'No repository yet. Choose 1 first.' }
    Step 'Following the latest build'
    $ids = Get-RunIds
    if ($ids.Count -eq 0) { throw 'There is no build yet. Choose 1 or 2 first.' }
    Follow-Run $ids[0]
}

function Show-LastError {
    if (Test-Path $ErrFile) { Start-Process notepad.exe $ErrFile } else { Say '   No build error saved. Good.' 'Green' }
}

function Open-Releases {
    Refresh-Path
    if (-not (Read-RepoFromGit)) { throw 'No repository yet. Choose 1 first.' }
    Start-Process "https://github.com/$($script:Repo)/releases/latest"
}

function Guard([scriptblock]$action) {
    try { & $action }
    catch {
        $script:Failed = $true
        Write-Host ''
        Write-Host "   !!  $($_.Exception.Message)" -ForegroundColor Red
        Say '   If this keeps happening, copy the red text and send it to Claude.' 'Yellow'
        # Unattended, the window closes by itself, so the message has to survive it.
        if ((IsAuto) -and -not $script:ErrSaved) {
            Set-Content -Path $ErrFile -Value @('=== STOPPED BEFORE OR AFTER THE BUILD ===', $_.Exception.Message)
            Start-Process notepad.exe $ErrFile
        }
    }
}

# ---------------------------------------------------------------- entry point
Refresh-Path
if ($Mode -eq 'rebuild') { Guard { Do-Rebuild }; exit [int]$script:Failed }
if ($Mode -eq 'everything') { Guard { Do-Everything }; exit [int]$script:Failed }

while ($true) {
    Write-Host ''
    Write-Host '  ======================  YOUTUBLY SETUP  ======================' -ForegroundColor Cyan
    Write-Host '   1) First time: set everything up and build my APK'
    Write-Host '   2) Rebuild my APK after changes (same as Rebuild-APK.bat)'
    Write-Host '   3) Change or re-save the signing key'
    Write-Host '   4) Show the last build error'
    Write-Host '   5) Open the Releases page'
    Write-Host '   6) A build is already running - wait for it and download the APK'
    Write-Host '   0) Close'
    $c = Prompt '  Type a number and press Enter'
    switch ($c) {
        '1' { Guard { Do-Everything } }
        '2' { Guard { Do-Rebuild } }
        '3' { Guard { Do-Signing } }
        '4' { Guard { Show-LastError } }
        '5' { Guard { Open-Releases } }
        '6' { Guard { Do-Follow } }
        '0' { return }
        default { Say '   Please type one of the numbers above.' 'Yellow' }
    }
}
