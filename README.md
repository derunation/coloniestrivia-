# Colonies Trivia

**Colonies Trivia** 是一个面向 Minecraft 1.21.1 / NeoForge 的纯客户端兼容模组，让 **MineColonies** 的小屋（hut）与农田方块显示在 **Diorama** 的全屏地图上，并支持直接点击打开对应界面。

| 项目 | 值 |
|---|---|
| 模组名 | Colonies Trivia |
| modId | `coloniestrivia` |
| 版本 | 0.0.1 |
| 目标 | Minecraft 1.21.1 / NeoForge 21.1.178+ |
| 运行侧 | 纯客户端（服务端无需安装） |
| 构建/签名检查目标 | MineColonies `1.1.1446-1.21.1-snapshot`、Diorama `0.15.1` |

## 功能

- 在 Diorama 的全屏地图（`MapScreen`）上绘制所有已同步的 MineColonies 小屋。
- 图标不是本模组自带的静态 PNG，而是 MineColonies 小屋方块对应的**真实物品图标**，通过原版物品渲染器绘制：
  - 使用 `minecolonies:blockhut*` 物品模型；
  - 会跟随资源包对 MineColonies 物品模型的修改（例如 `Minecolonies Refreshed`）；
  - 建筑类型由 `IBuildingView#getBuildingType().getBuildingBlock().asItem()` 决定。
- 鼠标左键点击小屋图标，打开与右键点击小屋完全相同的建筑主界面（`IBuildingView#openGui(false)`）。
- 将 MineColonies 的**农田方块**（`blockhutfield` / Scarecrow，`FarmField` 建筑扩展）像小屋一样绘制：
  - 图标为 `minecolonies:blockhutfield` 物品；
  - 点击打开该农田的 `WindowField`；
  - 如果客户端未加载该农田区块、无法取得 `TileEntityScarecrow`，则回退打开其所属农场小屋的主界面。
- 子建筑图标与主建筑图标重叠时，隐藏子建筑图标（例如主建筑与其塔楼/附属建筑）。
- 地图缩小时（Diorama zoom 低于配置阈值）隐藏所有小屋与农田图标，避免图标挤在一起。
- 纯客户端：不注册方块/物品、不需要网络包、不需要服务端同步协议。

## 配置

首次启动后生成 `config/coloniestrivia-client.toml`：

```toml
[display]
    # 隐藏全部图标时使用的 Diorama 缩放阈值
    minZoom = 1.5
    # 物品图标的屏幕像素尺寸，默认 16
    iconSize = 16
    # 父建筑与子建筑图标重叠时是否隐藏子建筑
    suppressChildOverlap = true
```

### 关于 minZoom

Diorama 的 `MapViewport.View#zoom()` 表示“每方块对应多少屏幕像素”：

- **数值越大，地图越放大（越靠近）**；
- **数值越小，地图越缩小（比例尺越大/视野越广）**。

本模组的图标使用固定屏幕像素大小，因此建筑越密集、地图越**缩小**时，图标越容易互相重叠。`minZoom` 实现的是：

```text
view.zoom() < minZoom  →  不渲染任何小屋/农田图标
```

默认 `minZoom = 1.5`。Diorama 默认打开地图的 zoom 为 2.0，所以初次打开时会显示图标；继续缩小到 1.5 以下时全部隐藏。如果希望图标更早或更晚隐藏，修改这个值即可。

获取缩放比例的位置是 Diorama 的 `MapScreen#view().zoom()`（`MapScreen` 也提供了等价的 `zoom()`），本模组在渲染和点击命中检测中使用同一个 `view`。

## 工作方式

### 1. 数据收集

每 20 个客户端 tick 从 MineColonies 客户端视图收集一次：

- `IColonyManager.getInstance().getColonyViews(level)`；
- `IColonyView#getClientBuildingManager().getBuildings()` 中的每个 `IBuildingView`；
- `IColonyView#getClientBuildingManager().getBuildingExtensions(...)` 中的 `FarmField`。

每个图标记录：

- 所在维度；
- 方块坐标；
- 父建筑坐标（来自 `IBuildingView#getParent()`，用于子建筑重叠判断）；
- 农田所属农场建筑坐标（点击农田区块未加载时的回退）；
- 物品图标（`ItemStack`）；
- 类型（`HUT` / `FIELD`）。

### 2. 渲染

通过 Mixin 注入 Diorama 的 `MapScreen#render`，在 `WaypointOverlay.draw(...)` 调用之前、地图瓦片与雷达之后绘制图标，因此：

- 图标位于地图之上；
- 在 Diorama 自己的路径点/玩家箭头之下；
- 顶部状态栏、底部帮助栏和地图控件仍由 Diorama 随后绘制在上层；
- 使用 `MapScreen#view()` 的投影与缩放，使用 `Projection.u/v` 计算地图坐标，因此旋转地图、缩放、平移时图标位置正确。

物品图标通过 `GuiGraphics#renderItem` 绘制，而不是 Diorama 的 `Marker` 图标接口。原因是 Diorama 的 `Marker` 只加载 `textures/waypoint_icons/` 下的静态 PNG，无法渲染 MineColonies 的 `ItemStack` 模型，也就无法反映资源包对 hut 物品模型的重绘。因此本模组对 Diorama 内部渲染流程做了一个很小的 Mixin，而不是使用 addon marker。

