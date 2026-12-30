<#
    Colonies Trivia - offline client-only build (no Gradle, no network).

    Usage:
      powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
      powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -Deploy

    Output:
      build/libs/coloniestrivia-0.5.10-mc1.21.1.jar
#>
param(
    [switch]$Deploy,
    [string]$McHome = 'F:\MC\Install',
    [string]$Mods = 'F:\MC\Instances\Rome1.21.1\mods',
    [string]$Jdk = ''
)

$ErrorActionPreference = 'Stop'
$root    = $PSScriptRoot
$build   = Join-Path $root 'build'
$libsDir = Join-Path $build 'libs'
$icon    = Join-Path $root 'icon.png'

function Find-One([string]$path, [string]$filter, [string]$what) {
    $hits = Get-ChildItem -Path $path -Filter $filter -Recurse -File -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending
    if (-not $hits) { throw "Missing $what ($filter under $path)" }
    return $hits[0].FullName
}

function Resolve-Jdk([string]$preferred) {
    $candidates = @()
    if ($preferred) { $candidates += $preferred }
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $candidates += @(
        'C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot',
        'G:\AI工作区\公用开发工具\.buildtools\jdk-21.0.7+6'
    )
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate 'bin\javac.exe'))) {
            return $candidate
        }
    }
    foreach ($base in @('C:\Program Files\Java', 'C:\Program Files\Eclipse Adoptium', (Join-Path $McHome 'runtime'))) {
        if (Test-Path $base) {
            $hit = Get-ChildItem $base -Recurse -Depth 4 -Filter 'javac.exe' -File -ErrorAction SilentlyContinue |
                Select-Object -First 1
            if ($hit) { return $hit.Directory.Parent.FullName }
        }
    }
    throw 'No JDK with javac.exe found; pass -Jdk <jdk-home>.'
}

function Find-Diorama([string]$modsDir) {
    $hit = Get-ChildItem $modsDir -Filter 'diorama-*.jar' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch 'dioramaframed|journeymap|coloniestrivia' } |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $hit) { throw "Missing Diorama (diorama-*.jar under $modsDir)" }
    return $hit.FullName
}

$Jdk = Resolve-Jdk $Jdk
$javac   = Join-Path $Jdk 'bin\javac.exe'
$jarTool = Join-Path $Jdk 'bin\jar.exe'
$javap   = Join-Path $Jdk 'bin\javap.exe'
foreach ($tool in @($javac, $jarTool, $javap)) {
    if (-not (Test-Path $tool)) { throw "JDK tool not found: $tool" }
}

$mcClient = Find-One (Join-Path $McHome 'libraries\net\minecraft\client') 'client-1.21.1-*-srg.jar' 'Minecraft 1.21.1 client jar'
$neoRoot = Join-Path $McHome 'libraries\net\neoforged\neoforge'
$neoVersion = Get-ChildItem $neoRoot -Directory |
    Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
