# Changelog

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
