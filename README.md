# Colonies Trivia

**Colonies Trivia** 是一个面向 Minecraft 1.21.1 / NeoForge 的兼容模组，让 **MineColonies** 的小屋（hut）、农田与种植园农田显示在 **Diorama** 的全屏地图上，并支持直接点击打开对应界面、查看 Diorama 原生 Tooltip、从地图远程管理殖民地。

| 项目 | 值 |
|---|---|
| 模组名 | Colonies Trivia |
| modId | `coloniestrivia` |
| 版本 | 0.3.1 |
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
  - 三个按钮固定为 Diorama 顶部“地图 / 路径点 / 设置”的 64px 宽度、2px 间距和右对齐列位置（`y=20`，位于自带上排下方）。
  - 左：**公民：开/关**：切换全屏地图上 Diorama 雷达的 MineColonies 公民（`minecolonies:citizen`，即 Diorama 分类“公民”）是否显示；不影响其他实体、小地图或 Diorama 自身的持久设置。地表与洞穴层独立；默认地表开、洞穴关。
  - 中：**普通地图：小屋：关闭/主要/完全**（保持原三态：`关闭`隐藏本模组的小屋与农田；`主要`显示主建筑和农田、禁用子建筑；`完全`显示全部，默认地表完全、洞穴关闭）。**规划模式：图标：过滤/完全**（默认过滤，`过滤`隐藏通过右侧菜单显隐按钮标记为隐藏的图标，`完全`显示它们）；两套状态独立保存，切换规划不会改写普通地图的小屋三态。
  - 右：**装饰：开/关**：显示/隐藏 MineColonies 装饰控制器（`minecolonies:decorationcontroller`）地图图标，使用该方块物品作为图标；默认地表/洞穴均关闭。装饰图标画在农田与小屋下方；悬停显示装饰 Tooltip，点击打开装饰选择菜单，选择条目后打开 `WindowDecorationController`。
- 状态保存在 `config/coloniestrivia-filters.properties`，重开游戏仍会保留；删除该文件即可恢复默认。
  - 按钮在鼠标悬停时高亮，点击时不会穿透到地图图标或地图本身。
  - 0.2.4 起，三个筛选按钮在规划模式下也可点击：公民/装饰开关即时生效（装饰开关控制规划模式中的装饰图标是否显示）；规划模式中间按钮为图标过滤/完全，控制被隐藏图标是否显示，普通地图仍走旧小屋三态。