if (-not $neoVersion) { throw "No NeoForge under $neoRoot" }
$neoClient    = Find-One $neoVersion.FullName '*-client.jar' 'NeoForge client jar'
$neoUniversal = Find-One $neoVersion.FullName '*-universal.jar' 'NeoForge universal jar'
$loader = Find-One (Join-Path $McHome 'libraries\net\neoforged\fancymodloader\loader') 'loader-*.jar' 'FancyModLoader'
$bus    = Find-One (Join-Path $McHome 'libraries\net\neoforged\bus') 'bus-*.jar' 'FML event bus'
$core   = Find-One (Join-Path $McHome 'libraries\net\neoforged\coremods') 'coremods-*.jar' 'FML coremods'
$mixin  = Find-One (Join-Path $McHome 'libraries\org\spongepowered\mixin') 'mixin-*.jar' 'Mixin'
$asmTree = Find-One (Join-Path $McHome 'libraries\org\ow2\asm\asm-tree') 'asm-tree-*.jar' 'ASM tree (Mixin plugin API)'
$slf4j  = Find-One (Join-Path $McHome 'libraries\org\slf4j\slf4j-api') 'slf4j-api-*.jar' 'slf4j-api'
$distApi = Find-One (Join-Path $McHome 'libraries\net\neoforged\mergetool') 'mergetool-*-api.jar' 'mergetool api (Dist)'
$nightCore = Find-One (Join-Path $McHome 'libraries\com\electronwill\night-config\core') 'core-*.jar' 'NightConfig core'
$nightToml = Find-One (Join-Path $McHome 'libraries\com\electronwill\night-config\toml') 'toml-*.jar' 'NightConfig toml'
$gson = Find-One (Join-Path $McHome 'libraries\com\google\code\gson\gson') 'gson-*.jar' 'Gson'
$guava = Find-One (Join-Path $McHome 'libraries\com\google\guava\guava') 'guava-*.jar' 'Guava'
$fastutil = Find-One (Join-Path $McHome 'libraries\it\unimi\dsi\fastutil') 'fastutil-*.jar' 'fastutil'
$brigadier = Find-One (Join-Path $McHome 'libraries\com\mojang\brigadier') 'brigadier-*.jar' 'Brigadier'
$datafixer = Find-One (Join-Path $McHome 'libraries\com\mojang\datafixerupper') 'datafixerupper-*.jar' 'DataFixerUpper'
$authlib = Find-One (Join-Path $McHome 'libraries\com\mojang\authlib') 'authlib-*.jar' 'AuthLib'
$errorProne = Find-One (Join-Path $McHome 'libraries\com\google\errorprone\error_prone_annotations') 'error_prone_annotations-*.jar' 'error_prone_annotations'
$jsr305 = Find-One (Join-Path $McHome 'libraries\com\google\code\findbugs\jsr305') 'jsr305-*.jar' 'jsr305'
$nettyBuffer = Find-One (Join-Path $McHome 'libraries\io\netty\netty-buffer\4.1.82.Final') 'netty-buffer-*.jar' 'Netty buffer (Minecraft 1.21.1 dependency)'
$nettyCommon = Find-One (Join-Path $McHome 'libraries\io\netty\netty-common\4.1.82.Final') 'netty-common-*.jar' 'Netty common (Minecraft 1.21.1 dependency)'

$diorama = Find-Diorama $Mods
$minecolonies = Find-One $Mods 'minecolonies-*.jar' 'MineColonies (1.21.1)'
$blockui = Find-One $Mods 'blockui-*.jar' 'Block UI'
$modJars = Get-ChildItem $Mods -Filter '*.jar' -File |
    Where-Object { $_.Name -notlike 'coloniestrivia-*' } |
    ForEach-Object { $_.FullName }

Write-Host "JDK        : $Jdk"
Write-Host "Minecraft  : $mcClient"
Write-Host "NeoForge   : $($neoVersion.Name)"
Write-Host "Diorama    : $diorama"
Write-Host "MineColonies: $minecolonies"

$classpathParts = @(
    $mcClient, $neoClient, $neoUniversal, $loader, $bus, $core, $mixin, $asmTree, $slf4j,
    $distApi, $nightCore, $nightToml, $gson, $guava, $fastutil, $brigadier, $datafixer,
    $authlib, $errorProne, $jsr305, $nettyBuffer, $nettyCommon, $diorama, $minecolonies
) + $modJars
$classpath = ($classpathParts | Select-Object -Unique) -join ';'

$classesDir = Join-Path $build 'classes'
if (Test-Path $classesDir) { Remove-Item $classesDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classesDir | Out-Null

$sources = Get-ChildItem (Join-Path $root 'src\main\java') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }
if (-not $sources) { throw 'No Java sources under src\main\java' }

Write-Host "Compiling $($sources.Count) source file(s) for Java 21..."
& $javac '--release' '21' '-encoding' 'UTF-8' '-proc:none' '-Xlint:all,-processing' '-d' $classesDir '-cp' $classpath @sources
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

