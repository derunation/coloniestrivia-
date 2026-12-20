# Colonies Trivia

**Colonies Trivia** 是一个面向 Minecraft 1.21.1 / NeoForge 的兼容模组，让 **MineColonies** 的小屋（hut）、农田与种植园农田显示在 **Diorama** 的全屏地图上，并支持直接点击打开对应界面、查看 Diorama 原生 Tooltip、从地图远程管理殖民地。

| 项目 | 值 |
|---|---|
| 模组名 | Colonies Trivia |
| modId | `coloniestrivia` |
| 版本 | 0.0.2 |
| 目标 | Minecraft 1.21.1 / NeoForge 21.1.178+ |
| 运行侧 | 客户端模组；单人游戏中远程操作由集成服务器生效 |
| 构建/签名检查目标 | MineColonies `1.1.1448-1.21.1`、Diorama `0.15.1` |

## 功能

- 在 Diorama 的全屏地图（`MapScreen`）上绘制所有已同步的 MineColonies 小屋。
- 图标不是本模组自带的静态 PNG，而是 MineColonies 方块对应的**真实物品图标**，通过原版物品渲染器绘制：
  - 使用 `minecolonies:blockhut*` 物品模型；
  - 会跟随资源包对 MineColonies 物品模型的修改（例如 `Minecolonies Refreshed`）；
  - 建筑类型由 `IBuildingView#getBuildingType().getBuildingBlock().asItem()` 决定。
- **图标缩放**：
  - `zoom < 0.5`（默认 `minZoom`）时隐藏所有图标；
  - `zoom` 在 `0.5 ~ 2.0` 之间时，图标随地图一起按比例缩放；
  - `zoom >= 2.0` 时使用最大尺寸，默认与 0.0.1 的 16 像素一致（受 `iconSize` 控制）。
- **点击打开 GUI 且保留地图**：
  - 左键点击小屋图标，打开与右键小屋相同的建筑主界面；
  - GUI 作为 NeoForge GUI 层压在 Diorama `MapScreen` 之上，地图不会被关闭；
  - 关闭 GUI 后直接回到原地图，缩放、平移、层位等状态保持不变；
  - MineColonies 的 BlockUI 子窗口（建筑页签、全部库存、农田窗口等）以及原版容器界面（库存、配方教学等）也会作为层打开，关闭后回到上一层。
- **远程操作**：
  - 远程可发送建筑操作消息：升级/维修/拆除、雇佣、风格、配方教学 GUI 打开、农田分配等；
  - 可远程打开建筑库存、仓库/墓穴容器与村民库存；
  - 可远程调整农田范围；
  - 仍保留 MineColonies 的权限检查（如 `ACCESS_HUTS`、`MANAGE_HUTS`）；
  - 只放宽上面列出的消息族的距离检查，不改变创建殖民地、拾取市政厅、传送等消息。
- **农田**：
  - 支持普通农田 `FarmField`（`blockhutfield` / Scarecrow）：图标为 `minecolonies:blockhutfield` 物品，点击打开 `WindowField`；
  - 支持种植园农田 `PlantationField`（`blockhutplantationfield`）：图标为 `minecolonies:blockhutplantationfield` 物品，点击打开 `WindowPlantationField`；
  - 种植园农田按方块坐标聚合：同一位置有多个作物类型时只画一个图标；
  - 种植园建筑自身位置上的“字段类型描述”不会额外绘制图标，避免叠在种植园小屋上；
  - 若客户端没有加载对应区块、无法取得方块实体，则回退打开其所属农场/种植园建筑界面。
- **Tooltip**：
  - 使用 Diorama 自己的 Tooltip 渲染流程（通过覆盖 `MapScreen#spotTooltip` 的返回值），不另画一套 Tooltip；
  - 小屋：`建筑名 N级` / `Building Name - Level N`；
  - 农田 / 种植园农田：类型标题 + `作物：小麦` / `Crop: Wheat`；
  - 种植园农田的作物取该位置所有 `PlantationField` 的 `IPlantationModule#getItem()`，多个以 `、` / `, ` 分隔；
  - 普通农田取 `FarmField#getSeed()`；空种子显示 `未种植` / `Not planted`；
  - 工具提示内容由 `client/tooltip/` 下的独立模块提供，可在 `MapTooltips.register(...)` 追加新信息，详见下文。
- 子建筑图标与主建筑图标重叠时，隐藏子建筑图标（例如主建筑与其塔楼/附属建筑）。

## 配置

首次启动后生成 `config/coloniestrivia-client.toml`。0.0.1 用户已有配置文件时，请把 `minZoom` 从 `1.5` 改为 `0.5`，或删除配置文件让游戏重新生成默认值。