- **规划模式（0.3.1）**：
  - 地图主界面只显示一个 **规划** 按钮（位于左上角“地表 / 洞穴”下方）；点击进入规划状态，默认 **升级**。规划状态中该行改为 **退出 / 升级 / 维修 / 部署 / 雇佣 / 住房** 六个按钮：`退出` 位于最左侧、紧挨“升级”左边；点击退出或按 Esc 都会退出规划并清空选择。点击当前已选模式不退出，点击其它模式会切换并清空列表。英文界面六个按钮使用短标签 `Exit / Upg / Rep / Dep / Hire / Home`，避免与右上角三个筛选按钮重叠；中文保持原标签。
  - 退出规划模式后，Diorama 的右侧控件（导出、缩放 +/−、绘制、回到玩家、朝向、昼夜、切片按钮及其直接绘制的图标/标记）全部恢复。修复了之前 `zoomIn`/`zoomOut`/`recenter`/`drawButton` 的 `visible=false` 未被 Diorama 的 `placeControls` 重置、导致退出后 +/− 等图标不恢复的问题。
  - 激活规划状态：地图内容区（顶部栏与底部栏之间）覆盖 `0x99000000` 黑色半透明蒙版；Diorama 地图的雷达/路径点/列车/坐标 Tooltip 被抑制，己方图标保留原 Tooltip。Diorama 顶部页签仍可使用；右上角三个筛选按钮可正常点击（见上）；右侧控制按钮（`export`、缩放、回到玩家、朝向、昼夜、切片、绘制）隐藏并移出点击区。
  - **鼠标操作**：Diorama 原生 **左键拖动平移** 与 **鼠标滚轮缩放** 保留；框选为 **右键按下并拖动**（MC Screen 按钮编号 1；0=左键，2=中键），松开蓝色矩形后把**图标中心落在矩形内**的当前可见图标追加到列表并去重。**Shift+右键拖动**改为删除框选（使用 GUI 中稳定的物理 Shift 判定 `Screen.hasShiftDown()`），矩形显示为红色，松开后从右侧选择列表移除矩形内图标（不影响显隐状态）。**左键单击**任一可见己方图标切换其加入/移出列表。底栏在规划模式中用完全不透明黑色全宽背景覆盖 Diorama 原生提示并显示 `左键拖动平移·滚轮缩放·右键拖动选择目标·Shift+右键拖动移除目标·ESC退出`。
  - 右侧渲染选择面板，**紧贴屏幕右边缘**（`x = width - panelWidth`，顶部 `y = 44`）；无标题，样式沿用选择菜单：半透明深色背景、浅色 1px 边框、可拖滚动条与滚轮。右侧菜单最大高度与左侧菜单使用同一可用垂直预算，不再受旧 8 行上限限制。悬停条目时其右侧依次显示 **绿色 `→` / 显隐按钮 / 红色 `×`**；Tooltip：`→`=“详情”，显隐按当前状态显示“显示”或“隐藏”，`×`=“删除”。点击 `×` 只移除该条目；点击条目本身只设置焦点高亮。显隐按钮恢复原 **12×12** 大小：可见状态为**蓝色底 + `visible.png`**，隐藏状态为**黄色底 + `invisible.png`**（资源路径 `assets/coloniestrivia/textures/gui/`，RGBA PNG 12×12）。点击隐藏：在 **过滤** 模式下立即从右侧列表移除并从地图消失；在 **完全** 模式下**不从列表删除**，图标仍显示，未选中时图标周围绘制**红色半透明背景**（比之前缩小 1 GUI 像素：图标外扩 2 像素），已选中时蓝色选中框优先（不画红色背景）。隐藏状态在退出规划后保留（本次客户端会话内），不写入磁盘。
  - **Diorama 洞穴高度条避让**：Diorama 的 `DepthGauge.layout` 原本 `top=44`、上箭头位于 y=30，会与右上角第三筛选按钮（y=20..36）重叠；`DepthGaugeMixin` 在 layout TAIL 将 `top` 下移到至少 58（上箭头从 y=44 开始），因此高度条缩短约 14 GUI 像素且命中区域/滑块位置同步使用新 top。
  - `→` 动作随模式不同：升级/维修打开该建筑的 `WindowBuildBuilding`（装饰打开装饰控制器、种植园农田打开对应窗口），部署打开该建筑的 `SettingsModuleView` 设置页（无设置模块时回退主界面），雇佣打开 `WindowHireWorker` 管理工人页，住房打开 `WindowAssignCitizen` 管理住房页。已选图标绘制蓝色方框于悬停金色方框**内侧**（金色框大小不变），焦点图标使用更粗、更亮的蓝框。
  - **升级**：忽略层筛选、旧小屋三态与重叠避让，但遵守新的“图标过滤/完全”和装饰开关（装饰开关关闭时规划中的装饰也不显示）。显示满足 `WindowBuildBuilding#canBeUpgraded`（含父建筑等级规则与等级 0 初始建造）、无进行中工作订单、未拆除的小屋；以及下一等级蓝图存在、无工作订单、主方块为装饰占位块的装饰。普通农田与种植园农田无升级操作，不显示。
  - **维修**：同样受“图标过滤/完全”和装饰开关约束。小屋需等级 > 0、无工作订单、未拆除；种植园农田需无该位置工作订单；装饰需满足原生维修条件（当前蓝图主方块为装饰占位块且无工作订单）。这三类都必须由服务端对比当前等级/当前蓝图与真实世界并确有差异后显示（Tweaks 市政厅“维修建筑”算法：`LoadOnlyStructureHandler` + `StructurePlacer GET_RES_REQUIREMENTS`，迭代谓词恒 false、不做 DONT_TOUCH 排除；同 `RemoteRepairStatusRequest/ResponseMessage`）。无差异或加载失败时不显示；进入/重新切换维修模式时重新扫描。普通农田没有维修操作，不显示。
  - **左侧名单（按模式）**：五种规划模式左侧都有可滚动名单（每行 18 GUI 像素，有滚动条与滚轮；标题随模式变化）：
    - **升级/维修**：当前维度所有在职建筑工（`ModJobs.BUILDER_ID`）；姓名左侧标记队列状态 `闲置·姓名`（对应建筑工小屋队列为 0）、`工作·姓名`（<5）、`繁忙·姓名`（≥5）。队列数按殖民地工单中 `getClaimedBy()` 等于该建筑工小屋位置的工单计数。单击某行单选，选中行绿色标记；对应小屋图标强制以绿色边框+底色高亮。右侧已选列表非空时用 Diorama `DrawingOverlay` 绘制从建筑工小屋到目标中心的绿色直线（同 16×16 GUI 像素格合并到平均中心）；退出规划清除选中、高亮与直线，切换升级/维修保留。
    - **雇佣**：当前维度可雇佣的无业市民，包括普通无业、图书馆学生（`student`）、骑士学徒（`combattraining`）、弓箭手学徒（`archertraining`）；名字左侧分别标记 `无业·姓名`（普通无业）、`学生·姓名`（图书馆学生）、`骑士·姓名`（骑士学徒）、`弓手·姓名`（弓箭手学徒）。英文这四个前缀统一为 4 字母：`UNEM` / `STUD` / `KNGT` / `RANG`（骑士/弓箭手学徒复用战斗职业缩写）。
    - **住房**：当前维度所有无家可归（`getHomeBuilding() == null`）的市民，标记 `无家可归·姓名`。
    - **部署**：右侧当前已选建筑中工作的卫兵，标记 `职业·姓名`；中文职业为 骑士 / 弓手 / 近卫 / 神射 / 骑兵 / 小德，英文为等长 4 字母 `KNGT / RANG / HUSC / MARK / CAVA / DRUI`（四个主要卫兵职业均为 4 字母）。受公民显示开关控制：公民：关时左侧名单不显示且地图雷达公民全部不显示；公民：开时地图雷达只显示这些所选建筑中的卫兵，其它市民被过滤。雷达过滤通过实体 `getCitizenDataView()` 的殖民地/市民 ID 匹配。部署模式只保留 **MineColonies 活跃入侵者实体**（`AbstractEntityMinecoloniesRaider` 子类：barbarian/archerbarbarian/chiefbarbarian、pirate、norsemen、egyptian、amazon、drowned pirate 等）与上述公民卫兵；其它任何实体（动物、村民、其它怪物、掉落物、其它玩家、`minecolonies:visitor`）图标都被隐藏。`minecolonies:mercenary` 是殖民地雇佣的友方佣兵（非 Raider），不属于入侵者，默认隐藏。过滤后的实体 blip 会在规划黑色蒙版之后、建筑图标之上用 `Radar.draw(..., players=false)` 重绘，部署模式下可清楚看到卫兵与入侵者。
  - **拖拽分配**：在升级/维修/雇佣/住房模式，可从左侧名单按住名字拖到**右侧列表条目**或**地图上的目标图标**（拖动时显示名称跟随鼠标的浮动标签），松开即执行：
    - 升级/维修：拖拽建筑工到目标 → 用该建筑工小屋位置对该目标发送原生升级/维修分配（沿用当前目标等级滑块与连续升级队列逻辑；装饰/种植园农田同样支持）。
    - 雇佣：拖拽无业/学生/学徒到小屋 → 收集该建筑中未满且 `canAssign(citizen)` 为真的 `IAssignmentModuleView`（若没有则退回未满模块）。只有一个职业时直接 `addCitizen`；**有多个可选职业时弹出“选择职业”菜单**，显示各职业名（`JobEntry#getTranslationKey`），点击选择后调用对应模块的 `addCitizen`；点菜单外或按 ESC 关闭不分配。
    - 住房：拖拽无家可归市民到住宅 → 若住宅未满，调用 `AssignUnassignMessage(home, true, citizenId, null)` 并设置客户端住房位置。
    - 部署模式的卫兵行不可拖拽。拖放目标无效或建筑已满/已有工单时不做任何事。
  - **分配按钮**：升级模式的右侧面板上方有一条可点击/拖动/滚轮的 1–5 目标等级滑块和 **分配** 按钮；维修模式只有 **分配** 按钮，位置/大小与升级模式相同（42 GUI 像素宽，右对齐）。升级模式目标等级默认 = 右侧当前所有已选小屋（及装饰）的最低等级 + 1，限制在 1–5；每次增删/框选条目会重新计算该默认值。点击 **分配**：对选中条目按 MineColonies 原生消息下单：小屋使用 `BuildRequestMessage`（升级 `Mode.BUILD`、维修 `Mode.REPAIR`）；若左侧选了建筑工则传其小屋位置，否则传 `BlockPos.ZERO`（原生自动分配）；装饰使用 `DecorationBuildRequestMessage`（升级下一等级 `BUILD`、维修当前蓝图 `REPAIR`）；种植园农田维修使用 `PlantationFieldBuildRequestMessage`（元数据来自维修扫描响应）。有 100 tick 的重复点击保护，已存在工单的小屋会跳过。
  - **连续升级任务**：升级模式下点击分配时，对目标等级高于当前等级 +1 的小屋或装饰在后台添加 `PendingUpgrade`；首个下一等级请求立即发送，随后每个客户端 tick 观察工单：小屋通过 `IBuildingView.hasWorkOrder()/getBuildingLevel()/getBuildingMaxLevel()`，装饰通过殖民地工单列表和每 100 tick 刷新的装饰元数据；完成后等级提升且未达到目标/最大等级（小屋为 `getBuildingMaxLevel()`，装饰上限按滑块 5）时自动重复发送下一等级请求；达到目标/上限、取消而未升级或超时则移除任务。任务独立于地图界面，退出规划模式后继续运行，并按存档作用域保存到 `config/coloniestrivia-pending-upgrades/<存档作用域>.txt`：单人存档使用 `singleplayer_<存档文件夹名>_<存档绝对路径哈希>.txt`，多人服务器使用 `server_<地址>_<地址哈希>.txt`；重新启动游戏并进入同一存档/服务器后加载并继续，切换到另一单人存档时自动保存旧队列并加载新存档队列（前提是对应殖民地视图与区块能重新加载）。已发出的工单本身由 MineColonies 保存；删除对应作用域文件会取消该存档未完成的后续队列。旧的全局 `coloniestrivia-pending-upgrades.txt` 在首次加载时迁移到当前存档作用域并改名为 `.migrated`。
  - **部署**：只显示并允许选择**有卫兵相关工作分配且不是训练建筑**的小屋；检查已分配市民的职业键 `ranger` / `knight` / `marksman` / `huscarl` / `cavalry` / `druid`；显式排除练兵场 `ModBuildings.barracks` 与靶场 `ModBuildings.archery`，训练职业不再计入。没有卫兵工作的建筑、训练建筑、农田和装饰不显示。左侧卫兵名单、Diorama 雷达守卫过滤与公民显示开关联动见上。
  - **部署 RTS 命令 0.3.3 更新**：巡逻标记仅在原生 `GUARD_TASK=PATROL` 且 `PATROL_MODE=MANUAL` 时显示（服务端状态同步 `manualPatrol`），守卫/自动巡逻模式下隐藏旧路线；取消所有实体到目的地的连线，只保留路径点间连线、防线折线、巡逻闭合路线；移动最终点兜底超时改为 5 分钟（整体 5 分钟上限保持）；防线单卫兵改为最多混合组：`min(近战数, 远程数)` 组、每组至少一近战一远程、余量轮询分配；第四标签改为 **解散 / Dismiss**，点击将所有选中建筑设为原生自动巡逻并清空巡逻节点/临时命令。下方 0.3.2 文本中与本节冲突处（编队、实体连线、60 秒、旧防线分组）以本节为准。
  - **部署 RTS 命令（0.3.2 历史细节）**：
    - 标签仍为 **移动 / 驻守 / 巡逻 / 编队**；切换子模式不清理已选建筑。**辅助键统一为 CTRL**：移动 = `CTRL+右键点击` 追加路径点；驻守 = `CTRL+右键拖动` 规划防线；巡逻 = `CTRL+右键点击` 清空巡逻节点并切换自动巡逻。`SHIFT+右键拖动` 仍是框选删除，普通右键拖动仍是框选添加；普通右键在移动/驻守/巡逻分别设置新路线（清空旧路径）、随机偏移驻守点、巡逻节点。
    - **Tooltip**：不再悬停在模式标签上；鼠标位于地图区域且不在规划 UI 上时，按当前子模式显示操作说明（移动/驻守/巡逻文本含 CTRL 新操作）。合法下达 1 秒显示 `指令下达至 X 名卫兵`（X 为客户端所选卫兵估算数）；殖民地外/未加载显示 `太远 / Too far` 1 秒；两者优先于普通模式说明。
    - **移动路径点**：`RemoteGuardOrderMessage(append=false)` 右键替换为新单点路线，`append=true`（CTRL）向所选卫兵共享的当前 MOVE 组追加路径点；若不共享当前组则从新路线开始。每路径点按卫兵职业优先级和随机半径生成各自槽位（1 个卫兵半径 0，40 个半径 8，`round(8*sqrt(total/40))`；越界向目标中心收紧）。`GuardCommandMixin` 的 `targetFor` 为每个卫兵维护路径点索引：每个非终点在第一实体到达后启动 10 秒门控，期间全部到达则立即前进，否则 10 秒后已到达者继续，落后者到达后也继续；最终点全部到达后进入 10 秒等待寻敌期再释放到原 AI。若最终点有人一直不到，第一到达后 60 秒兜底释放；整组创建超过 6000 tick 兜底释放。MOVE 组仅服务端内存。
    - **驻守**：`RemoteGuardOrderMessage(hold=true)` 设置原生 `GUARD_TASK=GUARD`、建筑级 `guardPos`（来自偏移槽位）并 `markDirty()`；同时创建一个单路径点、临时 MOVE 组（槽位即各建筑 guardPos）以加快应答——这就是“驻守命令同时安排一次移动命令”。临时组到达并完成 10 秒等待后释放，原生 GUARD 模式/驻守点仍在建筑 NBT 中持久保存。
    - **巡逻**：无快照/撤销。普通右键添加节点：服务端查看所选有效建筑的原生 `patrolTargets`；若所有建筑都有相同非空路线（即地图上显示共同节点）则追加；若没有共同显示（包括路线不同或为空）则先清空各建筑旧节点再添加，并设 `GUARD_TASK=PATROL`、`PATROL_MODE=MANUAL`。`CTRL+右键` 清空所有节点并设 `GUARD_TASK=PATROL`、`PATROL_MODE=AUTO`（自动巡逻）。节点/模式写入建筑 NBT，持久保留。
    - **防线**（驻守模式 `CTRL+右键拖动`）：拖动期间用 Diorama `DrawingOverlay` 画临时预览折线；客户端每约 3 GUI 像素采样一次，松手后 RDP 简化（容差 1.25 px、最多 128 个锚点）并通过 `RemoteGuardDefenseLineMessage` 发给服务端。服务端按殖民地筛选锚点、转换为折线并沿折线分配：**每个多卫兵建筑单独一组占一个节点**；其余单卫兵建筑按职业分成 **近战组（骑士/首领侍卫/骑兵）** 与 **远程组（弓箭手/神射手/德鲁伊）**，每组占一个节点（当前各职业组各一个组；若要把单卫兵继续拆成多个等规模小组需另定最大组规模）。各组按到折线的最近投影排序，在等长分段的中点 `(i+0.5)/N`（中点内缩，含单组时取线段中点）放置节点；单卫兵在组内分行偏移：近战沿远离殖民地中心方向、远程沿靠近殖民地中心方向，横向 ±2.5 格错开；多卫兵组共享原生建筑级 guardPos，由原生 AI 在附近分散。所有节点写原生 GUARD 模式/guardPos 并 `markDirty()`。
    - **Diorama 线条与标记**：重新用 `DrawingOverlay` 绘制（不改 Diorama 持久绘图）。移动：实体→下一个路径点（当前组下一路径锚点；按 32 GUI 像素聚类，每簇选离目的地最近的实体）；若多条路径点则依次连接所有路径点。驻守：每个所选状态的实体→其建筑 guardPos，并绘制防线折线。巡逻：共同巡逻路线按顺序连接并闭合（AB-BC-CA；新增 D 后 AB-BC-CD-DA）。**所有 `target.png/guard.png/patrol.png` 标记在线条之后渲染，位于线条上方**。标记数据来自服务端状态同步（每 20 tick 或选择变化时请求 `RemoteDeployStateRequest/Response`；`BuildingState` 包含 moveWaypoints、nextMoveAnchor、holdAnchor、defenseLine、guardPos），所以切回移动/驻守子模式或重进会话后，选中的建筑共享同一目标/驻守点/防线/巡逻路线会直接显示；巡逻共同路线来自原生 `AbstractBuildingGuards.View#getPatrolTargets()`。
    - **已知限制**：`编队` 仍未实现；驻守取消仍无专门按钮（右键新驻守点或改任务可覆盖）；防线是临时客户端预览+服务端采样结果，不是 Diorama 的持久笔刷；状态同步是临时显示，MOVE 组随服务器停止清空；驻守/防御使用原生建筑级 guardPos，同一建筑内多名卫兵不保存各自槽位。
  - **雇佣**：显示有工人/分配容量且已分配人数少于上限的小屋（同一套工人模块计数：组合雇佣上限 `CombinedHiringLimitModuleView` 只计一次）。面板顶部提供 **默认 / 自动 / 手动** 三个按钮，点击后对右侧菜单当前所有建筑的所有有容量 `IAssignmentModuleView` 批量设置 `HiringMode`（消息由对应模块的 `setHiringMode` 发送）。
  - **住房**：显示当前维度全部住宅（`LivingBuildingView`）。面板顶部提供 **默认 / 自动 / 手动 / 锁定** 四个按钮，点击后对右侧菜单当前所有住宅调用 `LivingBuildingView#setHiringMode` 批量设置并发送模式消息。