Copy-Item (Join-Path $root 'src\main\resources\*') $classesDir -Recurse -Force
if (Test-Path $icon) {
    Copy-Item $icon (Join-Path $classesDir 'icon.png') -Force
    $assets = Join-Path $classesDir 'assets\coloniestrivia'
    New-Item -ItemType Directory -Force -Path $assets | Out-Null
    Copy-Item $icon (Join-Path $assets 'icon.png') -Force
} else {
    Write-Warning "icon not found: $icon (mod will ship without a logo)"
}

$jarPath = Join-Path $libsDir 'coloniestrivia-0.5.10-mc1.21.1.jar'
New-Item -ItemType Directory -Force -Path $libsDir | Out-Null
if (Test-Path $jarPath) { Remove-Item $jarPath -Force }
& $jarTool '--create' '--file' $jarPath '-C' $classesDir '.'
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }
Write-Host "Built $jarPath ($([math]::Round((Get-Item $jarPath).Length / 1KB, 1)) KiB)"

function Assert-Javap([string]$jarFile, [string]$className, [string]$pattern, [string]$label) {
    $text = & $javap '-p' '-classpath' $jarFile $className 2>&1 | Out-String
    if ($text -notmatch $pattern) {
        throw "Target check failed: $label ($className)"
    }
}

# Fail loudly if the Diorama internals this mod hooks have changed.
Assert-Javap $diorama 'dev.diorama.MapScreen' 'public void render\(net\.minecraft\.client\.gui\.GuiGraphics, int, int, float\);' 'MapScreen.render'
Assert-Javap $diorama 'dev.diorama.MapScreen' 'private boolean released\(double, double, int\);' 'MapScreen.released'
Assert-Javap $diorama 'dev.diorama.MapScreen' 'public dev\.diorama\.render\.MapViewport\$View view\(\);' 'MapScreen.view'
Assert-Javap $diorama 'dev.diorama.MapScreen' 'public java\.lang\.String dimension\(\);' 'MapScreen.dimension'
Assert-Javap $diorama 'dev.diorama.MapScreen' 'public java\.util\.List<dev\.diorama\.waypoint\.WaypointOverlay\$Pin> pins\(\);' 'MapScreen.pins'
Assert-Javap $diorama 'dev.diorama.MapScreen' 'private java\.util\.List<net\.minecraft\.util\.FormattedCharSequence> spotTooltip\(int, int\);' 'MapScreen.spotTooltip'
Assert-Javap $diorama 'dev.diorama.MapScreen' 'public boolean mouseClicked\(double, double, int\);' 'MapScreen.mouseClicked'
Assert-Javap $diorama 'dev.diorama.render.Markers' 'public static void player\(net\.minecraft\.client\.gui\.GuiGraphics, float, float, float, float\);' 'Markers.player'
Assert-Javap $diorama 'dev.diorama.render.Radar' 'public static dev\.diorama\.render\.Radar\$Blip under\(dev\.diorama\.render\.MapViewport\$View, java\.util\.List<dev\.diorama\.render\.Radar\$Blip>, double, double\);' 'Radar.under'
Assert-Javap $diorama 'dev.diorama.Projection' 'public static double u\(double, double\);' 'Projection.u'
Assert-Javap $diorama 'dev.diorama.Projection' 'public static double v\(double, double, double\);' 'Projection.v'
Assert-Javap $diorama 'dev.diorama.render.MapViewport$View' 'public float screenX\(double, double\);' 'MapViewport.View.screenX'
Assert-Javap $diorama 'dev.diorama.render.MapViewport$View' 'public float screenY\(double, double\);' 'MapViewport.View.screenY'
Assert-Javap $diorama 'dev.diorama.render.MapViewport$View' 'public double zoom\(\);' 'MapViewport.View.zoom'
Assert-Javap $diorama 'dev.diorama.waypoint.WaypointOverlay' 'public static void draw\(net\.minecraft\.client\.gui\.GuiGraphics, dev\.diorama\.render\.MapViewport\$View, java\.util\.List<dev\.diorama\.waypoint\.WaypointOverlay\$Pin>, boolean, dev\.diorama\.waypoint\.WaypointOverlay\$Pin\);' 'WaypointOverlay.draw'
Assert-Javap $diorama 'dev.diorama.waypoint.WaypointOverlay' 'public static dev\.diorama\.waypoint\.WaypointOverlay\$Pin under\(java\.util\.List<dev\.diorama\.waypoint\.WaypointOverlay\$Pin>, double, double\);' 'WaypointOverlay.under'

