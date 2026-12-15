param(
    [switch]$TexturesOnly,
    [switch]$LegacyPreview
)

# Export the editable workshop project. -LegacyPreview generates a separate
# snapshot of the original 128px design under build/ for comparison.
#   powershell -NoProfile -ExecutionPolicy Bypass -File tools/generate-thermal-generator.ps1

$ErrorActionPreference = 'Stop'
if (-not $LegacyPreview) {
    $python = Get-Command -Name python3, python -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $python) { throw 'Python 3 is required by tools/export-workshop.py.' }
    $arguments = @((Join-Path $PSScriptRoot 'export-workshop.py'), '--project', 'thermal_generator')
    if ($TexturesOnly) { $arguments += '--textures-only' }
    & $python.Source @arguments
    if ($LASTEXITCODE -ne 0) { throw 'Could not export the thermal generator.' }
    return
}
Add-Type -AssemblyName System.Drawing
$root = Join-Path (Split-Path -Parent $PSScriptRoot) 'build/thermal-legacy-preview'
$blockDir = Join-Path $root 'src/main/resources/assets/quantumindustries/textures/block'
$modelDir = Join-Path $root 'src/main/resources/assets/quantumindustries/models/block'
$designDir = Join-Path $root 'design'
New-Item -ItemType Directory -Force -Path $blockDir, $modelDir, $designDir | Out-Null

$script:Tile = 32
$script:Atlas = 128

function Hex([string]$value) {
    return [System.Drawing.ColorTranslator]::FromHtml($value)
}

function Clamp([double]$value, [double]$min, [double]$max) {
    if ($value -lt $min) { return $min }
    if ($value -gt $max) { return $max }
    return $value
}

function Mix([System.Drawing.Color]$a, [System.Drawing.Color]$b, [double]$t) {
    $t = Clamp $t 0.0 1.0
    return [System.Drawing.Color]::FromArgb(
        255,
        [int][Math]::Round($a.R + ($b.R - $a.R) * $t),
        [int][Math]::Round($a.G + ($b.G - $a.G) * $t),
        [int][Math]::Round($a.B + ($b.B - $a.B) * $t))
}

function Shade([System.Drawing.Color]$c, [int]$delta) {
    return [System.Drawing.Color]::FromArgb(
        255,
        [int](Clamp ($c.R + $delta) 0 255),
        [int](Clamp ($c.G + $delta) 0 255),
        [int](Clamp ($c.B + $delta) 0 255))
}

function Px($bmp, [int]$x, [int]$y, [System.Drawing.Color]$c) {
    $bmp.SetPixel($x, $y, $c)
}

function FillGradient($bmp, [int]$ox, [int]$oy, [System.Drawing.Color]$top, [System.Drawing.Color]$bottom) {
    for ($y = 0; $y -lt 32; $y++) {
        $c = Mix $top $bottom ($y / 31.0)
        for ($x = 0; $x -lt 32; $x++) { Px $bmp ($ox + $x) ($oy + $y) $c }
    }
}

function AddNoise($bmp, [int]$ox, [int]$oy, [System.Random]$rng, [int]$amplitude) {
    for ($y = 0; $y -lt 32; $y++) {
        for ($x = 0; $x -lt 32; $x++) {
            $c = $bmp.GetPixel($ox + $x, $oy + $y)
            $d = $rng.Next(-$amplitude, $amplitude + 1)
            Px $bmp ($ox + $x) ($oy + $y) (Shade $c $d)
        }
    }
}

function AddEdgeBevel($bmp, [int]$ox, [int]$oy, [int]$light, [int]$dark, [int]$inset = 0) {
    for ($i = $inset; $i -lt 32 - $inset; $i++) {
        $top = $bmp.GetPixel($ox + $i, $oy + $inset)
        $bottom = $bmp.GetPixel($ox + $i, $oy + 31 - $inset)
        Px $bmp ($ox + $i) ($oy + $inset) (Shade $top $light)
        Px $bmp ($ox + $i) ($oy + 31 - $inset) (Shade $bottom $dark)
        $left = $bmp.GetPixel($ox + $inset, $oy + $i)
        $right = $bmp.GetPixel($ox + 31 - $inset, $oy + $i)
        Px $bmp ($ox + $inset) ($oy + $i) (Shade $left ([int]($light * 0.6)))
        Px $bmp ($ox + 31 - $inset) ($oy + $i) (Shade $right ([int]($dark * 0.6)))
    }
}