- **渲染层级**：
  - 图标画在 Diorama 的实体/雷达/玩家箭头上方；
  - 图标画在 Diorama 的路径点、深度仪表、顶部/底部栏和所有地图按钮下方；
  - `GuiGraphics#renderItem` 会以三维方式写入 GUI 深度缓冲；Diorama 的路径点图标使用 `LegacyShaders`（`NO_DEPTH_TEST` + 只写颜色）不会挡住后续 UI。本模组的物品图标无法共用该渲染管线，因此在图标和重绘路径点绘制后，先 `graphics.flush()`，再调用 `RenderSystem.clear(256, Minecraft.ON_OSX)` 真正清空 GUI 深度缓冲；`RenderSystem.clearDepth(1.0)` 只是设置清除值，并不会清空缓冲；
  - 路径点在地图标绘制后会重绘一次，以保持路径点原来的优先显示层级；
  - 筛选按钮画在图标之上，Diorama 自己的按钮和菜单仍在其上。
- **Tooltip**：
  - 使用 Diorama 自己的 Tooltip 渲染流程（通过覆盖 `MapScreen#spotTooltip` 的返回值），不另画一套 Tooltip；
  - 小屋图标与 Diorama 实体图标重叠时，**图标 Tooltip 优先**（高于所有雷达实体提示，包括玩家）；控件提示仍最高，路径点提示也保留更高优先级；
  - 小屋：`建筑名 N级` / `Building Name - Level N`；
  - 小屋第二行：工作状态（`工作中` / `闲置中` / `有需求`）与人数（`工人 X/Y` 或 `居民 X/Y`，两者都有则同时显示）。`工作中` 来自当前分配的工匠中至少一人的 `VisibleCitizenStatus.WORKING`；`有需求` 表示建筑有进入玩家请求解析器、等待玩家提供物品/处理的请求；其余有工人模块的小屋显示 `闲置中`。住宅只显示居民数量，不显示工作状态；
  - 农田 / 种植园农田：类型标题 + `作物：小麦` / `Crop: Wheat`；
  - 种植园农田的作物取该位置所有 `PlantationField` 的 `IPlantationModule#getItem()`，多个以 `、` / `, ` 分隔；
  - 普通农田取 `FarmField#getSeed()`；空种子显示 `未种植` / `Not planted`；
  - 工具提示内容由 `client/tooltip/` 下的独立模块提供，可在 `MapTooltips.register(...)` 追加新信息。
- **排除的信箱类建筑**：
  - 不渲染 MineColonies 的**信箱**（`ModBuildings.postBox` / `blockpostbox`）和**储藏箱**（`ModBuildings.stash` / `blockstash`）图标；
  - 其他小屋、农田、种植园农田照常显示。
- **点击打开 GUI 且保留地图**：
  - 左键点击小屋图标不再直接进入建筑 GUI，而是在鼠标旁弹出**小屋选择菜单**；菜单没有标题，列出被点击的小屋、指针中心 8 像素内的小屋、以及与被点击小屋因重叠而隐藏的小屋；若点击的是主建筑，还会列出它的全部子建筑（不受 8 像素限制，仍受“小屋：主要/完全”模式约束）；第二次点击列表中的小屋才打开其建筑主界面；
  - 选择菜单显示小屋图标、`名称 + 等级`；主建筑条目维持原缩进，子建筑条目向右缩进 **4 像素**并紧跟在其主建筑条目之后；所有条目组自动包含主建筑祖先；最多显示 5 行，超过 5 条时出现可拖动滚动条并支持鼠标滚轮，条目背景与文字避开滚动条区域；滚动条相对 0.1.0 向右移动 1 像素；
  - 鼠标悬停菜单条目时：**该行只保留背景高亮**（无边框）；同样的亮色背景+外框高亮转移到全屏地图上对应的小屋/装饰/农田图标；若该小屋图标当前因重叠被隐藏，会在全屏地图上临时显示它；点击菜单外、右键或 Esc 关闭；农田与种植园农田也使用相同的两步选择菜单机制；
  - GUI 作为 NeoForge GUI 层压在 Diorama `MapScreen` 之上，地图不会被关闭；
  - 关闭 GUI 后直接回到原地图，缩放、平移、层位等状态保持不变；
  - MineColonies 的 BlockUI 子窗口（建筑页签、全部库存、农田窗口等）以及原版容器界面（库存、配方教学等）也会作为层打开，关闭后回到上一层。
- **远程操作与远端统计**：
  - 远程可发送建筑操作消息：升级/维修/拆除、雇佣、风格、配方教学 GUI 打开、农田分配等；
  - 可远程打开建筑库存、仓库/墓穴容器与村民库存；
  - 建筑库存容器（`ContainerBuildingInventory`）在客户端已加载区块时使用真实方块实体；远处区块未加载时使用最小占位 `TileEntityColonyBuilding`（27 格、仅客户端显示），真实权限、物品与操作仍由服务端执行；
  - 可远程调整农田范围；
  - **点击图标时临时加载对应区块**：客户端发送 `remote_chunk_ticket`，服务端校验殖民地权限后为被点击的建筑/农田加载区块，并挂上 10 分钟有效的临时区块票据（小屋 5×5 区块；农田 3×3 区块，所属建筑另外 5×5）；
  - **所有库存（WindowHutAllInventory）** 由服务端按需汇总该建筑所有容器的物品后发给客户端，不再依赖客户端未加载的方块实体；0.0.6 修复了每秒刷新会丢弃上一笔响应的请求 ID 竞态，0.0.7 修复了回包被派发到 BOScreen 包装层、没有送达真正窗口的问题；
  - **建筑升级/修理的资源预览（WindowBuildBuilding）**：由服务端读取蓝图并对照服务端世界统计缺少的方块和实体，再把资源列表发回客户端；0.0.6 修复了因客户端 `hasChunk` 始终返回 true 导致预览从未触发的问题，0.0.7 同时修复其回包接收对象；
  - **仓库主信息空格子统计**：兼容 MineColonies Tweaks 的空格子计数器，远处没有客户端方块实体时向服务端查询真实空位数/总槽位数，不再显示 0/0；
  - 仍保留 MineColonies 的权限检查（如 `ACCESS_HUTS`、`MANAGE_HUTS`）；
  - 只放宽第 4 节列出的消息族距离检查，不改变创建殖民地、拾取市政厅、传送等消息；
  - 所有远端统计请求都是**打开窗口时按需发起**，没有为所有小屋常驻加载区块。
- **农田**：
  - 支持普通农田 `FarmField`（`blockhutfield` / Scarecrow）：0.1.3 起图标显示当前作物（例如小麦种子→小麦物品），点击打开 `WindowField`；没有选中作物时才回退 `blockhutfield` 物品；
  - 支持种植园农田 `PlantationField`（`blockhutplantationfield`）：图标显示该位置的作物模块物品，点击打开 `WindowPlantationField`；没有模块物品时才回退 `blockhutplantationfield` 物品；
  - 种植园农田按方块坐标聚合：同一位置有多个作物类型时只画一个图标；
  - 种植园建筑自身位置上的“字段类型描述”不会额外绘制图标，避免叠在种植园小屋上；
  - 农田与种植园农田的点击也先打开图标选择菜单；选择条目后，普通农田在远处向服务端请求最小元数据（四向半径 + 真实生物群系 ID）并构造占位 `TileEntityScarecrow` 打开 `WindowField`；种植园农田向服务端请求最小元数据后构造占位 `TileEntityPlantationField` 打开 `WindowPlantationField`；远端占位方块实体通过访问器设置为客户端已同步的 `IColonyView`，使作物/农夫/种子/按钮状态和范围调整可用；只有元数据请求失败或 GUI 构造失败时才回退打开其所属农场/种植园建筑界面。
  - **可扩展作物图标 API（0.1.3）**：`com.derunation.coloniestrivia.api.FieldCropIcons` 注册表、`FieldCropIconProvider` 与 `FieldCropIconContext`。每次地图图标刷新（每 20 tick）都会重新读取 `FarmField#getSeed()`（Pathfinding Edition / Colony Pathing Edition 的轮作 Mixin 会令其返回当前季种子，因此图标随季节/轮作自动变化）；种植园读取 `PlantationField#getModule().getItem()`。第三方模组可在初始化时调用 `FieldCropIcons.register(id, priority, context -> ItemStack)` 提供/覆盖图标；priority 越大越先执行，空栈表示交给下一个 provider，内置默认 provider 的 priority 为 `Integer.MIN_VALUE`。`FieldCropIcons.resolveCropFromSeed(seed)` 提供内置映射：MineColonies `ItemCrop` 本身就是作物物品；`wheat_seeds`→`wheat`、`beetroot_seeds`→`beetroot`、`melon_seeds`→`melon`、`pumpkin_seeds`→`pumpkin`、`torchflower_seeds`→`torchflower`、`pitcher_pod`→`pitcher_plant`，其它命名遵循 `xxx_seeds`→同命名空间 `xxx` 的通用规则；映射不到才显示种子/原方块图标。`FieldCropIconProvider` 接收 `FieldCropIconContext`（kind、colony、pos、按类型筛选的 live extensions），适合轮作模组/特殊作物模组做完全自定义。
- **远离农田的真实气候（0.1.3 引入，0.1.4 修正）**：`RemoteFarmFieldResponseMessage` 携带服务端 `serverLevel.getBiome(pos)` 的注册名；`LevelReaderBiomeMixin` 在客户端 `LevelReader#getBiome(BlockPos)` 的 HEAD 介入，仅当客户端对应区块尚未加载且该位置有服务端农田群系缓存时返回缓存的真实 `Holder<Biome>`（已加载区块完全走原客户端逻辑）。0.1.4 修复了检查客户端区块是否加载时的关键错误：原代码调用 `ClientLevel.hasChunk(int,int)`，但该方法在客户端恒返回 `true`，导致群系注入从未接管；现改用 `level.getChunkSource().hasChunk(cx,cz)` 判断真正的客户端区块缓存。该入口同时覆盖 `WindowField` 的生物群系/气候文字和选种过滤，以及 **Pathfinding Edition / Colony Pathing Edition** 的 `WindowCropRotation.addSeed()`（它绕过 `WindowField.selectSeed`，直接调用 `Minecraft.level.getBiome(fieldPos)` 筛选轮作作物）；群系 Holder 的温度、湿度、标签均可用于 MineColonies 的 `ItemCrop.canBePlantedIn` 判定。
- 所有小屋图标（主建筑与子建筑）使用统一的重叠避让：与已保留的小屋图标在扩展 `overlapPadding` 后的矩形相交就隐藏；被隐藏的小屋可在点击后的选择菜单中找到，并可通过悬停菜单项临时显示；“小屋：主要/关闭”时，子建筑相应隐藏。

## 配置