```toml
[display]
    # Diorama zoom 低于此值时隐藏全部图标（默认 0.5）
    minZoom = 0.5
    # 图标最大屏幕像素尺寸，在 zoom >= 2.0 时使用（默认 16）
    iconSize = 16
    # 父建筑与子建筑图标重叠时是否隐藏子建筑
    suppressChildOverlap = true
```

### 关于缩放

Diorama 的 `MapViewport.View#zoom()` 表示“每方块对应多少屏幕像素”：

- **数值越大，地图越放大（越靠近）**；
- **数值越小，地图越缩小（视野越广）**。

本模组的图标使用固定最大屏幕像素尺寸，因此建筑越密集、地图越**缩小**时，图标越容易互相重叠。缩放规则为：

```text
view.zoom() < minZoom                  →  不渲染任何图标
minZoom <= view.zoom() < 2.0           →  图标像素尺寸 = iconSize * (view.zoom() / 2.0)
view.zoom() >= 2.0                     →  图标像素尺寸 = iconSize
```

默认 `minZoom = 0.5`。Diorama 的详细地图最小 zoom 是 0.5，因此 0.5 时图标会缩小到最大尺寸的四分之一（默认 4 像素），再缩小（例如总览层）时全部隐藏。

获取缩放比例的位置是 Diorama 的 `MapScreen#view().zoom()`（`MapScreen` 也提供等价的 `zoom()`），本模组在渲染、命中检测和 Tooltip 命中中复用同一个 `view`。

## 工作方式

### 1. 数据收集

每 20 个客户端 tick 从 MineColonies 客户端视图收集一次：

- `IColonyManager.getInstance().getColonyViews(level)`；
- `IColonyView#getClientBuildingManager().getBuildings()` 中的每个 `IBuildingView`；
- `IColonyView#getClientBuildingManager().getBuildingExtensions(...)` 中的 `FarmField` 与 `PlantationField`。

每个图标记录：所在维度、殖民地 ID、方块坐标、父建筑坐标（仅小屋）、所属建筑坐标（仅农田/种植园农田）、`ItemStack` 图标与类型（`HUT` / `FARM_FIELD` / `PLANTATION_FIELD`）。

### 2. 渲染

通过 Mixin 注入 Diorama 的 `MapScreen#render`，在 `WaypointOverlay.draw(...)` 调用之前、地图瓦片与雷达之后绘制图标，因此：

- 图标位于地图之上；
- 在 Diorama 自己的路径点/玩家箭头之下；
- 顶部状态栏、底部帮助栏和地图控件仍由 Diorama 随后绘制在上层；
- 使用 `MapScreen#view()` 的投影与缩放，使用 `Projection.u/v` 计算地图坐标，因此旋转地图、缩放、平移时图标位置正确。

物品图标通过 `GuiGraphics#renderItem` 绘制，而不是 Diorama 的 `Marker` 图标接口。原因是 Diorama 的 `Marker` 只加载 `textures/waypoint_icons/` 下的静态 PNG，无法渲染 MineColonies 的 `ItemStack` 模型，也就无法反映资源包对 hut 物品模型的重绘。因此本模组对 Diorama 内部渲染流程做了 Mixin。

### 3. 点击与地图保留

Diorama 的点击逻辑在 `MapScreen#released` 中处理，而该重写方法在命中地图时不会调用 `super.mouseReleased`，所以 NeoForge 的 `ScreenEvent.MouseButtonReleased.Pre` 不会触发。本模组通过 Mixin 注入 `released` 中 `WaypointOverlay.under(...)` 调用之前：

1. 若鼠标下有 Diorama 路径点，交给 Diorama 处理（路径点优先）；
2. 否则用与渲染完全相同的布局计算结果做图标命中检测；
3. 命中后重新通过 `IColonyManager#getBuildingView` 获取最新建筑视图，检查权限；
4. 通过 `BOWindow#openAsLayer()` 打开建筑，或通过 `WindowField#openAsLayer()` / `WindowPlantationField#openAsLayer()` 打开农田界面；
5. 若农田区块未加载，则回退打开其所属建筑的主界面。

地图保留由三层机制组成：