$mapBytecode = & $javap '-p' '-c' '-classpath' $diorama 'dev.diorama.MapScreen' 2>&1 | Out-String
function Get-JavapMethodBody([string]$text, [string]$header) {
    $lines = $text -split "`r?`n"
    $start = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i].Trim() -eq $header) {
            $start = $i
            break
        }
    }
    if ($start -lt 0) { return '' }
    $body = New-Object System.Collections.Generic.List[string]
    for ($i = $start + 1; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        if ($line -match '^\s{2}(public|private|protected|static|final|abstract|native|synchronized)\s.*\);$') {
            break
        }
        $body.Add($line)
    }
    return ($body -join "`n")
}

$renderBody = Get-JavapMethodBody $mapBytecode 'public void render(net.minecraft.client.gui.GuiGraphics, int, int, float);'
$releasedBody = Get-JavapMethodBody $mapBytecode 'private boolean released(double, double, int);'
if ($renderBody -notmatch 'WaypointOverlay\.draw:') { throw 'Target check failed: MapScreen.render does not call WaypointOverlay.draw' }
if ($renderBody -notmatch 'Radar\.under:') { throw 'Target check failed: MapScreen.render does not call Radar.under' }
if (([regex]::Matches($renderBody, 'Markers\.player:')).Count -lt 2) { throw 'Target check failed: MapScreen.render no longer has two Markers.player calls' }
if ($releasedBody -notmatch 'WaypointOverlay\.under:') { throw 'Target check failed: MapScreen.released does not call WaypointOverlay.under' }

Assert-Javap $blockui 'com.ldtteam.blockui.views.BOWindow' 'public void open\(\);' 'BOWindow.open'
Assert-Javap $blockui 'com.ldtteam.blockui.views.BOWindow' 'public void openAsLayer\(\);' 'BOWindow.openAsLayer'
Assert-Javap $mcClient 'net.minecraft.client.Minecraft' 'public void setScreen\(net\.minecraft\.client\.gui\.screens\.Screen\);' 'Minecraft.setScreen'
Assert-Javap $neoUniversal 'net.neoforged.neoforge.client.ClientHooks' 'guiLayers;' 'ClientHooks.guiLayers'
Assert-Javap $neoUniversal 'net.neoforged.neoforge.client.ClientHooks' 'public static void pushGuiLayer\(net\.minecraft\.client\.Minecraft, net\.minecraft\.client\.gui\.screens\.Screen\);' 'ClientHooks.pushGuiLayer'
Assert-Javap $neoUniversal 'net.neoforged.neoforge.client.ClientHooks' 'public static void popGuiLayer\(net\.minecraft\.client\.Minecraft\);' 'ClientHooks.popGuiLayer'
$screenBytecode = & $javap '-p' '-c' '-classpath' $neoClient 'net.minecraft.client.gui.screens.Screen' 2>&1 | Out-String
if ($screenBytecode -notmatch 'Minecraft\.popGuiLayer:') { throw 'Target check failed: NeoForge Screen.onClose does not use popGuiLayer' }