首次启动后生成 `config/coloniestrivia-client.toml`。0.0.1 用户已有配置文件时，请把 `minZoom` 从 `1.5` 改为 `0.5`，或删除配置文件让游戏重新生成默认值。

```toml
[display]
    # Diorama zoom 低于此值时隐藏全部图标（默认 0.5）
    minZoom = 0.5
    # 图标最大屏幕像素尺寸，在 zoom >= 2.0 时使用（默认 16）
    iconSize = 16
    # 所有小屋（主建筑和子建筑）与任何已保留的小屋图标重叠时隐藏；隐藏项仍在点击选择菜单中
    suppressChildOverlap = true
    # 重叠判定额外向每边扩大的 GUI 像素数（默认 4；0 表示仅图标矩形实际相交）
    overlapPadding = 4
```

地图右上角三个筛选按钮的状态单独保存在 `config/coloniestrivia-filters.properties`：

```properties
hutModeSurface=FULL
hutModeCave=OFF
iconModeSurface=FILTER
iconModeCave=FILTER
citizensSurface=true
citizensCave=false
decorationsSurface=false
decorationsCave=false
```

`hutMode*` 控制普通地图的小屋三态（缺失时读取旧 `showHuts*`/`showChildren*` 键并迁移；默认地表 `FULL`、洞穴 `OFF`）；`iconMode*` 仅用于规划模式，默认两层都是 `FILTER`（`FULL` 时显示被隐藏图标）。两套状态互不覆盖。`showCitizensSurface` 的关闭状态仍会兼容读取，洞穴公民默认关闭；装饰开关按地表/洞穴分别保存。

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
- 接着绘制本模组的三个筛选按钮；
- 深度仪表、顶部/底部栏、`super.render` 的 Diorama 地图按钮、地图菜单和 Tooltip 都在其后绘制，所以仍压在小屋图标上方。

物品图标通过 `GuiGraphics#renderItem` 绘制，而不是 Diorama 的 `Marker` 图标接口。原因是 Diorama 的 `Marker` 只加载 `textures/waypoint_icons/` 下的静态 PNG，无法渲染 MineColonies 的 `ItemStack` 模型，也就无法反映资源包对 hut 物品模型的重绘。

### 3. 筛选与 Tooltip 优先级

- `MapIconFilters` 保存地表/洞穴各自的小屋三态 `HutMode`、公民开关与装饰开关；`MapIcons#layout` 在缩放过滤后应用小屋三态、装饰开关并对所有小屋执行扩展重叠判定。渲染、点击命中、Tooltip 命中都调用同一个 `layout`；`hutCandidatesNear` 另行保留被隐藏但可通过选择菜单访问的小屋及主建筑的子建筑，并把每个子建筑排到所属主建筑之下；`decorationCandidatesNear` 为装饰图标提供菜单候选；`MapIcons` 每 5 秒（或切换“装饰：开”时立即）向服务端查询各殖民地已加载区块中的 `TileEntityDecorationController` 位置与蓝图元数据（pack、path、schematic name、rotation）。
- `MapFilterButtons` 用两个原版 `Button` 实例在 `MapScreen#render` 中按当前模式显示状态并接收点击；`MapScreen#mouseClicked` 的 Mixin 会在 Diorama 处理地图之前拦截按钮点击；`MapIcons#iconAt` 会避开按钮区域，避免图标提示或点击穿透。
- Tooltip 入口仍是 `MapScreen#spotTooltip(int, int)` 的 HEAD；此外在 `MapScreen#render` 中重定向 `Radar.under(...)`：鼠标指向可见图标时返回 `null`，让 Diorama 跳过实体 Tooltip，最终落入 `spotTooltip` 返回图标内容。控件、路径点、列车提示仍保持各自更高优先级。

### 4. 点击与地图保留

Diorama 的点击逻辑在 `MapScreen#released` 中处理，而该重写方法在命中地图时不会调用 `super.mouseReleased`，所以 NeoForge 的 `ScreenEvent.MouseButtonReleased.Pre` 不会触发。本模组通过 Mixin 注入 `released` 中 `WaypointOverlay.under(...)` 调用之前：

1. 若鼠标下有 Diorama 路径点，交给 Diorama 处理（路径点优先）；
2. 否则用与渲染完全相同的布局计算结果做图标命中检测；
3. 命中后先发送服务端 `remote_chunk_ticket`，请求临时加载该建筑/农田区块；
4. 重新通过 `IColonyManager#getBuildingView` 获取最新建筑视图，检查权限；
5. 通过 `BOWindow#openAsLayer()` 打开建筑，或通过 `WindowField#openAsLayer()` / `WindowPlantationField#openAsLayer()` 打开农田界面；
6. 若农田区块未加载，则回退打开其所属建筑的主界面。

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

#### 点击时加载区块（0.0.4）

点击地图图标命中后，客户端在打开窗口前发送一条 `remote_chunk_ticket` 请求：

- 服务端先验证殖民地存在且玩家拥有 `ACCESS_HUTS`；
- 小屋图标加载建筑中心周围 5×5 区块（`ChunkPos` 半径 2）；农田图标加载 3×3 区块（半径 1），其所属农场/种植园建筑再加载 5×5 区块（半径 2）；
- 使用自定义 `TicketType`，存活约 10 分钟（`20 × 60 × 10` tick）；中心区块会同步加载，票据负责后续保持和周围区块加载；
- 每次点击或建筑操作消息都会刷新/增加票据；没有为未点击的建筑保持区块；
- 额外保护：MineColonies 的 `AbstractBuildingServerMessage#onExecute`、`OpenInventoryMessage#doHutInventory`、`FarmFieldPlotResizeMessage#onExecute` 在真正处理前也会调用同一个 `RemoteChunkLoader.loadAround`，所以即使票据已过期，库存、制作、升级、田地缩放等消息仍会按需加载所需区块。

这样服务端容器拥有真实方块实体，物品读取、建筑操作与修理工作订单不再依赖 MineColonies 的全局强制加载设置。

#### MineColonies 强制加载的实际条件（1448 源码与实例配置分析）

`forceLoadColony` 并不是“整个殖民地永远加载”的简单开关。1448 的逻辑如下：

1. `Colony.updateChunkLoadTimer()` 在 `worldTickSlow` 中每 500 tick 执行一次；它只有在 `getCloseSubscribers()` 中存在**殖民地管理员**（`getRank(sub).isColonyManager()`）时，才会把 `forceLoadTimer` 重置为 `loadtime * 20 * 60`。`forceLoadTimer` 初值为 0；“激活配置”本身不会给它初值，如果当时没有管理员处在属于该殖民地的已加载区块中，就不会开始挂票据。
2. 玩家登录时，管理员会被加入 `importantColonyPlayers`；在殖民地内活动/进入区块时才成为 `closeSubscribers`。`updateChunkLoadTimer` 在没有 close subscriber 时仍会递减计时器；有重要玩家时每 500 tick 减 500，没有时减 1500，到期后移除 MineColonies 的区块票据。
3. 只有同时满足以下条件的已加载区块才会被 MineColonies 加票据（半径 2）：
   - 该区块已经加载（`LevelChunk` 回调 `Colony.addLoadedChunk`）；
   - `BuildingManager.keepChunkColonyLoaded(chunk)` 为 true：`ColonyUtils.getAllClaimingBuildings(chunk).get(colonyId).size() >= colonyLoadStrictness`。
   也就是说，没被足够多“声明该区块的建筑”覆盖的殖民地地块不会加载。
4. 实例当前配置：`forceloadcolony = true`、`loadtime = 1440`、`colonyloadstrictness = 1`。strictness 已是最低值；`loadtime` 较大，但 forceLoadTimer 初值/管理员 close subscriber 条件仍可能使它在刚登录或玩家不在殖民地时没有生效。

已检查本实例的 `colonypathingedition` 与 `MineColonies Tweaks`：前者有针对 `WindowHutAllInventory` 的过滤谓词 Mixin，后者有 Colony 批量修理/升级数据 Mixin，但未发现修改上述 force-load/chunk ticket 逻辑的 Mixin。其它性能模组或 NeoForge 配置仍可能影响区块，需要以探针日志为准。

#### 诊断探针（0.0.5–0.0.7 历史记录；0.0.8 已全部移除）

0.0.8 已删除以下所有 `PROBE` 日志，只保留失败时的普通 warn/error。本节仅说明历史日志：

- `PROBE [client] icon click: ...`：客户端确实把图标点击转换成了区块加载请求；
- `PROBE [ticket] request: ...`：服务端收到 `remote_chunk_ticket`；
- `PROBE [ticket] colony=... closeSubscribers=... importantPlayers=... loadedChunks=... ticketedChunks=... mineColoniesTicketedThisChunk=... centreLoadedBefore=...`：目标殖民地强制加载状态与目标区块状态；
- `PROBE [chunk] loaded centre chunk ...`：实际触发了中心区块同步加载；
- `PROBE [ticket] after: centreLoaded=... blockEntity=...`：加载后目标坐标是否存在方块实体以及类型；
- `PROBE [remote response] type=... ok=... entries=...`：客户端是否收到服务端库存/修理统计响应。
- `PROBE [inventory apply] building=... request=... ok=... items=...`：服务端汇总是否真正写入当前 `WindowHutAllInventory`；
- `PROBE [preview request] building=... style=... targetLevel=... request=...`：建筑选项页是否发出远端预览请求；
- `PROBE [preview apply] building=... request=... ok=... resources=...`：远端预览是否应用到当前 `WindowBuildBuilding`；
- `PROBE [remote response] not applied: screen=... window=...`：解包 `BOScreen#getWindow()` 后仍不接收该类型回包（用于排查异步窗口/请求竞态）；
- `PROBE [slots request] ...`、`PROBE [slots server] building=... containers=... empty=... total=...`、`PROBE [slots response] ...`：MineColonies Tweaks 主界面空格子统计的请求、服务端结果和客户端接收；

0.0.7 复现“远处仓库主界面空格子 → 建筑物品栏概要 → 建筑选项”后，查看 `logs/latest.log`（或 `logs` 下按时间轮转的 `YYYY-MM-DD-N.log.gz`）中的 `PROBE` 行：`[inventory apply]`、`[preview request]`、`[preview apply]` 与 `[slots server]`/`[slots response]` 应依次出现；若某一步缺失，就能定位到对应窗口/数据包路径。0.0.5 的 `[client]`/`[ticket]` 行用于确认点击与服务端区块加载，已确认正常。

### 6. 远处建筑的服务端统计

有三个远端统计路径：MineColonies 的两个窗口加上 MineColonies Tweaks 的仓库主界面空位统计，都会直接读取**客户端世界方块/实体**，因此客户端未加载远处区块或实体不在跟踪范围时会出错。本模组用以下按需数据包处理（使用 BlockUI 的 `PlayMessageType`，在模组事件总线注册）：