function DrawRivet($bmp, [int]$x, [int]$y) {
    $shadow = Hex '#14161a'
    $body = Hex '#6e7685'
    $light = Hex '#9aa6b5'
    Px $bmp $x $y $shadow
    Px $bmp ($x + 1) $y $body
    Px $bmp ($x + 2) $y $shadow
    Px $bmp $x ($y + 1) $body
    Px $bmp ($x + 1) ($y + 1) $light
    Px $bmp ($x + 2) ($y + 1) $body
    Px $bmp $x ($y + 2) $shadow
    Px $bmp ($x + 1) ($y + 2) $body
    Px $bmp ($x + 2) ($y + 2) $shadow
}

function TileSteel($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#3e4656') (Hex '#22262e')
    AddNoise $bmp $ox $oy $rng 7
    for ($y = 10; $y -lt 32; $y += 10) {
        for ($x = 0; $x -lt 32; $x++) {
            Px $bmp ($ox + $x) ($oy + $y) (Hex '#1a1d24')
            Px $bmp ($ox + $x) ($oy + $y + 1) (Hex '#4d5666')
        }
    }
    DrawRivet $bmp ($ox + 3) ($oy + 3); DrawRivet $bmp ($ox + 26) ($oy + 3)
    DrawRivet $bmp ($ox + 3) ($oy + 26); DrawRivet $bmp ($ox + 26) ($oy + 26)
    AddEdgeBevel $bmp $ox $oy 16 -18
}

function TileSteelLight($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#6e7685') (Hex '#4d5666')
    AddNoise $bmp $ox $oy $rng 5
    for ($i = 0; $i -lt 40; $i++) {
        $x = $rng.Next(0, 32); $y = $rng.Next(0, 32); $len = $rng.Next(2, 7)
        for ($k = 0; $k -lt $len -and $y + $k -lt 32; $k++) {
            Px $bmp ($ox + $x) ($oy + $y + $k) (Hex '#7b88a1')
        }
    }
    for ($x = 0; $x -lt 32; $x++) { Px $bmp ($ox + $x) ($oy + 15) (Hex '#3e4656') }
    AddEdgeBevel $bmp $ox $oy 22 -28
}

function TileHazard($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    $yellow = Hex '#E5C84E'
    $black = Hex '#14161a'
    for ($y = 0; $y -lt 32; $y++) {
        for ($x = 0; $x -lt 32; $x++) {
            $stripe = [Math]::Floor(($x + $y) / 9) % 2
            $c = if ($stripe -eq 0) { $yellow } else { $black }
            Px $bmp ($ox + $x) ($oy + $y) $c
        }
    }
    AddNoise $bmp $ox $oy $rng 14
    for ($i = 0; $i -lt 26; $i++) {
        $x = $rng.Next(0, 31); $y = $rng.Next(0, 31)
        Px $bmp ($ox + $x) ($oy + $y) (Hex '#0b0c0e')
    }
    AddEdgeBevel $bmp $ox $oy 26 -34
}

function TileIronDark($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#2a2f3a') (Hex '#14161a')
    AddNoise $bmp $ox $oy $rng 6
    for ($x = 0; $x -lt 32; $x++) { Px $bmp ($ox + $x) ($oy + 16) (Hex '#101216') }
    DrawRivet $bmp ($ox + 4) ($oy + 5); DrawRivet $bmp ($ox + 25) ($oy + 5)
    AddEdgeBevel $bmp $ox $oy 12 -14
}

function TileDisplay($bmp, [int]$ox, [int]$oy, [bool]$on) {
    $bg = if ($on) { Hex '#062733' } else { Hex '#0a2531' }
    for ($y = 0; $y -lt 32; $y++) { for ($x = 0; $x -lt 32; $x++) { Px $bmp ($ox + $x) ($oy + $y) $bg } }
    $seg = if ($on) { Hex '#30ECFF' } else { Hex '#163c4a' }
    $core = if ($on) { Hex '#DFFBFF' } else { Hex '#1d5566' }
    for ($row = 0; $row -lt 3; $row++) {
        $y0 = 5 + $row * 8
        for ($x = 4; $x -lt 28; $x++) {
            $edge = ($x -eq 4 -or $x -eq 27)
            for ($y = $y0; $y -lt $y0 + 4; $y++) {
                $c = if ($edge) { Hex '#0b1a22' } else { $seg }
                Px $bmp ($ox + $x) ($oy + $y) $c
            }
            if (-not $edge) {
                Px $bmp ($ox + $x) ($oy + $y0) $core
            }
        }
        if ($on) {
            for ($x = 4; $x -lt 28; $x++) {
                Px $bmp ($ox + $x) ($oy + $y0 - 1) (Hex '#0d4a5c')
                Px $bmp ($ox + $x) ($oy + $y0 + 4) (Hex '#0d4a5c')
            }
        }
    }
    AddEdgeBevel $bmp $ox $oy 10 -12
}

