# Helpers for driving the phone over adb. Dot-source this file: . tools\phone.ps1
$script:Adb = Join-Path $PSScriptRoot 'platform-tools\adb.exe'

# Print visible texts with the centre point of each element.
function Show-PhoneUi {
    & $script:Adb shell uiautomator dump /data/local/tmp/ui.xml | Out-Null
    $tmp = Join-Path $env:TEMP 'phone-ui.xml'
    & $script:Adb pull /data/local/tmp/ui.xml $tmp | Out-Null
    & $script:Adb shell rm /data/local/tmp/ui.xml
    [xml]$x = [IO.File]::ReadAllText($tmp, [Text.Encoding]::UTF8)
    foreach ($n in $x.SelectNodes('//node')) {
        $label = "$($n.text) $($n.'content-desc')".Trim()
        if (($label -or $n.checkable -eq 'true') -and $n.bounds -match '\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]') {
            $cx = [int](([int]$Matches[1] + [int]$Matches[3]) / 2)
            $cy = [int](([int]$Matches[2] + [int]$Matches[4]) / 2)
            $chk = ''
            if ($n.checkable -eq 'true') { $chk = " [checked=$($n.checked)]" }
            "$cx,$cy | $label$chk"
        }
    }
}

function Save-PhoneShot([string]$Path) {
    & $script:Adb shell screencap -p /data/local/tmp/s.png
    & $script:Adb pull /data/local/tmp/s.png $Path | Out-Null
    & $script:Adb shell rm /data/local/tmp/s.png
}