- `remote_building_request`（客户端 → 服务端）：携带请求 ID、殖民地 ID、建筑坐标、请求类型；服务端检查 `ACCESS_HUTS`；
- `remote_building_response`（服务端 → 客户端）：携带请求 ID、建筑坐标、物品列表与数量；客户端只在当前窗口仍匹配建筑时应用。0.0.6 起 `WindowHutAllInventory` 不再要求响应 ID 等于最新请求 ID（它每秒刷新一次，响应稍晚到达就会被下一次请求覆盖，旧逻辑因此会丢弃所有回包）；`WindowBuildBuilding` 仍按请求 ID 与组合校验。**0.0.7**：BlockUI 实际窗口对象是 `BOScreen#getWindow()` 返回的 `BOWindow`，而 `Minecraft.screen` 是 `BOScreen` 包装层；0.0.6 的回包处理直接对 Screen 做 `instanceof RemoteInventoryReceiver/RemotePreviewReceiver`，因此始终失败（日志：`not applied: screen=com.ldtteam.blockui.BOScreen`）。现在先解包 `BOScreen` 取得真正的窗口，再检查接收接口。
- `remote_slots_request` / `remote_slots_response`：建筑坐标 → 服务端统计的空位数/总槽位数；客户端按建筑坐标缓存，供 Tweaks 的 `BuildingEmptySlotCounter` 使用。

使用位置：

| 窗口 | 问题 | 处理 |
|---|---|---|
| `WindowHutAllInventory` | 原本从客户端 `level.getBlockEntity` 逐个读 `TileEntityRack`，远处未加载区块统计不到 | Mixin 在 `updateResources` HEAD 取消本地扫描并请求服务端汇总；服务端读取 `TileEntityRack#getAllContent()` 后按物品聚合；客户端应用后保留原有的搜索、排序和 UI 刷新逻辑；0.0.6 修正响应 ID 竞态，0.0.7 从 `BOScreen#getWindow()` 取真正的窗口应用回包 |
| `WindowBuildBuilding` | 原本用 `LoadOnlyStructureHandler` 让蓝图与客户端世界对比；远处区块缺失时所有方块都被当成需要放置 | 0.0.6 起单人游戏中打开建筑选项页就向服务端发送当前风格与目标等级；服务端在服务端世界对照蓝图计算缺块/缺少的实体物品（物品展示框、盔甲架等）并返回列表；客户端用原 `addNeededResource` 和 `updateResourceList` 展示。旧逻辑用 `ClientLevel.hasChunk(int,int)` 判断是否需要请求，但 1.21.1 的该方法**始终返回 true**，所以之前从未发出预览请求；0.0.7 修正 BOScreen 窗口解包 |
| MineColonies Tweaks `BuildingEmptySlotCounter` | 通过客户端 `Level.getBlockEntity` 扫描建筑方块实体与所有容器，统计空格子/总格子；远处客户端世界没有这些方块实体，于是显示 0/0 | 可选的 `BuildingEmptySlotCounterMixin` 在 Tweaks 存在时接管该计数器：每 20 tick 请求 `remote_slots_request`，服务端用 `AbstractTileEntityRack#getInventory()`/`IItemHandlerCapProvider` 逐槽统计并返回；客户端把结果写入计数器的 `emptySlots`/`totalSlots`。未安装 Tweaks 或网络不可用时保留原逻辑 |

另外，`ContainerBuildingInventory` 的客户端构造器原本直接从客户端世界获取建筑方块实体；远处未加载时返回 `null` 会令库存界面根本打不开。`ContainerBuildingInventoryMixin` 只在该对象确实不存在且处于客户端时，创建一个最小占位 `TileEntityColonyBuilding` 供 27 格槽位布局使用；服务端容器仍使用真实方块实体，权限检查和所有物品操作都在服务端完成。占位对象的 `level.isClientSide` 为 true，MineColonies 自己的 `updateItemStorage`/`updateWarehouseIfAvailable` 会直接跳过，不会写入世界。

服务端只为当前打开的一个建筑工作：`collectInventory`、`collectSlots` 在需要时加载该建筑的容器区块；`sendPreview` 在需要时加载该建筑蓝图覆盖的区块，随后正常卸载。没有常驻的全局扫描器，也没有为地图图标预载区块（点击时的临时票据见上一节）。

### 7. 重叠与缩放过滤

- 缩放过滤：`view.zoom() < minZoom` 或当前模式的小屋总开关关闭时不绘制任何图标，点击和 Tooltip 也不会命中。
- 处理顺序：0.0.8 起所有小屋按统一顺序处理——主建筑（`getParent()` 为空）优先，然后按建筑方块 X、Z 升序，Y 降序。主建筑与子建筑使用同一重叠规则，不再只检查子建筑。
- 重叠判定：每个小屋与**所有已经保留的小屋图标**比较（含父建筑、无关主建筑、之前保留的主建筑和子建筑）；扩展 `overlapPadding`（默认 4 GUI 像素）后的矩形相交即隐藏后者。
- 这修复了同 X/Z、仅高度不同的两个主建筑（如图中的炼金实验室/住宅、门房/卫兵塔）在缩放时仍重叠的问题；被隐藏的小屋仍会出现在点击选择菜单中。
- “小屋：关闭”时所有小屋与农田图标隐藏，也不进入选择菜单；“小屋：主要”时子建筑全部隐藏，也不进入选择菜单；“小屋：完全”时显示全部子建筑。
- 农田与种植园农田不参与小屋重叠规则；主建筑与农田之间不做避让。
- 选择菜单的候选包含：被点击的小屋、与指针中心距离 **8 GUI 像素**内的同维度小屋、与被点击小屋在扩展矩形上重叠的小屋；若被点击的是主建筑（`parentPos == null`），额外包含它的全部子建筑（直接或间接 `parentPos` 指向它），不受 8 像素限制。任何候选子建筑的主建筑祖先都会一并加入候选，然后按“主建筑 + 其全部后代”的顺序分组；被点击项所在的组排最前，组内主建筑永远在子建筑之前（被点击的子建筑排在其主建筑之后的第一位）。仅包含当前维度/层级/小屋三态允许的小屋；菜单最多显示 5 行，超过时显示滚动条并支持滚轮/拖动。装饰与农田类图标也使用同样的 8px 指针候选与无标题滚动菜单，但不参与小屋层级分组。
- 菜单条目：主建筑正常缩进；子建筑（`parentPos != null`）的图标与文字向右缩进 **4 GUI 像素**并显示在所属主建筑下方。悬停时条目只绘制 `HOVER_BACKGROUND` 背景（范围截止到滚动条前的 `contentRight`），不画条目边框；亮色 `HOVER_BORDER` 外框 + `HOVER_BACKGROUND` 背景绘制在对应的小屋/装饰/农田地图图标上。悬停的隐藏小屋会由 `MapIcons#layout` 临时追加到可见列表并在最后绘制；悬停结束后恢复隐藏。滚动条轨道 x 坐标相对 0.1.0 右移 1px，悬停背景的右侧保持在其左侧。
- “装饰：开”时 `MapIcons` 追加 `MapIcon.Kind.DECORATION`：元数据来自服务端扫描殖民地已加载区块中 `TileEntityDecorationController` 的结果（每 5 秒刷新），图标固定为 `minecolonies:decorationcontroller` 物品，画在最底层；`DecorationTooltip` 显示装饰名称，点击打开与 huts 相同的无标题、可滚动选择菜单，选择条目后打开 `WindowDecorationController`。远端装饰 GUI 通过 `DecorationControllerWindowMixin` 用服务端同步的 pack/path/schematicName/rotation 构造仅在客户端存在的占位 `TileEntityDecorationController`（真实服务端方块实体不变）；装饰图标仍不参与小屋重叠避让。装饰候选现为被点击项及指针 8px 内的装饰图标。
- 装饰 `WindowBuildDecoration`（按钮“建造/维修”后打开）在 0.1.1 改走服务端材料预览：`WindowBuildDecorationMixin` 在 `updateResources` HEAD 请求 `RemoteDecorationPreviewRequestMessage`，服务端用 `RemoteBuildingService.sendDecorationPreview` 读取蓝图、按交付的 RotationMirror 旋转，并在服务端世界执行普通 `StructurePlacer` 的 `GET_RES_REQUIREMENTS`（装饰不套用建筑的 DONT_TOUCH 规则）；客户端成功回填资源并显示 build 按钮；请求/服务端计算失败时回退原客户端预览。`WindowDecorationController` 构造时自身对当前/下一等级蓝图的探查仍由 MineColonies/Structurize 执行。
- 农田窗口（0.1.2 修正，0.1.3 扩展，0.1.4 修复群系判断）：仅构造占位方块实体并不足以让 `WindowField` 显示作物和操作——它的 `updateFarmField/updateOwner/updateElementStates/setSeed` 都依赖 `TileEntityScarecrow.getCurrentColony()`，而该方法在客户端走 `IColonyManager.getIColony → getColonyView(w,pos)`；远处未加载区块是空客户端区块，没有 owning-colony 数据，因此返回 null，导致农夫/种子/按钮缺失。`TileEntityScarecrowAccessor` 将已同步的 `IColonyView` 写入占位实体的 `currentColony`；`TileEntityPlantationFieldAccessor` 对种植园占位做同样处理。`RemoteFarmFieldRequestMessage` / `RemoteFarmFieldResponseMessage` 发送真实 `TileEntityScarecrow.getFieldSize()` 与 `serverLevel.getBiome(pos)` 的注册名（若 `unwrapKey()` 为空则回退到注册表 `getKey(holder.value())`）。0.1.3 删除仅重定向 `WindowField` 的旧 Mixin，改用 `LevelReaderBiomeMixin` 在 `LevelReader#getBiome(BlockPos)` 入口为未加载区块的缓存农田位置返回真实 `Holder<Biome>`；0.1.4 将错误的 `ClientLevel.hasChunk`（恒 true）判断改为 `level.getChunkSource().hasChunk(cx,cz)` 后此逻辑真正生效。这样 `WindowField` 与 Pathfinding Edition 的 `WindowCropRotation` 等多个调用方都能同时获得正确的生物群系、温度、湿度和气候标签。已加载区块不拦截。`WindowPlantationField` 需要的字段类型 tags、pack/path/schematicName/rotation 通过 `RemotePlantationFieldRequestMessage` / `RemotePlantationFieldResponseMessage` 获取。请求失败、响应失败或窗口构造异常时回退 `openOwnerBuilding` 打开农场/种植园建筑界面。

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
build/libs/coloniestrivia-0.3.1-mc1.21.1.jar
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

## 游戏内验证步骤（0.3.1）