function TileFire($bmp, [int]$ox, [int]$oy, [bool]$on, [System.Random]$rng) {
    if ($on) {
        FillGradient $bmp $ox $oy (Hex '#cf4a17') (Hex '#ffd266')
        for ($i = 0; $i -lt 70; $i++) {
            $x = $rng.Next(1, 31); $y = $rng.Next(2, 30); $w = $rng.Next(1, 4); $h = $rng.Next(2, 6)
            $c = if ($rng.Next(0, 3) -eq 0) { Hex '#ffd266' } else { Hex '#f58426' }
            for ($dx = 0; $dx -lt $w -and $x + $dx -lt 31; $dx++) {
                for ($dy = 0; $dy -lt $h -and $y + $dy -lt 31; $dy++) { Px $bmp ($ox + $x + $dx) ($oy + $y + $dy) $c }
            }
        }
        for ($x = 0; $x -lt 32; $x++) { Px $bmp ($ox + $x) ($oy + 31) (Hex '#8c240d') }
    } else {
        FillGradient $bmp $ox $oy (Hex '#1f120c') (Hex '#0d0806')
        AddNoise $bmp $ox $oy $rng 5
        for ($y = 7; $y -lt 32; $y += 8) {
            for ($x = 0; $x -lt 32; $x++) { Px $bmp ($ox + $x) ($oy + $y) (Hex '#2c1a12') }
        }
        for ($i = 0; $i -lt 16; $i++) {
            $x = $rng.Next(2, 30); $y = $rng.Next(6, 30)
            Px $bmp ($ox + $x) ($oy + $y) (Hex '#8c240d')
            Px $bmp ($ox + $x) ($oy + $y + 1) (Hex '#4a1408')
        }
    }
    AddEdgeBevel $bmp $ox $oy 8 -18
}

function TileLava($bmp, [int]$ox, [int]$oy, [bool]$on, [System.Random]$rng) {
    if ($on) {
        for ($y = 0; $y -lt 32; $y++) {
            for ($x = 0; $x -lt 32; $x++) {
                $v = [Math]::Sin($x * 0.55) * 0.5 + [Math]::Cos($y * 0.42) * 0.5
                $c = if ($v -gt 0.35) { Hex '#ffd266' } elseif ($v -gt -0.15) { Hex '#f58426' } else { Hex '#cf4a17' }
                Px $bmp ($ox + $x) ($oy + $y) $c
            }
        }
        for ($i = 0; $i -lt 30; $i++) {
            $x = $rng.Next(1, 30); $y = $rng.Next(1, 30)
            Px $bmp ($ox + $x) ($oy + $y) (Hex '#4a1408')
            Px $bmp ($ox + $x + 1) ($oy + $y) (Hex '#8c240d')
        }
    } else {
        FillGradient $bmp $ox $oy (Hex '#2a1408') (Hex '#140a06')
        AddNoise $bmp $ox $oy $rng 4
        for ($i = 0; $i -lt 12; $i++) {
            $x = $rng.Next(2, 30); $y = $rng.Next(2, 30); $len = $rng.Next(2, 6)
            for ($k = 0; $k -lt $len; $k++) { Px $bmp ($ox + $x + $k) ($oy + $y) (Hex '#6e2812') }
        }
    }
    AddEdgeBevel $bmp $ox $oy 6 -20
}