- 建筑/农田窗口先用 `openAsLayer()` 压在地图上；
- `BOWindow#open` Mixin：当前是地图时用 `openAsLayer()`；地图已在下方且当前是 BlockUI 窗口层时，先弹出当前窗口层再用 `openAsLayer()` 打开新窗口（保持页签切换、返回上一窗口的“替换当前界面”语义，不会把旧窗口无限叠进层栈）；当前是容器层时，把 BlockUI 对话框压在容器之上，让容器能接住它的回调；若目标窗口实例已经在层栈中，则移除它上面的层并重新初始化该窗口，而不是重复压栈；
- `Minecraft#setScreen` Mixin：当前是地图时把容器/BlockUI 界面压在地图上；地图已在下方时，从建筑窗口打开的原版容器界面（库存、配方教学等）压在该建筑窗口之上；`setScreen(existingScreen)`（例如配方教学的请求选择器回调回到原 `WindowCrafting`）会移除其上的层并重新初始化原屏幕；新的容器界面替换当前容器层；`setScreen(null)` 改为弹出当前层。

因此，从建筑界面打开库存/配方教学等容器再关闭会回到该建筑界面，关闭建筑界面则回到地图。最底下的 `MapScreen` 仍是原来的对象，所以缩放、位置、打开的层位保持不变。

### 4. 远程操作

通过服务端 Mixin 放宽以下 MineColonies 协议消息的距离检查：

| 目标 | 覆盖的操作 |
|---|---|
| `AbstractBuildingServerMessage#onExecute` | 建筑升级/维修/拆除、雇佣、建筑设置、打开配方教学容器、农田分配等所有继承该基类的建筑消息 |
| `OpenInventoryMessage#doCitizenInventory` / `doHutInventory` | 查看建筑库存、仓库/墓穴容器、村民库存 |
| `FarmFieldPlotResizeMessage#onExecute` | 调整农田范围 |

权限检查、配方/建筑合法性检查等仍然由 MineColonies 自己执行。普通农田种子修改与种植园农田维修消息本来就没有距离检查，因此不需要额外放宽。

> 距离放宽位于服务端消息处理里：单人游戏由同一进程中的集成服务器执行；多人服务器需要服务端也加载对应 Mixin/版本（当前构建未验证专用服务器）。

### 5. 重叠与缩放过滤

- 缩放过滤：`view.zoom() < minZoom` 时不绘制任何图标，点击和 Tooltip 也不会命中。
- 父子重叠：若子建筑（`getParent()` 非零）与父建筑图标矩形相交，则不绘制子建筑。
- 只处理直接父子关系；农田与种植园农田不参与该父子规则。

### 6. Tooltip 模块

Tooltip 内容由 `com.derunation.coloniestrivia.client.tooltip` 下的独立模块提供：

```java
@FunctionalInterface
public interface IconTooltipProvider {
    void append(MapIcon icon, List<Component> lines);
}
```

内置模块按注册顺序执行：

- `HutTitleTooltip`：小屋名称 + 等级；
- `FieldTitleTooltip`：农田 / 种植园农田标题；
- `FieldCropTooltip`：当前作物。

以后要增加“工人数量”“建筑状态”“未完成请求”等信息，只需新增一个 `IconTooltipProvider` 并注册：

```java
MapTooltips.register(new MyExtraInfoTooltip());
```

`IconLookup` 提供实时查询建筑视图、殖民地视图与建筑扩展的辅助方法；`IconTooltipProvider` 可调用它获取客户端最新数据。Tooltip 文本使用 `assets/coloniestrivia/lang/en_us.json` 与 `zh_cn.json`。

Tooltip 的入口：注入 `MapScreen#spotTooltip(int, int)` 的 HEAD；Diorama 只在没有控件、雷达、路径点 Tooltip 时调用这个方法，因此我们的图标 Tooltip 天然服从 Diorama 的优先级和原生渲染器。它只在鼠标真正指向一个可见图标时替换 Diorama 的普通坐标 Tooltip。

## 构建

项目自带不依赖 Gradle、不联网的构建脚本（参考 Diorama with DO 项目）：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

构建产物：

```text
build/libs/coloniestrivia-0.0.2-mc1.21.1.jar
```

构建过程会：

- 使用实例中已安装的 Minecraft 1.21.1、NeoForge 21.1.x、Diorama、MineColonies 以及其他模组 jar 编译；
- 用 `javap` 检查 Diorama 的 `MapScreen`/`WaypointOverlay`/`MapViewport`/`Projection`、BlockUI 的 `BOWindow`、NeoForge 的 `ClientHooks`/`Screen`、MineColonies 的建筑/农作/网络消息目标；
- 任何目标签名或距离检查调用点变化都会让构建直接失败，避免生成一个会在游戏内静默失效的 jar。

