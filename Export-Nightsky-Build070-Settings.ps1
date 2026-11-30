# Run on Windows with Android Platform Tools (adb) and the Thor connected by USB.
[CmdletBinding()]
param(
    [string]$Adb = 'adb',
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$scriptDirectory = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($scriptDirectory)) {
    $scriptDirectory = (Get-Location -PSProvider FileSystem).Path
}
if ([string]::IsNullOrWhiteSpace($OutputDirectory)) {
    $OutputDirectory = $scriptDirectory
}

$package = 'com.butterpollo.client.sharp'
$main = $package + '_preferences.xml'
$files = @(
    $main,
    'NightskyCustomPresets.xml', 'StreamProfiles.xml', 'HostStreamProfiles.xml', 'AppStreamSettings.xml',
    'HostDisplayChoices.xml', 'AppQuitOnLeave.xml', 'AdaptiveQuality.xml', 'GlPreferences.xml', 'OSC.xml',
    'osc_modern.xml', 'ControllerAxisMaps.xml', 'ControllerButtonMaps.xml', 'GameTouchLayouts.xml',
    'menu_button.xml', 'mic_button.xml', 'glass_tier.xml', 'HostNames.xml', 'PinnedAddresses.xml',
    'AdaptiveBitrate.xml', 'PyroWaveBitrate.xml', 'pyrowave_pace.xml'
)

if ($Adb -eq 'adb' -and (Test-Path (Join-Path $scriptDirectory 'adb.exe'))) {
    $Adb = Join-Path $scriptDirectory 'adb.exe'
}
$adbCommand = Get-Command $Adb -CommandType Application -ErrorAction SilentlyContinue
if (-not $adbCommand) {
    throw 'ADB was not found. Put this script in your Android platform-tools folder and try again.'
}
$adbExe = $adbCommand.Source

function Read-Build070File([string]$DevicePath, [string]$LocalPath) {
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $adbExe
    $start.Arguments = "exec-out run-as $package cat $DevicePath"
    $start.UseShellExecute = $false
    $start.RedirectStandardOutput = $true
    $start.CreateNoWindow = $true
    $process = [System.Diagnostics.Process]::Start($start)
    try {
        $output = [IO.File]::Create($LocalPath)
        try {
            $process.StandardOutput.BaseStream.CopyTo($output)
        } finally {
            $output.Dispose()
        }
        $process.WaitForExit()
        if ($process.ExitCode -ne 0 -or (Get-Item -LiteralPath $LocalPath).Length -eq 0) {
            throw "Could not read $DevicePath from Build070."
        }
    } finally {
        $process.Dispose()
    }
}

function Export-HotkeyProfiles([string]$BindingsText, [string]$ImageScratch) {
    $bindings = ConvertFrom-Json -InputObject $BindingsText
    $profiles = @($bindings.profiles | Where-Object { $null -ne $_ })
    if ($profiles.Count -eq 0 -and $null -ne $bindings.hotkeys) {
        $profiles = @([pscustomobject]@{ name = 'Default'; showImages = $true; hotkeys = $bindings.hotkeys })
    }

    $utf8 = New-Object System.Text.UTF8Encoding($false)
    $hash = [Security.Cryptography.SHA256]::Create()
    $imageCache = @{}
    $index = 0
    try {
        foreach ($hotkeyProfile in $profiles) {
            $index++
            try {
                $hotkeys = @($hotkeyProfile.hotkeys)
                if ($hotkeys.Count -ne 15 -or [string]::IsNullOrWhiteSpace($hotkeyProfile.name)) {
                    throw 'The profile does not have a valid name and 15 hotkey slots.'
                }
                $images = @{}
                foreach ($hotkey in $hotkeys) {
                    $image = [string]$hotkey.visual.image
                    if ([string]::IsNullOrEmpty($image)) { continue }
                    if ($image -cnotmatch '\A[a-f0-9]{64}\.png\z') {
                        throw "Invalid hotkey image filename: $image"
                    }
                    if (-not $imageCache.ContainsKey($image)) {
                        Read-Build070File "files/thor-hotkey-images/$image" $ImageScratch
                        if ((Get-Item -LiteralPath $ImageScratch).Length -gt 384KB) {
                            throw "Hotkey image is too large: $image"
                        }
                        $bytes = [IO.File]::ReadAllBytes($ImageScratch)
                        $digest = [BitConverter]::ToString($hash.ComputeHash($bytes)).Replace('-', '').ToLowerInvariant()
                        if ($image -cne "$digest.png") {
                            throw "Hotkey image is damaged: $image"
                        }
                        $imageCache[$image] = [Convert]::ToBase64String($bytes)
                    }
                    $images[$image] = $imageCache[$image]
                }
                $backup = [ordered]@{
                    format = 'nightsky-thor-hotkeys'
                    version = 1
                    name = [string]$hotkeyProfile.name
                    showImages = ($null -eq $hotkeyProfile.showImages -or [bool]$hotkeyProfile.showImages)
                    hotkeys = $hotkeys
                    images = $images
                }
                $safeName = ([string]$hotkeyProfile.name) -replace '[^A-Za-z0-9_-]', '_'
                $backupName = 'Nightsky-Build070-Hotkeys-{0}-{1:D2}-{2}.json' -f $stamp, $index, $safeName
                $backupPath = Join-Path ([IO.Path]::GetDirectoryName($destination)) $backupName
                $json = ConvertTo-Json -InputObject $backup -Depth 20 -Compress
                if ($utf8.GetByteCount($json) -gt 8MB) { throw 'The hotkey backup is too large.' }
                [IO.File]::WriteAllText($backupPath, $json, $utf8)
                Write-Host "Saved hotkey profile '$($hotkeyProfile.name)': $backupPath"
                $backupPath
            } catch {
                Write-Warning "Could not export hotkey profile '$($hotkeyProfile.name)': $($_.Exception.Message)"
            }
        }
    } finally {
        $hash.Dispose()
    }
}