function TileGrate($bmp, [int]$ox, [int]$oy, [bool]$glow, [System.Random]$rng) {
    $bgTop = if ($glow) { Hex '#f58426' } else { Hex '#0b0a09' }
    $bgBottom = if ($glow) { Hex '#ffd266' } else { Hex '#14110f' }
    FillGradient $bmp $ox $oy $bgTop $bgBottom
    if ($glow) { AddNoise $bmp $ox $oy $rng 10 }
    $bar = Hex '#586378'
    $barShadow = Hex '#2a2f3a'
    for ($x = 0; $x -lt 32; $x++) {
        for ($y = 0; $y -lt 32; $y++) {
            if (($x % 9) -lt 2) { Px $bmp ($ox + $x) ($oy + $y) $bar }
            elseif (($x % 9) -eq 2) { Px $bmp ($ox + $x) ($oy + $y) $barShadow }
        }
    }
    foreach ($y in @(3, 15, 27)) {
        for ($x = 0; $x -lt 32; $x++) {
            Px $bmp ($ox + $x) ($oy + $y) $bar
            Px $bmp ($ox + $x) ($oy + $y + 1) $barShadow
        }
    }
    AddEdgeBevel $bmp $ox $oy 12 -16
}

function TileCopper($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#d4673b') (Hex '#6e2812')
    AddNoise $bmp $ox $oy $rng 6
    for ($y = 0; $y -lt 32; $y += 3) {
        for ($x = 0; $x -lt 32; $x++) {
            if ((($x + $y) % 7) -lt 2) { Px $bmp ($ox + $x) ($oy + $y) (Hex '#f09654') }
        }
    }
    for ($i = 0; $i -lt 10; $i++) {
        $x = $rng.Next(2, 30); $y = $rng.Next(2, 30)
        Px $bmp ($ox + $x) ($oy + $y) (Hex '#3b7a75')
    }
    AddEdgeBevel $bmp $ox $oy 18 -22
}

function TileYellowIron($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#f0d465') (Hex '#b08c23')
    AddNoise $bmp $ox $oy $rng 10
    for ($i = 0; $i -lt 14; $i++) {
        $x = $rng.Next(1, 30); $y = $rng.Next(1, 30)
        Px $bmp ($ox + $x) ($oy + $y) (Hex '#6b5312')
    }
    for ($x = 6; $x -lt 26; $x++) {
        Px $bmp ($ox + $x) ($oy + 24) (Hex '#14161a')
        Px $bmp ($ox + $x) ($oy + 25) (Hex '#14161a')
    }
    AddEdgeBevel $bmp $ox $oy 24 -30
}

function TileVent($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#1a1d24') (Hex '#0a0b0e')
    for ($y = 4; $y -lt 30; $y += 6) {
        for ($x = 3; $x -lt 29; $x++) {
            Px $bmp ($ox + $x) ($oy + $y) (Hex '#2a2f3a')
            Px $bmp ($ox + $x) ($oy + $y + 1) (Hex '#3e4656')
            Px $bmp ($ox + $x) ($oy + $y + 2) (Hex '#07080a')
        }
    }
    AddNoise $bmp $ox $oy $rng 3
    AddEdgeBevel $bmp $ox $oy 14 -10
}

function TileLabel($bmp, [int]$ox, [int]$oy, [System.Random]$rng) {
    FillGradient $bmp $ox $oy (Hex '#4d5666') (Hex '#2a2f3a')
    AddNoise $bmp $ox $oy $rng 4
    for ($y = 8; $y -lt 24; $y++) {
        for ($x = 5; $x -lt 27; $x++) { Px $bmp ($ox + $x) ($oy + $y) (Hex '#14161a') }
    }
    for ($i = 0; $i -lt 6; $i++) {
        $x = 8 + $i * 3
        Px $bmp ($ox + $x) ($oy + 12) (Hex '#E5C84E')
        Px $bmp ($ox + $x + 1) ($oy + 13) (Hex '#E5C84E')
        Px $bmp ($ox + $x) ($oy + 14) (Hex '#E5C84E')
    }
    Px $bmp ($ox + 8) ($oy + 18) (Hex '#E5C84E')
    Px $bmp ($ox + 9) ($oy + 17) (Hex '#E5C84E')
    AddEdgeBevel $bmp $ox $oy 16 -18
}

