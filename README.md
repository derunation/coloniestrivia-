# Colonies Trivia

**Colonies Trivia** 是一个面向 Minecraft 1.21.1 / NeoForge 的兼容模组，让 **MineColonies** 的小屋（hut）、农田与种植园农田显示在 **Diorama** 的全屏地图上，并支持直接点击打开对应界面、查看 Diorama 原生 Tooltip、从地图远程管理殖民地。

| 项目 | 值 |
|---|---|
| 模组名 | Colonies Trivia |
| modId | `coloniestrivia` |
| 版本 | 0.0.3 |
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
- **地图筛选按钮（右上角，第二行）**：
  - **小屋方块：开/关**：本模组地图图标层的总开关（小屋、普通农田、种植园农田一同切换）。地表与洞穴层各自保存独立状态；默认地表开、洞穴关。
  - **子建筑：开/关**：单独切换子建筑（`IBuildingView#getParent()` 非空的建筑）图标。地表与洞穴层各自保存独立状态；默认开。
  - 状态保存在 `config/coloniestrivia-filters.properties`，重开游戏仍会保留；删除该文件即可恢复默认。
  - 按钮在鼠标悬停时高亮，点击时不会穿透到地图图标或地图本身。
- **渲染层级**：
  - 图标画在 Diorama 的实体/雷达/玩家箭头上方；
  - 图标画在 Diorama 的路径点、深度仪表、顶部/底部栏和所有地图按钮下方；
  - 路径点在地图标绘制后会重绘一次，以保持路径点原来的优先显示层级；
  - 两个筛选按钮画在图标之上，Diorama 自己的按钮和菜单仍在其上。
- **Tooltip**：
  - 使用 Diorama 自己的 Tooltip 渲染流程（通过覆盖 `MapScreen#spotTooltip` 的返回值），不另画一套 Tooltip；
  - 小屋图标与 Diorama 实体图标重叠时，**图标 Tooltip 优先**（高于所有雷达实体提示，包括玩家）；控件提示仍最高，路径点提示也保留更高优先级；
  - 小屋：`建筑名 N级` / `Building Name - Level N`；
  - 农田 / 种植园农田：类型标题 + `作物：小麦` / `Crop: Wheat`；
  - 种植园农田的作物取该位置所有 `PlantationField` 的 `IPlantationModule#getItem()`，多个以 `、` / `, ` 分隔；
  - 普通农田取 `FarmField#getSeed()`；空种子显示 `未种植` / `Not planted`；
  - 工具提示内容由 `client/tooltip/` 下的独立模块提供，可在 `MapTooltips.register(...)` 追加新信息。
- **排除的信箱类建筑**：
  - 不渲染 MineColonies 的**信箱**（`ModBuildings.postBox` / `blockpostbox`）和**储藏箱**（`ModBuildings.stash` / `blockstash`）图标；
  - 其他小屋、农田、种植园农田照常显示。
- **点击打开 GUI 且保留地图**：
  - 左键点击小屋图标，打开与右键小屋相同的建筑主界面；
  - GUI 作为 NeoForge GUI 层压在 Diorama `MapScreen` 之上，地图不会被关闭；
  - 关闭 GUI 后直接回到原地图，缩放、平移、层位等状态保持不变；
  - MineColonies 的 BlockUI 子窗口（建筑页签、全部库存、农田窗口等）以及原版容器界面（库存、配方教学等）也会作为层打开，关闭后回到上一层。