Assert-Javap $minecolonies 'com.minecolonies.api.colony.buildings.views.IBuildingView' 'void openGui\(boolean\);' 'IBuildingView.openGui'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.buildings.views.IBuildingView' 'net\.minecraft\.core\.BlockPos getParent\(\);' 'IBuildingView.getParent'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.buildings.views.IBuildingView' 'com\.ldtteam\.blockui\.views\.BOWindow getWindow\(\);' 'IBuildingView.getWindow'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.IColonyManager' 'java\.util\.List<com\.minecolonies\.api\.colony\.IColonyView> getColonyViews\(net\.minecraft\.world\.level\.Level\);' 'IColonyManager.getColonyViews'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.IColonyManager' 'com\.minecolonies\.api\.colony\.buildings\.views\.IBuildingView getBuildingView\(net\.minecraft\.resources\.ResourceKey<net\.minecraft\.world\.level\.Level>, net\.minecraft\.core\.BlockPos\);' 'IColonyManager.getBuildingView'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.IColonyManager' 'com\.minecolonies\.api\.colony\.IColonyView getColonyView\(int, net\.minecraft\.resources\.ResourceKey<net\.minecraft\.world\.level\.Level>\);' 'IColonyManager.getColonyView'
Assert-Javap $minecolonies 'com.minecolonies.core.colony.buildingextensions.FarmField' 'class com\.minecolonies\.core\.colony\.buildingextensions\.FarmField' 'FarmField class'
Assert-Javap $minecolonies 'com.minecolonies.core.colony.buildingextensions.PlantationField' 'public com\.minecolonies\.api\.colony\.buildingextensions\.plantation\.IPlantationModule getModule\(\);' 'PlantationField.getModule'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.buildingextensions.plantation.IPlantationModule' 'net\.minecraft\.world\.item\.Item getItem\(\);' 'IPlantationModule.getItem'
Assert-Javap $minecolonies 'com.minecolonies.api.blocks.ModBlocks' 'blockPlantationField;' 'ModBlocks.blockPlantationField'
Assert-Javap $minecolonies 'com.minecolonies.core.tileentities.TileEntityScarecrow' 'class com\.minecolonies\.core\.tileentities\.TileEntityScarecrow' 'TileEntityScarecrow class'
Assert-Javap $minecolonies 'com.minecolonies.api.tileentities.AbstractTileEntityPlantationField' 'class com\.minecolonies\.api\.tileentities\.AbstractTileEntityPlantationField' 'AbstractTileEntityPlantationField class'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.containers.WindowField' 'class com\.minecolonies\.core\.client\.gui\.containers\.WindowField' 'WindowField class'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowPlantationField' 'class com\.minecolonies\.core\.client\.gui\.WindowPlantationField' 'WindowPlantationField class'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.buildings.ModBuildings' 'postBox;' 'ModBuildings.postBox'
Assert-Javap $minecolonies 'com.minecolonies.api.colony.buildings.ModBuildings' 'stash;' 'ModBuildings.stash'

Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'private void updateResources\(\);' 'WindowHutAllInventory.updateResources'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'private void updateResourceList\(\);' 'WindowHutAllInventory.updateResourceList'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'java\.util\.List<com\.minecolonies\.api\.crafting\.ItemStorage> allItems;' 'WindowHutAllInventory.allItems'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'private static int sortDescriptor;' 'WindowHutAllInventory.sortDescriptor'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'private int tick;' 'WindowHutAllInventory.tick'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'private final com\.minecolonies\.api\.colony\.buildings\.views\.IBuildingView building;' 'WindowHutAllInventory.building'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowHutAllInventory' 'private java\.lang\.String filter;' 'WindowHutAllInventory.filter'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'private void updateResources\(\);' 'WindowBuildBuilding.updateResources'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'public void updateResourceList\(\);' 'WindowBuildBuilding.updateResourceList'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'private final java\.util\.Map<java\.lang\.String, com\.minecolonies\.api\.crafting\.ItemStorage> resources;' 'WindowBuildBuilding.resources'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'private final com\.minecolonies\.api\.colony\.buildings\.views\.IBuildingView building;' 'WindowBuildBuilding.building'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'private com\.ldtteam\.blockui\.views\.DropDownList stylesDropDownList;' 'WindowBuildBuilding.stylesDropDownList'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'private java\.util\.List<java\.lang\.String> styles;' 'WindowBuildBuilding.styles'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'public boolean canBeUpgraded\(\);' 'WindowBuildBuilding.canBeUpgraded'
Assert-Javap $minecolonies 'com.minecolonies.core.client.gui.WindowBuildBuilding' 'public void addNeededResource\(net\.minecraft\.world\.item\.ItemStack, int\);' 'WindowBuildBuilding.addNeededResource'
Assert-Javap $minecolonies 'com.minecolonies.api.inventory.container.ContainerBuildingInventory' 'public com\.minecolonies\.api\.inventory\.container\.ContainerBuildingInventory\(int, net\.minecraft\.world\.entity\.player\.Inventory, int, net\.minecraft\.core\.BlockPos\);' 'ContainerBuildingInventory constructor'
Assert-Javap $minecolonies 'com.minecolonies.core.tileentities.TileEntityColonyBuilding' 'public com\.minecolonies\.core\.tileentities\.TileEntityColonyBuilding\(net\.minecraft\.core\.BlockPos, net\.minecraft\.world\.level\.block\.state\.BlockState\);' 'TileEntityColonyBuilding(BlockPos, BlockState)'

Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.AbstractBuildingServerMessage' 'protected final void onExecute\(net\.neoforged\.neoforge\.network\.handling\.IPayloadContext, net\.minecraft\.server\.level\.ServerPlayer, com\.minecolonies\.api\.colony\.IColony\);' 'AbstractBuildingServerMessage.onExecute'
Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.AbstractBuildingServerMessage' 'private final net\.minecraft\.core\.BlockPos buildingId;' 'AbstractBuildingServerMessage.buildingId'
Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage' 'private void doCitizenInventory\(net\.minecraft\.server\.level\.ServerPlayer\);' 'OpenInventoryMessage.doCitizenInventory'
Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage' 'private void doHutInventory\(net\.minecraft\.server\.level\.ServerPlayer, com\.minecolonies\.api\.colony\.IColony\);' 'OpenInventoryMessage.doHutInventory'
Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage' 'private net\.minecraft\.core\.BlockPos tePos;' 'OpenInventoryMessage.tePos'
Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.colony.building.fields.FarmFieldPlotResizeMessage' 'protected void onExecute\(net\.neoforged\.neoforge\.network\.handling\.IPayloadContext, net\.minecraft\.server\.level\.ServerPlayer\);' 'FarmFieldPlotResizeMessage.onExecute'
Assert-Javap $minecolonies 'com.minecolonies.core.network.messages.server.colony.building.fields.FarmFieldPlotResizeMessage' 'private final net\.minecraft\.core\.BlockPos position;' 'FarmFieldPlotResizeMessage.position'