1. 确保游戏完全退出后启动实例，在模组列表中确认 `Colonies Trivia 0.3.1` 已启用。
2. 检查 `config/coloniestrivia-client.toml` 的 `minZoom` 是否为 `0.5`（从 0.0.1 升级时手动改）。
3. 打开 Diorama 全屏地图，确认第二行三个按钮（公民 / 小屋 / 装饰）分别与上方 Diorama“地图 / 路径点 / 设置”三按钮等宽（64 GUI 像素）、同列右对齐。默认标签为“公民：开”“小屋：完全”“装饰：关”。
4. 地表连续点击中间按钮：应循环 `小屋：完全 → 小屋：关闭 → 小屋：主要 → 小屋：完全`。`关闭`时小屋与农田全部消失；`主要`时只显示主建筑与农田、子建筑全部隐藏；`完全`时全部小屋恢复。切到洞穴层：默认“公民：关”“小屋：关闭”“装饰：关”；三态分别保存。
5. 切换到洞穴层：默认没有本模组图标；按“小屋方块”应出现图标，按钮状态与地表相互独立；切回地表状态保持。
6. 关闭再启动游戏，确认按钮状态保留（`config/coloniestrivia-filters.properties`：`hutModeSurface`/`hutModeCave`、`iconModeSurface`/`iconModeCave`、`citizensSurface`/`citizensCave`、`decorationsSurface`/`decorationsCave`）。普通地图使用 `hutMode*`（默认地表 FULL、洞穴 OFF）；规划模式使用 `iconMode*`（默认 FILTER）；洞穴公民默认关。
7. 悬停一个与 Diorama 实体/玩家图标重叠的小屋，应显示小屋 Tooltip，而不是实体 Tooltip；悬停普通鼠标准确显示原来的 Diorama 通用提示。
8. 确认小屋图标在实体/玩家箭头之上、在路径点与地图按钮之下；**Diorama 自带按钮和三个筛选按钮都不被图标遮挡**，按钮仍可点击。
9. 确认信箱与储藏箱不再显示图标，其他小屋、普通农田、种植园农田照常显示。
10. 第一次左键点击小屋图标：只弹出选择菜单（不直接打开 GUI）；第二次点击菜单条目才打开建筑 GUI。关闭 GUI 后地图缩放/位置不变。选择菜单列出主建筑与附近被隐藏的小屋，具体验收见第 20 条。
11. 在远处仓库点击“查看所有物品/所有库存”，列表应包含该仓库所有容器的汇总物品；应在一秒内填充。打开后保持窗口，列表不应先空着直到你走回建筑附近才出现。
12. 在远处小屋点击主界面的“库存”按钮，应打开 27 格的建筑库存容器并可以正常移动物品，不应因客户端区块未加载而报错；关闭后回到建筑界面/地图。
12a. 在远处仓库主界面查看 MineColonies Tweaks 的空格子计数（`空格子：x/y` 及百分比）：应在一秒内显示服务端统计的真实空位/总槽位，而不是远处的 `0/0`。
13. 打开远处仓库/小屋的“建筑选项”：资源预览应只列出真正缺少的建筑方块和实体物品（如物品展示框、展示框内的物品、盔甲架等），而不是整栋建筑全部缺失。单人游戏现在**总是**由服务端计算预览，靠近后也应保持正确。
14. 远距离测试升级、配方教学；关闭容器应回到建筑界面，再关闭回到地图。
15. 找到同 X/Z、只有高度差的两个主建筑（例如截图中的炼金实验室/住宅、门房/卫兵塔），或紧密的父/子建筑：缩放时不应再有两个图标互相压叠；只保留排序靠前的一个（主建筑优先，其次 X/Z、Y 从上到下）。点击该位置，选择菜单应同时列出被隐藏的小屋。
16. 找到普通农田（Scarecrow）与种植园农田（`blockhutplantationfield`），鼠标悬停看 Diorama 原生 Tooltip，中文/英文资源包下应显示建筑名+等级或农田+当前作物。
17. 检查日志：应出现
    `Colonies Trivia 0.3.1 loaded: MineColonies huts and fields will be drawn on Diorama's map.`
    不应出现 Mixin 注入失败、`coloniestrivia` 异常或崩溃；日志中仍不应有 `PROBE` 行。