- **远程操作与远端统计**：
  - 远程可发送建筑操作消息：升级/维修/拆除、雇佣、风格、配方教学 GUI 打开、农田分配等；
  - 可远程打开建筑库存、仓库/墓穴容器与村民库存；
  - 建筑库存容器（`ContainerBuildingInventory`）在客户端已加载区块时使用真实方块实体；远处区块未加载时使用最小占位 `TileEntityColonyBuilding`（27 格、仅客户端显示），真实权限、物品与操作仍由服务端执行；
  - 可远程调整农田范围；
  - **所有库存（WindowHutAllInventory）** 由服务端按需汇总该建筑所有容器的物品后发给客户端，不再依赖客户端未加载的方块实体；
  - **建筑升级/修理的资源预览（WindowBuildBuilding）**：当客户端没有加载建筑所在区块时，由服务端读取蓝图并对照服务端世界统计缺少的建筑方块，再把资源列表发回客户端；不再把整栋远处建筑误算成“全部缺失”；
  - 仍保留 MineColonies 的权限检查（如 `ACCESS_HUTS`、`MANAGE_HUTS`）；
  - 只放宽第 4 节列出的消息族距离检查，不改变创建殖民地、拾取市政厅、传送等消息；
  - 所有远端统计请求都是**打开窗口时按需发起**，没有为所有小屋常驻加载区块。
- **农田**：
  - 支持普通农田 `FarmField`（`blockhutfield` / Scarecrow）：图标为 `minecolonies:blockhutfield` 物品，点击打开 `WindowField`；
  - 支持种植园农田 `PlantationField`（`blockhutplantationfield`）：图标为 `minecolonies:blockhutplantationfield` 物品，点击打开 `WindowPlantationField`；
  - 种植园农田按方块坐标聚合：同一位置有多个作物类型时只画一个图标；
  - 种植园建筑自身位置上的“字段类型描述”不会额外绘制图标，避免叠在种植园小屋上；
  - 若客户端没有加载对应区块、无法取得方块实体，则回退打开其所属农场/种植园建筑界面。
- 子建筑图标与主建筑图标重叠时，隐藏子建筑图标（例如主建筑与其塔楼/附属建筑）；关闭“子建筑”按钮时，远离主建筑的子建筑也一并隐藏。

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

地图右上角两个筛选按钮的状态单独保存在 `config/coloniestrivia-filters.properties`：

```properties
showHutsSurface=true
showHutsCave=false
showChildrenSurface=true
showChildrenCave=true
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
- `IColonyView#getClientBuildingManager().getBuildings()` 中的每个 `IBuildingView`（过滤 `ModBuildings.postBox` 与 `ModBuildings.stash`）；
- `IColonyView#getClientBuildingManager().getBuildingExtensions(...)` 中的 `FarmField` 与 `PlantationField`。

每个图标记录：所在维度、殖民地 ID、方块坐标、父建筑坐标（仅小屋）、所属建筑坐标（仅农田/种植园农田）、`ItemStack` 图标与类型（`HUT` / `FARM_FIELD` / `PLANTATION_FIELD`）。

### 2. 渲染与层级

通过 Mixin 注入 Diorama 的 `MapScreen#render`，注入点在第一次 `Markers.player(...)` 调用之后（玩家箭头已画完），因此：

- 图标位于地图瓦片、雷达实体/物品、路径点原始绘制、玩家箭头之上；
- 图标随后重绘 Diorama 的路径点，路径点仍在图标上方；
- 接着绘制本模组的两个筛选按钮；
- 深度仪表、顶部/底部栏、`super.render` 的 Diorama 地图按钮、地图菜单和 Tooltip 都在其后绘制，所以仍压在小屋图标上方。

物品图标通过 `GuiGraphics#renderItem` 绘制，而不是 Diorama 的 `Marker` 图标接口。原因是 Diorama 的 `Marker` 只加载 `textures/waypoint_icons/` 下的静态 PNG，无法渲染 MineColonies 的 `ItemStack` 模型，也就无法反映资源包对 hut 物品模型的重绘。

### 3. 筛选与 Tooltip 优先级