$buildingMessageBytecode = & $javap '-p' '-c' '-classpath' $minecolonies 'com.minecolonies.core.network.messages.server.AbstractBuildingServerMessage' 2>&1 | Out-String
if ($buildingMessageBytecode -notmatch 'Method isInRange:') { throw 'Target check failed: AbstractBuildingServerMessage.isInRange call not found' }
$inventoryBytecode = & $javap '-p' '-c' '-classpath' $minecolonies 'com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage' 2>&1 | Out-String
if ($inventoryBytecode -notmatch 'Method isInRange:') { throw 'Target check failed: OpenInventoryMessage.isInRange call not found' }
$resizeBytecode = & $javap '-p' '-c' '-classpath' $minecolonies 'com.minecolonies.core.network.messages.server.colony.building.fields.FarmFieldPlotResizeMessage' 2>&1 | Out-String
if ($resizeBytecode -notmatch 'Method isInRange:') { throw 'Target check failed: FarmFieldPlotResizeMessage.isInRange call not found' }
Write-Host 'Diorama and MineColonies target checks passed.'

if ($Deploy) {
    if (-not (Test-Path $Mods)) { throw "Instance mods folder not found: $Mods" }
    Get-ChildItem $Mods -Filter 'coloniestrivia-*.jar' -File -ErrorAction SilentlyContinue | Remove-Item -Force
    Copy-Item $jarPath (Join-Path $Mods (Split-Path $jarPath -Leaf)) -Force
    Write-Host "Deployed $(Split-Path $jarPath -Leaf) to $Mods"
} else {
    Write-Host 'Not deployed (pass -Deploy to copy the jar into the instance).'
}
