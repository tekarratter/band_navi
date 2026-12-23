# Builds the main app and one small package per arrow into app\out\*.apk (no Gradle needed).
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$tools = Join-Path (Split-Path $root) 'tools'
$bt = "$tools\build-tools_r34-windows\android-14"
$jar = "$tools\platform-34-ext7_r03\android-34\android.jar"
# Samsung's old CUP library, to draw on the Gear Fit; from github.com/wsvdmeer/Samsung-Gear-Fit-Xamarin-Binding
$cup = "$root\libs\cup-v1.0.0.jar"
$env:JAVA_HOME = (Get-ChildItem "$tools\jdk" -Directory | Select-Object -First 1).FullName
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$out = "$root\out"; $work = "$out\work"
New-Item -ItemType Directory -Force $work, "$work\classes", "$work\dex" | Out-Null

function Invoke-Tool([string]$Exe, [string[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Exe failed ($LASTEXITCODE)" }
}

# --- icons: 192 px PNG, white arrow on blue
Add-Type -AssemblyName System.Drawing
function Save-Icon([string]$Kind, [string]$Path) {
    $bmp = New-Object Drawing.Bitmap 192, 192
    $g = [Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = 'AntiAlias'
    $g.Clear([Drawing.Color]::FromArgb(0, 90, 220))
    $pen = New-Object Drawing.Pen ([Drawing.Color]::White), 24
    $pen.LineJoin = 'Round'; $pen.StartCap = 'Round'
    $w = [Drawing.Brushes]::White
    function New-Pt($x, $y) { New-Object Drawing.PointF $x, $y }
    if ($Kind -eq 'right') { $g.TranslateTransform(192, 0); $g.ScaleTransform(-1, 1) }
    switch ($Kind) {
        { $_ -in 'left', 'right' } {
            $g.DrawLines($pen, [Drawing.PointF[]]((New-Pt 132 160), (New-Pt 132 78), (New-Pt 80 78)))
            $g.FillPolygon($w, [Drawing.PointF[]]((New-Pt 26 78), (New-Pt 84 34), (New-Pt 84 122)))
        }
        'uturn' {
            $g.DrawLine($pen, 134, 160, 134, 84)
            $g.DrawArc($pen, 62, 46, 72, 76, 180, 180)
            $g.DrawLine($pen, 62, 84, 62, 112)
            $g.FillPolygon($w, [Drawing.PointF[]]((New-Pt 62 164), (New-Pt 22 108), (New-Pt 102 108)))
        }
        'main' {
            # location pin
            $g.FillEllipse($w, 44, 22, 104, 104)
            $g.FillPolygon($w, [Drawing.PointF[]]((New-Pt 52 98), (New-Pt 140 98), (New-Pt 96 174)))
            $hole = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(0, 90, 220))
            $g.FillEllipse($hole, 74, 52, 44, 44)
        }
        default {
            $g.DrawLine($pen, 96, 164, 96, 80)
            $g.FillPolygon($w, [Drawing.PointF[]]((New-Pt 96 24), (New-Pt 50 88), (New-Pt 142 88)))
        }
    }
    $g.Dispose(); $bmp.Save($Path, [Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
}

# Gear Fit Manager scales every icon to 63 x 63 without filtering well, so these are made in exactly
# that size: drawn 8 times larger, then reduced. The arrow fills the frame, one colour per direction.
function Save-GearIcon([string]$Kind, [string]$Path) {
    $big = New-Object Drawing.Bitmap 504, 504
    $g = [Drawing.Graphics]::FromImage($big)
    $g.SmoothingMode = 'AntiAlias'
    $g.Clear([Drawing.Color]::Black)
    $rgb = switch ($Kind) { 'straight' { 0, 230, 90 } 'uturn' { 255, 90, 60 } 'main' { 60, 190, 255 } default { 255, 214, 0 } }
    $colour = [Drawing.Color]::FromArgb($rgb[0], $rgb[1], $rgb[2])
    $fill = New-Object Drawing.SolidBrush $colour
    $pen = New-Object Drawing.Pen $colour, 104
    $pen.LineJoin = 'Round'
    function New-Pt($x, $y) { New-Object Drawing.PointF $x, $y }
    if ($Kind -eq 'right') { $g.TranslateTransform(504, 0); $g.ScaleTransform(-1, 1) }
    switch ($Kind) {
        { $_ -in 'left', 'right' } {
            $g.DrawLines($pen, [Drawing.PointF[]]((New-Pt 420 496), (New-Pt 420 196), (New-Pt 210 196)))
            $g.FillPolygon($fill, [Drawing.PointF[]]((New-Pt 8 196), (New-Pt 236 8), (New-Pt 236 384)))
        }
        'uturn' {
            $pen.Width = 92
            $g.DrawLine($pen, 430, 496, 430, 200)
            $g.DrawArc($pen, 146, 58, 284, 284, 180, 180)
            $g.DrawLine($pen, 146, 198, 146, 300)
            $g.FillPolygon($fill, [Drawing.PointF[]]((New-Pt 146 496), (New-Pt 4 290), (New-Pt 288 290)))
        }
        'main' {
            $g.FillEllipse($fill, 88, 8, 328, 328)
            $g.FillPolygon($fill, [Drawing.PointF[]]((New-Pt 114 250), (New-Pt 390 250), (New-Pt 252 496)))
            $g.FillEllipse([Drawing.Brushes]::Black, 186, 106, 132, 132)
        }
        default {
            $g.DrawLine($pen, 252, 496, 252, 220)
            $g.FillPolygon($fill, [Drawing.PointF[]]((New-Pt 252 8), (New-Pt 50 262), (New-Pt 454 262)))
        }
    }
    $g.Dispose()
    $small = New-Object Drawing.Bitmap 63, 63
    $g = [Drawing.Graphics]::FromImage($small)
    $g.InterpolationMode = 'HighQualityBicubic'; $g.PixelOffsetMode = 'HighQuality'
    $edge = New-Object Drawing.Imaging.ImageAttributes
    $edge.SetWrapMode([Drawing.Drawing2D.WrapMode]::TileFlipXY)
    $g.DrawImage($big, (New-Object Drawing.Rectangle 0, 0, 63, 63), 0, 0, 504, 504, 'Pixel', $edge)
    $g.Dispose(); $big.Dispose(); $small.Save($Path, [Drawing.Imaging.ImageFormat]::Png); $small.Dispose()
}

# --- code, shared by every package
Get-ChildItem "$work\classes" -Recurse -Filter *.class | Remove-Item
$src = Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object FullName
Invoke-Tool 'javac' (@('-encoding', 'UTF-8', '--release', '8', '-Xlint:-options', '-cp', "$jar;$cup", '-d', "$work\classes") + $src)
$cls = Get-ChildItem "$work\classes" -Recurse -Filter *.class | ForEach-Object FullName
Invoke-Tool "$bt\d8.bat" (@('--min-api', '28', '--lib', $jar, '--output', "$work\dex", $cup) + $cls)

# --- local signing key (keep it: updates must use the same key)
$ks = "$root\debug.keystore"
if (-not (Test-Path $ks)) {
    Invoke-Tool 'keytool' @('-genkeypair', '-keystore', $ks, '-storepass', 'android', '-keypass', 'android',
        '-alias', 'debug', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000', '-dname', 'CN=Debug')
}

$version = 58
$packages = @(
    @{ kind = 'main'; id = 'app.maimonav'; label = 'Band_Navi' },
    @{ kind = 'left'; id = 'app.maimonav.left'; label = 'RẼ TRÁI' },
    @{ kind = 'right'; id = 'app.maimonav.right'; label = 'RẼ PHẢI' },
    @{ kind = 'straight'; id = 'app.maimonav.straight'; label = 'ĐI THẲNG' },
    @{ kind = 'uturn'; id = 'app.maimonav.uturn'; label = 'QUAY ĐẦU' },
    # direction not recognised: tell the rider to look at the map
    @{ kind = 'card'; id = 'app.maimonav.card'; label = 'XEM BẢN ĐỒ' },
    # the same five for the Gear Fit; the band stores an icon by package id and never asks again,
    # so a changed picture needs a new id here and in Watch.java, ticked again in Gear Fit Manager
    @{ kind = 'left'; name = 'gear-left'; id = 'app.gearnav2.left'; label = 'Gear rẽ trái' },
    @{ kind = 'right'; name = 'gear-right'; id = 'app.gearnav2.right'; label = 'Gear rẽ phải' },
    @{ kind = 'straight'; name = 'gear-straight'; id = 'app.gearnav2.straight'; label = 'Gear đi thẳng' },
    @{ kind = 'uturn'; name = 'gear-uturn'; id = 'app.gearnav2.uturn'; label = 'Gear quay đầu' },
    @{ kind = 'card'; name = 'gear-card'; icon = 'main'; id = 'app.gearnav2.card'; label = 'Gear xem bản đồ' }
)
foreach ($p in $packages) {
    $name = if ($p.name) { $p.name } else { $p.kind }
    $d = "$work\$name"
    $gear = $p.id -like 'app.gearnav2.*'
    $res = "$d\res\" + $(if ($gear) { 'drawable-nodpi' } else { 'drawable-xxhdpi' })
    New-Item -ItemType Directory -Force $res | Out-Null
    $kind = if ($p.icon) { $p.icon } else { $p.kind }
    if ($gear) {
        # left from builds before 0.15, would win over the exact-size icon
        Remove-Item "$d\res\drawable-xxhdpi\icon.png" -ErrorAction Ignore
        Save-GearIcon $kind "$res\icon.png"
    } else { Save-Icon $kind "$res\icon.png" }
    if ($p.kind -eq 'main') {
        $perm = '<permission android:name="app.maimonav.permission.POST" android:protectionLevel="signature"/><uses-permission android:name="app.maimonav.permission.POST"/><uses-permission android:name="android.permission.BLUETOOTH"/><uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/><uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>'
        $body = '<meta-data android:name="SAMSUNG_CUP_APP" android:value="Band_Navi;icon;true"/><activity android:name="app.maimonav.MainActivity" android:exported="true" android:launchMode="singleTop" android:theme="@android:style/Theme.Material.Light.NoActionBar"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter><intent-filter><action android:name="com.samsung.android.sdk.cup"/></intent-filter></activity><service android:name="app.maimonav.MapService"/><service android:name="app.maimonav.MapsListener" android:exported="true" android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"><intent-filter><action android:name="android.service.notification.NotificationListenerService"/></intent-filter></service>'
    } else {
        $perm = ''
        $body = '<activity android:name="app.maimonav.ArrowActivity" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><receiver android:name="app.maimonav.PostReceiver" android:exported="true" android:permission="app.maimonav.permission.POST"/>'
    }
    # Maimo Fit accepts every app.maimonav.* package without an icon, so theirs starts hidden; Gear
    # Fit Manager lists only apps with one. Band_Navi can show or hide them all.
    if ($p.id -like 'app.maimonav.*') { $body = $body -replace 'ArrowActivity"', 'ArrowActivity" android:enabled="false"' }
    $manifest = @"
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$($p.id)" android:versionCode="$version" android:versionName="0.$version">
<uses-sdk android:minSdkVersion="28" android:targetSdkVersion="28"/>
$perm
<application android:label="$($p.label)" android:icon="@drawable/icon" android:allowBackup="false">$body</application>
</manifest>
"@
    [IO.File]::WriteAllText("$d\AndroidManifest.xml", $manifest, (New-Object Text.UTF8Encoding $false))
    Invoke-Tool "$bt\aapt2.exe" @('compile', '--dir', "$d\res", '-o', "$d\res.zip")
    Invoke-Tool "$bt\aapt2.exe" @('link', '-I', $jar, '--manifest', "$d\AndroidManifest.xml", '-o', "$d\raw.apk", "$d\res.zip")
    Invoke-Tool 'jar' @('uf', "$d\raw.apk", '-C', "$work\dex", 'classes.dex')
    # Streets for the map on the band, made by map\make_roads.py.
    if ($p.id -eq 'app.maimonav') { Invoke-Tool 'jar' @('uf', "$d\raw.apk", '-C', "$root\assets-main", 'assets/roads.bin') }
    Invoke-Tool "$bt\zipalign.exe" @('-f', '4', "$d\raw.apk", "$d\aligned.apk")
    Invoke-Tool "$bt\apksigner.bat" @('sign', '--ks', $ks, '--ks-pass', 'pass:android', '--out', "$out\$name.apk", "$d\aligned.apk")
    "built $name.apk $((Get-Item "$out\$name.apk").Length) bytes"
}