- `MapIconFilters` 保存地表/洞穴各自的小屋总开关与子建筑开关；`MapIcons#layout` 在缩放过滤后应用总开关，在父子重叠判断前应用子建筑开关。渲染、点击命中、Tooltip 命中都调用同一个 `layout`。
- `MapFilterButtons` 用两个原版 `Button` 实例在 `MapScreen#render` 中按当前模式显示状态并接收点击；`MapScreen#mouseClicked` 的 Mixin 会在 Diorama 处理地图之前拦截按钮点击；`MapIcons#iconAt` 会避开按钮区域，避免图标提示或点击穿透。
- Tooltip 入口仍是 `MapScreen#spotTooltip(int, int)` 的 HEAD；此外在 `MapScreen#render` 中重定向 `Radar.under(...)`：鼠标指向可见图标时返回 `null`，让 Diorama 跳过实体 Tooltip，最终落入 `spotTooltip` 返回图标内容。控件、路径点、列车提示仍保持各自更高优先级。

### 4. 点击与地图保留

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

### 5. 远程操作

通过服务端 Mixin 放宽以下 MineColonies 协议消息的距离检查：

| 目标 | 覆盖的操作 |
|---|---|
| `AbstractBuildingServerMessage#onExecute` | 建筑升级/维修/拆除、雇佣、建筑设置、打开配方教学容器、农田分配等所有继承该基类的建筑消息 |
| `OpenInventoryMessage#doCitizenInventory` / `doHutInventory` | 查看建筑库存、仓库/墓穴容器、村民库存 |
| `FarmFieldPlotResizeMessage#onExecute` | 调整农田范围 |

权限检查、配方/建筑合法性检查等仍然由 MineColonies 自己执行。普通农田种子修改与种植园农田维修消息本来就没有距离检查，因此不需要额外放宽。

> 距离放宽位于服务端消息处理里：单人游戏由同一进程中的集成服务器执行；多人服务器需要服务端也加载对应 Mixin/版本（当前构建未验证专用服务器）。

### 6. 远处建筑的服务端统计

有两个 MineColonies 窗口会直接读取**客户端世界方块**，因此客户端未加载远处区块时会出错。本模组增加了两个按需数据包（使用 BlockUI 的 `PlayMessageType`，在模组事件总线注册）：

- `remote_building_request`（客户端 → 服务端）：携带请求 ID、殖民地 ID、建筑坐标、请求类型；服务端检查 `ACCESS_HUTS`；
- `remote_building_response`（服务端 → 客户端）：携带请求 ID、建筑坐标、物品列表与数量；客户端只在当前窗口仍匹配建筑和请求 ID 时应用。

使用位置：

| 窗口 | 问题 | 处理 |
|---|---|---|
| `WindowHutAllInventory` | 原本从客户端 `level.getBlockEntity` 逐个读 `TileEntityRack`，远处未加载区块统计不到 | Mixin 在 `updateResources` HEAD 取消本地扫描并请求服务端汇总；服务端读取 `TileEntityRack#getAllContent()` 后按物品聚合；客户端应用后保留原有的搜索、排序和 UI 刷新逻辑 |
| `WindowBuildBuilding` | 原本用 `LoadOnlyStructureHandler` 让蓝图与客户端世界对比；远处区块缺失时所有方块都被当成需要放置 | 当客户端没有加载建筑中心区块时，向服务端发送当前风格与目标等级；服务端用服务端世界读蓝图的 `GET_RES_REQUIREMENTS`，返回缺失资源清单；客户端用原 `addNeededResource` 和 `updateResourceList` 展示 |

另外，`ContainerBuildingInventory` 的客户端构造器原本直接从客户端世界获取建筑方块实体；远处未加载时返回 `null` 会令库存界面根本打不开。`ContainerBuildingInventoryMixin` 只在该对象确实不存在且处于客户端时，创建一个最小占位 `TileEntityColonyBuilding` 供 27 格槽位布局使用；服务端容器仍使用真实方块实体，权限检查和所有物品操作都在服务端完成。占位对象的 `level.isClientSide` 为 true，MineColonies 自己的 `updateItemStorage`/`updateWarehouseIfAvailable` 会直接跳过，不会写入世界。

服务端只为当前打开的一个建筑工作：`collectInventory` 在需要时加载该建筑的容器区块；`sendPreview` 在需要时加载该建筑蓝图覆盖的区块，随后正常卸载。没有常驻的全局扫描器，也没有为地图图标预载区块。