18. 悬停一个工人建筑 Tooltip：第二行应显示 `工作中 · 工人 X/Y`、`闲置中 · 工人 X/Y` 或 `有需求 · 工人 X/Y`；住宅应显示 `居民 X/Y`（不作工人状态判断）。有需求的建筑可结合“全部库存/建筑选项”和请求状态一起验证。
19. 按“公民：开/关”按钮：关掉后全屏地图上 `minecolonies:citizen` 雷达图标应消失，其它生物/物品雷达不受影响，再按恢复；切到洞穴层状态独立（默认关）；Diorama 小地图和 Diorama 自己的设置不改变。
20. 点击一个小屋图标应出现**无标题**选择菜单，第一项为被点击的小屋，显示图标与 `名称 等级`；指针中心 8 像素内、重叠隐藏的项应在列；点击主建筑时，其全部子建筑也应在列（即使离鼠标很远）。主建筑条目与之前一致；子建筑条目在所属主建筑下方、图标和文字向右缩进 **4 像素**。超过 5 条时菜单固定显示 5 行并出现滚动条：可用鼠标滚轮滚动，或拖动/点击滚动条；少于等于 5 条时不显示滚动条且高度随条数收缩。点击外部、右键或 Esc 关闭；点击条目才打开对应小屋 GUI。
20a. 鼠标移到菜单某一项上：**菜单行只显示背景高亮，没有边框，且背景不覆盖右侧滚动条**；亮色外框 + 同样背景应出现在地图上对应的小屋图标上；若该图标因重叠隐藏，应在地图上临时显示并高亮，移出后恢复隐藏。悬停期间 Tooltip 不应盖住菜单。
20b. 打开“装饰：开”：全屏地图上应出现殖民地已加载区块内所有 `minecolonies:decorationcontroller` 的图标（`minecolonies:decorationcontroller` 物品），画在农田/小屋下层；默认关闭，重新开启后最多约 5 秒刷新。悬停装饰图标应显示“装饰：名称”Tooltip；点击后先打开同款无标题选择菜单（无子建筑缩进；悬停仍有菜单行背景与地图图标高亮），再次点击条目才打开装饰控制器 GUI。远离装饰时 GUI 使用服务端同步的元数据占位，界面应按正常装饰窗口显示。
20c. 多个子建筑（如主建筑带塔楼、附属屋）点击主建筑：菜单中每个主建筑后紧跟其子建筑，子建筑缩进 4px；若某子建筑因距离/重叠被加入，其主建筑也应在列表中位于它上方。滚动条出现后，确认滚动条比 0.1.0 向右 1px，条目背景、文字和图标仍不越入滚动条区域。
20d. 点击远处普通农田（Scarecrow）：第一次点击应打开无标题选择菜单（条目显示农田标题/作物，可含附近其他农田）；第二次点击条目应打开 **WindowField 农田窗口**，应显示正确的**农夫、已选种子、四向半径、生物群系/气候**，并能点击选择种子和四向 +/- 调整范围。若元数据请求/构造失败，应回退打开所属农场主界面。
20e. 点击远处种植园农田：同样先菜单后条目；选择后应打开 **WindowPlantationField**（植物列表可见，修复按钮可用，作物/修复操作正常）；元数据请求失败时回退所属种植园建筑界面。远端 `WindowField`/`WindowPlantationField` 的殖民地、农场/种植园分配信息来自已同步的 `IColonyView`，不再因 `getCurrentColony()` 返回 null 而隐藏。
20f. 在远处点击殖民地内的装饰 → 建造/维修按钮进入 `WindowBuildDecoration`：不应再弹出“离你的殖民地太远了…”并关闭；材料列表应来自服务端真实世界（不再把整栋装饰算成全部缺失）；蓝图不存在或服务端预览失败时回退原客户端计算。若装饰的**整个蓝图占地**不都在殖民地声明内，服务端 `WorkManager` 边界检查才可能真正拒绝下单。
20g. 核对普通农田图标：选中小麦种子时应显示小麦物品图标，选中 MineColonies 自带作物（如番茄）时显示该作物物品，清空种子时恢复 `blockhutfield` 物品。种植园农田应显示其作物模块物品。启用 Pathfinding Edition 的轮作后，让季节推进/切换当前季种子，图标应在约 1 秒内随当前季作物变化；含多种 `PlantationField` 模块的位置只显示一个图标（默认取首个有效模块，可由 `FieldCropIcons` provider 自定义）。
20h. 在远处打开普通农田 GUI，点击选种（Pathfinding Edition 会打开 `WindowCropRotation` 轮作季节选择窗口）：每个季节的选种列表应按该农田所在区块的真实生物群系气候筛选，不再按未加载客户端区块的默认平原筛选；`ItemCrop` 的冷/温/湿/干标签和温度/湿度检查应与近处同一农田一致。近处已加载的农田仍走客户端原始群系逻辑。
20i. 如需验证可扩展 API：第三方模组在客户端初始化调用 `FieldCropIcons.register(ResourceLocation.fromNamespaceAndPath("mymod", "my_crop"), 100, context -> ...)` 后，对应农田图标应改用该 provider 返回的物品；返回 `ItemStack.EMPTY` 时应回退默认 provider/原方块图标。
20j. 主地图只显示一个 **规划** 按钮；点击后进入规划状态（默认升级），按钮行变为 **退出 / 升级 / 维修 / 部署 / 雇佣 / 住房** 六个按钮（退出紧挨升级左边）。地图变暗，右侧面板紧贴屏幕右边缘，Diorama 右侧缩放/回到玩家/朝向/昼夜/切片/绘制等按钮及对应图标隐藏；底栏原生提示被不透明全宽背景覆盖，只显示 `左键拖动平移·滚轮缩放·右键拖动选择目标·ESC退出`。按 Esc 或点“退出”退出并清空所有选择和蓝框。
20k. 鼠标与选中框：左键拖地图平移；滚轮在地图上缩放、在面板内滚列表；右键拖出蓝色矩形，松开后追加矩形中心命中的可见图标并去重；左键单击可见己方图标切换加入/移出；右键单击地图不出现 Diorama 菜单。悬停已选图标：金色框保持原大小，蓝色选中框应位于金色框内侧；焦点项蓝框更粗/更亮。
20l. 右侧条目悬停时按顺序出现绿色 `→`、12×12 的 `visible.png`（蓝底）或 `invisible.png`（黄底）显隐图标、红色 `×`（从左到右）。`×` 只删除条目；`→` 按当前模式：升级/维修→`WindowBuildBuilding`（装饰/种植园农田→对应控制或农田窗口）、部署→该建筑的设置页（`SettingsModuleView`，无则回退主界面）、雇佣→`WindowHireWorker` 管理工人页、住房→`WindowAssignCitizen` 管理住房页。Tooltip 分别应为：详情 / 当前状态“显示”或“隐藏” / 删除。显隐按钮点击到隐藏：**过滤模式下**条目被移出列表且图标从地图消失；**完全模式下**条目保留在列表、图标仍在，未选中时周围出现缩小 1px 的红色半透明背景，选中时蓝框优先于红色背景；切到过滤模式后隐藏图标从地图和列表消失。
20m. 五模式资格：升级=资格小屋+下一等级有效的装饰，普通/种植园农田隐藏；维修=有蓝图差异的小屋、有蓝图差异的种植园农田、有蓝图差异且原生维修条件满足的装饰，无差异或无工单不符者隐藏（进入维修应有短暂服务端扫描）；部署=有卫兵职业分配的非训练建筑，练兵场/靶场、无卫兵小屋、农田/装饰隐藏；雇佣=有工人模块容量且已分配少于上限的小屋；住房=全部住宅。
20n. 雇佣模式：顶部有三个按钮“默认 / 自动 / 手动”；在右侧选中多个未满工人上限的小屋后逐个点击这些按钮，菜单中所有小屋的工人模块 `HiringMode` 应批量切换并在重新打开管理工人页时反映。住房模式：顶部有“默认 / 自动 / 手动 / 锁定”四按钮，批量切换选中住宅的住房分配模式；重新打开管理住房页应反映。
20o. 退出规划模式后确认地图亮度、Diorama 右侧按钮/底栏原提示、平移/缩放、右键菜单、路径点/雷达和普通图标筛选全部恢复；重新打开地图时规划状态不保留。
20p. 验证恢复彻底：规划中隐藏的 Diorama 右侧按钮退出后必须全部回来，尤其 `+`/`−` 缩放、回到玩家、绘图（之前 0.2.3 会缺失）；调整昼夜/洞穴/维度后控件可见性也应正确。按 Esc 退出、点击“退出”、再次打开地图走一遍。
20q. 在规划模式点击右上角三个筛选按钮：公民开关即时切换雷达公民；装饰开关即时控制规划中的装饰图标与普通地图装饰；中间按钮应显示 **图标：过滤 / 图标：完全**（默认过滤）。过滤模式不显示被显隐按钮隐藏的图标，完全模式显示它们；地表/洞穴各自独立。退出规划后中间按钮应恢复为普通地图的 **小屋：关闭/主要/完全** 三态（默认地表完全、洞穴关闭），正常地图不受规划过滤模式影响。
20r. 升级/维修模式左侧应出现“建筑工”列表，每行显示 `闲置/工作/繁忙·姓名`（队列 0 / <5 / ≥5）；单击某名字（单选）后，其对应小屋显示绿色高亮；右侧选中两个以上目标时，出现从该小屋到目标（同格合并到 16×16 区域中心）的绿色直线。切换升级↔维修保留选择；点退出/ESC/关闭地图后绿色高亮与直线消失。建筑工超过一屏时应出现左侧滚动条，可拖动并在列表上滚轮滚动至最后一名。
20s. 升级模式面板上方应有 1–5 数值滑块和“分配”按钮（维修模式只有“分配”，且与升级模式的分配按钮同宽、同样右对齐）。选择若干建筑后，滑块默认应变为这些建筑最低等级+1（上限 5）；可点击轨道、拖动滑块拇指或用滚轮改值。
20t. 选好建筑工和目标后点“分配”：小屋/装饰应产生正常 MineColonies 升级/维修工单（无指定建筑工时自动分配）。升级到高于当前+1 的目标等级时，建筑/装饰完成一级后应在后台自动再发下一级工单，直到目标等级或最大等级（装饰按滑块上限 5）；中途取消工单（等级未变）应停止后续任务。维修模式下确认装饰与种植园农田的“分配”也发出各自原生工单；检查日志有无 `Could not send planner assignment`。
20u. 连续升级队列应写入 `config/coloniestrivia-pending-upgrades/` 下的当前存档作用域文件（单人 `singleplayer_<存档文件夹>_<路径哈希>.txt`，多人 `server_<地址>_<哈希>.txt`）。在队列等待期间完全退出并重开游戏/重新进入同一存档，任务应从对应文件恢复；建筑/装饰完成当前工单后仍自动发下一级，达到目标后文件条目被移除。进入另一个单人存档应生成/加载另一个作用域文件，不会读到前一个存档的队列；删除当前作用域文件只取消该存档的后续队列。
20v. Shift+右键拖动应为红色删除框：松开后仅把矩形内图标从右侧列表移除，不改变其显隐状态。底栏提示包含“Shift+右键拖动移除目标”。
20w. 雇佣模式左侧应列出 `无业·姓名`（普通无业）、`学生·姓名`（图书馆学生）、`骑士·姓名`（骑士学徒）、`弓手·姓名`（弓箭手学徒）；英文前缀为四字母 `UNEM/STUD/KNGT/RANG`。住房模式左侧应列出 `无家可归·姓名`。超出屏幕时左侧同样有滚动条。
20x. 拖拽：升级/维修从左名单拖建筑工到右侧条目或地图目标应发送指定建筑工的工单；特别注意升级模式把建筑工拖到**地图上的高等级小屋图标**（即使其等级 ≥ 当前滑块默认目标）也应发出至少下一级工单。雇佣拖公民到多职业小屋应弹出职业选择菜单并可点击选择；单职业直接分配；住房拖无家可归市民到未满住宅应分配住房。拖到无效区域或已满建筑应无变化。
20y. 部署模式：先选中有卫兵的建筑，左侧应只列这些建筑中工作的卫兵（`骑士·AAA`/`弓手·BBB`/`近卫·CCC`/`神射·DDD`/`骑兵·EEE`/`小德·FFF`；英文等长为 `KNGT/RANG/HUSC/MARK/CAVA/DRUI`）；地图上 MineColonies 公民雷达只保留这些卫兵。部署模式下除公民卫兵与实际入侵者 blip 外，其它实体图标应全部隐藏；公民：关时左侧卫兵名单与雷达公民都不显示，但入侵者仍应显示。
20aa. 部署模式下，被过滤后的卫兵/入侵者实体 blip 应绘制在规划半透明黑色蒙版之上（比周围地图/建筑清晰）；离开部署模式后恢复 Diorama 原生实体显示。英文界面规划按钮应显示短标签 `Exit / Upg / Rep / Dep / Hire / Home`，与右上角 `Citizens / Huts / Decor` 按钮不重叠。
20ab. 部署模式右侧面板上方应出现 `移动 / 驻守 / 巡逻 / 编队` 标签（英文 `Move / Hold / Patrol / Form`），默认移动；编队点击暂不生效。悬停标签分别应显示 Tooltip `右键点击目的地` / `右键点击驻守位置` / `SHIFT+右键点击巡逻节点，CTRL+右键点击取消`。选中至少一座有卫兵的部署建筑后，在殖民地内右键单击不拖动：移动/驻守应发送命令；移动模式地图目标处出现 `target.png` 标记（不再有 Diorama 直线）。点击殖民地外或未加载区块应显示 `太远/Too far` Tooltip 约 1 秒而非动作栏消息。右键拖动仍只框选，不发送命令。
20ac. 移动命令下达后，各卫兵按职业分到不同槽位：骑士最远离殖民地中心，其次首领侍卫/huscarl、弓手/ranger、德鲁伊、神射手、骑兵；1 名卫兵时槽位就是目标点，40 名时随机半径约 8 格；越界槽位自动向殖民地中心收紧。卫兵应实际寻路移动、到达后索敌战斗。到达 5 格范围内约 10 秒后应解除临时覆盖并恢复原守卫/巡逻工作；若 60 秒内未全员到达应自动释放。检查 `latest.log` 无因 GuardCommandMixin/GuardWorkerAccessor 导致的 Mixin apply 失败。
20ad. 驻守模式：右键点击目标后，所选建筑应切换为 MineColonies 原生“守卫(guard)”模式，`guardPos` 为偏移后的坐标；地图出现 `guard.png` 标记后消失规划、重启存档再进入，守卫仍应在该驻守点附近守卫（建筑设置/编队界面应保留守卫模式与守卫点，重启不恢复成巡逻或原驻守点）。
20ae. 巡逻模式：按 SHIFT+右键点击地图会为所选建筑设置原生手动巡逻，地图各节点显示 `patrol.png`；继续 SHIFT+右键追加节点。CTRL+右键应取消（恢复先前任务/模式/巡逻点；若重启后快照丢失则清空巡逻点并回到守卫模式）。巡逻任务与节点在重进存档后应保留。
20af. 0.3.2 验证：地图上移动鼠标应显示当前模式操作 Tooltip（不在标签上）；右键合法目标后 1 秒显示“指令下达至 X 名卫兵”，点击殖民地外显示“太远”。移动模式：右键设置新路线并清空旧路线，CTRL+右键追加路径点；路径点之间与实体→下一路径点有 Diorama 线条，target.png 在线条上方。到达第一路径点后 10 秒内全到则立即继续，否则 10 秒后已到达者继续；最终全部到达后等待约 10 秒再恢复原 AI。普通右键拖动选框仍可用；SHIFT+右键拖动仍删除选择。
20ag. 0.3.2 验证：驻守模式右键设置随机偏移驻守点（立即有临时移动辅助，不再等约 50 秒），建筑持久原生守卫模式；CTRL+右键拖动时出现橙色 Diorama 预览折线，松手后显示 guard.png 在各建筑 guardPos，实体与 guardPos 有连线；多卫兵建筑各自节点、单卫兵近战/远程各一组，节点按线段中点内缩，近战偏外、远程偏内。巡逻模式：普通右键在无共同节点时清空旧路线后新增，有共同显示节点时追加；CTRL+右键清空并切自动巡逻；地图节点按顺序闭合连线。切回子模式后共享状态直接从服务端同步显示。
20z. 右侧菜单条目多于 8 行时应继续增长到与左侧名单相同的可用屏幕高度；洞穴模式下右上角“装饰”按钮不再与 Diorama 高度条的上箭头重叠，高度条从 y=58 顶开始缩短约 14px，拖动/点击仍生效。

## 已知限制