$state = & $adbExe get-state
if ($LASTEXITCODE -ne 0 -or $state -ne 'device') {
    throw 'Connect the Thor by USB, enable USB debugging, and approve the prompt on the Thor. Connect only one device.'
}
$available = @(& $adbExe shell run-as $package ls -1 shared_prefs)
if ($LASTEXITCODE -ne 0 -or $available -notcontains $main) {
    throw 'Build070 settings were not found. Keep Build070 installed, open it once, then try again.'
}

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$name = "Nightsky-Build070-Settings-$stamp.zip"
$destination = [IO.Path]::GetFullPath((Join-Path $OutputDirectory $name))
$stage = Join-Path ([IO.Path]::GetTempPath()) ('nightsky-settings-' + [Guid]::NewGuid().ToString('N'))
New-Item -Path $stage -ItemType Directory | Out-Null
$bindingsText = ''
$hotkeyBackups = @()

try {
    foreach ($file in $files) {
        if ($available -notcontains $file) { continue }
        $path = Join-Path $stage $file
        Read-Build070File "shared_prefs/$file" $path
        $options = New-Object System.Xml.XmlReaderSettings
        $options.DtdProcessing = [System.Xml.DtdProcessing]::Prohibit
        $reader = [System.Xml.XmlReader]::Create($path, $options)
        try {
            if ($reader.MoveToContent() -ne [System.Xml.XmlNodeType]::Element -or $reader.Name -ne 'map') {
                throw "Build070 returned an invalid preferences file: $file"
            }
            $document = New-Object System.Xml.XmlDocument
            $document.XmlResolver = $null
            $document.Load($reader)
            if ($file -eq $main) {
                $node = $document.SelectSingleNode("/map/string[@name='thor_controls_bindings_v1']")
                if ($null -ne $node) { $bindingsText = $node.InnerText }
            }
        } finally {
            $reader.Dispose()
        }
    }
    Set-Content -LiteralPath (Join-Path $stage 'nightsky-settings-v1.txt') `
        -Value 'Nightsky Stream Build070 settings v1' -Encoding ASCII
    Compress-Archive -Path (Join-Path $stage '*') -DestinationPath $destination
    if (-not [string]::IsNullOrWhiteSpace($bindingsText)) {
        try {
            $hotkeyBackups = @(Export-HotkeyProfiles $bindingsText (Join-Path $stage 'thumbnail.png'))
        } catch {
            Write-Warning "Could not read the Build070 hotkey profiles: $($_.Exception.Message)"
        }
    }
} finally {
    Remove-Item -LiteralPath $stage -Recurse -Force
}

Write-Host "Saved on your PC: $destination"
& $adbExe push $destination "/sdcard/Download/$name"
if ($LASTEXITCODE -ne 0) {
    Write-Warning 'The PC copy is ready. Copy the ZIP to the Thor Downloads folder manually.'
}
Write-Host "On the Thor: Nightsky Stream 071 > Settings > App > Import Build070 settings"
Write-Host "Choose $name from Downloads."
foreach ($backupPath in $hotkeyBackups) {
    $backupName = [IO.Path]::GetFileName($backupPath)
    & $adbExe push $backupPath "/sdcard/Download/$backupName"
    if ($LASTEXITCODE -ne 0) {
        Write-Warning "Copy $backupPath to the Thor Downloads folder manually."
    }
}
if ($hotkeyBackups.Count -gt 0) {
    Write-Host 'For each hotkey JSON: Settings > Controls > Keyboard > Thor hotkey backups > Import as a new profile'
}