### 7. 重叠与缩放过滤

- 缩放过滤：`view.zoom() < minZoom` 或当前模式的小屋总开关关闭时不绘制任何图标，点击和 Tooltip 也不会命中。
- 父子重叠：若子建筑（`getParent()` 非零）与父建筑图标矩形相交，则不绘制子建筑。
- “子建筑”开关关闭时，即使子建筑与父建筑不重叠也会隐藏。
- 只处理直接父子关系；农田与种植园农田不参与该父子规则。

### 8. Tooltip 模块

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

## 构建

项目自带不依赖 Gradle、不联网的构建脚本（参考 Diorama with DO 项目）：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

构建产物：

```text
build/libs/coloniestrivia-0.0.3-mc1.21.1.jar
```

构建过程会：

- 使用实例中已安装的 Minecraft 1.21.1、NeoForge 21.1.x、Diorama、MineColonies、Minecraft 1.21.1 对应的 Netty 4.1.82 以及其他模组 jar 编译；
- 用 `javap` 检查 Diorama 的 `MapScreen`/`Markers`/`Radar`/`WaypointOverlay`/`MapViewport`/`Projection`、BlockUI 的 `BOWindow`、NeoForge 的 `ClientHooks`/`Screen`、MineColonies 的建筑/农作/网络消息/两个统计窗口目标；
- 任何目标签名或距离检查调用点变化都会让构建直接失败，避免生成一个会在游戏内静默失效的 jar。

安装到实例：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -Deploy
```

默认实例路径为 `F:\MC\Instances\Rome1.21.1`，可用 `-Mods`、`-McHome`、`-Jdk` 覆盖。

## 游戏内验证步骤（0.0.3）

1. 确保游戏完全退出后启动实例，在模组列表中确认 `Colonies Trivia 0.0.3` 已启用。
2. 检查 `config/coloniestrivia-client.toml` 的 `minZoom` 是否为 `0.5`（从 0.0.1 升级时手动改）。
3. 打开 Diorama 全屏地图，确认右上角第二行出现“小屋方块：开/关”“子建筑：开/关”两个按钮。
4. 地表模式：按“小屋方块”应隐藏/恢复全部本模组图标；按“子建筑”应隐藏/恢复子建筑图标（远离主建筑测试最明显）。
5. 切换到洞穴层：默认没有本模组图标；按“小屋方块”应出现图标，按钮状态与地表相互独立；切回地表状态保持。
6. 关闭再启动游戏，确认两个模式的开关状态保留（`config/coloniestrivia-filters.properties`）。
7. 悬停一个与 Diorama 实体/玩家图标重叠的小屋，应显示小屋名称+等级，而不是实体 Tooltip；悬停普通鼠标准确显示原来的 Diorama 通用提示。
8. 确认小屋图标在实体/玩家箭头之上、在路径点与地图按钮之下；按钮不被图标遮挡。
9. 确认信箱与储藏箱不再显示图标，其他小屋、普通农田、种植园农田照常显示。
10. 打开远处小屋 GUI：应看到建筑界面；关闭后地图缩放/位置不变。
11. 在远处小屋点击“查看所有物品/所有库存”，列表应包含该仓库所有容器的汇总物品（不是只显示附近的）；在很远的未加载区块建筑测试。
12. 在远处小屋点击主界面的“库存”按钮，应打开 27 格的建筑库存容器并可以正常移动物品，不应因客户端区块未加载而报错；关闭后回到建筑界面/地图。
13. 打开远处小屋的升级/修理界面：资源预览应只列出真正缺少的建筑方块，而不是整栋建筑；点击修理发出工作订单应成功。靠近建筑时仍使用原版客户端预览。
14. 远距离测试升级、配方教学；关闭容器应回到建筑界面，再关闭回到地图。
15. 找到普通农田（Scarecrow）与种植园农田（`blockhutplantationfield`），鼠标悬停看 Diorama 原生 Tooltip，中文/英文资源包下应显示建筑名+等级或农田+当前作物。
16. 检查日志：应出现
    `Colonies Trivia 0.0.3 loaded: MineColonies huts and fields will be drawn on Diorama's map.`
    不应出现 Mixin 注入失败、`coloniestrivia` 异常或崩溃。若统计请求失败，日志应包含 `Could not ... remote preview` 一类警告，可一并发给我。