- 仅作用于 Diorama 的全屏地图（`MapScreen`）；小地图 HUD 不绘制这些图标。
- 只收集当前维度的殖民地视图；Diorama 的全屏地图切换到其他维度时不会显示其他维度的殖民地小屋。
- 普通地图仍使用旧的“小屋：关闭/主要/完全”三态（默认地表完全、洞穴关闭），不受规划模式“图标：过滤/完全”和隐藏状态影响。只有规划模式按隐藏状态过滤图标、并在完全模式给隐藏图标红色半透明背景。
- 三个筛选按钮的状态保存在 `coloniestrivia-filters.properties`：`hutMode*` 为普通地图三态、`iconMode*` 为规划模式（默认过滤）；删除该文件会恢复默认：地表 `公民开 / 小屋完全 / 图标过滤 / 装饰关`，洞穴 `公民关 / 小屋关闭 / 图标过滤 / 装饰关`。隐藏图标的显隐状态仅保存在本次客户端内存，不写入磁盘。
- 种植园农田按“实际农田方块位置”绘制，种植园建筑自身位置上的字段类型描述不会单独出图标。
- 普通农田种子读取自客户端 `FarmField#getSeed()`；种植园农田作物读取自字段模块。它们反映客户端已同步的数据，尚未同步时可能暂时显示“未种植/未知”。
- 规划模式的选择仅保存于当前 `MapScreen` 的客户端内存：切换模式、按 Esc 或关闭地图都会清空，不会持久化；绿色 `→` 只打开对应页面，`雇佣/住房` 顶部模式按钮发送 `HiringMode` 变更消息；升级/维修只有点击 **分配** 或从左侧拖拽建筑工才发送工单，部署模式右键单击地图发送移动/驻守命令。
- 小屋、种植园农田和装饰在维修模式中的差异判定由服务端按 Tweaks 市政厅“维修建筑”的方式对当前蓝图与真实世界做 `GET_RES_REQUIREMENTS`（无 DONT_TOUCH 排除）；需要逐个加载相关区块/蓝图，首次切到维修模式可能短暂卡顿或逐批出现图标。无差异、蓝图加载失败或服务端未安装本模组时不显示该条目。服务端比较可能需要加载占地区块，建筑/农田/装饰很多时一次性请求数量较大（上限 4096 个位置）。
- 装饰的升级资格使用原生 `WindowDecorationController` 条件（下一等级蓝图主方块为装饰占位方块且无进行中工单）；维修资格还需服务端实际差异比较。种植园农田仅在维修模式显示（同样需要实际差异）；普通农田无升级/维修操作，因此升级/维修模式不显示。
- 部署模式只过滤“有卫兵相关工作分配的非训练建筑”：检查 `getAllAssignedCitizens()` 对应市民的职业键（`ranger/knight/marksman/huscarl/cavalry/druid`），显式排除练兵场与靶场，并排除所有训练职业；不是检查其当前刻是否处于 WORKING 状态。没有相应工人分配的建筑不显示。
- **部署 RTS 命令的已知限制**：MOVE 临时命令只存服务端内存，服务器停止清空；HOLD/PATROL 写入 MineColonies 建筑设置/巡逻点 NBT，重新进入游戏保留（HOLD 建筑级 guardPos 不能让同一建筑内多名守卫各自保存不同槽位；PATROL 快照仅内存，重启后的 CTRL+取消回退为清空巡逻点+守卫模式）。MOVE 的 10 秒保留从所有预期卫兵（含阵亡/未到达者）进入目标 5 格后开始，有人死亡/卡住时退化为 60 秒后释放；HOLD 一直保持到建筑被设为其它任务或重新设为驻守，当前无独立取消按钮；巡逻取消见上。Mixin 仅在守卫 AI `decide()` 期间覆盖 MOVE 目标，睡觉/战斗/寻路仍按 MineColonies 逻辑。不会传送实体，无路可走可能原地卡住。只校验点击中心（殖民地内+已加载区块）；随机槽位越界会自动向中心收紧。半径公式为 `total<=1 ? 0 : max(1, round(8*sqrt(total/40)))`。标记图片为 12×12 `target/guard/patrol.png`；HOLD 的 `guard.png` 标记只记录本地最后一次命令目标，重启后驻守点仍生效但可能不显示标记；巡逻标记来自同步的原生巡逻点。`编队` 仍未实现。
- 雇佣/住房模式的批量按钮只作用于**右侧菜单中当前已选中的条目**（不是地图上全部符合资格的条目）；分别修改对应建筑的所有有容量工人分配模块 / 全部住宅的 `HiringMode`。规划模式使用屏幕坐标投射框选可见图标，只有图标中心落在矩形内才会被选中，不包含被屏幕裁掉的图标。
- 左侧名单按模式读取客户端殖民地视图：升级/维修为在职建筑工（`ModJobs.BUILDER_ID`，状态由 `getClaimedBy()` 等于其小屋位置的殖民地工单计数：0 闲置、<5 工作、≥5 繁忙）；雇佣为无业/`placeholder`/`student`/`combattraining`/`archertraining`（`student` 标“学生/STUD”，两种学徒分别标骑士/弓手，英文 `KNGT/RANG`；普通无业 `UNEM`）；住房为 `getHomeBuilding()==null` 的市民；部署为右侧当前所选建筑中 `GUARD_JOBS` 的已分配卫兵，受公民开关控制。列表超过屏幕可容纳行数（每行 18 GUI 像素）时有滚动条，可拖动或滚轮。建筑工高亮和连线是每帧临时覆盖，不写入 Diorama 绘图存档；退出规划清除。同格合并按目标图标中心所在 16×16 GUI 像素格分组并取平均位置。
- 拖拽仅支持左键从左侧名单行开始、移动超过 4 GUI 像素后进入拖拽；可落在右侧当前条目或当前规划模式下可见的地图图标。部署守卫不可拖。升级/维修拖拽建筑工时，如果当前滑块目标等级低于或等于该目标建筑当前等级，会强制按“至少下一等级”发送（避免地图上未在右侧列表中、等级较高的目标无响应）。雇佣拖拽会收集未满且 `canAssign` 为真的 `IAssignmentModuleView`；多职业时弹出选择菜单，单职业直接分配，若没有 `canAssign` 模块则退回未满模块。住房拖拽仅检查客户端 `getResidents().size() < getMax()`。原生消息的服务端校验仍全部生效，服务器若拒绝，客户端列表会在后续同步中恢复。
- **分配** 使用原生 MineColonies 客户端消息（`BuildRequestMessage` / `DecorationBuildRequestMessage` / `PlantationFieldBuildRequestMessage`），因此权限、金币/资源、工作订单距离与殖民地边界等规则仍由 MineColonies 服务端处理；模组不绕过这些检查。目标等级滑块作用于小屋/装饰的升级，装饰上限按滑块最大 5；小屋和装饰连续升级队列写入 `config/coloniestrivia-pending-upgrades/<作用域>.txt`（退出规划/关闭地图不清除，重开游戏后按存档恢复并继续）。单人存档作用域由存档文件夹名和绝对路径哈希组成；多人服务器按服务器地址区分（无法区分同一服务器上的多个服务端世界）。进入另一单人存档会切换作用域文件，不会串读；种植园农田仅维修分配。重复点击有 100 tick 保护，若服务端拒绝请求，队列在超时/工单未出现或等级未变化后移除。
- 农田与种植园农田现在也会先进入选择菜单，并可在远处打开各自的农田窗口；占位方块实体只在客户端存在。仅在缺少扩展视图/元数据请求失败/窗口构造失败时回退到所属农场或种植园的**建筑**界面。种植园农田的 GUI 打开需要一次服务端元数据往返，有极短延迟。
- 重叠过滤对所有小屋生效（主建筑和子建筑）；主建筑之间也不再叠放，被隐藏的小屋通过点击后的选择菜单访问。主建筑与农田之间仍不做避让。
- 小屋第二行状态只分 `工作中/闲置中/有需求`：`有需求` 以进入玩家请求解析器的请求为准；工人暂时吃饭、睡觉、患病或等待可自动配送的请求时，没有 `WORKING` 标记会显示 `闲置中`。住宅不判定工作状态。工人上限对普通模块求和、共享的组合雇用上限取一次；特殊建筑可能和单个 MineColonies 界面显示的口径略有差异。
- 点击小屋后的选择菜单（无规划模式下）只列当前维度、当前小屋三态（关闭/主要/完全）允许的小屋；候选为被点击项、指针中心 8 像素内、被点击项的重叠隐藏项，以及被点击主建筑的全部子建筑；在“小屋：主要/关闭”时子建筑被禁用，不会进入此菜单。
- “装饰”图标的位置与 pack/path/schematicName/rotation 元数据来自服务端扫描**殖民地已加载区块**中的 `TileEntityDecorationController`，尚未加载的区块不会出现在结果中。开启“装饰”期间每 5 秒左右会重新扫描一次，可能存在很短暂的服务端开销。远处装饰 GUI 使用客户端占位方块实体显示与发送按钮请求，真实服务端方块实体不会被替换。装饰的建造/维修材料预览已改为服务端计算（0.1.1）；但 MineColonies 的 `WindowDecorationController` 构造器仍会在客户端探查当前/下一等级蓝图，若所选装饰结构包缺少对应蓝图，Structurize 会记录 `NoSuchFileException`/`Error loading blueprint` 这类日志（与玩家距离和区块加载无关）。
- **装饰下单的“离你的殖民地太远”有两处来源，0.1.1 之前的归因不完整**：`WindowBuildDecoration.updateBuilders()` 在客户端用 `IColonyManager.getIColony(level, structurePos)` 查找殖民地；该方法在客户端走 `getColonyView(w,pos)`，需要该位置的客户端区块有 owning-colony 数据。超过约 220 格的装饰客户端区块未加载，查找返回 null，窗口便发送 `workorder.outofcolony`（其参数是 path、x、z，与日志中“x: walls/...blueprint, z: 1536 … 911”的错位格式吻合）并关闭。**这正是本次远距离装饰被拒绝的原因，不是玩家距离限制。** 0.1.2 在 `WindowBuildDecorationMixin.updateBuilders` 重定向该查找：原查找为 null 时改用 MineColonies 自己的 `getClosestColonyView`（先尝试区块归属、再回退到最近的已同步殖民地视图），因此殖民地内约 220 格以上的装饰不再误报并可持续下单。
- 另一处 `WorkManager.addWorkOrder → isWorkOrderWithinColony` 是真正的**服务端殖民地声明边界检查**：它会加载蓝图并检查其占地经过的每一个区块是否属于该殖民地。若蓝图真的跨越殖民地声明范围（不只是控制器的单个方块在范围内），即使在旁边下单也会被拒绝；0.1.2 不绕过这一保护规则。若确认整个蓝图占地都在殖民地内但仍出现同一提示，请把坐标、蓝图名和日志发我区分是客户端查找还是服务端边界检查。
- 地图保留覆盖 MineColonies 的 BlockUI 窗口和原版容器界面；如果某个第三方界面直接使用 `setScreen` 而非这两类界面，它仍可能替换地图。
- 工具提示优先级高于实体/雷达提示，但 Diorama 的控件提示、路径点提示和列车提示仍优先。
- 0.1.4 在单人/集成服务器中总是使用服务端预览，所以蓝图范围内方块和实体的可见性不再依赖客户端区块或实体跟踪距离；在未安装本模组服务端的专用服务器上，客户端仍回退到原始本地预览。
- 点击图标时服务端会立即加载中心区块并挂上临时票据（约 10 分钟）；农田另按半径 1、所属建筑按半径 2 加载。重复点击/建筑操作会刷新或增加票据，过期后由服务端正常卸载；没有为未点击图标常驻加载区块。
- 服务端统计会在打开对应窗口时同步加载该建筑所需的未加载区块并计算蓝图，可能有一次性延迟；非常大的建筑在服务端计算期间可能造成短暂卡顿。
- 远端统计需要集成服务器/专用服务器能够执行本模组的服务端 Mixin 与数据包处理；当前构建为客户端模组，距离放宽与统计在单人游戏（集成服务器）中生效，专用服务器尚未实测。
- 渲染、Tooltip、GUI 深度重置、窗口统计与距离/区块加载钩子均依赖特定版本内部方法；升级 Diorama/BlockUI/MineColonies 后请重新运行构建脚本检查目标。
- 需要 MineColonies 与 Diorama 同时安装；不安装 Diorama 时本模组不加载。
- MineColonies Tweaks 的“空格子”修复是可选集成（目标为 `MineColonies_Tweaks-1.21.1-3.36.jar`）；未安装 Tweaks 时该 Mixin 不应有可见效果。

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
