# Changelog

## 0.0.2 — 2026-12-20

### 中文

- 默认 `minZoom` 调整为 `0.5`；在 `zoom 0.5 ~ 2.0` 之间，图标随地图一起缩放，`zoom >= 2.0` 时保持原来的最大尺寸。
- 从地图打开小屋/农田 GUI 时不再关闭地图：MineColonies BlockUI 窗口和原版容器界面以 GUI 层压在 Diorama 地图上，关闭后回到原地图并保持缩放、位置和层位。
- 新增远程操作支持：放宽 `AbstractBuildingServerMessage`、`OpenInventoryMessage`、`FarmFieldPlotResizeMessage` 的服务端距离检查，可远程升级、查看库存、打开配方教学、调整农田范围等；权限检查仍然保留。
- 新增种植园农田（`PlantationField` / `blockhutplantationfield`）的图标、点击打开 `WindowPlantationField`，并按方块位置聚合作物类型。
- 新增 Diorama 原生 Tooltip 内容：小屋显示“名称 N级”，普通农田与种植园农田显示当前作物；支持中文与英文，并拆分为可注册的 Tooltip 内容模块。
- 构建目标更新为 MineColonies `1.1.1448-1.21.1`、BlockUI `1.0.212`、Diorama `0.15.1`；构建脚本增加 GUI 层与远程操作 Mixin 目标检查。

### English

- Changed default `minZoom` to `0.5`; icons scale with the map between zoom `0.5` and `2.0`, then keep the previous maximum size at `2.0` and above.
- Opening a hut or field GUI from the map no longer closes the map: MineColonies BlockUI windows and vanilla container screens are pushed as GUI layers over Diorama's map, and closing them returns to the same map with its zoom, position and layer preserved.
- Added remote-operation support by relaxing server-side range checks for `AbstractBuildingServerMessage`, `OpenInventoryMessage` and `FarmFieldPlotResizeMessage`: upgrades, inventories, crafting-teaching screens, field resizing and other building actions work at any distance, while permission checks remain.
- Added plantation fields (`PlantationField` / `blockhutplantationfield`): map icon, click opens `WindowPlantationField`, and crop types are grouped per field-block position.
- Added Diorama-native tooltip content: huts show name and level; farm and plantation fields show their current crop. Localized in Chinese and English and split into registrable tooltip content modules.
- Updated build targets to MineColonies `1.1.1448-1.21.1`, BlockUI `1.0.212` and Diorama `0.15.1`; added Mixin target checks for GUI layers and remote-operation hooks.

## 0.0.1 — 2026-12-20

### 中文

- 首个版本：在 Diorama 全屏地图上显示 MineColonies 小屋。
- 小屋图标使用 MineColonies 的真实物品图标（通过原版物品渲染器），可随资源包对 hut 物品模型的修改而变化。
- 左键点击小屋图标打开与右键小屋相同的建筑界面。
- 支持 MineColonies 农田方块（`blockhutfield` / Scarecrow，`FarmField`）图标与点击打开农田界面。
- 子建筑图标与主建筑图标重叠时，自动隐藏子建筑图标。
- 当 Diorama 的缩放低于配置的 `minZoom` 时隐藏全部图标，避免图标重叠。
- 增加客户端配置：`minZoom`、`iconSize`、`suppressChildOverlap`。

### English

- Initial release: shows MineColonies huts on Diorama's full map.
- Hut icons are the actual MineColonies hut item icons rendered through the vanilla item renderer, so resource packs that change hut item models are reflected.
- Left-clicking a hut icon opens the same building screen as right-clicking the hut.
- Supports MineColonies farm fields (`blockhutfield` / Scarecrow, `FarmField`): renders an icon and opens the field screen on click.
- Hides a child building's icon when it overlaps its parent building's icon.
- Hides all icons when Diorama's zoom falls below the configured `minZoom`.
- Adds client config options: `minZoom`, `iconSize`, `suppressChildOverlap`.