## 已知限制

- 仅作用于 Diorama 的全屏地图（`MapScreen`）；小地图 HUD 不绘制这些图标。
- 只收集当前维度的殖民地视图；Diorama 的全屏地图切换到其他维度时不会显示其他维度的殖民地小屋。
- “小屋方块”按钮是本模组整个图标层的总开关，因此会一并切换普通农田和种植园农田；如果你希望它只控制小屋而让农田单独显示，需要再区分。
- 两个筛选按钮的状态按本次客户端存档保存在 `coloniestrivia-filters.properties`；删除该文件会恢复默认（地表开/洞穴关、子建筑开）。
- 种植园农田按“实际农田方块位置”绘制，种植园建筑自身位置上的字段类型描述不会单独出图标。
- 普通农田种子读取自客户端 `FarmField#getSeed()`；种植园农田作物读取自字段模块。它们反映客户端已同步的数据，尚未同步时可能暂时显示“未种植/未知”。
- 点击农田时若客户端没有加载对应区块，无法创建方块实体，会回退到所属农场/种植园建筑界面。
- 父/子重叠只处理直接父子关系，不做所有图标之间的全局避让。
- 地图保留覆盖 MineColonies 的 BlockUI 窗口和原版容器界面；如果某个第三方界面直接使用 `setScreen` 而非这两类界面，它仍可能替换地图。
- 工具提示优先级高于实体/雷达提示，但 Diorama 的控件提示、路径点提示和列车提示仍优先。
- 远处修理/升级资源预览仅当客户端未加载建筑中心区块时改走服务端；若中心区块已加载但建筑蓝图边缘跨入未加载区块，仍可能使用客户端预览。可在日志中确认是否发出了远端预览请求。
- 服务端统计会在打开对应窗口时同步加载该建筑所需的未加载区块并计算蓝图，可能有一次性延迟；非常大的建筑在服务端计算期间可能造成短暂卡顿。没有常驻区块票据，也不为地图图标预载远处区块。
- 远端统计需要集成服务器/专用服务器能够执行本模组的服务端 Mixin 与数据包处理；当前构建为客户端模组，距离放宽与统计在单人游戏（集成服务器）中生效，专用服务器尚未实测。
- 渲染、Tooltip、GUI 层、窗口统计与距离检查均依赖特定版本内部方法；升级 Diorama/BlockUI/MineColonies 后请重新运行构建脚本检查目标。
- 需要 MineColonies 与 Diorama 同时安装；不安装 Diorama 时本模组不加载。

## 依赖与兼容目标

- Minecraft 1.21.1
- NeoForge 21.1.178+
- MineColonies `1.1.1448-1.21.1`（构建与目标检查用版本）
- BlockUI `1.0.212-1.21.1-snapshot`
- Diorama `0.15.1`（目标范围 `0.15.x`）
- Netty `4.1.82.Final`（Minecraft 1.21.1 自带，仅编译数据包序列化时需要）

## 参考

- 工作区已有 `Caravan` 项目的 Diorama 附加标记接入与 BlockUI 网络消息示例；
- 工作区已有 `Diorama with DO` 项目的离线构建脚本与 Mixin 目标校验方式；
- Diorama API：`dev.diorama.api`（本模组因需要渲染 `ItemStack` 未使用其 marker API，而是直接注入全屏地图渲染与 `spotTooltip`）；
- MineColonies 客户端 API：`IBuildingView`、`IColonyManager`、`FarmField`、`PlantationField`、`WindowField`、`WindowPlantationField`、`WindowHutAllInventory`、`WindowBuildBuilding`。

## License

MIT