function BuildAtlas([bool]$active, [string]$path) {
    $bmp = New-Object System.Drawing.Bitmap 128, 128
    $rng = New-Object System.Random 91731
    $t = 32

    TileSteel      $bmp 0      0      $rng
    TileSteelLight $bmp $t     0      $rng
    TileHazard     $bmp (2*$t) 0      $rng
    TileIronDark   $bmp (3*$t) 0      $rng

    TileDisplay    $bmp 0      $t     ([bool]$active)
    TileDisplay    $bmp $t     $t     ([bool]$active)
    TileFire       $bmp (2*$t) $t     ([bool]$active) $rng
    TileLava       $bmp (3*$t) $t     ([bool]$active) $rng

    TileGrate      $bmp 0      (2*$t) ([bool]$active) $rng
    TileGrate      $bmp $t     (2*$t) ([bool]$active) $rng
    TileCopper     $bmp (2*$t) (2*$t) $rng
    TileYellowIron $bmp (3*$t) (2*$t) $rng

    TileVent       $bmp 0      (3*$t) $rng
    TileLabel      $bmp $t     (3*$t) $rng
    TileSteel      $bmp (2*$t) (3*$t) $rng
    TileSteelLight $bmp (3*$t) (3*$t) $rng

    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

$idlePath = Join-Path $blockDir 'thermal_generator.png'
$activePath = Join-Path $blockDir 'thermal_generator_active.png'
BuildAtlas $false $idlePath
BuildAtlas $true $activePath
Write-Host "textures: $idlePath"
Write-Host "textures: $activePath"

if ($TexturesOnly) { return }

$tiles = @{
    steel = 0; steelLight = 1; hazard = 2; ironDark = 3
    cyanOff = 4; cyanOn = 5; fireOff = 6; fireOn = 7
    lavaOff = 8; lavaOn = 9; grate = 10; grateGlow = 11
    copper = 12; yellowIron = 13; vent = 14; label = 15
}

function Element([string]$name, $from, $to, [string]$mat, $faces = $null) {
    return [pscustomobject]@{
        name = $name
        from = $from
        to = $to
        mat = $mat
        faces = $faces
    }
}

$elements = @(
    Element 'Safety plinth'      @(0.35,0,0.35)     @(15.65,2.3,15.65) 'hazard' @{ up='ironDark'; down='ironDark' }
    Element 'Plinth corner'      @(0,0,0)           @(2.1,2.6,2.1)     'yellowIron'
    Element 'Plinth corner'      @(13.9,0,0)        @(16,2.6,2.1)      'yellowIron'
    Element 'Plinth corner'      @(0,0,13.9)        @(2.1,2.6,16)      'yellowIron'
    Element 'Plinth corner'      @(13.9,0,13.9)     @(16,2.6,16)       'yellowIron'
    Element 'Plinth vent'        @(3.8,0.55,0.3)    @(6.8,1.85,0.37)   'vent'
    Element 'Plinth label'       @(9.4,0.65,0.3)    @(12.2,1.8,0.37)   'label'
    Element 'Steel shell'        @(1,2.3,2.4)       @(15,11.5,15)      'steel' @{ north='ironDark'; south='ironDark'; down='ironDark' }
    Element 'Frame top'          @(2.3,9.7,1.45)    @(13.7,11.5,2.45)  'steelLight'
    Element 'Frame bottom'       @(2.3,2.4,1.45)    @(13.7,3.8,2.45)   'steelLight'
    Element 'Frame left'         @(2.3,3.8,1.45)    @(3.6,9.7,2.45)    'steelLight'
    Element 'Frame right'        @(12.4,3.8,1.45)   @(13.7,9.7,2.45)   'steelLight'
    Element 'Combustion chamber' @(3.6,3.8,2.2)     @(12.4,9.7,2.55)   'fireOff' @{ north='fireOff'; south='ironDark' }
    Element 'Sight glass frame'  @(1.15,3.2,1.35)   @(2.25,9.0,2.2)    'copper'
    Element 'Sight glass'        @(1.35,3.45,1.3)   @(2.05,8.75,2.1)   'lavaOff' @{ north='lavaOff' }
    Element 'Fastener'           @(2.45,3.15,1.25)  @(3.05,3.75,1.45)  'steelLight'
    Element 'Fastener'           @(12.95,3.15,1.25) @(13.55,3.75,1.45) 'steelLight'
    Element 'Fastener'           @(2.45,9.9,1.25)   @(3.05,10.5,1.45)  'steelLight'
    Element 'Fastener'           @(12.95,9.9,1.25)  @(13.55,10.5,1.45) 'steelLight'
    Element 'Corner upright'     @(0.35,2.3,1.5)    @(1.5,12.0,3.2)    'steelLight'
    Element 'Corner upright'     @(0.35,2.3,12.8)   @(1.5,12.0,14.5)   'steelLight'
    Element 'Corner upright'     @(14.5,2.3,1.5)    @(15.65,12.0,3.2)  'steelLight'
    Element 'Corner upright'     @(14.5,2.3,12.8)   @(15.65,12.0,14.5) 'steelLight'
    Element 'Instrument bezel'   @(15.0,4.2,4.2)    @(15.4,6.9,12.3)   'ironDark'
    Element 'Output indicator'   @(15.4,4.45,4.5)   @(15.55,6.65,12.0) 'cyanOff' @{ east='cyanOff' }
    Element 'Instrument bezel'   @(15.0,7.7,4.2)    @(15.4,10.4,12.3)  'ironDark'
    Element 'Output indicator'   @(15.4,7.95,4.5)   @(15.55,10.15,12.0) 'cyanOff' @{ east='cyanOff' }
    Element 'Vent panel'         @(15.0,2.6,5.5)    @(15.25,3.6,11.0)  'vent' @{ east='vent' }
    Element 'Instrument bezel'   @(0.6,4.2,4.2)     @(1.0,6.9,12.3)    'ironDark'
    Element 'Output indicator'   @(0.45,4.45,4.5)   @(0.6,6.65,12.0)   'cyanOff' @{ west='cyanOff' }
    Element 'Instrument bezel'   @(0.6,7.7,4.2)     @(1.0,10.4,12.3)   'ironDark'
    Element 'Output indicator'   @(0.45,7.95,4.5)   @(0.6,10.15,12.0)  'cyanOff' @{ west='cyanOff' }
    Element 'Vent panel'         @(0.75,2.6,5.5)    @(1.0,3.6,11.0)    'vent' @{ west='vent' }
    Element 'Finned crown'       @(2.8,11.4,3.4)    @(13.2,15.3,13.6)  'steel' @{ up='steelLight'; down='ironDark' }
    Element 'Exhaust slot'       @(4.0,15.25,4.3)   @(6.9,15.55,12.6)  'grate' @{ up='grateGlow'; north='fireOn'; south='fireOn' }
    Element 'Exhaust slot'       @(9.1,15.25,4.3)   @(12.0,15.55,12.6) 'grate' @{ up='grateGlow'; north='fireOn'; south='fireOn' }
    Element 'Crown grille'       @(3.9,15.5,5.6)    @(12.1,15.75,6.3)  'ironDark'
    Element 'Crown grille'       @(3.9,15.5,8.2)    @(12.1,15.75,8.9)  'ironDark'
    Element 'Crown grille'       @(3.9,15.5,10.8)   @(12.1,15.75,11.5) 'ironDark'
    Element 'Crown clamp'        @(2.6,11.4,3.2)    @(4.0,16.0,4.6)    'steelLight'
    Element 'Crown clamp'        @(2.6,11.4,12.4)   @(4.0,16.0,13.8)   'steelLight'
    Element 'Crown clamp'        @(12.0,11.4,3.2)   @(13.4,16.0,4.6)   'steelLight'
    Element 'Crown clamp'        @(12.0,11.4,12.4)  @(13.4,16.0,13.8)  'steelLight'
    Element 'Crown exhaust'      @(5.2,12.5,3.15)   @(10.8,14.1,3.4)   'ironDark' @{ north='grateGlow' }
    Element 'Crown exhaust'      @(5.2,12.5,13.6)   @(10.8,14.1,13.85) 'ironDark' @{ south='grateGlow' }
    Element 'Rear socket'        @(6.3,5.2,15.0)    @(9.7,8.5,15.75)   'copper' @{ south='brass'; }
    Element 'Rear contact'       @(7.1,5.9,15.7)    @(8.9,7.8,16.0)    'copper'
    Element 'Rear vent'          @(2.6,6.0,15.0)    @(5.6,9.0,15.25)   'vent' @{ south='vent' }
    Element 'Rear vent'          @(10.4,6.0,15.0)   @(13.4,9.0,15.25)  'vent' @{ south='vent' }
    Element 'Rear label'         @(7.0,9.4,15.0)    @(9.0,10.2,15.15)  'label' @{ south='label' }
)

# The brass tile does not exist as its own index; brass trim shares copper.
$tiles['brass'] = 12

function FaceUv([string]$material) {
    $index = $tiles[$material]
    $ux = ($index % 4) * 4
    $uy = [Math]::Floor($index / 4) * 4
    return @($ux, $uy, ($ux + 4), ($uy + 4))
}

function FaceUvPixels([string]$material) {
    $index = $tiles[$material]
    $ux = ($index % 4) * 32
    $uy = [Math]::Floor($index / 4) * 32
    return @($ux, $uy, ($ux + 32), ($uy + 32))
}

$faceNames = @('north', 'south', 'east', 'west', 'up', 'down')

function BuildModel([bool]$active, [string]$texture, [string]$path) {
    $list = New-Object System.Collections.ArrayList
    foreach ($element in $elements) {
        $faces = [ordered]@{}
        foreach ($face in $faceNames) {
            $material = $element.mat
            if ($element.faces -and $element.faces.ContainsKey($face)) { $material = $element.faces[$face] }
            if ($active) {
                switch ($material) {
                    'fireOff' { $material = 'fireOn' }
                    'lavaOff' { $material = 'lavaOn' }
                    'cyanOff' { $material = 'cyanOn' }
                    'grate' { $material = 'grateGlow' }
                }
            }
            $faces[$face] = [ordered]@{
                uv = (FaceUv $material)
                texture = '#atlas'
            }
        }
        [void]$list.Add([ordered]@{
            name = $element.name
            from = $element.from
            to = $element.to
            faces = $faces
        })
    }
    $model = [ordered]@{
        parent = 'minecraft:block/block'
        textures = [ordered]@{
            atlas = $texture
            particle = $texture
        }
        elements = $list
    }
    $json = $model | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($path, $json, (New-Object System.Text.UTF8Encoding $false))
    Write-Host "model: $path"
}

BuildModel $false 'quantumindustries:block/thermal_generator' (Join-Path $modelDir 'thermal_generator.json')
BuildModel $true 'quantumindustries:block/thermal_generator_active' (Join-Path $modelDir 'thermal_generator_active.json')

function BuildBlockbench([string]$png, [string]$path) {
    $bytes = [System.IO.File]::ReadAllBytes($png)
    $base64 = [Convert]::ToBase64String($bytes)
    $bbElements = New-Object System.Collections.ArrayList
    $outliner = New-Object System.Collections.ArrayList
    $index = 0
    foreach ($element in $elements) {
        # Stable identifiers keep regeneration byte-for-byte reproducible.
        $uuid = '00000000-0000-0000-0000-{0:x12}' -f $index
        $faces = [ordered]@{}
        foreach ($face in $faceNames) {
            $material = $element.mat
            if ($element.faces -and $element.faces.ContainsKey($face)) { $material = $element.faces[$face] }
            $faces[$face] = [ordered]@{
                uv = (FaceUvPixels $material)
                texture = 0
            }
        }
        [void]$bbElements.Add([ordered]@{
            name = $element.name
            from = $element.from
            to = $element.to
            faces = $faces
            type = 'cube'
            uuid = $uuid
            origin = @(8, 8, 8)
        })
        [void]$outliner.Add($uuid)
        $index++
    }
    $project = [ordered]@{
        meta = [ordered]@{
            format_version = '4.10'
            model_format = 'java_block'
            box_uv = $false
        }
        name = 'thermal_generator'
        model_identifier = 'quantumindustries:thermal_generator'
        resolution = [ordered]@{ width = 128; height = 128 }
        elements = $bbElements
        outliner = $outliner
        textures = @([ordered]@{
            path = ''
            name = [System.IO.Path]::GetFileName($png)
            folder = 'block'
            namespace = 'quantumindustries'
            id = '0'
            width = 128
            height = 128
            uv_width = 128
            uv_height = 128
            particle = $true
            render_mode = 'default'
            visible = $true
            mode = 'bitmap'
            saved = $true
            uuid = '00000000-0000-0000-0000-00000000ffff'
            source = "data:image/png;base64,$base64"
        })
        visible_box = @(0, 0, 0)
        variable_placeholders = ''
        variable_placeholder_buttons = @()
        timeline_setups = @()
        unhandled_root_fields = [ordered]@{}
    }
    $json = $project | ConvertTo-Json -Depth 20
    [System.IO.File]::WriteAllText($path, $json, (New-Object System.Text.UTF8Encoding $false))
    Write-Host "blockbench: $path"
}

BuildBlockbench $idlePath (Join-Path $designDir 'thermal_generator.bbmodel')
Write-Host "done: $($elements.Count) elements"