安装到实例：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -Deploy
```

默认实例路径为 `F:\MC\Instances\Rome1.21.1`，可用 `-Mods`、`-McHome`、`-Jdk` 覆盖。

## 游戏内验证步骤（0.0.2）

1. 确保游戏完全退出后启动实例，在模组列表中确认 `Colonies Trivia 0.0.2` 已启用。
2. 检查 `config/coloniestrivia-client.toml` 的 `minZoom` 是否为 `0.5`（从 0.0.1 升级时手动改）。
3. 打开 Diorama 全屏地图，确认能看到殖民地内的小屋图标。
4. 在地图上缩放：`zoom` 在 `0.5 ~ 2.0` 时图标应随地图变小/变大，最大不超过原来的 16 像素；低于 `0.5` 时全部消失。
5. 左键点击一个小屋图标，确认建筑 GUI 覆盖在地图之上；关闭后回到地图，缩放和位置保持不变。
6. 在建筑 GUI 中分别测试：升级小屋、查看库存、打开配方教学容器；远距离操作应成功，关闭容器后回到建筑界面/地图。
7. 找到普通农田（Scarecrow）与种植园农田（`blockhutplantationfield`），确认地图上有对应图标；鼠标悬停看 Diorama 原生 Tooltip，中文/英文资源包下应显示建筑名+等级或农田+当前作物。
8. 点击农田/种植园农田图标，确认打开 `WindowField` / `WindowPlantationField`；调整普通农田范围、种植园农田维修等操作应可远程执行。
9. 找到带子建筑的建筑：放大到图标分离时两个都显示；缩小到主/子图标重叠时，子建筑图标应消失。
10. 切换 `Minecolonies Refreshed` 资源包，确认地图图标仍跟随 hut 物品模型。
11. 检查日志：应出现
    `Colonies Trivia 0.0.2 loaded: MineColonies huts and fields will be drawn on Diorama's map.`
    不应出现 Mixin 注入失败、`coloniestrivia` 异常或崩溃。

## 已知限制

- 仅作用于 Diorama 的全屏地图（`MapScreen`）；小地图 HUD 不绘制这些图标。
- 只收集当前维度的殖民地视图；Diorama 的全屏地图切换到其他维度时不会显示其他维度的殖民地小屋。
- 种植园农田按“实际农田方块位置”绘制，种植园建筑自身位置上的字段类型描述不会单独出图标。
- 普通农田种子读取自客户端 `FarmField#getSeed()`；种植园农田作物读取自字段模块。它们反映客户端已同步的数据，尚未同步时可能暂时显示“未种植/未知”。
- 点击农田时若客户端没有加载对应区块，无法创建方块实体，会回退到所属农场/种植园建筑界面。
- 不绘制名称标签；名称/等级/作物通过 Diorama 原生悬停 Tooltip 显示。
- 父/子重叠只处理直接父子关系，不做所有图标之间的全局避让。
- 地图保留覆盖 MineColonies 的 BlockUI 窗口和原版容器界面；如果某个第三方界面直接使用 `setScreen` 而非这两类界面，它仍可能替换地图。
- 远程操作通过放宽 MineColonies 指定消息族的距离检查实现，是明确的服务端玩法改动；权限检查仍保留。仅验证目标是单人游戏（集成服务器）；专用服务器需要服务端加载本模组的服务端 Mixin，当前元数据仍按客户端模组打包，专用服务器支持尚未实际验证。
- 渲染、Tooltip、GUI 层与距离检查均依赖特定版本内部方法；升级 Diorama/BlockUI/MineColonies 后请重新运行构建脚本检查目标。
- 需要 MineColonies 与 Diorama 同时安装；不安装 Diorama 时本模组不加载。

## 依赖与兼容目标

- Minecraft 1.21.1
- NeoForge 21.1.178+
- MineColonies `1.1.1448-1.21.1`（构建与目标检查用版本）
- BlockUI `1.0.212-1.21.1-snapshot`
- Diorama `0.15.1`（目标范围 `0.15.x`）

## 参考

- 工作区已有 `Caravan` 项目的 Diorama 附加标记接入；
- 工作区已有 `Diorama with DO` 项目的离线构建脚本与 Mixin 目标校验方式；
- Diorama API：`dev.diorama.api`（本模组因需要渲染 `ItemStack` 未使用其 marker API，而是直接注入全屏地图渲染与 `spotTooltip`）；
- MineColonies 客户端 API：`IBuildingView`、`IColonyManager`、`FarmField`、`PlantationField`、`WindowField`、`WindowPlantationField`；
- NeoForge GUI 层：`ClientHooks#guiLayers`、`ClientHooks#pushGuiLayer` / `popGuiLayer`。

## License

MIT