### 3. 点击

Diorama 的点击逻辑在 `MapScreen#released` 中处理，而该重写方法在命中地图时不会调用 `super.mouseReleased`，所以 NeoForge 的 `ScreenEvent.MouseButtonReleased.Pre` 不会触发。本模组通过 Mixin 注入 `released` 中 `WaypointOverlay.under(...)` 调用之前：

1. 若鼠标下有 Diorama 路径点，交给 Diorama 处理（路径点优先）；
2. 否则用与渲染完全相同的布局计算结果做图标命中检测；
3. 命中后重新通过 `IColonyManager#getBuildingView` 获取最新建筑视图，检查 `Action.ACCESS_HUTS`，调用 `openGui(false)`；
4. 农田命中后打开 `WindowField`（或按其所属农场建筑回退）。

### 4. 重叠与缩放过滤

- 缩放过滤：`view.zoom() < minZoom` 时不绘制任何图标，点击也不会命中。
- 父子重叠：若子建筑（`getParent()` 非零）与父建筑图标矩形相交，则不绘制子建筑。
- 只处理直接父子关系；字段（农田）不参与该父子规则。

## 构建

项目自带不依赖 Gradle、不联网的构建脚本（参考 Diorama with DO 项目）：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

构建产物：

```text
build/libs/coloniestrivia-0.0.1-mc1.21.1.jar
```

构建过程会：

- 使用实例中已安装的 Minecraft 1.21.1、NeoForge 21.1.x、Diorama、MineColonies 以及其他模组 jar 编译；
- 用 `javap` 检查 Diorama 的 `MapScreen`/`WaypointOverlay`/`MapViewport`/`Projection` 以及 MineColonies 的关键方法仍然存在；
- 任何目标签名变化都会让构建直接失败，避免生成一个会在游戏内静默失效的 jar。

安装到实例：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -Deploy
```

默认实例路径为 `F:\MC\Instances\Rome1.21.1`，可用 `-Mods`、`-McHome`、`-Jdk` 覆盖。

## 游戏内验证步骤

1. 启动实例，在模组列表中确认 `Colonies Trivia 0.0.1` 已启用；首次启动会生成 `config/coloniestrivia-client.toml`。
2. 打开 Diorama 全屏地图，确认能看到殖民地内的小屋图标；图标应与 MineColonies 物品栏中的 hut 物品外观一致。
3. 启用 `Minecolonies Refreshed` 等修改 hut 物品模型的资源包，重新加载资源包，确认地图图标随物品模型改变。
4. 左键点击一个小屋图标，确认打开的界面与直接右键该小屋一致。
5. 找到一块农田（Scarecrow），确认地图上有 `blockhutfield` 图标；点击应打开农田界面。
6. 找到带子建筑的建筑（例如兵营与其塔楼），放大到两者图标分离时两个图标都显示；缩小时子建筑图标应在与主建筑重叠时消失。
7. 继续缩小地图，确认 zoom 低于 `minZoom` 后所有图标消失。
8. 检查日志：应出现 `Colonies Trivia 0.0.1 loaded: MineColonies huts and farm fields will be drawn on Diorama's map.`；不应出现 Mixin 注入失败或 `coloniestrivia` 异常。

## 已知限制

- 仅作用于 Diorama 的全屏地图（`MapScreen`）；小地图 HUD 不绘制这些图标。
- 只收集当前维度的殖民地视图；Diorama 的全屏地图切换到其他维度时不会显示其他维度的殖民地小屋。
- 农田目前只支持 MineColonies 的 `FarmField`（`blockhutfield`/Scarecrow），尚未支持 `PlantationField`。
- 点击农田时若客户端没有加载对应区块，无法创建 `TileEntityScarecrow`，会回退到所属农场建筑界面。
- 不绘制名称标签或悬停提示（icons only），图标为物品图标本身。
- 父/子重叠只处理直接父子关系，不做所有图标之间的全局避让。
- 渲染与点击依赖 Diorama 0.15.x 的内部方法；升级 Diorama 后请重新运行构建脚本检查目标签名。
- 需要 MineColonies 与 Diorama 同时安装；不安装 Diorama 时本模组不加载。

## 依赖与兼容目标

- Minecraft 1.21.1
- NeoForge 21.1.178+
- MineColonies `1.1.1446-1.21.1-snapshot`（构建与目标检查用版本）
- Diorama `0.15.1`（目标范围 `0.15.x`）

## 参考

- 工作区已有 `Caravan` 项目的 Diorama 附加标记接入；
- 工作区已有 `Diorama with DO` 项目的离线构建脚本与 Mixin 目标校验方式；
- Diorama API：`dev.diorama.api`（本模组因需要渲染 `ItemStack` 未使用其 marker API，而是直接注入全屏地图渲染）；
- MineColonies 客户端 API：`IBuildingView`、`IColonyManager`、`FarmField`、`WindowField`。

## License

MIT
