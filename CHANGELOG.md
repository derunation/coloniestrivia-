# Changelog

## 0.9.19 — 2027-01-02

### 中文

- 信箱底部的“附魔物品”与“物品栏”按钮一起向右移动 30 个 GUI 单位（附魔物品 47,210；物品栏 137,210），保持原有 4 单位间距，避免超出左侧纸张边缘，并与上方物品列表范围对齐。本次仅调整界面位置，未改动附魔与请求逻辑。
- 版本提升到 0.9.19。

### English

- Moved the mailbox "Enchant Item" and vanilla "Inventory" buttons 30 GUI units to the right together (Enchant Item at 47,210; Inventory at 137,210), keeping their original 4-unit gap so they stay inside the paper edge and align with the item list above. Only the GUI position changed; enchantment and request logic is untouched.
- Version bumped to 0.9.19.

## 0.9.18 — 2027-01-02

### 中文

- 修复附魔师主请求创建后完全无人处理的问题：附魔师的 `CraftingWorkerBuildingModule` 本身已注册原版制作解析器，旧版“建筑没有 resolver 才补注册”的判断永远不成立，导致本模组的附魔解析器从未注册、主请求没有进入附魔流程且没有任何探针输出。现在改为单独检查并补注册本模组的 `EnchanterRequestResolver`，保留并共存于原版制作解析器。
- 自动接管在旧版本中已经下单、但仍停留在玩家/重试解析器或未分配状态的在制附魔主请求，使旧的钻石头盔等订单在升级后可以自动继续。
- 信箱“附魔物品”按钮修复：为按钮补上文本尺寸（原先 `ButtonImage` 文本区为 0 导致无文字），并移动到“物品栏”按钮左侧。
- 附魔选择界面改为复用后勤面板的中间与右侧菜单布局：采用与后勤面板相同的三列 `Layout`、`CenterMetrics` 尺寸/位置/配色和高度公式；中栏左侧改为六类装备分类，右侧物品选择区保留搜索框、分页器以及原位的确认/取消按钮，仅移除“自动”“留空”两个按钮；右栏沿用后勤面板标题、副标题和带边框内容框布局显示附魔列表。
- 版本提升到 0.9.18。

### English

- Fixed the enchanted-item main request never being handled: the enchanter's `CraftingWorkerBuildingModule` already registers a native crafting resolver, so the old "register only when the building has no resolvers" check never fired. Our enchanter resolver was therefore never registered, the request never entered the enchantment flow and no probe was emitted. The resolver is now checked and registered on its own while coexisting with the native crafting resolver.
- Automatically takes over enchanted-item main requests created with the previous build that are still sitting on the player/retry resolver or left unassigned, so existing orders (such as the diamond-helmet order) continue after upgrading.
- Fixed the mailbox "Enchant Item" button: its text box had zero size and therefore rendered no label; the text size is now set, and the button is moved to the left of the vanilla inventory button.
- Reworked the enchantment picker to reuse the logistics panel's centre and right menus: the same three-column `Layout`, `CenterMetrics` geometry/colours/height formula, category column in place of the slot list, search field, pager and in-place confirm/cancel buttons; only the Auto and Empty buttons are omitted. The right panel uses the logistics title, subtitle and bordered content box for the enchantment list.
- Version bumped to 0.9.18.

## 0.9.17 — 2027-01-02

### 中文

- 附魔师建筑新增“设置”页：`工作方式`（随机生产 / 请求生产，默认随机生产）与 `优先消耗`（附魔师魔力 / 古魔法书，古魔法书使用 `minecolonies:ancienttome` 的物品翻译键）。设置按每个附魔师建筑独立保存并随建筑同步。
- 请求生产模式下，附魔师不再开始随机附魔书配方；卷轴等固定产物配方仍按原版时段正常制作；空闲时继续执行原版吸取，目标改为 `min(建筑等级 × 20, 99)` Mana。
- 信箱新增“附魔物品”按钮与附魔选择界面：中间“选择物品”提供头盔、胸甲、护腿、靴子、工具、武器六类及具体物品；右侧“选择附魔”按等级分行列出所选物品的全部可用附魔并支持多选。同附魔其他等级与互斥附魔会置灰但仍可点击，点击后自动取消冲突选择并选中被点击项（方案 A），悬停提示“由于附魔冲突，点击将取消XXX”。仅接受无附魔、满耐久的基底装备，服务端重新校验物品、等级、适用性、互斥关系与组件。
- 新增自定义主请求、附魔步骤请求与每附魔师解析器：主请求拆解为空白基底装备请求和顺序执行的附魔步骤；每个附魔步骤下挂载目标等级附魔书 ×1、低一级附魔书 ×2、古魔法书 ×1 三个同级子请求。先请求目标等级书并等待 200 tick（10 秒），再请求低一级书并等待 200 tick。
- 子请求进入“已解析/等待送货”会创建原版送货子请求，视为可满足；或从玩家/重试解析器被其它解析器（例如 Caravan）接管时，选择该路线并注销其它同级子请求。目标等级书路线使用 1 本；低一级书路线沿用原版附魔等待时间后直接消耗 2 本，并直接应用目标等级附魔（跳过合并步骤）。
- 自行附魔按设置的优先顺序消耗附魔师魔力或古魔法书：魔力消耗目标附魔等级 L 级 Mana（MineColonies 技能等级下限为 1），古魔法书每次消耗 1 个，不做混合消耗；一项不足时自动改用另一项。两者均不足时追加古魔法书子请求，同时保留已有附魔书请求。
- 宝藏附魔永远不由附魔师自行生成；超时后保留附魔书子请求，交由请求系统（最终为玩家/重试解析器及 Caravan 等接管方）处理。自行附魔进行时也保留附魔书请求，任一附魔书子请求被满足或被接管后仍可切换并注销其它同级子请求。
- 完成一项附魔后按顺序处理下一项；全部完成后把最终附魔装备设为请求结果，通过原版 Delivery 送回请求者。附魔师一次处理一件主请求，其余按到达顺序排队。
- 世界保存/重载后可根据 MineColonies 持久化的请求树恢复主请求、当前步骤、已有子请求与已附魔前缀，继续处理在制订单。
- 所有关键阶段输出 `[coloniestrivia][enchant]` 探针日志，并在游戏聊天栏广播简短中文提示（用于单人验证版，发布前随探针一并移除）。
- 版本提升到 0.9.17。

### English

- Added a Settings page to the enchanter building: `Work mode` (Random production / Request production, default Random production) and `Preferred resource` (Enchanter Mana / Ancient Tome, using the `minecolonies:ancienttome` item translation key). Settings are stored per enchanter building and synchronised with the building view.
- In Request production mode the enchanter no longer starts random enchanted-book recipes; fixed-output recipes such as scrolls still craft in the vanilla time slot; when idle it keeps draining normal books until Mana reaches `min(buildingLevel * 20, 99)`.
- Added an "Enchant Item" button to the mailbox and an enchantment picker screen. The centre "Choose Item" panel offers the six categories helmet, chestplate, leggings, boots, tool and weapon plus concrete items; the right "Choose Enchantment" panel lists every applicable enchantment of the selected item, one row per level, and allows multi-select. Other levels of the same enchantment and exclusive enchantments are greyed but remain clickable: clicking one cancels the conflicting selections and selects the clicked entry (scheme A), with the hover text "Enchantment conflict: clicking will cancel XXX". Only unenchanted, full-durability base items are accepted; the server re-validates the item, levels, applicability, compatibility and components.
- Added a custom main request, enchant step requests and one resolver per enchanter. The main request is split into blank-base-item requests and sequential enchant steps. Each step owns three sibling child requests: the target-level enchanted book ×1, the next lower-level book ×2 and an Ancient Tome ×1. The target-level book is requested first and waits 200 ticks (10 seconds), then the lower-level book is requested and waits another 200 ticks.
- A child request that reaches resolved/follow-up creates a vanilla delivery request and is treated as satisfiable. A child taken over from the player/retry resolver by another resolver (for example Caravan) also commits that route; the other sibling requests are then detached and cancelled. The target-level book route consumes 1 book; the lower-level route waits the vanilla enchanting time and then directly consumes 2 books to apply the target level, skipping book merging.
- Self-enchanting consumes Mana or an Ancient Tome according to the configured preference: Mana costs the target enchantment level L (MineColonies clamps skill levels to a minimum of 1), an Ancient Tome costs 1 item regardless of level, and mixed payment is not used. If the preferred resource is insufficient the other is used; if both are insufficient an Ancient Tome child request is added while the existing book requests stay open.
- Treasure enchantments are never self-enchanted; after the timeouts only the book child requests stay open for the request system (eventually the player/retry resolver and takeover resolvers such as Caravan). Book requests are also kept during self-enchanting; if one becomes satisfied or taken over, the step can switch to it and cancel the other siblings.
- After one enchantment completes the next one is handled in order; once all are applied the finished item is set as the main result and delivered through the vanilla Delivery follow-up. An enchanter processes one main request at a time and queues later requests in arrival order.
- After a world save/reload the work state is rebuilt from MineColonies' persisted request tree (main request, current step, existing child requests and applied enchantment prefix) so in-progress orders can continue.
- Added `[coloniestrivia][enchant]` probe logs at every key stage and short Chinese chat broadcasts for single-player verification; these are to be removed together with the probes before release.
- Version bumped to 0.9.17.

## 0.9.16 — 2027-01-02

### 中文

- 启用“战场急救”研究门控：未完成该研究时，后勤面板不显示消耗品格位，服务端不接受新的消耗品配置，卫兵也不会携带、请求或使用治疗药水与回城卷轴；已有消耗品配置不再生效，并在下次保存时清理。
- 完成“战场急救”后消耗品格位恢复可用；武器、护甲与护盾的原有后勤规则不受该研究影响。
- 后勤错误提示新增“需要先完成‘战场急救’研究”。
- 版本提升到 0.9.16。

### English

- Enabled the Field First Aid research gate. Without that research the Logistics panel does not show the Consumables slot, the server rejects new consumable configuration, and guards neither carry, request nor use healing potions or Recall Scrolls. Existing consumable rules become inactive and are removed on the next save.
- Completing Field First Aid restores the Consumables slot. Existing weapon, armor and shield logistics rules are not affected by this research.
- Added the "Complete the Field First Aid research first" Logistics error message in Chinese and English.
- Version bumped to 0.9.16.

## 0.9.15 — 2027-01-02

### 中文

- 新增“回城卷轴”（`coloniestrivia:recall_scroll`），使用工作区提供的 16×16 图标。附魔师配方：3 张纸 + 1 颗末影珍珠 → 3 张回城卷轴。
- 回城卷轴已加入后勤面板的“消耗品”列表，每个卫兵最多携带 1 张；优先从工作建筑库存补充，不足时通过殖民地请求系统请求。
- 当卫兵生命值严格低于最大生命 20%（原版低血量撤离阈值）且其工作建筑启用了低血量撤退设置时，会自动消耗一张回城卷轴，传送到工作建筑附近的安全位置并进入原版恢复状态；每个低血量阶段只使用一次，生命恢复后才会重新触发。
- “战场急救”研究效果描述更新为“卫兵可以携带最多两瓶指定的治疗药水或一张回城卷轴”，英文同步更新。
- 修复高级药水因缺少酿造材料而无法推进的问题：当 II/I 级配方订单量足够一整批、但酿造材料（非基底输入，如荧石粉）不足时，会按缺少的数量向殖民地请求系统请求该材料（按物品去重），同时继续扫描下一等级配方。基底药水不在此处另行请求，由已有请求链与下一等级待酿造配方负责，避免重复触发一级药水生产导致溢出。
- 移除炼金师酿造调度器的调试探针日志；保留 0.9.14 的优先级、并发与取料修复。
- 版本提升到 0.9.15。

### English

- Added the Recall Scroll (`coloniestrivia:recall_scroll`) using the supplied 16×16 icon. Enchanter recipe: 3 paper + 1 ender pearl → 3 Recall Scrolls.
- The Recall Scroll is available in the Logistics "Consumables" slot; each guard carries at most one. Guards top up from their work building's stock first and request more through the colony request system when short.
- When a guard's health falls strictly below 20% of maximum (the vanilla low-health retreat threshold) and its work building has low-health retreat enabled, the guard consumes a Recall Scroll, teleports to a safe spot around its work building and enters the normal recovery state. A scroll is used at most once per low-health episode, re-arming after health recovers.
- Updated the "Field First Aid" effect description to "Allows guards to carry up to two configured healing potions or one Recall Scroll" (Chinese and English).
- Fixed higher-tier potion orders stalling when a brewing material is missing. When a tier-II or tier-I recipe has demand for a full batch but lacks a brewing material (a non-base input such as glowstone dust), the missing amount is requested from the colony request system (deduplicated per item) while the scan continues with the next tier. Base potions are not requested again here; the existing request chain and lower-tier queued recipes supply them, preventing duplicate lower-tier potion production.
- Removed the alchemist brewing scheduler's debug probes while keeping the 0.9.14 priority, concurrency and gathering fixes.
- Version bumped to 0.9.15.

## 0.9.14 — 2027-01-02

### 中文

- 将炼金师酿造流程重写为按产品等级优先的多配方并发调度器：扫描任务队列中的所有酿造请求，按药水效果等级从高到低寻找（II级药水 → I级药水 → 无效果的粗制/基础药水），同级按队列顺序。
- II级与I级订单只有在剩余订单达到一整批（一批最多 3 瓶）且工人/实验室中原料足够一次酿造时才开酿；如果最高级不满足就继续寻找下一级。最低级（如粗制成品）只要有订单需求，即使不足一整批或原料不足也会选它，缺料时创建原料请求；若缺的是下界疣且实验室有灵魂沙种植位，会触发原 AI 的下界疣收获（带冷却）。
- 酿造进行中时继续扫描其他可酿造的订单；只要未达到公民主属性上限（沿用 `Dexterity / 10 + 1` 与炼药台数限制），可以同时使用多台炼药台，而且不同配方可以混用并发。每批仍为最多 3 瓶。
- 完成品按产品等级优先取回并交付给对应订单；订单通过请求 token 解析，不再受队列头限制，任意位置的排队订单完成后都会正常移除并生成后续交付。
- 在制批次数量由炼药台内容推断（基础药水+原料或已完成的成品），不需额外持久化状态。如果一轮寻找没有可酿造的订单，则等待现有酿造完成或等待材料补给后重新寻找；只有没有任何酿造订单时才回退到原 AI，继续处理魔法药水等非酿造合成以及空闲时的下界疣/槲寄生收获。
- 修复初版 0.9.14 中调度 Mixin 未生效的问题：Mixin 目标 `EntityAIWorkAlchemist` 无法用 `@Shadow` 读取声明在父类上的字段，导致游戏启动时 Mixin 应用失败、实际运行原版 AI。现在通过在 `AbstractAISkeleton`、`AbstractEntityAIBasic`、`AbstractEntityAICrafting` 上声明的 accessor 读取这些字段。
- 新增低频探针日志（前缀 `[coloniestrivia][alchemist]`）：仅在调度决策、填充、取货、缺料请求发生变化时输出，用于确认调度器已激活并观察优先级选择。
- 最低级缺料请求改为按具体物品检查已有开放请求，避免被其他不相关的 `Stack` 请求阻挡。
- 修复并发上不去的问题：此前给原版取料状态设置 `needsCurrently` 时传入的是“还缺多少”，而原版第二参数表示“工人应持有的目标总量”。工人手里一旦已有部分原料，原版会立刻认为达标而不取料，导致反复重选同一订单、炼药台长时间不被填充。现在改为传入目标总量，工人在拿取后能正确补足，随后继续填充下一台炼药台。
- 探针增加取料目标、前往炼药台、填充被推迟（炼药台不再空/工人材料不足）等事件，便于确认并发是否正常。
- 版本提升到 0.9.14。

### English

- Rewrote alchemist brewing as a priority-based, mixed-recipe concurrent scheduler. It scans all queued brewing requests and searches by potion effect tier from high to low (tier-II potions, then tier-I potions, then effect-less base potions such as awkward), preserving queue order within a tier.
- Tier-II and tier-I orders are started only when a full order batch (at most three bottles) remains and the worker/hut has the materials for one batch; if the highest tier cannot start, the next tier is tried. The lowest tier is selected whenever it has any outstanding demand, even if that demand is less than a batch or materials are missing; missing materials are requested. If the missing ingredient is nether wart and the laboratory has soul-sand planting spots, the original nether wart harvest state is triggered with a cooldown.
- While batches are brewing the scheduler keeps searching for other startable orders. Up to the citizen attribute cap (the vanilla `Dexterity / 10 + 1` formula, bounded by the number of stands), several stands can run different recipes at the same time. Each batch is still at most three bottles.
- Completed outputs are retrieved highest product tier first and delivered to the matching request. Requests are resolved by token, not restricted to the queue head, so any queued order can finish and be removed normally with its follow-up deliveries.
- In-flight batches are inferred from stand contents (base potions plus ingredient, or completed output); no additional persistent state is needed. If a search round finds no brewable order, the alchemist waits for a brew to finish or for material deliveries and searches again. Only when no brewing orders remain does the original AI run again for non-brewing crafts such as magic potion and for its idle nether wart / mistletoe harvesting.
- Fixed the scheduling mixin not applying in the first 0.9.14 build: the mixin targeting `EntityAIWorkAlchemist` could not `@Shadow` fields declared on its superclasses, so Mixin application failed at startup and the vanilla AI ran instead. The fields are now accessed through accessors declared on `AbstractAISkeleton`, `AbstractEntityAIBasic` and `AbstractEntityAICrafting`.
- Added low-frequency probe logging (prefix `[coloniestrivia][alchemist]`), emitted only when the scheduling decision, filling, retrieval or a missing-material request changes, to confirm the scheduler is active and to observe priority selection.
- Missing-material requests for the lowest tier now check for an existing open request of the same item, so an unrelated open `Stack` request no longer blocks them.
- Fixed concurrency stalling: `needsCurrently` was given the remaining shortfall, but its integer is the total the worker should hold. A worker already carrying part of an input was therefore treated as stocked, the same order kept being selected without taking materials, and the next stand was never filled. It now receives the target total, so the worker tops up the input and proceeds to fill the next stand.
- Extended the probes with gathering targets, walking to a stand, and deferred-fill reasons (stand no longer empty, worker short of an input) to confirm concurrent operation.
- Version bumped to 0.9.14.

## 0.9.13 — 2027-01-02

### 中文

- 新增炼金师并发酿造 Mixin：在保持原版“一批最多 3 瓶”的基础上，把任务队列中连续的同配方请求作为滚动窗口并行处理。并发批次数同时受公民主属性上限（沿用 MineColonies 的 `Dexterity / 10 + 1` 与炼药台数量限制，例如 Dexterity 24 最多 3 台、38 最多 4 台）、队列剩余批次数和当前材料可用量限制。
- 修正“队列里都是单批请求时只开一台”的问题：原 AI 按当前队首请求的 1 批（3 瓶）规划材料，所以只会开一台；现在会为连续同配方的后续排队请求一并准备材料并在多台炼药台同时酿造。
- 取货改为逐批交付：每取出一台炼药台的成品就交付给队首请求，达到该请求所需数量后调用 `finishRequest(true)` 自动推进队列，下一笔同配方请求立即接续；只有配方切换或队列耗尽时才结束本轮。完成度由请求的真实交付记录计算，重载后也能从队列恢复。
- 并发填充不再沿用原版按 3 倍数量检查原料的公式：药水按窗口剩余批次补足 3 瓶，原料按待加料炼药台数量从库存补给；材料暂时不足时降低并发等待补给，而不是误取消请求。燃料补充、加速和经验统计保持原有机制。
- 版本提升到 0.9.13。

### English

- Added a concurrent brewing mixin for the alchemist. The vanilla cap of three bottles per batch is unchanged, but consecutive queued requests for the same recipe now form a rolling window and are brewed in parallel. The number of concurrent batches is limited by the citizen attribute cap (MineColonies' `Dexterity / 10 + 1`, bounded by the number of stands; e.g. Dexterity 24 allows 3 stands and 38 allows 4), the remaining queued batches and the materials currently available.
- Fixed the "only one stand with a queue of single-batch requests" problem: the vanilla AI planned materials for only the head request's one batch, so it could only open one stand. The mixin now prepares materials for consecutive same-recipe queued requests and keeps multiple stands brewing.
- Retrieval now delivers one completed batch at a time to the head request. When that request has received its required amount, `finishRequest(true)` advances the queue normally and the next same-recipe request continues immediately; the run ends only when the recipe changes or the queue is exhausted. Progress is derived from the request's real deliveries, so it survives a reload.
- The concurrent filling path no longer uses the vanilla ingredient check that could ask for three times as many ingredients. Potion bottles are filled to the rolling window's planned batch count, and ingredients are gathered according to the number of stands waiting for them. Temporary material shortages lower concurrency while supplies arrive instead of cancelling requests. Fuel handling, brewing acceleration and experience tracking stay as before.
- Version bumped to 0.9.13.

## 0.9.12 — 2027-01-02

### 中文

- 修复炼金师炼药台列表重复登记：MineColonies 在建筑施工、升级时会对同一蓝图的炼药台重复调用 `BuildingAlchemist.registerBlockPosition`，读档时也原样载入保存的列表。新增 Mixin `BuildingAlchemistBrewingStandDedupeMixin`，在建筑登记后、反序列化后以及 `getAllBrewingStandPositions()` 返回时按原顺序去重。
- 修复炼金师“只放两瓶药水/水瓶后卡住”：重复的炼药台条目会让 `getExtendedCount()` 将架上已有的水瓶/药水按重复次数放大，`fillUpBrewingStand()` 算出的 `targetCount` 很快小于等于 0，于是跳过补满第三个药水槽；同时 `checkIfAbleToSmelt()` 反复选中同一台未放满的炼药台，形成原地循环。去重后药水与原料计数、正在工作的炼药台计数、加速次数和烈焰粉请求量都会按真实的炼药台数量计算，可正常补齐第 3 瓶并开始酿造，也能按技能上限使用多台炼药台。
- 保留 MineColonies“只登记蓝图炼药台”的设计，不增加对玩家手动放置炼药台的识别。
- 版本提升到 0.9.12。

### English

- Fixed duplicate alchemist brewing-stand registrations: MineColonies calls `BuildingAlchemist.registerBlockPosition` for the same blueprint brewing stands on every construction/upgrade pass and loads the saved list verbatim. A new mixin, `BuildingAlchemistBrewingStandDedupeMixin`, removes duplicate positions in original order after registration, after deserialization, and when `getAllBrewingStandPositions()` returns the list.
- Fixed the alchemist stalling after placing two potion/water bottles: duplicate entries made `getExtendedCount()` multiply the bottles already on the stands, so `fillUpBrewingStand()` computed `targetCount <= 0` and skipped the third potion slot; `checkIfAbleToSmelt()` then repeatedly selected the same partially filled stand. After deduplication, potion/ingredient counts, bubbling-stand counts, brewing acceleration and blaze-powder requests use the real stand count, allowing the third bottle and ingredient to be added and multiple stands to be used up to the skill limit.
- Kept MineColonies' blueprint-only registration design; manually placed brewing stands are still not discovered.
- Version bumped to 0.9.12.

## 0.9.11 — 2027-01-02

### 中文

- 新增研究节点“战场急救”：父节点“制式盔甲”，前置建筑 5 级炼金实验室，研究花费 64 `minecraft:nether_wart` 与 16 `minecraft:glass_bottle`。描述为“压住这里！绑住那里！”，效果描述为“使卫兵可以携带最多两瓶指定治疗药水”。对应的后勤携带药水功能此前已经存在；本节点暂不加入解锁检查（门控未启用）。
- 新增研究节点“宵禁”：父节点“警钟”，前置建筑 3 级门房，研究花费 16 `minecraft:clock`。描述为“对夜猫子很不友好。”，效果描述为“必要时保持大门关闭”。
- “宵禁”研究完成后立即生效：在殖民地白天工作时段结束后，服务端每个殖民地 tick 检查该殖民地认领区块内已开放的大门，并将其关闭。大门位置通过扫描已加载认领区块的方块段调色板发现并缓存，普通方块放置/破坏时令所在区块失效重扫，每 10 秒重建一次缓存；不会为检查大门而加载未加载区块。
- 版本提升到 0.9.11。

### English

- Added the Field First Aid research node: parent Standardized Armor, requires an Alchemist building at level 5, costs 64 `minecraft:nether_wart` and 16 `minecraft:glass_bottle`. Subtitle: "Apply pressure here! Bandage that!" Effect text: "Allows guards to carry up to two configured healing potions". The Logistics guard-potion feature already exists; this node is not wired into an unlock check yet (gate disabled).
- Added the Curfew research node: parent Alarm Bell, requires a Gatehouse at level 3, costs 16 `minecraft:clock`. Subtitle: "Not great for night owls." Effect text: "Keeps the colony gates closed when necessary".
- Curfew takes effect immediately once researched: after the colony's daytime working period ends, the server checks gates in that colony's claimed chunks every colony tick and closes any open gate. Gate positions are discovered by scanning the block-section palettes of loaded claimed chunks and cached per colony; normal block placement/removal invalidates the affected chunk for rescanning, and the cache is rebuilt every 10 seconds. Unloaded chunks are never loaded just to check gates.
- Version bumped to 0.9.11.

## 0.9.10 — 2027-01-01

### 中文

- 防卫-部署-编队详情页面的卫兵条目旁新增鼠标悬停绿色 `→` 按钮：悬停条目时显示，点击后在 MineColonies 中打开对应公民 GUI。编队状态同步新增殖民地、公民 ID 和维度，客户端据此定位公民。
- 防卫-部署模式下，“选择：建筑”且“公民：开”时也显示卫兵实体，但仍不能选中；“公民：关”时不显示非选中卫兵。部署模式中未选中的公民图标保持可见但被半透明遮罩压暗，仅所选建筑的卫兵和袭击者在遮罩上方高亮。
- 记录部署模式“选择：建筑/卫兵”和征召模式“模式：补缺/整编”的玩家选择，写入客户端 `coloniestrivia-filters.properties`（键 `deployGuardSelection`、`recruitFillOnly`），下次进入对应模式时保持上次退出时的状态；不再在进入或退出模式时重置这两项。
- 版本提升到 0.9.10。

### English

- Formation detail rows on the Defense → Deploy page now show a green `→` button on hover: hovering a guard row reveals it, and clicking opens that citizen's GUI in MineColonies. Formation state sync now carries colony id, citizen id and dimension so the client can locate the citizen.
- In deploy mode, guard entities are shown when "Select: Building" is active as long as the citizen toggle is on, but they cannot be selected; with citizens off, non-selected guards stay hidden. Unselected citizen icons remain visible but dimmed under the translucent planner mask, while guards of the selected buildings and raiders are redrawn above the mask.
- The deploy "Select: Building/Guards" and recruit "Mode: Fill/Reorganize" choices are persisted to the client `coloniestrivia-filters.properties` file (keys `deployGuardSelection` and `recruitFillOnly`), so the next visit to each mode keeps the last state instead of resetting on mode entry or exit.
- Version bumped to 0.9.10.

## 0.9.9 — 2027-01-01

### 中文

- 修复部署模式下“太远”提示在地图远处误报：真正原因是 `ColonyView.isCoordInColony`（以及服务端的 `Colony.isCoordInColony`）通过 `Level.getChunkAt(pos)` 读取区块的殖民地归属；约 220 格处客户端区块未加载，即使移除 `hasChunk` 检查也会判为不在殖民地。客户端与服务端现都改用 MineColonies 已同步的 `IColonyManager.getClaimData(维度, ChunkPos)` 和 `getOwningColony()` 按区块坐标直接判定归属，不读取或加载区块，客户端也不再依赖 `IBuildingView` 做范围校验。只有点击位置不属于任一已选殖民地时才提示“太远”。
- 移动、坚守、手动巡逻命令的服务端处理在权限和领地校验通过后，对服务端未加载的目标区块按需调用现有临时区块票据（目标周围 3×3 区块、10 分钟，与现有远程访问机制一致），随后计算地表高度。目标区块已加载时不做任何额外加载；无权限或目标在殖民地外时也不会触发加载，不增加轮询或常驻加载。
- 版本仍为 0.9.9（同版本重新发布）。

### English

- Fixed the deploy-mode "Too far" notice appearing at long map distances. The real cause was that `ColonyView.isCoordInColony` (and server-side `Colony.isCoordInColony`) read chunk ownership through `Level.getChunkAt(pos)`. At around 220 blocks the client chunk is not loaded, so even with the `hasChunk` check removed the target was still treated as outside the colony. Client and server now use MineColonies' synchronised `IColonyManager.getClaimData(dimension, ChunkPos)` and `getOwningColony()` to check ownership by chunk coordinates without reading or loading chunks; the client also no longer relies on `IBuildingView` for the range check. "Too far" is shown only when the clicked point is outside every selected colony.
- Server handling for Move, Hold and manual Patrol still checks permission and ownership first, then, only if the target chunk is not loaded on the server, uses the existing temporary chunk ticket around the target (3×3 chunks, 10 minutes, matching the existing remote-access mechanism) before resolving surface height. Already loaded targets do no extra loading; unauthorized requests and targets outside the colony never trigger loading. No polling or permanent loading is added.
- Version remains 0.9.9 (republished under the same version).

## 0.9.8 — 2027-01-01

### 中文

- 兼容修复 Somnia Awoken: Community Edition 3.5.0 的清醒药水酿造配方忽略药水组件的问题。Somnia 用 `Ingredient.of(ItemStack...)` 包装夜视药水，而 1.21.1 的普通 `Ingredient` 只比较物品 ID，导致任意药水都能作为清醒药水材料，并遮住了原版治疗药水配方（治疗药水无法正常打开/匹配）。
- 安装 Somnia 时，本模组现在会取消它的 6 条自定义酿造注册，改用按 `Potion` Holder 精确匹配的原版 `addMix` 重新注册：夜视药水/长时夜视药水 + 闪光西瓜片 → 清醒/长时清醒药水，夜视药水 + 烈焰粉 → 强效清醒药水，以及清醒类药水 + 发酵蜘蛛眼 → 对应的三种失眠药水。治疗药水与强效治疗药水恢复原版配方。
- 未安装 Somnia 时不加载此兼容 Mixin。
- 版本提升到 0.9.8。

### English

- Compatibility fix for Somnia Awoken: Community Edition 3.5.0 ignoring potion components in its Awakening brewing recipes. Somnia wrapped Night Vision in `Ingredient.of(ItemStack...)`, but a normal 1.21.1 `Ingredient` only compares item ids. Any potion could therefore be used as the Awakening input, and the custom recipe shadowed the vanilla Healing Potion recipe.
- When Somnia is installed, the mod now cancels its six custom brewing registrations and re-registers exact Potion-holder mixes with vanilla `addMix`: Night Vision / Long Night Vision + Glistering Melon Slice to Awakening / Long Awakening, Night Vision + Blaze Powder to Strong Awakening, and the three Awakening variants + Fermented Spider Eye to the corresponding Insomnia potions. Healing and Strong Healing use their vanilla recipes again.
- The compatibility Mixin is only applied when Somnia is installed.
- Version bumped to 0.9.8.

## 0.9.7 — 2027-01-01

### 中文

- 未完成“兵种配比”研究时，征召模式中点击“自动”按钮现在仍会把所选建筑的雇佣模式设为自动，只阻止进入配比页面；提示 Tooltip 改为“研究‘兵种配比’以解锁进一步功能”。完成研究后点击“自动”仍打开配比页。
- 版本提升到 0.9.7。

### English

- When the Troop Composition research is incomplete, clicking "Auto" in Recruit mode now still sets the selected buildings' hiring mode to Auto while blocking the composition page. The tooltip now reads "Research \"Troop Composition\" to unlock further features". With the research complete, clicking "Auto" still opens the composition page.
- Version bumped to 0.9.7.

## 0.9.6 — 2027-01-01

### 中文

- 配比建筑的 Tooltip 职业行缩进从 2 个空格改为 1 个空格，与其他建筑 Tooltip 的职业/工人行一致。
- 启用“兵种配比”研究门控：未完成 `coloniestrivia:administration/troop_composition` 研究的殖民地不能打开配比页，服务端也拒绝读取、预览和保存；配比的自动补员规则、地图标记/Tooltip 与征召拖动筛选暂不生效。已有配比数据保留，完成研究后恢复生效。客户端点击时会给出“需要研究‘兵种配比’”提示。
- 将后勤面板的“消耗品”项移到部位列表最底部。
- 修复后勤药水请求只按 `minecraft:potion` 物品 ID 匹配、忽略药水组件的问题：MineColonies 的 `Stack` 请求现在同时启用 `matchDamage` 和 `matchNBT`，强效治疗药水不再显示或匹配成水瓶。升级后会自动取消 0.9.5 生成的、`matchNBT=false` 的药水请求并按所选药水重新请求；已错误交付到库存中的水瓶不会自动删除。
- 版本提升到 0.9.6。

### English

- Reduced the profession-line indentation in saved composition tooltips from two spaces to one, matching other buildings' tooltips.
- Enabled the Troop Composition research gate: colonies without `coloniestrivia:administration/troop_composition` cannot open the composition page, and the server rejects load/preview/save requests. Automatic composition hiring, map markers/tooltips and recruit drag filtering stay inactive until the research is complete; existing composition data is preserved and becomes active again afterward. The client shows a "Requires the Troop Composition research" notice when the button is clicked.
- Moved the Logistics "Consumables" entry to the bottom of the slot list.
- Fixed potion requests matching only the `minecraft:potion` item id while ignoring potion components: the MineColonies `Stack` request now sets both `matchDamage` and `matchNBT`, so Strong Healing Potions are no longer shown or matched as water bottles. On upgrade, 0.9.5 potion requests created with `matchNBT=false` are cancelled and re-created for the configured potion; water bottles already delivered to stock are not removed automatically.
- Version bumped to 0.9.6.

## 0.9.5 — 2027-01-01

### 中文

- 兵种配比冲突确认弹窗的宽度改为与中间菜单一致的动态宽度，文本精简为居中的两行：“有 X 名卫兵的职业与本次分配不符 / 是否将他们解雇？”。
- 已保存配比的建筑地图 Tooltip 精简为建筑名，以及每个具体职业一行 `职业 现有/计划`；含自动岗位时最后显示 `自动 现有/计划`。其他通用 Tooltip 行在这类建筑上不再显示。
- 后勤新增“消耗品”部位，可选治疗药水、强效治疗药水、再生药水、强效再生药水（共 4 个带药水组件的物品，按配比作用域保存）。配置后卫兵默认在背包中保持 2 瓶：先从建筑库存取用，不足时通过殖民地请求系统补货；生命值严格低于 50% 且未在饮用时饮用一瓶。再生类药水在已有再生效果时不重复饮用。
- 卫兵饮用期间暂停其 MineColonies AI，避免盾牌、弓等原生物品使用打断饮用；完成后恢复原主手武器并施加药水效果。EpicColonies 公民的药水饮用动画改为其已注册的 `LivingMotions.DRINK`（`BIPED_DRINK`），其他物品使用保持 `USE`；未安装 EpicColonies 时使用原版 `UseAnim.DRINK`。
- 新增 OP 调试命令 `/coloniestrivia debug drink`：让准心指向的存活实体获得并完成饮用一瓶 I 级再生药水，然后恢复原主手并清理临时药水。
- 版本提升到 0.9.5。

### English

- The troop composition conflict dialog now uses the dynamic width of the middle menu. Its text is reduced to two centered lines: "There are X guards whose profession does not match this assignment / Dismiss them?".
- Saved-composition building tooltips are reduced to the building name and one `profession current/planned` line per concrete profession, plus an `Auto current/planned` line when Auto slots exist. Generic tooltip lines are no longer shown for these buildings.
- Logistics now has a Consumables slot offering Potion of Healing, Potion of Strong Healing, Potion of Regeneration and Potion of Strong Regeneration (four potion-component item variants, stored per building-type/job scope). Guards keep two bottles in their inventory, pulling from building stock first and requesting from the colony request system when short, and drink one when strictly below 50% health and not already drinking. Regeneration potions are skipped while a regeneration effect is already active.
- While drinking, the guard's MineColonies AI is paused so shields, bows and other native item uses cannot interrupt it. The original main-hand weapon is restored and the potion effect applied on completion. Epic Colonies citizens use the already-registered `LivingMotions.DRINK` motion (`BIPED_DRINK`) for potion drinking; other item uses keep `USE`. Without Epic Colonies the vanilla `UseAnim.DRINK` is used.
- Added the OP debug command `/coloniestrivia debug drink`: the living entity under the crosshair receives and completes a Potion of Regeneration, after which its original main-hand item is restored and the temporary potion is cleaned up.
- Version bumped to 0.9.5.

## 0.9.4 — 2027-01-01

### 中文

- 兵种配比页下拉选项列表的弹出菜单左侧增加 20 像素缩进，不再遮住左侧建筑图标。
- 新增保存前的冲突检查与二次确认：
  - 点击确认后，服务器先按候选配比检查现有卫兵。具体岗位按职业最多保留计划数量；AUTO 岗位可继续保留其他允许职业的卫兵；无法纳入配比的卫兵计为冲突（职业不在方案内、超过计划数量或超出当前岗位容量）。
  - 存在冲突时显示“解雇与本次分配方式冲突的卫兵？”。选“是”会解除这些卫兵的卫兵职业（变为无业公民），随后按配比补员；选“否”保留现有卫兵并保存配比，只填补空缺岗位。没有冲突时直接保存，不显示二次确认。
  - 此前不会自动解雇任何卫兵，只补充空缺。
- 已保存配比的同步与显示：
  - 玩家登录或保存配比后，服务器将配比同步到客户端缓存；服务器启动时已在线的玩家也会同步。
  - 已设置配比的建筑，其地图图标、征召右侧建筑列表图标和建筑选择弹窗图标叠加工作区提供的 16×16 marker 纹理（工作区实际文件名为 `auto-marker.png`）。
  - 地图 Tooltip 增加“兵种配比：”以及每种已分配职业一行（另含自动岗位数量）。
  - 征召模式下拖动公民到已设置配比的建筑时，职业选择只显示具体配比中仍有缺额的职业；选择“自动”的岗位不产生具体职业缺额，仍留给原生自动雇佣。
- 版本提升到 0.9.4。

### English

- The dropdown option list on the Troop Composition page is now indented 20 px on the left so it no longer covers the building icon.
- Added a conflict check and second confirmation before saving:
  - After Confirm, the server checks the current guards against the proposed composition. Specific job slots keep up to the planned number of matching guards; AUTO slots may keep further allowed guards; any guard that cannot fit into the plan counts as a conflict (job not in the plan, more than the planned count, or above the current slot capacity).
  - When conflicts exist, a dialog asks "Dismiss guards that conflict with this assignment?". Yes releases those guards from their guard job (they become unemployed), after which vacancies are filled according to the composition; No keeps the existing guards and saves the composition so it only fills vacancies. With no conflicts the page saves directly without the second prompt.
  - Previously the mod never dismissed guards automatically and only filled vacancies.
- Sync and display of saved compositions:
  - The server sends saved compositions to client caches on player login and after a save, and also to players already online when the server starts.
  - Buildings with a saved composition display the workspace 16x16 marker texture over their map icon, their Recruit right-list icon and their building-picker icon (the actual workspace file is `auto-marker.png`).
  - The map tooltip now includes a "Troop composition:" section with one line per planned profession plus the Auto slot count.
  - In Recruit mode, dragging a citizen onto a building with a saved composition shows only professions that still have a specific deficit in the plan. Auto slots do not create a profession deficit and remain reserved for native automatic hiring.
- Version bumped to 0.9.4.

## 0.9.3 — 2027-01-01

### 中文

- 修正征召模式“整编”过滤：现在显示所有设有卫兵岗位的建筑（兵营塔、哨塔、门房、马厩），无论当前是否有人上岗、是否满员；仍排除靶场、战斗学院和兵营等训练或非卫兵岗位建筑。“补缺”规则不变。
- 修正各模式同屏菜单的高度：左侧“可用公民”等列表的 18 像素行高按整行取整后，最大高度比共享上限少最多 17 像素。列表需要滚动时，面板高度现在直接采用共享最大高度，与中间和右侧面板一致；内容不足时仍按内容高度显示。
- 版本提升到 0.9.3。

### English

- Fixed the Recruit "Reorganize" filter: it now shows every building with guard job slots (Barracks Tower, Guard Tower, Gatehouse and Stable), regardless of current staffing or whether the building is full. Archery, Combat Academy and Barracks (training or non-guard-slot buildings) remain excluded. "Fill" is unchanged.
- Fixed same-screen menu heights: the left "available citizens" and similar lists use 18 px rows, so rounding to whole rows could leave their maximum height up to 17 px below the shared limit. When the list needs to scroll, the panel height now uses the shared maximum directly, matching the middle and right panels. Shorter content still uses its natural height.
- Version bumped to 0.9.3.

## 0.9.2 — 2027-01-01

### 中文

- 兵种配比中间菜单的宽度现在填满征召模式左右菜单之间的剩余空间：左缘紧接左侧菜单，右缘始终停在右侧菜单左侧（各留 6 像素间隔）；右侧菜单变宽时中间菜单自动变窄，不再与右侧菜单重合。
- 建筑类型分组继续用建筑图标表示；每个类型的岗位下拉框改为纵向排列，每个下拉框占满中间菜单内容区宽度（仅扣除滚动条）。列表内容超过可用高度时显示滚动条，可用鼠标滚轮或拖动滚动条滚动。
- 中间菜单过窄时，阈值区和“雇佣学徒”会自动换行以保持完整标签和顺序；宽度足够时仍保持“近战组 [输入框] 远程组 [输入框] 德鲁伊 [输入框] [复选框] 雇佣学徒”的单行格式。
- 统一同屏菜单的最大高度为规划器右侧建筑菜单的最大高度（包含顶部按钮栏、内边距和整行取整）：适用于右侧建筑菜单、左侧建筑/编队菜单、后勤三栏、兵种配比中栏及库存日报面板；小型弹窗（建筑选择、编队管理等）不在调整范围。
- 版本提升到 0.9.2。

### English

- The Troop Composition middle menu now fills the remaining horizontal space between Recruit's left and right menus: its left edge follows the left menu and its right edge always stops before the right menu (6 px gaps). When the right menu grows wider, the middle menu narrows automatically instead of overlapping it.
- Building-type groups keep their building icon. Each type's job dropdowns are now stacked vertically, with every dropdown filling the middle menu's content width (except for the scrollbar). When the groups exceed the available height, a scrollbar appears and the list can be scrolled by wheel or by dragging the scrollbar.
- When the middle menu is very narrow, the thresholds row and the Hire trainees option wrap automatically so their labels and order stay intact; at wider sizes they keep the specified single-line format.
- The maximum height of same-screen menus is now unified to the planner's right-hand building menu maximum (including its top button bar, padding and whole-row rounding). This applies to the right building menu, the left building/formation menus, all three Logistics columns, the Troop Composition middle menu and the stock report panel. Small popups (hut picker, formation dialogs, etc.) are unchanged.
- Version bumped to 0.9.2.

## 0.9.1 — 2026-12-31

### 中文

- 征召子模式：
  - 右上角的“装饰：开/关”按钮在征召模式下替换为“模式：补缺/整编”按钮；其它模式下仍是装饰开关。
  - 补缺：建筑图标过滤保持原来的规则，即有招募空缺的军事建筑以及已建成的训练建筑。
  - 整编：显示所有实际雇佣了至少一名卫兵的建筑，包括已经满员而没有空缺的建筑；靶场、战斗学院等训练建筑不显示。进入征召模式时默认为补缺。
  - 切换补缺/整编会关闭已打开的兵种配比页面，避免旧的选择范围继续生效。
- 兵种配比页面：
  - 改为与后勤子模式中间栏同宽同高，位于征召模式左右两侧菜单之间，不再使用覆盖全屏的居中弹窗。
  - 阈值区域改为：第一行“主属性阈值”，第二行依次为“近战组 [输入框] 远程组 [输入框] 德鲁伊 [输入框] [复选框] 雇佣学徒”。
  - 三个输入框的悬停提示分别为：选择骑士、首领侍卫、骑兵需要的最低适应力值；选择弓箭手、神射手需要的最低敏捷值；选择德鲁伊需要的最低魔力值。
  - 下方列表取消“建筑”和“岗位1、岗位2……”表头，改为每种建筑类型一行，并以建筑图标代替建筑名称。
  - 同一类型的所有选中建筑共用一行设置；在其中修改任意岗位会覆盖选择范围内该类型的所有建筑。若这些建筑原先的配置不同，页面显示该类型中第一栋有已保存规则的建筑的配置。
- 版本提升到 0.9.1。

### English

- Recruit sub-mode:
  - The top-right "Decor: On/Off" button is replaced by a "Mode: Fill/Reorganize" button in Recruit mode; other modes keep the decoration toggle.
  - Fill keeps the existing map icon filter: military buildings with vacancies and completed training buildings.
  - Reorganize shows every building that actually employs at least one guard, including full buildings without vacancies; training buildings such as Archery and the Combat Academy are hidden. Fill is the default when entering Recruit mode.
  - Switching between Fill and Reorganize closes an open Troop Composition page so that the old selection scope is no longer used.
- Troop Composition page:
  - Now uses the Logistics sub-mode center column's width and height and sits between Recruit's left and right menus instead of being a full-screen centered dialog.
  - The thresholds section now has "Primary skill thresholds" on the first line and "Melee [input] Ranged [input] Druid [input] [checkbox] Hire trainees" on the second.
  - Hovering the three inputs shows the minimum primary skill needed to choose the corresponding jobs: Adaptability for Knight, Huscarl and Cavalry; Agility for Archer and Marksman; Mana for Druid.
  - The "Building" and "Slot 1, Slot 2, ..." header is removed. Each building type now has one row identified by its building icon instead of its name.
  - All selected buildings of the same type share one row; editing a slot applies to every selected building of that type. If their previous rules differed, the row shows the configuration of the first building of that type with saved rules.
- Version bumped to 0.9.1.

## 0.9.0 — 2026-12-31

### 中文

- 后勤：骑士的后勤主手规则现将 Epic Fight 武器类别为 `TRIDENT` 且非双手的物品纳入可选范围；覆盖原版三叉戟，以及 `lets_forge_bronze_and_iron` 的青铜/铁 Fascina、青铜/铁 Pilum。原有的剑类判定保持不变，其他职业规则不变，首领侍卫仍不接受这些三叉戟类武器。
- 新增研究节点“兵种配比”：
  - 副标题：`我要重新集结部队！`；效果：`设置殖民地的兵种构成`。
  - 父节点：“征兵制”；研究等级 5；前置：5 级靶场；费用：16 个雕刻南瓜、16 个干草块。
  - 请求中的 `carved_pumplin` 拼写已按真实物品 ID 修正为 `minecraft:carved_pumpkin`。
  - 研究门控暂不启用：研究节点与效果已经存在，但当前不会阻止使用配比页面或自动补员。
- 征召模式顶部的“自动”按钮不再直接批量设置雇佣模式，改为打开居中的兵种配比页面；其他模式与按钮行为不变。
- 兵种配比页面：
  - 只列出当前选中且拥有卫兵岗位的建筑，可来自多个殖民地：兵营塔、哨塔、门房和马厩；不列出靶场、战斗学院或兵营。
  - 每栋建筑按最高等级的容量固定显示岗位数：兵营塔 5、哨塔 1、门房 2、马厩 5（仅骑兵，不含马厩管理员）。每个岗位可选该建筑允许的卫兵职业或“自动”。
  - 当前等级容量不足时，只启用按顺序靠前的岗位；其余设置仍会保存，待升级后生效。
  - 页面共用三个最低主属性阈值和一个“雇佣学徒”复选框，确认后应用到当前列出的全部建筑：
    - 骑士组（骑士、首领侍卫、骑兵）最低适应力；
    - 弓箭手组（弓箭手、神射手）最低敏捷；
    - 德鲁伊组（德鲁伊）最低魔力。
  - 在该页保存时，模组会把建筑卫兵模块的雇佣模式设为 AUTO，并按复选框同步 MineColonies 的 HIRE_TRAINEE。选择“自动”的岗位留给原生自动雇佣；具体岗位由模组补员。混合配置时具体岗位优先补齐并保留所需名额，剩余名额才可由原生招募填充。
  - 具体岗位补员只填补空缺，不改动已在岗卫兵；满员时即使存在职业错配，也不会主动解雇或转岗。
  - 候选规则：
    - 无业成年公民和学生可进入任意具体卫兵岗位；
    - 骑士学徒只能转入骑士组的骑士、首领侍卫、骑兵；弓箭手学徒只能转入弓箭手组的弓箭手、神射手；德鲁伊没有对应学徒；学徒不得跨组；
    - 学徒仅在建筑实际启用 HIRE_TRAINEE 时纳入候选，学生和无业公民不受此限；
    - 按目标岗位组的主属性等级从高到低选取达到阈值的候选。
  - 规则按建筑、按殖民地保存在存档根目录的 `coloniestrivia-troop-composition.json`，服务器启动时加载；管理需要殖民地成员身份和 ACCESS_HUTS 权限。跨殖民地选择时按殖民地分别读取与保存。
- 版本提升到 0.9.0。

### English

- Logistics: the knight's logistics main-hand rule now accepts items whose Epic Fight weapon category is `TRIDENT` and which are not two-handed. This covers the vanilla trident and the bronze/iron Fascina and bronze/iron Pilum from `lets_forge_bronze_and_iron`. The existing sword check is unchanged, other jobs' rules are unchanged, and the huscarl still does not accept these trident-category weapons.
- Added the "Troop Composition" research node:
  - Subtitle: `I want to regroup the troops!`; effect: `Set the colony's troop composition`.
  - Parent: Conscription; research level 5; requirement: a level 5 Archery; cost: 16 carved pumpkins and 16 hay bales.
  - The requested `carved_pumplin` spelling was corrected to the real item ID `minecraft:carved_pumpkin`.
  - Research gating is disabled for now: the node and effect exist, but they do not yet block the composition page or automatic replenishment.
- The AUTO button at the top of Recruit mode no longer applies a hiring mode directly in bulk. It opens the centered Troop Composition page; all other modes and buttons keep their existing behavior.
- Troop Composition page:
  - Lists only the currently selected buildings that have guard slots, across colonies if applicable: Barracks Towers, Guard Towers, Gatehouses and Stables. Archery buildings, Combat Academies and Barracks are not listed.
  - Each building shows a fixed number of slots for its maximum-level capacity: Barracks Tower 5, Guard Tower 1, Gatehouse 2, Stable 5 (cavalry only, excluding the stablehand). Each slot can be set to an allowed guard job for that building or to Auto.
  - When the current level provides fewer slots, only the leading slots are active; the remaining settings are saved and take effect after an upgrade.
  - One shared set of three minimum primary-skill thresholds and one "Hire trainees" checkbox apply to every listed building on Confirm:
    - Knight group (knight, huscarl, cavalry): minimum Adaptability;
    - Archer group (archer, marksman): minimum Agility;
    - Druid group (druid): minimum Mana.
  - Saving the page sets the building guard modules' hiring mode to AUTO and synchronizes MineColonies' HIRE_TRAINEE with the checkbox. Auto slots are left to native automatic hiring; specific slots are maintained by this mod. With mixed settings, specific slots are filled first and their places are reserved before remaining places may be filled by native hiring.
  - Specific-slot replenishment only fills vacancies and never changes an already employed guard. When the building is full, mismatched jobs are not dismissed or transferred.
  - Candidate rules:
    - Unemployed adult citizens and students are eligible for any specific guard job;
    - A knight trainee may only move to the knight group's knight, huscarl or cavalry; an archer trainee may only move to the archer group's archer or marksman; there is no druid trainee; trainees may not cross groups;
    - Trainees are eligible only while the building's actual HIRE_TRAINEE setting is enabled; students and unemployed citizens are not restricted by it;
    - Candidates meeting the threshold are chosen by highest primary-skill level for the target slot's group.
  - Rules are stored per building and per colony in `coloniestrivia-troop-composition.json` at the world root and loaded on server start. Managing them requires colony membership and ACCESS_HUTS. When selections span colonies, each colony is loaded and saved separately.
- Version bumped to 0.9.0.

## 0.8.2 — 2026-12-31

### 中文

- 移除“同仇敌忾”的日志探针代码及相关导入；研究门控保持启用。
- 启用“精锐斥候”研究门控：卫兵必须同时满足主属性至少 20、所属殖民地已完成“精锐斥候”研究，才会使用增强索敌。
- 调整“精锐斥候”的隔门检索：
  - 只有当普通视线被门或大门挡住并依靠门类透明效果才能看到目标时，才只检索卫兵水平距离 16 格、垂直高度差 8 格范围内的目标。
  - 无遮挡的普通视线（包括打开的门）仍使用原来的倍增搜索盒。
- 大门遇袭召唤的范围收缩：
  - 仅由突袭者的破门 AI 触发；移除玩家攻击/拆除与箭矢/三叉戟命中的触发。
  - 只召集被攻击殖民地自己的、距大门 50 格内的卫兵。
  - 同时屏蔽 MineColonies 原生破门 AI 内未受研究门控的临时巡逻点召唤，避免绕过“警钟”研究。
- 新增研究节点“警钟”：
  - 描述：`敲响任何会响的东西！`
  - 效果描述：`在大门遭到攻击时，召集卫兵抵抗`
  - 父节点：“战争艺术”；研究等级 4；前置建筑：2 级门房；费用：4 个钟。
  - 门控立即启用：未完成该研究时突袭者破门不会触发召集；完成后破门才会召集本殖民地卫兵。
- 版本提升到 0.8.2。

### English

- Removed the Shared Enmity log probe and its import; the research gate remains enabled.
- Enabled the Elite Scouts research gate: a guard needs both a guard-job primary skill of at least 20 and a completed Elite Scouts research in its colony to use enhanced target acquisition.
- Refined Elite Scouts' door-assisted search:
  - Only when the normal line of sight is blocked by a door/gate and the target is visible solely because of door transparency, the guard searches only targets within 16 blocks horizontal distance and 8 blocks vertical distance.
  - Clear lines of sight, including through open doors, keep the existing doubled search box.
- Narrowed the gate-attacked response:
  - Only the raider break-door AI triggers it; player attack/break and arrow/trident hit triggers are removed.
  - It only gathers guards belonging to the attacked colony within 50 blocks of the gate.
  - MineColonies' native ungated temporary patrol-point summons inside that same break-door AI are suppressed so they cannot bypass the Alarm Bell research.
- Added the "Alarm Bell" research node:
  - Subtitle: `Ring anything that rings!`
  - Effect: `Summon guards to resist when a gate is attacked`
  - Parent: The Art of War; research level 4; requirement: a level 2 Gatehouse; cost: 4 bells.
  - The gate is enabled immediately: without this research, raiders breaking a gate do not trigger a summons; after completion, only that colony's guards respond.
- Version bumped to 0.8.2.

## 0.8.1 — 2026-12-31

### 中文

- 启用“同仇敌忾”研究门控：接收方卫兵所属殖民地必须已完成“同仇敌忾”，编队共享目标才会生效，`CT_FORMATION_AID` 也只会在此时输出。门控按接收卫兵自己的殖民地判断，因为一个编队可以包含多个殖民地的建筑。
- 收敛“精锐斥候”的隔门索敌：
  - 只有当普通视线被门或大门挡住、依靠精锐斥候的门类透明效果才能看到目标时，才把有效的三维索敌距离从增强后的最大 64 格减少 16 格，即最多 48 格。
  - 无遮挡的普通视线、打开的门以及被其他方块遮挡的视线不受这 16 格削减影响。
  - 搜索间隔仍为 40 tick，水平和垂直搜索盒仍为原来的 2 倍。
  - 回滚追击/警戒基础距离翻倍：`getPersecutionDistance()` 恢复原生数值；攻击距离不变，骑兵冲锋未修改。
- 新增大门遇袭响应：
  - 木质大门/铁质大门（MineColonies `gate_wood`、`gate_iron`）遭到玩家攻击或拆除、箭矢/三叉戟命中，或突袭者使用破门 AI 时，吸引同一维度中距大门约 50 格内的卫兵。
  - 使用临时移动命令把卫兵带到大门旁更靠近响应者的一侧，不修改原生警戒任务、岗位或编队；全部到达约 10 秒后返回原任务，若有人无法到达则按原命令超时规则释放。睡眠中的卫兵会被唤醒并响应。
  - 连续攻击时每个门列最多每 80 tick 触发一次，避免每 tick 重置卫兵的命令。
  - 本殖民地成员，或拥有该殖民地放置方块、破坏方块、管理建筑权限的玩家拆门/打门不会吸引该殖民地卫兵；外来玩家、突袭者、敌对箭矢等仍会触发。殖民地公民射出的流矢不会触发。玩家自己下达的地图移动/集结命令不会被门警覆盖。
- 版本提升到 0.8.1。

### English

- Enabled the Shared Enmity research gate: a receiving guard's own colony must have completed Shared Enmity before formation target sharing applies, and `CT_FORMATION_AID` is logged only when that gate is open. The check is per receiving guard because one formation can contain buildings from multiple colonies.
- Refined Elite Scouts' door-aware target acquisition:
  - When the normal line of sight is blocked by a door/gate and the target is visible only because Elite Scouts makes that block transparent, the effective 3D acquisition range is reduced by 16 blocks from the enhanced maximum of 64, giving a maximum of 48.
  - Clear lines of sight, open doors and lines blocked by other solid blocks are not shortened by this 16-block reduction.
  - The search interval remains 40 ticks and the horizontal/vertical search box remains doubled.
  - Reverted the doubled base pursuit/guard distance: `getPersecutionDistance()` now returns its native value again. Attack distance and the cavalry charge are unchanged.
- Added a gate-attack response:
  - When a MineColonies wooden or iron gate (`gate_wood`, `gate_iron`) is attacked or broken by a player, hit by an arrow/trident, or worked on by a raider's door-breaking AI, guards in the same dimension within about 50 blocks are drawn toward the gate.
  - A transient move order gathers them beside the gate on the side where more responders stand. Native guard tasks, posts and formations are not modified. They return after all responders arrive (about 10 seconds), or on the existing command timeout if someone cannot arrive. Sleeping guards are woken.
  - Continuous attacks are rate-limited to one alarm per gate column every 80 ticks, so holding left-click does not rebuild the order every tick.
  - Colony members and players with place, break or building-management permission in that colony do not pull that colony's guards by attacking or dismantling a gate. Foreign players, raiders and hostile arrows still trigger a response. Arrows owned by colony citizens are ignored. Player-issued manual map MOVE/HOLD routes are not overwritten.
- Version bumped to 0.8.1.

## 0.8.0 — 2026-12-31

### 中文

- 为“同仇敌忾”添加简单日志探针：每当它把编队内另一名卫兵拉入战斗时输出 `CT_FORMATION_AID`，记录被唤醒的卫兵、目标以及卫兵在此之前的状态。
- 新建研究节点“精锐斥候”：
  - 描述：`情报就是一切。`
  - 效果描述：`卫兵等级足够高时，可以学会更强的索敌技巧`
  - 父节点：“战场指挥”；前置建筑：5 级兵营。
  - 研究费用：16 个书架、16 个雕纹书架。
  - 研究门控暂时不启用：卫兵主属性达到 20 就会启用增强索敌，不要求已完成该研究。
  - 主属性按卫兵职业读取：骑士、扈从、骑兵为适应力；游侠、神射手为敏捷；德鲁伊为魔力。
- 增强索敌：
  - 新目标搜索间隔由 80 tick 缩短到 40 tick（包括需要物品或背包已满时的忙碌状态搜索）；原有每 5 tick 的威胁表检查不变。
  - 搜索阶段视线可穿过门与大门：徒步卫兵可穿过木质/铁质门、栅栏门、活板门和 MineColonies 大门；骑兵仅穿过栅栏门与 MineColonies 大门，不穿过普通门与活板门。
  - 水平/垂直搜索盒边界相对卫兵位置整体翻倍，任务基础追击/警戒距离也翻倍；攻击距离本身不变。
  - 只增强索敌阶段；攻击时的实际视线检查、骑兵冲锋逻辑与冲锋寻路均未修改。
- 版本提升到 0.8.0。

### English

- Added a simple log probe for Shared Enmity: each time it pulls another formation guard into combat, it logs `CT_FORMATION_AID` with the guard, the target and the guard's previous state.
- Added the "Elite Scouts" research node:
  - Subtitle: `Intelligence is everything.`
  - Effect: `Guards of sufficiently high skill learn advanced target-acquisition techniques`
  - Parent: Battlefield Command; requirement: a level 5 Barracks.
  - Cost: 16 bookshelves and 16 chiseled bookshelves.
  - The research gate is intentionally disabled: the enhanced search activates when the guard-job primary skill reaches 20, without requiring the research to be complete.
  - Primary skills follow the guard type: Adaptability for knights, huscarls and cavalry; Agility for rangers and marksmen; Mana for druids.
- Enhanced target acquisition:
  - The nearby-entity scan interval drops from 80 to 40 ticks, including the busy-group scan used while needing an item or while the inventory is full; the existing 5-tick threat-table check is unchanged.
  - Search line of sight passes through doors and gates: foot guards see through wooden/iron doors, fence gates, trapdoors and MineColonies gates; cavalry only through fence gates and MineColonies gates, not ordinary doors or trapdoors.
  - The horizontal and vertical search box extents are doubled around the guard, and the base pursuit/guard distance is doubled; attack distance itself is unchanged.
  - Only the target-acquisition stage is enhanced. Runtime attack visibility, cavalry charge logic and charge pathing are untouched.
- Version bumped to 0.8.0.

## 0.7.2 — 2026-12-31

### 中文

- 在雇佣、征召和住房模式下，把左栏公民拖放到同一殖民地的建筑后，如果该公民仍处于选中状态，会立即解除选中。雇佣弹窗和“需要选择实际工作建筑”的二次选择流程仍使用拖放时保存的公民，不受取消高亮影响。
- 放错殖民地或拖到非建筑目标时不会清除选中。
- 版本提升到 0.7.2。

### English

- In Hire, Recruit and Housing modes, dropping a left-list citizen onto a building in the same colony now clears that citizen's selection if it was still selected. Hiring popups and the "choose actual workplace" redirect keep their own captured citizen, so clearing the highlight does not break those flows.
- Dropping on a building from another colony or on a non-building target leaves the selection unchanged.
- Version bumped to 0.7.2.

## 0.7.1 — 2026-12-31

### 中文

- 修复“制式盔甲”在研究页面不可见：
  - 0.7.0 将该研究的 `researchLevel` 写为 5，而父节点“战争艺术”为 3 级。MineColonies 要求子研究等级必须正好比父节点高 1，因此日志记录了 `Parent cannot be set multiple levels deep` 并将该节点从研究树移除。
  - 现已将“制式盔甲”的研究等级改为 4，使其成为“战争艺术”的直接子节点；研究费用、5 级兵营塔前置、效果和后续后勤门控均保持不变。
- 更新“苏格拉底”描述：
  - 英文：`Pax optima rerum`（西利乌斯·伊塔利库斯《布匿战争》11.592，“和平是万物之至善”）。
  - 中文按之前确定的规则使用该谚语的中译：“和平是万物之至善。”
- 版本提升到 0.7.1。

### English

- Fixed "Standardized Armor" missing from the research page:
  - 0.7.0 used `researchLevel` 5 while its parent "The Art of War" is depth 3. MineColonies requires a direct child to be exactly one level deeper, logged `Parent cannot be set multiple levels deep`, and removed the node from the tree.
  - The research level is now 4, making it a direct child of The Art of War. Costs, the level 5 Barracks Tower requirement, the effect and the Logistics gate are unchanged.
- Updated the Socrates description:
  - English: `Pax optima rerum` (Silius Italicus, Punica 11.592, "Peace is the best of things").
  - Chinese follows the previously agreed rule and uses the proverb's Chinese translation: "和平是万物之至善。"
- Version bumped to 0.7.1.

## 0.7.0 — 2026-12-31

### 中文

- 苏格拉底门控正式启用：
  - 未完成“苏格拉底”研究时，靶场和战斗学院的“设置”页签不再显示；完成研究后才出现。
  - 学生优先自动雇佣同时检查研究完成状态；未完成时不会自动把图书馆学生转为训练兵，普通无业公民自动雇佣继续照常工作。
  - 门控常量 `TrainingStudentHiring.SOCRATES_GATING_ENABLED` 现为 `true`，设置页由客户端设置模块视图按同一研究状态隐藏。
- 防卫模式恢复子模式：
  - 从“防卫”进入部署模式时，会自动恢复上次退出时所在的防卫子模式（部署、征召或后勤）；如果该子模式当前未解锁（例如尚未完成制式盔甲），则回退到部署模式。
  - 行为与规划模式记忆上次升级/维修/雇佣/住房子模式一致。
- 新增研究“制式盔甲”：
  - 父节点：战争艺术。前置建筑：5 级兵营塔。研究等级 5，排序值 18。
  - 研究费用：铁头盔、铁胸甲、铁护腿、铁靴各 1 件。
  - 描述：“不，你不用花钱买它。”；效果：“解锁后勤模式，统一调度卫兵装备”。
  - 后勤模式门控立即启用：客户端模式按钮、后勤面板的殖民地筛选和服务端请求校验都要求先完成“制式盔甲”（并保留“战争艺术”前置检查）。
  - 已保存的后勤装备规则不会删除，但在研究完成前不会实际作用于卫兵；完成研究后自动恢复生效。
  - 后勤错误文本更新为提示完成“制式盔甲”。
- 新增研究“同仇敌忾”：
  - 父节点：编队训练。前置建筑：5 级战斗学院。研究等级 5，排序值 19。
  - 研究费用：16 个卫兵求援卷轴（`minecolonies:scroll_guard_help`）。
  - 描述：“岂曰无衣，与子同袍。”；英文描述使用维吉尔《埃涅阿斯纪》1.198 的战友诗句 `O socii, neque enim ignari sumus ante malorum.`（“啊，伙伴们，我们并非不知先前的苦难。”）。
  - 效果：“同一编队中的卫兵会互相帮助”。服务端每 5 tick 检查编队：只要编队内有一名卫兵拥有存活目标，同编队、同维度、尚未拥有存活目标的其他卫兵就会通过仇恨表和状态机获得同一敌人并进入战斗；睡眠中的编队卫兵会被唤醒，正在低血撤退/恢复的卫兵不会被强行拉回战斗。
  - 本研究的实际效果暂不启用研究门控：`FormationCombatAid.GATING_ENABLED = false`，研究节点可显示和完成，效果保持开启。未来启用时按每个接收卫兵所属殖民地的研究完成状态判定，以兼容跨殖民地编队。
- 版本提升到 0.7.0。

### English

- Socrates research gate is now enabled:
  - The Archery Range and Combat Academy Settings tab is hidden until the colony completes Socrates and appears afterwards.
  - Student-first automatic hiring also checks the research; until it is complete, library students are not moved to trainee jobs, while ordinary jobless-citizen auto hire still works.
  - `TrainingStudentHiring.SOCRATES_GATING_ENABLED` is now `true`; a client-side training settings view hides the tab using the same research id.
- Defense sub-mode memory:
  - Entering Defense from the map restores the Defense sub-mode used when the planner was last exited (Deploy, Recruit or Logistics). If that sub-mode is currently locked, the planner falls back to Deploy.
  - This mirrors the existing Planning memory of the last Upgrade/Repair/Hire/Housing page.
- New research "Standardized Armor":
  - Parent: The Art of War. Requirement: level 5 Barracks Tower. Research level 5, sort order 18.
  - Cost: one iron helmet, chestplate, leggings and boots each.
  - Description: "No, you don't have to pay for it." Effect: "Unlocks Logistics mode for coordinated guard equipment."
  - The Logistics gate starts immediately: the client mode button, the colony selection in the Logistics panel and the server request check require Standardized Armor in addition to the existing Art of War requirement.
  - Saved logistics rules are preserved but do not affect guards until the research is complete; they become active automatically afterwards.
  - The logistics error text now names Standardized Armor.
- New research "Shared Enmity":
  - Parent: Formation Training. Requirement: level 5 Combat Academy. Research level 5, sort order 19.
  - Cost: 16 `minecolonies:scroll_guard_help`.
  - Description: "岂曰无衣，与子同袍。" (a Book of Songs line about sharing a battle robe with comrades). English uses Virgil, Aeneid 1.198: `O socii, neque enim ignari sumus ante malorum.` ("O comrades, for we are not ignorant of former hardships.")
  - Effect: "Guards in the same formation help one another." Every 5 server ticks, if one guard in a formation has a live target, every other live guard in the same formation and dimension that lacks a live target acquires the same enemy through the threat table and combat state machine. Sleeping formation guards are woken; guards in low-health flee/regenerate states are not forcibly pulled back into combat.
  - The effect is intentionally left ungated for now: `FormationCombatAid.GATING_ENABLED = false`; the research node still displays and completes. When enabled later, the check uses each receiving guard's own colony so mixed-colony formations remain coherent.
- Version bumped to 0.7.0.

## 0.6.0 — 2026-12-30

### 中文

- 0.5.11 日志检查与清理：
  - `latest.log` 中 68 条 `CT_CHARGE`：结束原因 `completed` 5 次、`target_lost` 1 次；未发现本模组相关的加载或 Mixin 异常。
  - 冲锋启动瞬间仍会读到上一 tick 的高速，导致少量攻击的伤害倍率仍按 22.52–27.82 格/秒计算并封顶到 ×3.0，随后速度反馈才把实际速度稳定到 11.79–14.57 格/秒。0.6.0 计算伤害时取“实测速度”和“计划冲锋速度”的较小值，避免这一 tick 的误判；速度反馈、命中后继续冲锋到终点、击退和防打断机制全部保留。
  - 删除全部 `CT_CHARGE` 探针及相关代码：`CavalryChargeGoal` 中的搜索/移动/攻击窗口/攻击开始/结束/眩晕日志与仅日志字段；`CavalryChargeCombat` 中的伤害、击退、10 tick 位移结果日志以及 `PENDING`、`onServerTick`、`clearAll`；`EpicColoniesCavalryMountMixin` 的 `attackLimit` 日志；`EpicFightChargeStunMixin` 的日志调用；`ColoniesTrivia` 中对应的 ServerTick 监听和清理调用。
- 新增研究“苏格拉底”：
  - 父节点为“征兵制”，前置建筑为 5 级图书馆，研究等级 5，排序值 17。
  - 研究费用：16 个书、8 个盾、8 把弓。
  - 描述采用直译拉丁文 `Bellum est censura corporis.`（中文：战争是肉体的批判。）；没有找到与此句完全对应的拉丁谚语，因此英文描述使用拉丁文直译，效果描述为“可以自动雇佣学生作为训练兵”。
  - 0.6.0 先关闭研究门控：`TrainingStudentHiring.SOCRATES_GATING_ENABLED = false`。苏格拉底节点可以正常显示和完成，但设置页与自动雇佣逻辑不检查研究是否完成，方便直接测试完整功能；未来启用门控时只需打开该常量，并同步考虑设置页的显示条件。
- 训练建筑“设置”页面（靶场、战斗学院）：
  - 为两座训练建筑动态追加 `SettingsModule`，客户端生成建筑视图时也会注册对应的设置页签；旧存档中的既有训练建筑同样会获得该页面。
  - 新增“雇佣学生”开关，默认关闭，行为参考卫兵塔的“雇佣学徒”：仅在自动雇佣模式开启且建筑未满时，优先寻找当前职业为图书馆学生（`minecolonies:student`）的公民，并按智力从高到低选择。
  - 新增“智力要求”文本输入框，默认 0；填 0 表示不限制，非 0 时只考虑智力大于等于该值的学生。该项只过滤学生候选；如果没有合格学生，仍回退到原有自动雇佣无业公民的逻辑。学生转为训练兵时沿用游戏原生的岗位分配和住宿处理，分配失败会尝试恢复其图书馆学生岗位。
  - 修改设置后会立即标记建筑数据为脏，确保开关和智力要求随殖民地存档保存。
- 修复“就近安置”研究对学童无效：
  - 测试存档“罗马”中该研究实际已是 `FINISHED` 状态，问题在于重定向逻辑明确排除了学校学童模块。
  - 现在把 `ChildrenBuildingModule` 纳入捕获和重定向；候选学校与来源学校都按学童模块原本的自动雇佣条件（不按职业标签过滤）检查，并继续要求同职业、自动雇佣、未满且距离学童住宅更近。
- 移除研究主页“行政”按钮的悬停提示：删除行政分支的 `subtitle` 字段及对应语言键，使其与其它分支按钮一致。

### English

- 0.5.11 log check and probe cleanup:
  - The 0.5.11 log contained 68 `CT_CHARGE` entries: 5 `completed` and 1 `target_lost`; no loading or Mixin errors related to this mod were found.
  - A charge's first measured tick could still contain the previous tick's high speed, so a few hits used 22.52–27.82 blocks/s and hit the ×3.0 cap before the speed feedback settled at 11.79–14.57 blocks/s. 0.6.0 now uses the smaller of measured speed and planned charge speed for damage, preventing that one-tick inflation. Speed feedback, pass-through after the hit, knockback and charge super-armor remain intact.
  - Removed every `CT_CHARGE` probe and probe-only code: search/movement/attack-window/attack-start/animation-end/stun logs and log-only fields from `CavalryChargeGoal`; damage, knockback and 10-tick displacement logs plus `PENDING`, `onServerTick` and `clearAll` from `CavalryChargeCombat`; the `attackLimit` log from `EpicColoniesCavalryMountMixin`; the stun log call from `EpicFightChargeStunMixin`; and the matching ServerTick listener and cleanup call from `ColoniesTrivia`.
- Added the "Socrates" research:
  - Parent: Conscription; requirement: level 5 Library; research level 5; sort order 17.
  - Cost: 16 books, 8 shields and 8 bows.
  - The description uses the direct Latin translation `Bellum est censura corporis.` (Chinese: "战争是肉体的批判。"). No exact Latin proverb for this sentence was found, so English uses the Latin line. The effect text is "Allows automatic hiring of students as trainees".
  - Research gating is disabled in 0.6.0: `TrainingStudentHiring.SOCRATES_GATING_ENABLED = false`. The Socrates node displays and can be completed normally, but the settings page and automatic hiring do not check research completion yet, so the complete feature can be tested immediately. The constant is the future auto-hire gate; if it is enabled later, the settings tab visibility should be gated separately at the same time.
- Training building Settings page (Archery Range and Combat Academy):
  - Dynamically appends a `SettingsModule` to both building entries and registers the matching client view when the building view is produced. Existing training buildings in old saves also receive the page.
  - New "Hire Students" toggle, off by default, modelled on the guard tower's Hire Trainee setting: only in automatic hiring mode and while the building has space, the building first looks for citizens currently employed as Library students (`minecolonies:student`) and picks the highest-Intelligence eligible student.
  - New "Intelligence requirement" text field, default 0. Zero means no restriction; a non-zero value only considers students whose Intelligence is at least that value. It filters student candidates only; when no student qualifies, the normal jobless-citizen auto hire still runs as a fallback. Moving a student to a trainee job uses the game's native job and housing handling; if assignment fails, the code attempts to restore the student's Library job.
  - Setting updates immediately mark the building data dirty so the toggle and Intelligence threshold persist in colony saves.
- Fixed Nearby Placement for school pupils:
  - The "罗马" test save has the research in the `FINISHED` state; the redirect logic explicitly excluded the school's ChildrenBuildingModule.
  - The module is now included in capture and relocation. Both source and candidate schools use the pupil module's original auto-hire condition (no job-tag filtering), while still requiring the same job, automatic hiring, a free slot and a strictly closer home distance.
- Removed the research main-page Administration button tooltip by deleting the administration branch `subtitle` field and its language keys, matching the other branch buttons.

## 0.5.11 — 2026-12-30

### 中文

根据 0.5.10 的测试日志：

- 速度与伤害分析：
  - 日志中实际速度约为计划速度的 1.545 倍：计划 8.47 实测 13.09、计划 11.18 实测 17.28、计划 12.09 实测 18.69、计划 14.57 实测 22.52 格/秒。这是坐骑自身 `travel` 中仍叠加了移动输入加速度。
  - 伤害倍率本身计算正确且始终跟随实测速度：13.09 → ×2.31、17.28 → ×2.73、18.69 → ×2.87、22.52 → 原始 ×3.25 封顶 ×3.0；但由于速度偏高，伤害也明显偏高，许多目标一击死亡，反而看不到击退过程。
- 修复冲锋速度过高：
  - 新增 `CavalryChargeTravelMixin`：仅在已提交的直线冲锋期间，在坐骑 `travel` 前清零移动输入 `speed/zza/xxa`，保留冲锋目标写入的位移速度，使实际速度回到按坐骑属性换算的骑乘速度（属性 0.2/0.26/0.28/0.34 对应约 8.47/11.18/12.09/14.57 格/秒）。
  - 冲锋目标同时加入防御性速度修正：若实测速度仍高于计划速度 2%，按比例下调驱动速度，避免其他模组叠加移动输入导致超速。
  - 伤害倍率仍按实测速度计算；速度修正后测试马匹的典型倍率会降到约 ×1.85–×2.46，而不再是之前的 ×2.31–×3.0。
  - 调整 `MoveControl` 的零速目标到冲锋线前方，避免坐骑 AI 把刚经过的位置当作回退目标。
- 修复命中后被提前拦截：
  - 0.5.10 日志中许多 `stopped` / `target_moved` 发生在命中后 2–5 tick：目标被击退或死亡后，旧逻辑立即中止了冲锋，马停在目标附近，看起来像“被阻挡”。
  - 本次在攻击已经触发（`attackTriggered`）之后，不再因目标死亡、目标切换、目标被击退或目标漂移而中止；冲锋继续沿锁定直线冲到目标后方终点。只有坐骑丢失、研究丢失、通道/地面失效等真正影响冲锋的条件才中止。
  - 到达终点并结束攻击动画后仍进入 40 tick 冷却，随后重新寻找最近的 10–20 格起点，形成“冲锋 → 击退/冲过 → 冷却 → 迂回选新起点 → 再冲锋”的循环。目标丢失时的结束原因拆分为 `target_lost` / `mount_lost`。
  - 正常到达终点时不再强制把坐骑速度清零，保留惯性继续滑行一小段；只有中途异常终止（失去目标、通道、卡住等）才刹车。
- Epic Fight 多目标上限核查：
  - 0.5.10 的 14 次冲锋攻击中，10 次命中 1 个目标、**2 次命中 2 个目标**、2 次未命中。日志中目标 2446 与 2445、4733 与 4717 都是在同一次冲锋攻击中被命中，证明 Epic Fight 的 `max_strikes` 多目标上限确实被应用；我们的代码没有额外的一目标限制。
  - `CavalryChargeCombat` 对所有由该次冲锋产生的伤害事件生效，不筛选目标数量；限制只来自 Epic Fight `AttackAnimation` / 武器 `max_strikes`。
  - 新增 `CT_CHARGE attackLimit` 探针，在每次冲锋攻击开始时记录武器 ID、Epic Fight 武器类别与实际 `maxStrikes`，便于确认装备的上限。
- 扩展长矛/长枪类武器覆盖：
  - Epic Fight 基础模组的长柄武器类别只有 `SPEAR` 和 `TRIDENT`；Epic Knights 的 `magistuarmory:pike` 是自定义武器类型，其定义本身声明 `"category": "spear"`。
  - 骑兵装备类型、冲锋门控、骑乘长柄攻击选择现在接受 `SPEAR` 与 `TRIDENT` 两类。原先只接受 `SPEAR`，因此 `minecraft:trident` 以及 Roman Antiquity 的 pilum/fascina 类（`epicfight:trident`，max_strikes 2–3）不会出现在骑兵允许装备中。现在这些也会被纳入。
  - 骑乘长杆 reach 对齐仅对骑兵额外扩展 `TRIDENT` 类别，避免影响其他兵种。
  - 装饰性鹰旗（eagle standard）使用的 `epicfight:polearm` 类型不是 Epic Fight 已定义的长柄武器类别，也不属于长枪；没有纳入。

### English

Based on the 0.5.10 test log:

- Speed and damage findings:
  - Actual speed was about 1.545× the planned speed: planned 8.47 → measured 13.09, 11.18 → 17.28, 12.09 → 18.69, 14.57 → 22.52 blocks/s. The horse's `travel` still added movement-input acceleration.
  - The damage multiplier itself was correct and followed measured speed: 13.09 → ×2.31, 17.28 → ×2.73, 18.69 → ×2.87, 22.52 → raw ×3.25 capped at ×3.0. The excessive speed also made damage too high and killed most targets in one hit, hiding the knockback.
- Fixed excessive charge speed:
  - New `CavalryChargeTravelMixin` zeros the AI movement inputs `speed/zza/xxa` immediately before a committed charge horse's `travel`, while preserving the charge goal's delta movement. This brings actual speed to the mount-attribute speed (0.2/0.26/0.28/0.34 → about 8.47/11.18/12.09/14.57 blocks/s).
  - Added a defensive trim in the charge goal: if measured speed is still more than 2% above the planned speed, drive speed is reduced proportionally.
  - Damage still follows measured speed; typical test-horse multipliers should now be ×1.85–×2.46 instead of ×2.31–×3.0.
  - `MoveControl` now gets a zero-speed target ahead on the charge line instead of at the horse's current position, so the AI no longer turns back toward the position it just left.
- Fixed the early stop after a hit:
  - In the 0.5.10 log, many `stopped` / `target_moved` events occurred 2–5 ticks after the hit, when the target was knocked back or died. The old goal aborted immediately, stopping the horse near the target and making it look blocked.
  - After the attack has started (`attackTriggered`), target death, target switching, target knockback and target drift no longer abort the charge. It continues along the locked straight line to the endpoint behind the target. Only mount loss, research loss, corridor/ground loss and similar conditions abort.
  - After the endpoint and attack animation, the existing 40-tick cooldown and nearest 10–20-block start search resume, producing a charge → knockback/pass-through → cooldown → wheel-around/new start → charge cycle. Target loss finish reasons are now split into `target_lost` / `mount_lost`.
  - Normal endpoint completion no longer forces the horse's velocity to zero; it coasts briefly. Only abnormal aborts (lost target/corridor, stuck, etc.) brake the horse.
- Epic Fight multi-target check:
  - Of 14 charge attacks in the 0.5.10 log, 10 hit one target, **2 hit two targets**, and 2 missed. Targets 2446+2445 and 4733+4717 were each hit in the same charge attack, proving Epic Fight's `max_strikes` limit is being applied. There is no extra one-target cap in our code.
  - `CavalryChargeCombat` applies to every damage event produced by that charge attack and does not filter by target count; the limit comes only from Epic Fight's `AttackAnimation` / weapon `max_strikes`.
  - New `CT_CHARGE attackLimit` probe logs the weapon id, Epic Fight category and effective `maxStrikes` at each charge attack start.
- Broader polearm coverage:
  - Epic Fight's base polearm categories are `SPEAR` and `TRIDENT`; Epic Knights' `magistuarmory:pike` is a custom weapon type whose definition declares `"category": "spear"`.
  - Cavalry equipment, charge gating and mounted polearm attack selection now accept both `SPEAR` and `TRIDENT`. Previously only `SPEAR` was accepted, so `minecraft:trident` and the Roman Antiquity pilum/fascina items (`epicfight:trident`, max_strikes 2–3) were absent from the cavalry allowed-equipment list. They are now included.
  - Mounted-reach alignment extends `TRIDENT` only for cavalry, avoiding changes to other guard types.
  - Decorative eagle standards use an undefined `epicfight:polearm` type and are not polearms; they remain excluded.

## 0.5.10 — 2026-12-30

### 中文

根据 0.5.9 的两次测试日志修复：

- 日志显示正常接近时马速只有约 0.91 格/秒、冲锋时约 2.06 格/秒；测试马匹的 `MOVEMENT_SPEED` 属性实际为 0.196976，正常骑乘应约 8–9 格/秒。确认 MineColonies 的 AI 行走控制没有发挥坐骑速度。
- 取消固定的 50% 速度修饰符。进入 `CHARGE` 阶段后不再让 MineColonies 导航跟随路径，而是锁定已校验的直线方向，直接按坐骑属性换算的骑乘速度驱动马匹：
  - `冲锋目标速度 = 坐骑 MOVEMENT_SPEED × 43.0 格/秒`；测试马匹约 **8.47 格/秒**。
  - 持续锁定朝向和直线方向，避免逐格寻路导致的不停转向；逐 tick 驱动直到到达目标后方终点。
  - 起始接近仍使用 MineColonies 寻路，但改为在所有有效候选中选择**离骑兵最近**的起点；接近超时改为按到起点距离计算（120–600 tick）。
  - 直线通道检查增加地面支撑采样，防止直线冲锋冲下缺口或悬崖。
  - `CHARGE` 开始后阻止 MineColonies 导航新建路径，避免受击退避/回复状态重新抢占坐骑控制。
- 根据日志中 `SPEAR_MOUNT_ATTACK` 约 0.60 秒的实际接触延迟，将攻击提前常量从 0.40 秒改为 0.60 秒；触发距离仍按实际速度动态计算 `2.4 + 速度 × 0.60`。
- 速度伤害现在使用实际位移测得的冲锋速度。测试马匹约 8.47 格/秒时倍率约为 **×1.85**（0.5.9 日志中只有 ×1.21）；10 格/秒仍为 +100%，上限 3 倍。
- 增加冲锋防打断：
  - 冲锋期间伤害照常结算，但骑手不会进入 Epic Fight 的受击/硬直动画（可选 `EpicFightChargeStunMixin`）；首次拦截会记录 `CT_CHARGE stunBlocked`。
  - 冲锋期间马匹保持 `isReadyForCombat()` 为真，避免受击导致 MineColonies 中途强制下马；马匹战斗冷却仍会累积，可能在冲锋结束后才因伤退战。
  - 进入直线冲锋段后，即使守卫因受伤切换到 `GUARD_FLEE` / `GUARD_REGEN`，本次冲锋仍完成并允许触发那一次冲锋攻击（可选 `EpicColoniesChargeCommitMixin`）；接近阶段仍允许中止冲锋后撤退。
- 修复击退不可见：0.5.9 中攻击先给目标施加 Epic Fight 硬直，`cancelKnockback` 随后取消了原版 `LivingKnockBackEvent`，导致 `knockbackApplied` 有日志但速度没有变化。现在直接写入与原版击退 II 相同的速度冲量，不再经过会被取消的击退事件；仍尊重目标的击退抗性，每个目标每次冲锋只施加一次。
- 修复静态冲锋状态被客户端同 ID 实体访问的问题：0.5.9 日志中 `attackAnimationEnd` 出现在 Render thread（实体名为 `91/?`）。现在所有静态状态查询都限定在服务端，客户端动画结束回调不会再清除服务端的攻击加成/击退状态。
- `CT_CHARGE` 新增/完善的探针：
  - `chargeStart` / `movement` / `attackStarted` 增加 `horseAttr`、`plannedSpeedBps`（目标速度）与 `speedBps`（按位移实测速度）、`chargeDir`、`yaw`。
  - `knockbackApplied` 增加实际强度、击退抗性、施加后的速度向量。
  - 新增 `knockbackResult`：击退 10 tick 后记录目标实际位移。
  - 新增 `stunBlocked`：记录被冲锋霸体拦截的硬直。

### English

Based on the two 0.5.9 test logs:

- Logs showed ~0.91 blocks/s while approaching and ~2.06 blocks/s during the charge, while the test horse's real `MOVEMENT_SPEED` was 0.196976 (normal ridden speed roughly 8–9 blocks/s). MineColonies' AI walking control was not using the mount's speed.
- Removed the fixed 50% speed modifier. During `CHARGE` the goal no longer follows the MineColonies path; it locks the validated straight direction and drives the horse directly at the mount's own ridden speed:
  - `charge target speed = horse MOVEMENT_SPEED × 43.0 blocks/s`; about **8.47 blocks/s** for the test horse.
  - Heading and direction stay locked for the whole charge, removing the constant turning from grid path following.
  - The approach still uses MineColonies pathing, but now picks the **nearest** valid start to the rider; the approach timeout is now distance-based (120–600 ticks).
  - Corridor validation now samples ground support as well, preventing straight charges across holes or off cliffs.
  - Once `CHARGE` begins, new MineColonies navigation paths are blocked so a damage-driven flee/regen goal cannot retake control of the horse.
- The attack lead constant changed from 0.40 s to 0.60 s based on the measured `SPEAR_MOUNT_ATTACK` contact delay in the logs; trigger distance remains speed-scaled: `2.4 + speed × 0.60`.
- Speed damage now uses measured actual charge speed. At ~8.47 blocks/s the test horse gets about **×1.85** (0.5.9 logged only ×1.21); 10 blocks/s is still +100%, capped at 3×.
- Added charge interruption protection:
  - Damage still applies, but the charging rider cannot enter Epic Fight's hit/stun animation (optional `EpicFightChargeStunMixin`); the first suppression logs `CT_CHARGE stunBlocked`.
  - The horse stays `isReadyForCombat()` during the charge so damage cannot force a mid-charge dismount. Combat cooldown still accumulates and the horse may become unavailable after the charge.
  - Once the straight charge has started, a damage-driven `GUARD_FLEE` / `GUARD_REGEN` switch no longer suppresses the single charge attack (optional `EpicColoniesChargeCommitMixin`). The approach stage can still abort and retreat before commitment.
- Fixed invisible knockback: in 0.5.9 the hit applied Epic Fight's stun first, and its `cancelKnockback` then cancelled the vanilla `LivingKnockBackEvent`, leaving the speed unchanged despite `knockbackApplied` logs. The charge now writes the same velocity impulse as vanilla Knockback II directly, bypassing that cancellable event, while still respecting knockback resistance and applying it once per target.
- Fixed cross-side access to static charge state: 0.5.9 logged `attackAnimationEnd` on the Render thread with entity name `91/?`. Static state is now server-side only, so client-side animation callbacks cannot clear the server's attack bonus/knockback state.
- Improved/added `CT_CHARGE` probes:
  - `chargeStart` / `movement` / `attackStarted` now include `horseAttr`, `plannedSpeedBps` and measured `speedBps`, `chargeDir`, and `yaw`.
  - `knockbackApplied` now logs effective strength, resistance, and resulting velocity.
  - New `knockbackResult` logs the target's actual displacement 10 ticks after the impulse.
  - New `stunBlocked` records a hit/stun suppressed by charge super-armor.

## 0.5.9 — 2026-12-30

### 中文

- 新增第一版模拟骑兵冲锋，绑定旋风研究 `KNIGHT_WHIRLWIND`，只对骑乘状态的骑兵且主手为 Epic Fight `SPEAR` 类别武器生效：
  - 在目标周围 10–20 格搜索可站立的冲锋起点，并验证起点、穿过目标、再到目标后方约 4 格（3–5 格范围）的直线通道无方块、无液体遮挡；找不到时不进入冲锋，继续原有骑乘攻击。
  - 使用 MineColonies 的 `EntityNavigationUtils` / 寻路先普通速度到达起点，再临时给坐骑增加 50% 移动速度，沿寻路冲向目标后方终点。
  - 冲锋期间跳过 MineColonies `AttackMoveAI.move` 的普通移动，并依靠带 `MOVE`/`LOOK` 标志的 Goal 阻止 Epic Fight 的骑乘追击 Goal 抢占导航。
  - 在 `GuardReach.mountedCavalryAttackReach + 当前坐骑速度(格/秒) × 0.40 秒` 的距离进入唯一一次攻击窗口，复用现有 `SPEAR_MOUNT_ATTACK`。攻击前摇期间拦截 Epic Fight 对骑手导航调用 `stop()`，避免马在命中前被停下。
  - 本次攻击在命中伤害事件中按实际水平速度放大：倍率 `1 + 速度 / 10`，即 10 格/秒时为 +100%，上限 3 倍伤害；击退使用原版击退 II 强度，每个目标每次冲锋攻击只施加一次，方向沿冲锋方向。
  - 到达终点且攻击动画结束后进入 40 tick 重试间隔，之后重新搜索新的冲锋起点；目标移动超过 2 格、通道失效、驯服/装备/研究条件丢失、超时或卡住时退出冲锋并恢复普通骑乘 AI。
  - 新增 `CT_CHARGE` 日志探针：`searchOk` / `searchFail`、`chargeStart`、`movement`、`attackWindow`、`attackStarted`（含速度、伤害倍率、触发距离）、`damage`、`knockbackApplied` / `knockbackSkipped`、`attackAnimationEnd` / `attackBuffExpired`、`finish`（含结束原因）。
- 修复部署-后勤子模式中等级标题的 Tooltip 扩散到左侧装备栏位：每帧渲染开始时重置 `hoveredTier` 与 `hoveredTierBlocked`。

### English

- Added the first simulated cavalry charge, gated by the Whirlwind research `KNIGHT_WHIRLWIND` and limited to mounted cavalry whose main hand is an Epic Fight `SPEAR`:
  - Searches a standable start 10–20 blocks around the target and validates an unobstructed straight corridor through the target to a standable endpoint about 4 blocks behind it (3–5 block range). Without a valid corridor it falls back to the normal mounted attack.
  - Uses MineColonies' `EntityNavigationUtils` pathing to reach the start at normal speed, then temporarily adds 50% mounted movement speed and charges toward the endpoint behind the target.
  - Skips MineColonies `AttackMoveAI.move` during the charge and uses a `MOVE`/`LOOK` goal to block Epic Fight's mounted chase goal from taking over navigation.
  - Opens a single attack window at `GuardReach.mountedCavalryAttackReach + current horse speed (blocks/s) × 0.40 s` and reuses the existing `SPEAR_MOUNT_ATTACK`. During the wind-up it suppresses Epic Fight's `navigation.stop()` call so the horse keeps moving through the hit.
  - Scales this attack's incoming damage by actual horizontal speed: `1 + speed / 10`, e.g. +100% at 10 blocks/s, capped at 3×. Knockback uses vanilla Knockback II strength, applied once per target per charge attack along the charge direction.
  - After reaching the endpoint and finishing the attack animation, waits a 40-tick retry interval and searches for another charge start. Target drift over 2 blocks, lost corridor/mount/weapon/research, timeout or being stuck aborts the charge and restores normal mounted AI.
  - Added `CT_CHARGE` probes: `searchOk` / `searchFail`, `chargeStart`, `movement`, `attackWindow`, `attackStarted` (speed, damage multiplier, trigger distance), `damage`, `knockbackApplied` / `knockbackSkipped`, `attackAnimationEnd` / `attackBuffExpired`, and `finish` with its reason.
- Fixed the logistics tier-header tooltip leaking into the left equipment slot column by resetting `hoveredTier` and `hoveredTierBlocked` at the start of every render frame.

## 0.5.8 — 2026-12-30

### 中文

- Roman Antiquity 隐藏过滤现在**只使用其公开 API**：调用 `HiddenItemsApi.isHidden`。如果 Roman Antiquity 未安装、API 不存在或调用失败，则不隐藏任何物品，不再使用本地 JSON 或命名空间回退规则。
- 修复骑兵使用带 `ENTITY_INTERACTION_RANGE` 加成长矛时的持续空挥：
  - 骑乘攻击的起手条件与骑兵寻路停止距离改为原版骑兵的 2.4 格（`GuardReach.mountedCavalryAttackReach`），不再把长矛的交互距离加成放大到骑乘起手/停步距离。
  - 长矛的 Epic Fight 碰撞箱仍保留完整的 `getReach` 加成，所以马匹在 2.4 格附近开始攻击时，命中范围仍然充足，不会因为提前起手而在远处连续空挥。
  - 先锋/骑兵调用的 `MeleeCombatLogisticsMixin.getAttackDistance` 不再为骑兵叠加武器交互距离加成；其他兵种保持不变。
- 重做旋风研究在 Epic Fight 攻击链上的效果（骑士与首领侍卫）：
  - 每名符合条件的市民拥有独立的 600 tick 冷却；冷却结束后，下一次 Epic Fight 攻击动画按**必定触发**处理。
  - 该次攻击动画的所有阶段最终 `maxStrikes` 翻倍，使本次攻击可命中的目标上限翻倍；攻击动画结束时消耗触发状态。
  - 触发时在服务器播放 Epic Fight 的 `WHOOSH_SHARP` 武器技能挥砍音效。
  - 通过可选的 `WhirlwindAttackAnimationMixin` 接入 `AttackAnimation.begin/end/getMaxStrikes`；冷却状态不持久化，实体卸载后重新计算。

### English

- Roman Antiquity filtering now uses **only** its public `HiddenItemsApi.isHidden` API. If Roman Antiquity, its API, or the call is unavailable, nothing is hidden; the local JSON/namespace fallback rules were removed.
- Fixed cavalry repeatedly swinging without hitting with spears that add `ENTITY_INTERACTION_RANGE`:
  - Mounted attack-start range and cavalry pathing stop distance are now the vanilla cavalry 2.4 blocks (`GuardReach.mountedCavalryAttackReach`), instead of scaling the long-spear interaction-range bonus into the mounted start/stop distance.
  - The Epic Fight spear collider keeps the full `getReach` bonus, so attacks started near 2.4 blocks still have ample hit range without starting far away while the horse is moving.
  - `MeleeCombatLogisticsMixin.getAttackDistance` no longer adds the weapon interaction-range bonus to cavalry; other jobs are unchanged.
- Reworked Whirlwind on the Epic Fight attack path for Knight and Huscarl:
  - Each eligible citizen tracks an independent 600-tick cooldown; after it expires, the next Epic Fight attack animation is guaranteed to trigger the bonus.
  - Every phase of that attack doubles its final `maxStrikes`, doubling the attack's target cap; the effect is consumed when the attack animation ends.
  - The server plays Epic Fight's `WHOOSH_SHARP` weapon-skill swing sound when it triggers.
  - Implemented through the optional `WhirlwindAttackAnimationMixin` on `AttackAnimation.begin/end/getMaxStrikes`. Cooldown state is not persisted and is recalculated after an entity unloads.

## 0.5.7 — 2026-12-30

### 中文

- 骑兵 AI 的武器检查与请求改为使用专用装备类型 `coloniestrivia:cavalry_spear`，通过 Mixin 让 `JobCavalry.getWeaponType()` 返回该类型。`EntityAICavalry` 的 `toolsNeeded` 检查和 `CavalryCombatAI` 的 `canAttack()` 都会使用它，因此 AUTO 自动检查/请求时会同时考虑 MineColonies 长矛和 Epic Fight 的 `SPEAR` 类别，而不是只认固定物品 ID 的单个 MineColonies 长矛。`Tool` 请求仍只请求“一件符合该装备类型的物品”，但解析器现在可使用所有匹配物品。
- 新增物品标签 `coloniestrivia:cavalry_spears`（包含 `minecolonies:spear` 和 6 把 Epic Fight 原生长矛），可继续由数据包追加物品；同时专用装备类型会直接检查 Epic Fight capability 的 `SPEAR` 类别，因此无需逐个列出所有模组长矛。装备等级按长矛耐久计算，后勤列表和服务器校验也使用该等级；`CavalryEquipmentTypes.java` 与 `JobCavalryWeaponMixin.java` 为本次新增实现。
- Roman Antiquity 隐藏物品过滤改为优先调用其公开 API `HiddenItemsApi.isHidden`（通过反射保持可选依赖，不要求该 API 存在于旧版本）；旧版没有 API 时仍回退到原来的 `hidden_items.json` + 命名空间规则。
- 按你的要求删除针对“骑士抽搐”新增的限制与诊断：移除 `EpicColoniesGuardAnimationMixin`（攻击结束前禁止开始防御的限制）、全部 `CT_PROBE` 日志/`CombatReachProbe` 类和 Mixin 应用决策日志。保留 0.5.5 中攻击距离条件与实际碰撞箱对齐的逻辑，因为它修复的是攻击命中距离，不是防御限制。

### English

- Cavalry AI now uses a dedicated equipment type, `coloniestrivia:cavalry_spear`. A Mixin makes `JobCavalry.getWeaponType()` return it, so both `EntityAICavalry`'s `toolsNeeded` checks and `CavalryCombatAI.canAttack()` accept it. AUTO checks and requests now consider both MineColonies' spear and Epic Fight's `SPEAR` category instead of only the fixed MineColonies item id. A `Tool` request still asks for one item matching the equipment type; its resolver can now choose any matching item.
- Added item tag `coloniestrivia:cavalry_spears` (containing `minecolonies:spear` and the six native Epic Fight spears); data packs can add more items. The dedicated type also checks Epic Fight's `SPEAR` capability directly, so all modded spears are covered without enumerating ids. Its equipment level is durability-based, and logistics tiers/server validation use the same level. See `CavalryEquipmentTypes.java` and `JobCavalryWeaponMixin.java`.
- Roman Antiquity filtering now prefers its public `HiddenItemsApi.isHidden` API via reflection (optional dependency; older versions fall back to the previous `hidden_items.json` + namespace rules).
- Removed the twitching-specific workaround and diagnostics as requested: deleted `EpicColoniesGuardAnimationMixin`, all `CT_PROBE` logging/`CombatReachProbe` and mixin-decision logs. Retained the 0.5.5 attack-condition/collider alignment because it fixes hit distance, not the guard restriction.

## 0.5.6 — 2026-12-30

### 中文

- 骑兵 AUTO 主手现在也支持 Epic Fight 长矛：当主手规则为 AUTO 或未配置时，`MeleeCombatAI.canAttack` 会先在背包中查找 Epic Fight capability 类别为 `SPEAR`、且不高于当前建筑装备等级上限的长矛并装备；如果没有符合条件的 Epic Fight 长矛，再回退到原版 MineColonies 自动逻辑（只会使用 MineColonies 自己的长矛）。EXACT 与 NONE 的语义不变。物品选择见 [LogisticsService.java](<G:\AI工作区\ColoniesTrivia项目\src\main\java\com\derunation\coloniestrivia\logistics\LogisticsService.java>)，AI 回退见 [MeleeCombatLogisticsMixin.java](<G:\AI工作区\ColoniesTrivia项目\src\main\java\com\derunation\coloniestrivia\mixin\MeleeCombatLogisticsMixin.java>)。
- 后勤装备候选列表现在会过滤 Roman Antiquity 隐藏的物品。当实例加载 `romanantiquity` 时，按其 1.0.0 的 JEI 规则处理：读取 `assets/romanantiquity/hidden_items.json`，并隐藏 `magistuarmory` / `epicfight` 命名空间中除 `magistuarmory:woolen_fabric`、`magistuarmory:gilding_template`、`epicfight:skillbook` 之外的所有物品；未加载 Roman Antiquity 时不做过滤。只影响后勤待选列表，不取消已保存规则，也不修改物品注册。实现见 [RomanAntiquityHiddenItems.java](<G:\AI工作区\ColoniesTrivia项目\src\main\java\com\derunation\coloniestrivia\client\RomanAntiquityHiddenItems.java>)。

### English

- Cavalry AUTO main-hand now supports Epic Fight spears as well. When the main-hand rule is AUTO or absent, `MeleeCombatAI.canAttack` first equips an inventory item whose Epic Fight capability category is `SPEAR` and whose equipment level fits the current building, then falls back to MineColonies' vanilla automatic logic (which only uses MineColonies' own spear). EXACT and NONE semantics are unchanged. See [LogisticsService.java](<G:\AI工作区\ColoniesTrivia项目\src\main\java\com\derunation\coloniestrivia\logistics\LogisticsService.java>) and [MeleeCombatLogisticsMixin.java](<G:\AI工作区\ColoniesTrivia项目\src\main\java\com\derunation\coloniestrivia\mixin\MeleeCombatLogisticsMixin.java>).
- The logistics equipment picker now filters items hidden by Roman Antiquity. When `romanantiquity` is loaded, it mirrors that mod's 1.0.0 JEI rules: read `assets/romanantiquity/hidden_items.json`, and hide all items in the `magistuarmory` / `epicfight` namespaces except `magistuarmory:woolen_fabric`, `magistuarmory:gilding_template` and `epicfight:skillbook`. No filtering is applied when Roman Antiquity is absent. This only affects the logistics picker; existing saved rules and item registration are unchanged. See [RomanAntiquityHiddenItems.java](<G:\AI工作区\ColoniesTrivia项目\src\main\java\com\derunation\coloniestrivia\client\RomanAntiquityHiddenItems.java>).

## 0.5.5 — 2026-12-30

### 中文

- 骑士动作抽搐分析与修复：
  - 最新日志已确认 `EpicFightGuardReachMixin`、`EpicFightAttackDistanceMixin` 均已生效，没有 Mixin/攻击相关报错；探针只记录到 1 次武器风格切换，不符合“风格频繁切换”的表现。问题集中在距离条件和防御行为：`TargetInDistance` 是 Epic Fight 的通用条件，0.5.4 对 `max >= 2.0` 的所有条件都加武器加成，导致 Epic Colonies 的防御条件（`0..4`）被扩展到很远，同时攻击条件（`min>0, max=3`）的上限 `3+加成` 比实际停步距离/碰撞箱 `2+加成` 多 1 格。卫兵会在碰撞箱外提前起手、挥空并重复尝试，防御行为也会在远距离被选中；防御站姿作为复合动画覆盖在攻击恢复段上时，看起来就像攻击被自己反复打断。
  - `EpicFightAttackDistanceMixin` 现在只调整攻击条件（`min > 0` 且 `max >= 2.0`），并把上限设为与实际停步距离和 `LivingEntityPatch.getReach` 完全一致的 `2.0 + 加成`（骑兵 `2.4 + 1.2×加成`）；防御 `0..4`、闪避和骑乘等 `min = 0` 的条件不再被放大。
  - 对 Epic Fight capability 类别为 `SPEAR` 的物品，即使它没有 `ENTITY_INTERACTION_RANGE` 属性加成（Epic Fight 自带长矛即如此），也会把碰撞箱与攻击条件对齐到 `2.0/2.4 + 加成`，避免寻路停步为 2.0/2.4 而长矛碰撞箱仍为 1.0；其他无加成武器保持原有行为。
  - 新增 `EpicColoniesGuardAnimationMixin`：在攻击动画（包括 `ATTACKING` 有效帧之后的恢复段）完全结束前，不允许 Epic Colonies 开始防御。原版 `CitizenGuardHandler.canStartGuard()` 只检查 `attacking()`，因此恢复段可以启动防御并覆盖攻击动画。此修改只延迟下一次防御，不阻止正常攻击。
- 骑兵使用 Epic Fight SPEAR 类别：
  - 后勤主手物品列表与服务端校验现在对骑兵额外接受 Epic Fight capability 中类别为 `SPEAR` 的物品（如 Epic Fight / Epic Knights / Antique Legacy 的长矛），不再只认 MineColonies 的 `ItemSpear`。**AUTO 仍是原版自动装备逻辑，只会自动使用 MineColonies 长矛；要让骑兵使用模组长矛，请在后勤中把主手设为具体长矛（EXACT）。**
  - 新增 `EpicColoniesCavalryMountMixin`：骑兵骑乘时使用动态骑乘战斗行为。主手为 Epic Fight `SPEAR` 类别时播放 Epic Fight 自带的 `SPEAR_MOUNT_ATTACK`，并以与寻路和碰撞箱一致的骑兵 reach（`2.4 + 1.2×武器加成`）作为起手距离；其他已武装武器保持原来的 `SWORD_MOUNT_ATTACK` 和 1.8 格范围。每次攻击都会重新检查主手，因此骑乘后再由后勤换成长矛也能正确切换。
  - Epic Colonies 本身没有专门的骑兵攻击动画；其骑乘 AI 使用 Epic Fight 通用的 `MOUNT_HUMANOID_BEHAVIORS`（固定 `SWORD_MOUNT_ATTACK`、距离 `0..1.8`）。Epic Fight 的玩家版 `SPEAR` moveset 已包含 `SPEAR_MOUNT_ATTACK`，但该 mob 行为不会自动读取它，因此需要上述 Mixin 才能在骑兵骑乘时真正播放长矛骑乘动画。
  - 可选 Mixin 插件现在同时检查 `epicfight` 与 `epic_colonies`，新增两个 Epic Colonies Mixin 的 `mixinDecision` 会记录 `epicFightLoaded` / `epicColoniesLoaded`；新增探针 `CT_PROBE mountedCavalry ... category=... attackReach=... animation=...`。
- 说明：本次改动已完成编译和静态检查，但未启动游戏做实机测试；重启后请用 `latest.log` 中的 `CT_PROBE` 验证上述 Mixin 与距离/动画结果。

### English

- Knight animation twitch analysis and fix:
  - The latest log confirms `EpicFightGuardReachMixin` and `EpicFightAttackDistanceMixin` are active, with no mixin/attack errors. Only one weapon-style transition was sampled, so frequent style switching is not supported by the log. The issue is in the shared distance/guard conditions: `TargetInDistance` is generic, and 0.5.4 added the weapon bonus to every condition with `max >= 2.0`. Epic Colonies' guard condition (`0..4`) was therefore extended to long range, while the attack condition (`min > 0, max = 3`) became `3 + bonus`, one block longer than the real pathing stop/hit collider (`2 + bonus`). Guards started attacks outside their hitbox, whiffed and retried, and selected guard behavior from far away; the guard stance is a composite living animation that can overlay attack recovery, making the attack look repeatedly interrupted.
  - `EpicFightAttackDistanceMixin` now only adjusts attack conditions (`min > 0` and `max >= 2.0`) and aligns their upper bound exactly with pathing stop distance and `LivingEntityPatch.getReach`: `2.0 + bonus` (`2.4 + 1.2×bonus` for cavalry). Guard (`0..4`), dodge and mounted conditions with `min = 0` are no longer extended.
  - For items whose Epic Fight capability category is `SPEAR`, even without an `ENTITY_INTERACTION_RANGE` attribute (Epic Fight's own spears), the collider and attack conditions are aligned to `2.0/2.4 + bonus`. This prevents pathing at 2.0/2.4 while the spear collider remains at 1.0; other weapons without a bonus keep their previous behavior.
  - Added `EpicColoniesGuardAnimationMixin`: Epic Colonies may not start guarding until the current attack animation has fully ended, including the recovery phase after the `ATTACKING` contact frames. Vanilla `CitizenGuardHandler.canStartGuard()` only checked `attacking()`, so recovery could start a guard and overlay the attack animation. This only delays the next guard; regular attacks are unaffected.
- Cavalry Epic Fight SPEAR category:
  - The logistics main-hand list and server validation now additionally accept items whose Epic Fight capability category is `SPEAR` (Epic Fight / Epic Knights / Antique Legacy spears) for cavalry, instead of only MineColonies' `ItemSpear`. **AUTO still uses vanilla automatic equipment logic and only automatically uses the MineColonies spear; select a specific spear (EXACT) in logistics to use a modded spear.**
  - Added `EpicColoniesCavalryMountMixin`: mounted cavalry use a dynamic mounted combat behavior. With an Epic Fight `SPEAR` item they play Epic Fight's own `SPEAR_MOUNT_ATTACK` and use the cavalry reach matching pathing and the attack collider (`2.4 + 1.2×bonus`); every other armed weapon keeps the previous `SWORD_MOUNT_ATTACK` and 1.8-block range. The main hand is rechecked for every attack, so a spear equipped by logistics after mounting is picked up as well.
  - Epic Colonies has no dedicated cavalry attack animation; its mounted AI uses Epic Fight's generic `MOUNT_HUMANOID_BEHAVIORS` (hard-coded `SWORD_MOUNT_ATTACK`, distance `0..1.8`). Epic Fight's player `SPEAR` movesets already include `SPEAR_MOUNT_ATTACK`, but that mob behavior does not read it automatically, which is why the mounted mixin is needed to actually play the spear mount attack.
  - The optional mixin plugin now checks both `epicfight` and `epic_colonies`; the new Epic Colonies mixin decisions log `epicFightLoaded` / `epicColoniesLoaded`. Added probe `CT_PROBE mountedCavalry ... category=... attackReach=... animation=...`.
- Note: these changes were compiled and statically checked but not run in-game. Restart and verify the mixins and distance/animation results through `CT_PROBE` in `latest.log`.

## 0.5.4 — 2026-12-30

### 中文

- 首领侍卫武器清单现在同时接受原有 Epic Knights `twoHanded` 武器以及 Epic Fight 中具备双手操作风格的武器（包括长枪/长剑等单手与双手两用武器，以及双手专用大剑、太刀、打刀等）。Epic Fight 的 SWORD/DAGGER 类别中 TWO_HAND 风格实际是双持，不算双手操作，已排除；可用 Epic Fight capability 无法判断时回退到 Epic Knights 的 `twoHanded` 配置。
- 后勤物品列表改为按 Tier 分组显示：分组标题单独一行，只显示 Tier 5、4、3、2、1（中文为五级到一级）；无法分类的武器统一归入 Tier 0（零级）。每个 Tier 内物品按护甲等效值（护甲 + 4×韧性）或主手攻击力从高到低排序。移除了物品行的 T 分级/材质文字标签。
- 分组标题颜色根据当前所选建筑能否使用该 Tier 决定：所有选中建筑均可使用时为白色，否则为红色；悬停红色标题显示“有X座建筑无法使用此等级装备”。判定使用与 MineColonies 一致的建筑上限：护甲按兵营等级等效（门房 1/2/3 级等效 1/3/5），武器按 `getMaxEquipmentLevel`（达到最高建筑等级时为无上限，门房按原版覆盖规则）。建筑等级不足时，运行期 EXACT 规则会在该建筑上自动回退到原版 AUTO 装备逻辑（不会强行使用超限物品）；本次 UI 的红色分组与计数是提前提示哪些选中建筑不支持该等级。
- 骑士盾牌与骑兵盾牌槽位只列出真正的 `ShieldItem` 盾牌，排除 EpicKnights 等“可格挡武器”被 MineColonies 宽泛盾牌判定误判为盾牌的情况；骑兵主手仍严格只允许 MineColonies 自己的长矛（`ModEquipmentTypes.spear`，即 `itemStack.is(ModItems.spear)`），EpicKnights/Antique Legacy 的 SwordItem 长枪不会出现在骑兵武器中。MineColonies 骑兵可以装备盾牌：`EntityAICavalry` 会加入 OFFHAND 盾牌 GuardGear，`JobCavalry.ignoresDamage` 在研究 SHIELD_USAGE 且背包有盾牌时用盾牌抵挡弹射物/爆炸伤害。
- 修复 Epic Fight 可选 Mixin 被“loaded too early”拒绝的问题：上版本探针日志显示 `EpicFightGuardReachMixin target ... was loaded too early`，原因是 Mixin 插件为了判断模组存在而提前加载了 EpicFight target 类，导致两个 EpicFight Mixin 实际未应用。现在改用 FML 早期 `LoadingModList` 判断模组存在，不触碰 target 类；重启后 `CT_PROBE` 应出现 `active mixin=EpicFightGuardReachMixin` / `active mixin=EpicFightAttackDistanceMixin` 以及 `epicCondition`/`epicReach` 记录。

### English

- The Huscarl weapon list now accepts both the previous Epic Knights `twoHanded` weapons and weapons with an Epic Fight two-handed style (dual-use longswords/spears plus two-handed-only greatswords, tachi, uchigatana, etc.). Epic Fight's SWORD/DAGGER TWO_HAND style is dual-wielding rather than two-handed operation and is excluded; if the Epic Fight capability cannot be determined, the Epic Knights `twoHanded` flag is used as fallback.
- Logistics items are grouped by Tier: each tier has its own header row showing Tier 5, 4, 3, 2, 1 (五级 to 一级 in Chinese); unclassifiable weapons are grouped into Tier 0 (零级). Within a tier, items are sorted high-to-low by effective armour (armour + 4×toughness) or main-hand attack damage. Removed the per-item T/material grade text.
- Tier headers are white when every selected building can use that tier and red otherwise; hovering a red header shows "有X座建筑无法使用此等级装备". The check mirrors MineColonies limits: armour uses building level equivalent (Gatehouse 1/2/3 → 1/3/5), weapons use `getMaxEquipmentLevel` (unlimited at max building level, with the Gatehouse override). At runtime an EXACT rule above a building's limit falls back to vanilla AUTO for that building/slot; the red headers and counts are an early warning.
- Knight/Cavalry shield slots now list only real `ShieldItem` shields, excluding block-capable weapons that MineColonies' broad shield check incorrectly accepts. Cavalry main-hand still strictly allows only MineColonies' own spear (`ModEquipmentTypes.spear`, i.e., `itemStack.is(ModItems.spear)`); EpicKnights/Antique Legacy SwordItem spears do not appear there. MineColonies cavalry can equip shields: `EntityAICavalry` adds an OFFHAND shield GuardGear and `JobCavalry.ignoresDamage` uses it for projectile/explosion damage when SHIELD_USAGE is researched and a shield is in inventory.
- Fixed the Epic Fight optional mixins being rejected as "loaded too early": probes showed `EpicFightGuardReachMixin target ... was loaded too early` because the mixin plugin loaded the target class while testing mod presence, so both EpicFight mixins were actually not applied. The plugin now uses FML's early `LoadingModList` instead of touching the target class. After restart, `CT_PROBE` should contain `active mixin=EpicFightGuardReachMixin` / `active mixin=EpicFightAttackDistanceMixin` and `epicCondition`/`epicReach` lines.

## 0.5.3 — 2026-12-30

### 中文

- 后勤装备列表悬停显示物品原有 Tooltip（名称、属性、附魔、组件与模组提示）；列表按护甲等效值（护甲 + 4×韧性）或主手攻击力从低到高排序，并以 MineColonies 装备等级显示 `T` 分级：护甲按 `getArmorLevel` 的 T1–T5，武器/工具/远程/盾牌按对应 EquipmentType 的 `getMiningLevel`（含武器的 0–4 材质等级与远程/盾牌的耐久等级）。空间足够时同时显示 MineColonies 本地化的材质分级文案（如“T3 铁制”），空间不足时仅显示 `T3`。
- 后勤编辑改为草稿模式：点击自动/留空/物品只修改本地草稿；中间菜单左下角新增“确认/取消”按钮。确认才把全部差异按建筑类型+职业提交服务端；取消把槽位和混合状态全部恢复为最近一次服务端确认的配置。未确认直接退出后勤也会丢弃草稿。
- 雇佣/征召左侧分类标题显示人数/容量：学生、骑士学徒、弓箭手学徒（例如“学生 9/10”）；人数为当前维度殖民地中该职业市民数，容量为该维度图书馆/战斗学院/靶场对应模块的 `getMaxInhabitants()` 总和（每 250ms 刷新）。
- 征召模式下训练建筑（战斗学院、靶场）始终可见（已建成时），右侧列表标签直接追加学徒人数/容量，图标 Tooltip 也用“骑士学徒 X/Y / 弓箭手学徒 X/Y”替代卫兵统计行。
- 卫兵攻击距离问题分析与修复：
  - 上一版只在 EpicFight `LivingEntityPatch.getReach` 的武器能力基础 reach（默认约 0.2）上加武器加成，而 MineColonies 寻路停止距离为 2.0+加成；Epic Colonies 的实际攻击碰撞箱会比停步位置短，导致卫兵停在远处空挥或卡住。现在公民的 EpicFight getReach 改为与寻路一致的 `2.0 + 加成`（骑兵 `2.4 + 1.2×加成`），并保留原能力 reach 的较大值；攻击距离条件仍由 `TargetInDistance` 按 `3.0 + 加成`（骑兵 1.2 倍）扩展，形成一致的停步—起手—命中距离。
  - 可选 Mixin 插件现在会在 `ModList` 尚未就绪时按目标类存在性乐观放行，避免 EpicFight/EpicColonies 的 Mixin 被静默跳过。
  - 新增日志探针（前缀 `CT_PROBE`）：记录 mixin 应用决策与激活、`MeleeCombatAI.getAttackDistance` 的加成/结果、Epic Colonies 攻击距离条件（min/baseMax/extendedMax/目标距离/是否落在原范围/扩展范围/武器 category/style）、EpicFight 碰撞箱 reach 加成。每实体每类探针最多每 3 秒一条，便于在 latest.log 中定位停步但无法攻击的原因。

### English

- Logistics item rows now show the item's original Tooltip (name, attributes, enchantments, components and mod tooltips). Items are sorted ascending by effective armour (`armour + 4×toughness`) or main-hand attack damage, and display MineColonies equipment grades as `T` tiers: armour uses `getArmorLevel` T1–T5; weapons/tools/ranged/shields use the relevant EquipmentType's `getMiningLevel` (0–4 material tiers for weapons and durability-based tiers for ranged/shields). When width permits, the localized MineColonies grade wording is shown too (for example "T3 Iron"); otherwise only `T3`.
- Logistics editing is now draft-based: Auto/Empty/item clicks only change the local draft; Confirm/Cancel buttons were added at the bottom-left of the centre menu. Confirm submits all differences to the server per building type + job; Cancel restores every slot and Mixed state to the last server-confirmed configuration. Leaving Logistics without confirming also discards the draft.
- Hire/Recruit group headers now show current/capacity counts for Student, Knight trainee and Archer trainee (for example "Student 9/10"). Current counts are job holders in the colonies of the current dimension; capacities are the summed `getMaxInhabitants()` of matching Library / Combat Academy / Archery modules, refreshed every 250 ms.
- In Recruit mode, training buildings (Combat Academy, Archery) are always visible when built; their right-list labels append apprentice current/capacity and their tooltip shows "Knight trainee X/Y / Archer trainee X/Y" instead of guard totals.
- Guard attack-distance analysis and fix:
  - The previous version added the weapon bonus only to Epic Fight's capability base reach (about 0.2 by default), while MineColonies pathing stopped at 2.0 + bonus; the actual Epic Colonies attack collider could therefore be shorter than the stopping distance, leaving guards swinging out of range or stuck. For citizens, Epic Fight's `getReach` now returns the same `2.0 + bonus` base as pathing (cavalry `2.4 + 1.2×bonus`), keeping the larger of that and the original capability reach. The `TargetInDistance` attack condition remains extended to `3.0 + bonus` (cavalry ×1.2), aligning stop distance, attack initiation and hit reach.
  - The optional mixin plugin now falls back to optimistic application when ModList is not ready yet, so EpicFight/EpicColonies mixins are not silently skipped.
  - Added `CT_PROBE` diagnostic logs: mixin application decisions/activation, `MeleeCombatAI.getAttackDistance` bonus/result, Epic Colonies attack condition (min/baseMax/extendedMax/target distance/in base or extended range/weapon category/style) and Epic Fight collider reach. Each probe is throttled to one line per entity per type every 3 seconds so latest.log can be used to diagnose stop-but-no-attack cases.

## 0.5.2 — 2026-12-29

### 中文

- 简化后勤界面文本：左栏仅保留“后勤”标题、一排四个建筑小屋物品图标和职业列表；建筑图标在方框内向右下各移动 1 像素，悬停 Tooltip 改为“数量 建筑名”（如“92 卫兵塔”），职业也使用同样简化的“数量 职业名”Tooltip。移除左栏的副标题、分区标题、选中摘要和置灰提示。
- 中栏标题改为“所选建筑·所选职业·默认装备”；移除“作用范围”“各部位默认装备”“选择「头盔」”等标题。装备槽显示部位名和当前值（自动/留空/物品名/混合）；右侧是自动/留空按钮、搜索栏和物品列表。
- 建筑与职业均改为多选：非置灰项点击可切换选中/取消；置灰项点击会清除两侧选择并只选中该项。移除已选项目时，会清理因此失去全部支持的对侧已选项，避免继续显示无支持的选择。
- 主手/副手槽位按职业分化：骑士武器/骑士盾牌、弓箭手武器、神射手武器、首领侍卫武器、骑兵武器/骑兵盾牌；选择多个职业时同时显示每个职业的武器栏位。护甲槽位在所选建筑与职业的兼容组合间共享；若同一槽位在不同组合中的配置不同，显示“混合”，应用时统一写入所有目标组合。
- 中栏搜索栏改用与库存模式一致的 `EditBox`（带边框、聚焦、长度限制、提示文本和光标），并复用库存模式的 Just Enough Characters 拼音匹配逻辑，支持全拼、首字母和物品 ID 搜索。
- 底部操作提示改为“选择工作建筑与对应职业，并配置其默认装备”。
- 按手持武器联动卫兵攻击距离：`MeleeCombatAI.getAttackDistance()` 附加武器 `ENTITY_INTERACTION_RANGE` 正值，从而影响 MineColonies 的寻路停止距离与近战攻击距离；Epic Fight 的 `TargetInDistance` 条件对 MineColonies 公民附加相同加成（仅对 max >= 2.0 的条件，骑兵按 1.2 缩放），让 Epic Colonies 的长矛等武器可以从更远处开始攻击；配合上一版的 `LivingEntityPatch.getReach`，攻击碰撞箱也会读取同样加成。Mixin 仍只在安装 Epic Fight 时启用。
- 说明：该距离联动会把武器上的实体交互距离同时用于寻路停止距离、Epic Colonies 攻击触发距离和 Epic Fight 攻击碰撞箱；Epic Colonies 全局 `Max Attack Distance` 仍保留为基础上限（当前 3.0），武器加成在其上叠加。未做游戏内实机测试，需重启后验证。

### English

- Simplified Logistics text: the left column now has only the "Logistics" title, a row of four MineColonies hut-item icons and the job list. Icons are shifted 1 px right/down inside their boxes, and their tooltip is now "count building-name" (for example "92 Guard Tower"); job tooltips use the same "count job-name" form. Removed left-column subtitles, section headers, selection summaries and grey hints.
- The centre title is now "selected buildings · selected jobs · Default equipment"; removed the "Scope", "Default equipment per slot" and "Choose Helmet" headers. Slot rows show the slot name and current value (Auto / Empty / item name / Mixed); the right side has Auto/Empty buttons, the search bar and the item list.
- Building types and jobs are both multi-select: clicking a non-grey entry toggles it; clicking a grey entry clears both sides and selects only that entry. Removing a selected entry also prunes opposite entries whose only supporting selections disappeared.
- Main-hand/off-hand slots are now split by job: Knight weapon/shield, Archer weapon, Marksman weapon, Huscarl weapon and Cavalry weapon/shield. Selecting several jobs shows every job's weapon slots at once. Armour slots are shared across compatible selected building/job pairs; differing rules for the same slot display as "Mixed" and applying a choice writes it to all target pairs.
- The centre search bar now uses an `EditBox` like Stock mode (bordered, focused, length-limited, hint and cursor) and reuses the Stock view's Just Enough Characters pinyin matching (full pinyin, initials and item IDs).
- Bottom help text is now "Select work buildings and matching jobs, then configure their default equipment".
- Weapon-based guard reach integration: `MeleeCombatAI.getAttackDistance()` adds the weapon's positive `ENTITY_INTERACTION_RANGE` bonus, affecting MineColonies pathing stop distance and melee range; Epic Fight's `TargetInDistance` condition adds the same bonus for MineColonies citizens (only for conditions with max >= 2.0; cavalry scaled by 1.2), allowing Epic Colonies spear guards to start attacks farther away; combined with the previous `LivingEntityPatch.getReach` extension, attack colliders use the same bonus. These mixins still apply only when Epic Fight is installed.
- Note: weapon interaction-range bonuses now affect pathing stop distance, Epic Colonies attack initiation distance and Epic Fight attack colliders together. Epic Colonies' global `Max Attack Distance` remains the base cap (currently 3.0), with the weapon bonus added on top. No in-game testing was performed; restart and verify in game.

## 0.5.1 — 2026-12-29

### 中文

- 后勤界面改为三栏布局：左侧为建筑类型（使用对应建筑小屋物品图标，排成一行）与职业选择，中间为装备槽和物品选择，右侧预留给后续附魔/装饰模块。左侧建筑图标悬停 Tooltip 显示本殖民地该类型建筑总数；职业行显示当前范围内的人数。
- 建筑与职业改为双向兼容选择：当前职业不支持的建筑、当前建筑不支持的职业会置灰；点击置灰项会清除两侧选择并只选中被点击项，解除另一侧选择后可重新选择。中心装备区仅在建筑与职业同时选中的兼容组合下显示槽位和物品列表。
- 调查并部分支持 Antique Legacy 的“+X 实体交互距离”：该词条来自 Epic Knights 的 `MedievalWeaponItem.createAttributeModifiersBuilder`（写入 `Attributes.ENTITY_INTERACTION_RANGE`，id 为 `magistuarmory:base_entity_interaction_range_id`，数值来自武器配置的 `bonusAttackReach`），不是 Epic Fight 自己添加的词条。Epic Fight 的 Collider 只对玩家读取该实体属性，对卫兵（非玩家实体）不会自动生效。新增 EpicFight 条件 Mixin，让公民/卫兵的 `LivingEntityPatch.getReach` 读取主手物品的该属性加成；该 Mixin 只在安装 Epic Fight 时启用。
- 注意：Epic Colonies 的卫兵攻击触发距离目前由其配置 `Max Attack Distance`（默认 3.0）统一限制，且 MineColonies 的近战寻路停止距离仍是 2.0，因此本次只把武器 reach 接入 Epic Fight 的攻击碰撞箱；要让长矛在更远处开始攻击，还需要同时调整 Epic Colonies / MineColonies 的攻击距离与寻路逻辑，或调大 Epic Colonies 的该配置（会影响所有武器，需自行权衡）。

### English

- Reworked the Logistics UI into three columns: building types (using the actual MineColonies hut item icons in one row) and jobs on the left, equipment slots and item selection in the centre, and a placeholder for future Enchantment/Decoration modules on the right. Hovering a building icon shows a tooltip with the total number of that building type in this colony; each job row shows its current-scope headcount.
- Added two-way building/job compatibility: buildings not supported by the current job and jobs not supported by the current building are greyed out. Clicking a greyed entry clears both sides and selects only the clicked entry; clearing one side lets you pick again. The centre equipment area appears only for a compatible building + job pair.
- Investigated Antique Legacy's "+X entity interaction range": it comes from Epic Knights' `MedievalWeaponItem.createAttributeModifiersBuilder` (it writes `Attributes.ENTITY_INTERACTION_RANGE` with id `magistuarmory:base_entity_interaction_range_id`, using the weapon config's `bonusAttackReach`), not from Epic Fight itself. Epic Fight's Collider only reads that entity attribute for players, so guards (non-player entities) gain nothing automatically. Added a conditional EpicFight mixin so citizens'/guards' `LivingEntityPatch.getReach` reads the main-hand item's bonus; it is enabled only when Epic Fight is installed.
- Note: Epic Colonies currently gates guard attack initiation by its global `Max Attack Distance` config (default 3.0), and MineColonies' melee pathing still stops at 2.0. This release therefore only applies the weapon reach to Epic Fight's attack collider. To start attacks from farther away with spears, Epic Colonies / MineColonies attack-distance and pathing logic would need further changes, or the Epic Colonies config value can be raised (which affects all weapons and should be tuned carefully).

## 0.5.0 — 2026-12-29

### 中文

- 防卫模式新增“后勤”子模式，暂时与“战争艺术”一起解锁。后勤模式不选中建筑、不显示右侧建筑列表，只按“建筑类型 + 职业”配置默认装备；配置按殖民地保存，地图左侧面板直接编辑，选择后立即同步到服务端。
- 支持四类设施及实际岗位：卫兵塔（骑士/弓箭手/神射手/首领侍卫）、军营塔（骑士/弓箭手/德鲁伊/神射手/首领侍卫）、门房（骑士/弓箭手）、马厩（骑兵）。槽位包含头盔、胸甲、护腿、靴子、主手与副手；德鲁伊没有常规武器槽，首领侍卫与远程职业不显示副手盾牌槽。
- 每个槽位支持“自动（原版）”“指定物品”“留空（不请求）”。指定装备只按物品 ID 匹配（忽略耐久与组件），使用精确物品请求通道；未指定部位继续原版请求。取消指定或改为留空时，会取消旧的后勤物品请求及原版同类 Tools 请求，避免重复囤积。
- 指定装备保留原版等级上限、取消下限：5 级卫兵塔可以指定 1 级护甲；护甲上限按建筑等效等级（门房等级 1/2/3 分别等效 1/3/5），武器上限按建筑 `getMaxEquipmentLevel()`；首领侍卫没有副手，盾牌仍要求“盾牌使用”研究。物品列表与校验按职业限制。
- Epic Fight / Epic Knights 兼容：后勤武器列表按职业与单双手过滤，骑士只列单手武器，首领侍卫只列 Epic Knights 标记为双手的武器，弓箭手/神射手/骑兵仍分别只列弓/弩/长枪；并新增精确武器战斗识别 Mixin，首领侍卫用双手非斧类武器也能正常攻击。界面显示 Epic Knights 武器的“单手/双手”标记。
- 修复模组护甲等级缓存不刷新：`Compatibility.getItemLevel` 对 `ArmorItem` 改为实时读取当前物品属性，解决 Property Modifier / Antique Legacy 配置修改后物品属性达到 5 级而 MineColonies 仍按启动缓存旧等级识别的问题。
- 修复首领侍卫与盾牌的原版不一致：从首领侍卫的装备档位列表移除副手盾牌，不再请求或装备盾牌。
- 修复 Epic Knights / Antique Legacy 数据包无法改武器类别：Epic Fight 会优先读取 `data/<namespace>/capabilities/weapons/<item>.json` 直接能力文件，`item_keyword` 正则只对没有直接文件的物品生效。已在数据包 `Epic_Knights_Antique_Weapon_Tweak` 中为受影响的 10 把 Antique Legacy 武器生成直接覆盖文件：`iron_xiphos`、`iron_spatha`、`iron_early_spatha`、`iron_celtic_sword` → `epicfight:longsword`；`iron_rhomphaia` → `epicfight:greatsword`；`iron_doru`/`iron_retiarius`/`iron_sarissa` → `epicfight:spear`；`iron_eagle_standard`/`iron_weathered_eagle_standard` → `epicfight:axe`。原 `item_keyword` 文件保留。需重新进世界/重启游戏使数据包与装备属性重新加载。

### English

- Added a Logistics sub-mode under Defense, temporarily unlocked with The Art of War. It does not select huts or show the right-hand hut list; equipment defaults are configured by building type + job and saved per colony, edited in the map's left panel with immediate server sync.
- Covered Guard Tower (Knight/Archer/Marksman/Huscarl), Barracks Tower (Knight/Archer/Druid/Marksman/Huscarl), Gatehouse (Knight/Archer) and Stable (Cavalry). Slots are helmet, chestplate, leggings, boots, main hand and off hand; Druids have no regular weapon slot, and Huscarls/ranged jobs do not show an offhand shield slot.
- Each slot supports Auto (vanilla), Exact item and Empty (do not request). Exact items match only the item ID (ignoring damage/components) and use a precise item request channel; untouched slots keep vanilla requests. Changing or clearing a rule cancels the old logistics item request and vanilla Tool requests for that slot.
- Exact items keep vanilla upper level limits but no longer have vanilla lower limits (a level-5 Guard Tower can use level-1 armor). Armor limits follow building level equivalent (Gatehouse 1/2/3 → 1/3/5); weapon limits use `getMaxEquipmentLevel()`. Huscarls never get an offhand shield; shields still require Shield Usage research.
- Epic Fight / Epic Knights compatibility: the item list filters by job and handedness — Knights list only one-handed weapons and Huscarls only Epic Knights weapons marked two-handed; Archer/Marksman/Cavalry still list bow/crossbow/spear. A combat mixin lets Huscarls attack with configured two-handed non-axe weapons, and the UI shows One-handed/Two-handed tags.
- Fixed stale modded armor tiers: `Compatibility.getItemLevel` now computes `ArmorItem` levels live from current item attributes, so configs that raise armor/toughness to level 5 are recognized even when the startup cache disagrees.
- Fixed the vanilla Huscarl/shield inconsistency by removing the offhand shield entry from Huscarl gear tiers.
- Fixed Epic Fight weapon-category data packs being ignored: Epic Fight prefers direct `data/<namespace>/capabilities/weapons/<item>.json` files, while `item_keyword` regexes only apply to items without a direct file. Added direct overrides to the `Epic_Knights_Antique_Weapon_Tweak` data pack for all 10 affected Antique Legacy weapons (`iron_xiphos`/`iron_spatha`/`iron_early_spatha`/`iron_celtic_sword` → `epicfight:longsword`; `iron_rhomphaia` → greatsword; `iron_doru`/`iron_retiarius`/`iron_sarissa` → spear; `iron_eagle_standard`/`iron_weathered_eagle_standard` → axe). Existing keyword files are kept. Re-enter the world/restart to reload the data pack and item attributes.

## 0.4.9 — 2026-12-29

### 中文

- 新增研究“征兵制”（Conscription）：父节点“战争艺术”，深度 4，前置建筑为 5 级兵营，研究费用 8 个 `minecraft:shield`，描述“拿起武器，朋友们！”，效果“解锁征召模式，批量补充兵源”。“征召”子模式现在必须完成“征兵制”才会出现在防卫栏；仅完成“战争艺术”时防卫栏只有“部署”。
- 将远距离实体追踪扩展到入侵者与雇佣兵：`CitizenTrackingMixin` 的绕过条件由 `AbstractEntityCitizen` 扩展为 `AbstractEntityCitizen`（公民/访客）、`AbstractEntityMinecoloniesRaider`（所有入侵者）与 `EntityMercenary`（雇佣兵）。它们同样保留 MineColonies 的 256 区块（4096 格）追踪范围，只绕过原版的玩家渲染距离封顶和客户端区块追踪检查；其他实体仍保持原版行为。
- 修复 0.4.8 在远距离（实测约 220–240 格外）出现的公民标记大量抖动：进一步核对原版代码发现 `ClientPacketListener` 收到移动包调用的是 `LivingEntity.lerpTo`，它只把目标写入 `lerpX/lerpY/lerpZ/lerpSteps`，真正把目标逐步应用到当前位置的是客户端 `LivingEntity.aiStep`。远距离实体位于客户端未加载区块而不在 `ClientLevel.tickingEntities`，客户端 tick 和目标步进都不会执行；0.4.8 的 `Entity.lerpTo` Mixin 对覆盖了该方法的 `LivingEntity` 子类也不生效，于是地图标记的位置状态不一致并产生抖动/跳动。删除旧 Mixin，新增客户端 `FarTrackedEntityTickMixin`：在 `ClientLevel.tickEntities` 开头，对客户端未加载区块中的远距离公民/访客/入侵者/雇佣兵先执行 `setOldPosAndRot()`，再按原版 `Entity.lerpPositionAndRotationStep` 的相同公式（`Mth.lerp`、`Mth.rotLerp` 后 `setPos`/`setRot`）消费一次 `lerpSteps` 并递减，从而让未加载区块中的远距离实体也按正常客户端 tick 节奏平滑移动。`LivingEntityLerpAccessor` 仅用于读写这些插值字段。
- 远距离抖动与远程读取失败的距离关联分析：实例的 `options.txt` 中 `renderDistance:12`、`simulationDistance:32`，所以 220–240 格附近出现的边界不是模拟距离，而是客户端渲染距离/客户端区块加载边界（192 格再加区块边界与测试距离误差）。客户端未加载区块时，客户端没有实体 tick，之前也没有区块内的方块实体数据；远程读取蓝图/货物功能此前改为在服务端读取目标区块，正是为了绕过客户端未加载区块的数据缺失。现在日志中仍有大量 `RemoteBuildingService` 错误，但具体是 Domum Ornamentum 方块实体状态不匹配（`Invalid block entity domum_ornamentum:materially_retexturable ... got Block domum_ornamentum:cream_bricks`）导致的远程维修扫描报错，与距离和本次公民抖动不是同一原因。之前未定位的“公民在两个地点间来回抽搐”如确实是世界内实际实体移动，则与本次仅影响地图雷达插值的抖动不能直接认定为同一原因；本次修复的是 0.4.8 远距离实体追踪引入的地图标记反跳。

### English

- Added research "Conscription": parent The Art of War, depth 4, level-5 Barracks requirement, cost 8 `minecraft:shield`, subtitle "Take up arms, friends!", effect "Unlocks Recruit mode for replenishing troops in bulk". The Recruit sub-mode now appears in the Defense bar only after Conscription is complete; with only The Art of War, Defense shows only Deploy.
- Extended far-entity tracking to raiders and mercenaries: `CitizenTrackingMixin` now bypasses the vanilla view-distance cap/chunk-tracked check for `AbstractEntityCitizen` (citizens/visitors), `AbstractEntityMinecoloniesRaider` (all raider types) and `EntityMercenary`, while keeping MineColonies' 256-chunk (4096-block) tracking range. Other entities keep vanilla behaviour.
- Fixed the heavy jitter of distant citizen markers observed around 220–240 blocks in 0.4.8: closer inspection showed that `ClientPacketListener` calls `LivingEntity.lerpTo` for movement packets; it only stores targets in `lerpX/lerpY/lerpZ/lerpSteps`, and the actual step toward those targets happens in the client-ticking `LivingEntity.aiStep`. Far entities in client-unloaded chunks are not in `ClientLevel.tickingEntities`, so neither their client tick nor that interpolation step ran; the 0.4.8 `Entity.lerpTo` mixin also had no effect on LivingEntity subclasses that override the method. The stale/pending position state made Diorama markers jitter/jump. Removed the old mixin and added client `FarTrackedEntityTickMixin`: at the start of `ClientLevel.tickEntities`, far tracked citizens/visitors/raiders/mercenaries in client-unloaded chunks first get `setOldPosAndRot()`, then consume one `lerpSteps` step using the same arithmetic as vanilla `Entity.lerpPositionAndRotationStep` (`Mth.lerp`/`Mth.rotLerp` followed by `setPos`/`setRot`) and decrement the step count, so they move smoothly at the normal client tick cadence. `LivingEntityLerpAccessor` only exposes those interpolation fields.
- Analysis of the distance correlation: this instance's `options.txt` has `renderDistance:12` and `simulationDistance:32`, so the boundary near 220–240 blocks is the client render-distance / client chunk-loading boundary (192 blocks plus chunk edges and measurement margin), not simulation distance. Outside client-loaded chunks there is no client entity tick and previously no client-side block-entity data; remote blueprint/inventory reading was moved to the server precisely to avoid missing client data outside loaded chunks. The current log still has many `RemoteBuildingService` errors, but those are Domum Ornamentum block-entity state mismatches (`Invalid block entity domum_ornamentum:materially_retexturable ... got Block domum_ornamentum:cream_bricks`) during remote repair scans, unrelated to distance and to this jitter. The earlier unresolved "citizen pacing back and forth between two places" cannot be confirmed as the same issue if it was actual in-world entity movement; this fix addresses the map-marker oscillation introduced by 0.4.8's far entity tracking.

## 0.4.8 — 2026-12-29

### 中文

- 移除 0.4.7 的绿色静态方块补画（删除 FarCitizens 叠加层），改用真正的客户端实体让 Diorama 原生雷达渲染远距离公民。
- 核实 MineColonies 1.1.1448 的实体注册：公民、访客以及野蛮人/海盗/木乃伊/亚马逊等全部入侵者都统一使用 `setTrackingRange(256)`，即 256 区块（4096 格）的客户端追踪范围；代码中入侵者并没有比公民更大的追踪范围。原版 `ChunkMap.TrackedEntity.updatePlayer` 又用 `min(实体追踪范围, 玩家渲染距离 × 16)` 封顶并检查目标区块是否在玩家追踪视图内，所以渲染距离 12 区块时所有 256 区块范围的实体都会在 12 区块处被客户端停止接收。MineColonies 的强制加载区块票据（中心区块票据等级 33-2=31，ENTITY_TICKING）让殖民地照常运算，因此出现了“殖民地继续工作但远距离公民从地图消失”的现象。
- 新增 common Mixin `CitizenTrackingMixin`（作用于 `net.minecraft.server.level.ChunkMap$TrackedEntity`）：仅对 `AbstractEntityCitizen`（公民与访客）绕过原版的玩家渲染距离封顶（固定返回 256 区块上限，保留 MineColonies 的 4096 格追踪范围）和 `isChunkTracked` 区块追踪检查。其他实体（包括入侵者、玩家、动物）仍走原版逻辑。服务端照常通过实体追踪包发送这些公民的位置、旋转和实体数据，客户端 `ClientLevel.addEntity` 会把它们加入实体存储（即使对应区块未在客户端加载），因此 Diorama 的 `Radar.collect(level.entitiesForRendering())` 会像附近公民一样把它们纳入原生雷达，使用原生图标/样式、悬停和 Tooltip，位置更新频率沿用 MineColonies 的实体更新间隔（公民 `setUpdateInterval(2)`），接近实时。
- 新增客户端 Mixin `CitizenFarInterpolationMixin`（作用于 `Entity.lerpTo`）：客户端未加载区块中的远距离公民不会进入 `ClientLevel.tickingEntities`，因此不会正常执行 tick 来刷新 `xo/yo/zo/…O` 旧坐标；在 Diorama 用 partialTick 插值 `xo→当前坐标` 时会从旧位置偏移。现在对这些客户端未加载区块的公民，在移动包调用 `lerpTo` 前把旧坐标快照为当前位置，使原生雷达标记按每个移动包的实时位置平滑移动，避免静态或滞后显示。
- 说明：此方案仍受 MineColonies 的 4096 格实体追踪范围限制，不能无限远；客户端未加载区块内的远距离实体不会正常 tick，因此其完整公民外观/皮肤可能需要等实体进入客户端已加载区块后才会初始化（远距离先用实体默认外观显示）；同时所有位于玩家 4096 格内的殖民地公民与访客都会通过原版实体追踪持续同步，超大殖民地会增加一定网络流量。需重启游戏后实测。

### English

- Removed the static green-block overlay from 0.4.7 (deleted the FarCitizens overlay) and switched to real client entities so Diorama's native radar renders distant citizens.
- Verified MineColonies 1.1.1448 entity registration: citizens, visitors and all raiders (barbarians, pirates, mummies, amazons and their variants) use the same `setTrackingRange(256)`, meaning 256 chunks / 4096 blocks. Raiders have no larger tracking range in code. Vanilla `ChunkMap.TrackedEntity.updatePlayer` then caps every entity by `min(entity tracking range, player render distance * 16)` and requires the entity's chunk to be tracked by the player, so at render distance 12 chunks every 256-chunk entity stops being sent to the client at 12 chunks. MineColonies' forced chunk tickets (centre chunk ticket level 33-2=31, ENTITY_TICKING) keep colonies ticking, explaining why the colony works while far citizens vanish from the map.
- Added common mixin `CitizenTrackingMixin` (on `net.minecraft.server.level.ChunkMap$TrackedEntity`): only for `AbstractEntityCitizen` (citizens and visitors), skip vanilla's render-distance cap (report the 256-chunk limit, keeping MineColonies' 4096-block tracking range) and the `isChunkTracked` check. Other entities (raiders, players, animals) keep vanilla behaviour. The server still sends position/rotation/entity-data tracking packets for these citizens, and client `ClientLevel.addEntity` keeps them in entity storage even when the corresponding client chunk is not loaded. Diorama's `Radar.collect(level.entitiesForRendering())` therefore includes them with its native icons/style, hover and tooltips, with positions updated at MineColonies' entity update interval (`setUpdateInterval(2)` for citizens), effectively near real-time.
- Added client mixin `CitizenFarInterpolationMixin` (on `Entity.lerpTo`): distant citizens in client-unloaded chunks are not in `ClientLevel.tickingEntities`, so their normal tick never refreshes previous-position fields (`xo/yo/zo/...O`). Diorama interpolates `xo → current position` with partialTick and would show them offset from stale positions. Before a movement packet's `lerpTo` updates position, the previous position fields are now snapshotted to the current position for those far, client-unloaded citizens, so the native radar marker follows each movement packet smoothly.
- Limits: this still respects MineColonies' 4096-block entity tracking range and is not unlimited; far client entities in unloaded chunks are not client-ticked, so full citizen appearance/skin may initialize only once they enter client-loaded chunks (far ones initially use default entity appearance); and all colony citizens/visitors within 4096 blocks now continuously sync via vanilla entity tracking, which adds some network traffic in very large colonies. In-game testing after restart is required.

## 0.4.7 — 2026-12-28

### 中文

- 修复 0.4.6 引入的顶部左侧按钮异常过宽问题：统一宽度计算误用了不存在的翻译键 `coloniestrivia.planner.deploy`，导致按原始键名字符串的宽度撑开按钮。现在直接读取规划、防卫、退出、升级、维修、部署、征召、雇佣、住房等实际按钮文本的宽度（库存按钮使用库存文本），并保留 Diorama 标签宽度作为下限，恢复为短按钮宽度。
- 远程选择/命令范围由圆形直线距离改为 XZ 平面方形判定：玩家与目标小屋中心的水平差满足 `|dx| < 范围 且 |dz| < 范围` 才可使用，Y 高度不参与判定；范围数值不变（信使 100、传令官 200、赫尔墨斯不限，单位格）。该判定位于共享的 ResearchAccess 入口，地图选择、打开小屋以及卫队/编队命令都走同一范围门控，并与已经绘制的方形 AREA 范围提示一致；边界取严格小于。
- 为地图补充“未加载公民”显示：Diorama 的雷达只收集客户端已加载实体，超出模拟/实体追踪距离的公民没有客户端实体可用，因此会从地图消失。新增客户端叠加层 FarCitizens，遍历当前维度的殖民地视图，对客户端 `level.getEntity(entityId)` 不存在（或已移除）的公民，用殖民地视图中最后已知位置绘制一个 Diorama 被动生物样式的小方块。该显示仅在普通地图模式生效，不在规划/库存的深色遮罩模式下绘制；遵循 Diorama 的地图雷达总开关、允许雷达的服务器规则、被动生物显示开关，以及本模组的“公民：开/关”筛选。它只是最后已知位置标记，不能点击、没有实体/Tooltip，也不会让服务器继续加载区块、实体或模拟；位置随 MineColonies 的殖民地视图公民同步更新，若要公民持续真实移动和即时刷新，仍需提高服务器模拟距离。存档内已消失的未加载公民会以最后同步位置保留在地图上。

### English

- Fixed the oversized top-left mode buttons introduced in 0.4.6: the shared width calculation measured the nonexistent translation key `coloniestrivia.planner.deploy`, so the raw key name stretched the buttons. It now measures the actual button messages for Planning, Defense, Exit, Upgrade, Repair, Deploy, Recruit, Hire and Housing (and the Stock label for the Stock button), keeping Diorama's tab width as a lower bound and restoring short buttons.
- Remote selection/command range changed from circular straight-line distance to a square on the XZ plane: a target hut is allowed only when `|dx| < range` and `|dz| < range` between player and hut centre; Y does not matter. Range values are unchanged (Messenger 100, Herald 200, Hermes unlimited, in blocks). The check lives in the shared ResearchAccess gate used by map selection, opening huts and guard/formation commands, matching the square AREA range indicator already drawn; the boundary is strict.
- Added a map overlay for unloaded citizens: Diorama's radar only collects client-loaded entities, so citizens beyond the simulation/entity-tracking distance have no client entity and disappear. The new client overlay FarCitizens walks colony views for the current dimension and, for each citizen whose client `level.getEntity(entityId)` is absent (or removed), draws a small Diorama-style passive blip at the citizen's last known colony-view position. It only renders on the ordinary map, not over the dark planner/stock masks, and respects Diorama's map radar toggle, the server's radar permission rule, the passive-mob toggle and this mod's citizen filter. It is a last-known-position marker only: not clickable, no entity/tooltip, and it does not keep chunks, entities or simulation running on the server. Positions update as MineColonies syncs the colony view; continuous real movement and fresh positions still require a larger server simulation distance. Unloaded citizens already absent from the world remain on the map at their last synced position.

## 0.4.6 — 2026-12-28

### 中文

- 修复进入规划/防卫子模式后顶部按钮无法对齐的问题：规划/防卫主按钮、退出与各子模式按钮、库存/退出按钮现在共用“全局顶部工具栏按钮宽度”（取全部左侧工具栏标签的最大宽度并保留固定内边距），统一从 Diorama 的第一个标签位置起排、统一 2 像素间距；按钮宽度不再随当前模式、解锁状态或按钮所属分组变化。库存按钮排在规划/防卫之后的坐标也使用同一宽度。
- 雇佣模式下马厩只保留“马厩主管”岗位：Tooltip 不再显示骑兵；可雇佣判定、拖拽目标技能预览和岗位选择都排除骑兵。作为对应规则，征召模式下马厩只保留“骑兵”岗位，排除马厩主管。马厩之外建筑的雇佣岗位列表不变。
- 雇佣与征召模式的岗位 Tooltip 在职业名与数量之间增加空格，并整行缩进 1 个字符（中文示例 ` 马厩主管 1/1`，英文同样格式）。原先中文无空格、无缩进，英文有职业名/数量空格但无缩进。
- 征召模式的建筑 Tooltip 统一为：第一行仅为建筑名（不再带“几级”）；随后 ` 卫兵 X/Y`；再按建筑岗位模块顺序列出 ` 数量 职业`，只显示已分配数量大于 0 的卫兵职业（示例中的 A/B/C 是数量占位，实际如 ` 2 骑士`、` 1 弓箭手`）。X 为去重后的已分配卫兵数，Y 为卫兵岗位容量；马厩只统计骑兵岗位；共享雇佣上限的 Combined 模块只计一次容量。无卫兵岗位的军事建筑仍显示 ` 卫兵 0/0` 且不列职业行。
- 新增“行政 → 住房福利”子研究“就近安置”：描述“钱多事少离家近，总得占一个。”，效果“在有多处同一职业的工作机会时，公民会选择更近的一处”，深度 5，费用 8 个 `structurize:caliper`，前置建筑为 5 级学校。服务端在建筑的自动雇佣 tick 前后对比岗位模块的已分配公民，仅处理该 tick 内新出现的自动雇佣；若同殖民地另一座被设为自动雇佣（MineColonies 的自动雇佣判定：AUTO 始终自动，DEFAULT 仅在殖民地开启自动雇佣设置时自动）、同一职业、有空位且距公民住所严格更近的建筑存在，则把该公民转移到最近的那座建筑。距离以 MineColonies 的公民住所位置为基准（有住宅用住宅；无住宅则按 MineColonies 规则使用酒馆/市政厅位置）；不转移距离相等或更远的情况。仅处理真正拥有该职业的岗位模块（IAssignsJob）；学校儿童（pupil）托管、仓库快递员/矿场采石工模块和住房模块不在范围内。转移失败时会尝试放回原岗位。
- 修复日志中 `DruidCombatAIMixin` 应用失败的问题：原 Mixin 在 `DruidCombatAI` 上 `@Shadow` 继承自父类 `TargetAI` 的 `user` 字段，导致该 Mixin 在类加载时抛 `InvalidMixinException`，每次构造德鲁伊战斗 AI 都报错。现将读取方式改为在 `TargetAI` 上新增 `TargetAIAccessor`，德鲁伊友军过滤逻辑可正常应用。
- 关于公民在两地点间反复抽搐移动：本轮仅检查了现有日志和 Pathing Edition、Epic Colonies 的实现。日志没有寻路失败/卡住的直接记录，尚不能确定责任模组，因此暂不修改寻路/移动逻辑，留待后续用更针对性的复现与日志定位。可以确定的只有上述本模组德鲁伊 Mixin 失败日志，已单独修复。

### English

- Fixed top toolbar alignment after entering Planning/Defense sub-modes: the Planning/Defense main buttons, Exit and every sub-mode button, and the Stock/Exit buttons now share one global top-toolbar button width (the widest left-toolbar label plus fixed padding), one start X from Diorama's first tab and one 2 px gap. The width no longer depends on the current mode, unlock state or button group. The Stock button's X coordinate after Planning/Defense uses the same width.
- In Hire mode the stable now exposes only the Stablemaster job: its tooltip hides Cavalry, and hire-open checks, drag skill previews and the job chooser all exclude Cavalry. Symmetrically, Recruit mode keeps only Cavalry at the stable and hides Stablemaster. Other buildings' Hire job lists are unchanged.
- Hire/Recruit job tooltips now put a space between job name and counts and indent the whole line by one character (Chinese example ` 马厩主管 1/1`, English uses the same format). Previously the Chinese text had neither space nor indent; English had the name/count space but no indent.
- Recruit building tooltips are now standardized: the first line is only the building name (no level); then ` 卫兵 X/Y`; then ` count job` lines in the building's hiring-module order, showing only guard professions with an assigned count above zero (A/B/C in the example are count placeholders; real examples are ` 2 骑士` and ` 1 弓箭手`). X is the de-duplicated number of assigned guards and Y is guard capacity; the stable counts only Cavalry, and a shared Combined hiring cap is counted once. Military buildings with no guard profession still show ` 卫兵 0/0` with no profession lines.
- Added "Nearby Placement" under Administration → Housing Welfare: description "Good pay, light work, close to home—pick at least one.", effect "When the same job is available at several workplaces, citizens choose the closer one", depth 5, cost 8 `structurize:caliper`, requirement level-5 School. On the server, each building's automatic-hiring tick is bracketed to find citizens newly assigned during that tick; if another workplace in the colony is auto-hiring (MineColonies semantics: AUTO always, DEFAULT only when the colony auto-hire setting is enabled), offers the same job, has a free slot and is strictly closer to the citizen's home, the citizen is moved to the nearest such workplace. Distance is measured from MineColonies' citizen home position (their residence, or the tavern/town hall fallback when homeless); equal or farther targets are not chosen. Only modules that own their job (IAssignsJob) participate; school pupil assignment, warehouse courier/quarry modules and living modules are excluded. A failed move attempts to restore the original job.
- Fixed the log error where `DruidCombatAIMixin` failed to apply: it @Shadow-ed the `user` field inherited from TargetAI on DruidCombatAI, so the mixin threw InvalidMixinException at class load and every druid combat AI construction failed. The field is now read through a new TargetAIAccessor on TargetAI, allowing the druid friendly-target filtering to apply.
- Regarding citizens twitching back and forth between two places: this round only reviewed the existing logs and the Pathing Edition / Epic Colonies implementations. The logs contain no direct path-failure or stuck records, so the responsible mod cannot be determined; pathing/movement logic is left unchanged for now pending a more targeted reproduction and log capture. The only confirmed related defect found was this mod's own failing druid mixin logged above, which is fixed separately.

## 0.4.5 — 2026-12-28

### 中文

- 新增与“规划”同级的主模式“防卫”：主地图工具栏从左到右为“规划、防卫、库存”；打开“防卫”默认进入“部署”子模式，防卫栏还提供“征召”子模式。规划栏现在只保留升级、维修、雇佣、住房，不再包含部署。
- 研究树调整：“战争艺术”父节点由“市政规划”改为“信使”，深度由 4 改为 3；其子节点“编队训练”“战场指挥”深度由 5 改为 4，父节点仍为“战争艺术”。“战争艺术”效果描述改为“解锁防卫模式，在地图上调遣卫兵”。
- “部署”子模式右上角的装饰开关改为“选择：建筑/卫兵”切换：默认“选择：建筑”；完成“战场指挥”后解锁“选择：卫兵”。卫兵模式下可左键点击地图上的卫兵实体或右键框选卫兵实体，选中其所属的卫兵建筑并沿用既有建筑级守卫命令；该选择不依赖“信息筛选”研究，也不依赖隐藏建筑图标或公民显示过滤。未完成“战场指挥”时点击按钮显示“需要研究‘战场指挥’”Tooltip 2 秒（通过 ResearchAccess 的两秒提示机制）。移除了原先依赖 HIDDEN 图标状态/公民开关的旧卫兵框选路径；信息筛选仍只控制地图图标的主要/过滤等精简显示模式。
- “战场指挥”效果描述改为“允许在地图上直接选中卫兵下达命令”。
- “雇佣”子模式隐藏军事相关建筑：兵营、兵营塔、卫兵塔、门房、靶场、练兵场；马厩作为特殊建筑仍显示。拖拽成年公民到马厩时，雇佣模式默认直接分配“马厩主管”，征召模式默认直接分配“骑兵”（优先岗位已满时回退到原有的岗位选择流程）；拖拽技能预览同步优先显示该默认岗位的技能。
- “雇佣”和“征召”模式下，小屋悬停 Tooltip 不再显示“工作中/闲置中/有需求”、工人总数、居民总数等汇总文本；改为按岗位分行显示“职业 已分配/上限”，例如“商队领袖1/1”单独一行、“商队成员2/4”单独一行（英文使用“Job assigned/capacity”）。其他模式保持原有 Tooltip。
- “防卫”下新增“征召”子模式：暂时沿用“雇佣”的左侧可用公民列表、拖拽分配、雇佣弹窗、雇佣模式按钮与右侧面板；地图只显示可雇佣的军事建筑（含马厩），马厩默认职业为骑兵。征召随“战争艺术/防卫模式”解锁，暂无独立研究节点。
- 修复远程打开公民 GUI 后点击物品栏导致客户端报错退出的问题：日志中的 NPE 发生在 MineColonies `ContainerCitizenInventory` 客户端构造函数的 `Optional.of(level.getEntity(entityId))`（18:58:39、18:59:38、19:01:27 三次相同堆栈）。本模组允许远程打开公民物品栏时，远处公民实体未在客户端加载，`getEntity` 返回 null 导致 `Optional.of(null)` 抛异常。新增客户端 Mixin `ContainerCitizenInventoryMixin` 将该调用重定向为 `Optional.ofNullable`，物品栏可正常打开，仅省略未加载公民的 3D 预览。服务端不受此客户端 NPE 影响；日志中重复出现的 `RemoteBuildingService` 装饰方块实体错误与此崩溃无关。

### English

- Added a top-level "Defense" mode alongside "Planning": the main toolbar now reads Plan, Defense, Stock from left to right. Opening Defense enters the Deploy sub-mode by default, and the Defense bar also offers Recruit. The Planning bar now contains only Upgrade, Repair, Hire and Housing (no Deploy).
- Research tree: The Art of War's parent is changed from Urban Planning to Messenger and its depth from 4 to 3; Formation Training and Battlefield Command keep The Art of War as parent but move from depth 5 to depth 4. The Art of War effect now reads "Unlocks Defense Mode to command guards on the map".
- The top-right decoration button in Deploy mode is now a "Select: Buildings / Guards" toggle, defaulting to Buildings; Battlefield Command unlocks Guard selection. Guard mode selects guard entities directly with left-click or right-drag rectangles and resolves them to their owning guard buildings, using the existing building-level guard orders. It does not depend on Information Filtering, hidden building icons or the citizen visibility filter. Clicking the button before Battlefield Command shows "Requires the Battlefield Command research" for 2 seconds through the existing ResearchAccess notice. The old hidden-icon/citizen-toggle guard box-selection path was removed; Information Filtering still governs icon simplification modes.
- Battlefield Command's effect now reads "Allows selecting guards directly on the map to give orders".
- Hire mode now hides military buildings (barracks, barracks tower, guard tower, gatehouse, archery, combat academy); the stable remains as a special building. Dragging an adult citizen onto a stable directly assigns Stablemaster in Hire mode and Cavalry in Recruit mode by default (falling back to the normal job chooser when the preferred job is full); the drag skill preview follows the preferred job as well.
- In Hire and Recruit modes, hut map tooltips no longer show Working/Idle/Needs attention, total workers or residents. Instead every profession is shown on its own line as "Job assigned/capacity" (for example a line "商队领袖1/1" and another line "商队成员2/4"); English uses "Job assigned/capacity". Other modes keep the existing tooltips.
- Added a "Recruit" sub-mode under Defense. It currently reuses Hire's available-citizen list, drag assignment, hiring popup, hiring-mode buttons and right-hand panel, but the map shows only hireable military buildings (including the stable). The stable's default job is Cavalry. Recruit is unlocked together with Defense (The Art of War); no separate research node exists yet.
- Fixed the client crash after remotely opening a citizen GUI and clicking the inventory: the logs show a NullPointerException at MineColonies `ContainerCitizenInventory`'s client constructor in `Optional.of(level.getEntity(entityId))` (three identical stacks at 18:58:39, 18:59:38 and 19:01:27). When the remote citizen entity is not loaded on the client, getEntity returns null and Optional.of(null) throws. A new client mixin `ContainerCitizenInventoryMixin` redirects that call to Optional.ofNullable, so the inventory opens normally while only the 3D citizen preview is omitted. The dedicated/integrated server is not affected by this client NPE. The repeated `RemoteBuildingService` decoration block-entity errors elsewhere in the log are unrelated to this crash.

## 0.4.4 — 2026-12-28

### 中文

- 库存格子改为“左侧图标、右上当前数量、右下昨日变化”：当前数量中文使用“万”（≥10,000，保留 2 位小数）、英文使用 K/M（≥1,000/1,000,000，保留 2 位小数），阈值以下显示整数；变化量按相同单位保留 1 位小数并带符号（如 `+1.3万`、`-2.6K`），上升为白色、下降为红色、不变为灰色。昨日对比以日报日期的前一天（`day - 1`）的已保存日报为准；若前一天没有日报则不显示变化行。
- 启用“物资调度”研究门控：`StockView.ENFORCE_RESEARCH_GATE` 改为 `true`；客户端所有入口以及目标殖民地选择都要求“物资调度”研究，服务端日报请求也会校验该研究并返回“需要研究‘物资调度’”。每日后台扫描只为已完成该研究的殖民地排队。服务端仍校验成员身份与 `ACCESS_HUTS` 权限。
- 库存格子悬停时改为显示 Minecraft 原生物品 Tooltip（`GuiGraphics.renderTooltip(font, stack, mouseX, mouseY)`），包含原生的名称、稀有度、附魔/组件说明与 Tooltip 图像；不再显示自定义的“名称 × 数量”文本。
- 库存合并逻辑改为忽略 `DataComponents.DAMAGE`（耐久损耗）组件：同一物品、名称及其他全部组件相同但耐久度不同的堆叠会合并数量；附魔、自定义名称或其它组件不同仍分开显示。旧版已保存的历史日报在加载/显示时也会按同一规则重新合并。服务端扫描、历史持久化与日报发送统一使用该合并键。

### English

- Stock grid cells now show the icon on the left, the current quantity at the top right and the change from the previous day below it in a smaller font. Chinese quantities use 万 from 10,000 with two decimals; English quantities use K/M from 1,000/1,000,000 with two decimals; values below those thresholds are exact integers. Changes use the same unit with one decimal and a sign (for example `+1.3万`, `-2.6K`): increases are white, decreases red and no change gray. The baseline is the stored report for the previous calendar day (`day - 1`); if that day has no report, no change line is shown.
- The Logistics Dispatch research gate is now applied: `StockView.ENFORCE_RESEARCH_GATE` is `true`; every client entry point and target-colony selection requires Logistics Dispatch, and the server also validates it for report requests, returning "Requires the Logistics Dispatch research" otherwise. Daily background scans are queued only for colonies that completed the research. The server still validates membership and `ACCESS_HUTS`.
- Hovering a stock cell now renders Minecraft's native item tooltip (`GuiGraphics.renderTooltip(font, stack, mouseX, mouseY)`), including the vanilla name, rarity, enchantments/components and tooltip image; the custom "name × count" text tooltip was removed.
- Stock aggregation now ignores only the `DataComponents.DAMAGE` (durability loss) component: stacks of the same item, name and all other components merge across different durability, while different enchantments, custom names or other components stay separate. Previously saved history reports are re-merged with the same rule when loaded/displayed. Server scanning, history persistence and report sending share this aggregation key.

## 0.4.3 — 2026-12-28

### 中文

- “物资调度”与“沙盘”解耦：库存按钮、库存页面与地图蒙版不再依赖“沙盘”；未完成沙盘时只是看不到本模组的小屋图标，左上角仍有“库存”按钮并可打开库存日报。启用门控后，仅由“物资调度”研究控制库存功能总开关（所有入口统一经 `StockView.isUnlocked()`）；服务端仍校验殖民地成员与 `ACCESS_HUTS` 权限。当前仍为测试方便保持 `ENFORCE_RESEARCH_GATE = false`，不要求完成任何研究。
- 库存改为每日后台扫描并持久化：在服务器主世界 `dayTime % 24000 == 0`（原版日出）时，为所有维度中的殖民地排队一次后台扫描。保留既有扫描机制：仓库优先、每服务器 tick 最多处理 2 个建筑、只汇总货架（`TileEntityRack`）库存、不强制加载区块、未加载容器跳过并计数。扫描结束后把当天快照写入存档根目录的 `coloniestrivia-stock-history.json`，每个殖民地保留最近 10 天。
- 打开库存页面不再触发扫描，只读取该殖民地最近一份已保存日报；库存页打开期间不会等待或重复扫描。移除了 0.4.2 的按需扫描入口与 `RemoteStockCancelMessage` 取消消息；`RemoteStockRequestMessage` 现在只请求日报数据，响应增加日报天数。
- 库存页面标题改为“<殖民地名>·库存日报”；状态行显示日报天数、扫描建筑数、物品种类数，以及未加载容器跳过数量；尚无日报时提示将在每天日出时自动生成。
- 库存页面新增搜索栏：先做不区分大小写的名称子串匹配（也匹配物品 ID），再用反射软调用 Just Enough Characters 5.x 的 `Match.contains` 进行拼音/首字母搜索；未安装 JEC 或接口不兼容时自动退回普通子串搜索。`neoforge.mods.toml` 增加了可选客户端依赖 `jecharacters`。
- 库存列表改为 5 列网格，每个格子只显示物品图标和数量，不再内联显示名字；鼠标悬停仍显示完整物品名与数量。
- 库存网格滚动条现在支持点击跳转与按住拖动。已复查本模组原有的规划器目标列表、建筑工/编队列表以及建筑选择器（HutPicker）的滚动条，它们原本就已支持点击拖动。

### English

- Logistics Dispatch is decoupled from Sand Table: the stock button, stock page and map mask no longer require the Sand Table research. Without Sand Table only this mod's hut icons are hidden; the top-left Stock button and the daily report remain available. When enabled, Logistics Dispatch is the sole gate for the stock feature (every entry point goes through `StockView.isUnlocked()`); the server still checks colony membership and `ACCESS_HUTS`. `ENFORCE_RESEARCH_GATE` intentionally remains `false` for testing, so no research is required yet.
- Stock is now scanned daily in the background and persisted: at overworld `dayTime % 24000 == 0` (vanilla sunrise), every colony in every dimension is queued for one background scan. The existing scan mechanism is kept: warehouses first, at most two buildings per server tick, rack (`TileEntityRack`) stock only, no forced chunk loading, and unloaded containers are skipped and counted. Completed snapshots are saved to `coloniestrivia-stock-history.json` in the world root, keeping the newest ten days per colony.
- Opening the stock page no longer scans; it only reads the newest stored report for the target colony. No scan starts, waits or repeats while the page is open. The 0.4.2 on-demand scan trigger and `RemoteStockCancelMessage` were removed; `RemoteStockRequestMessage` now only requests report data, and the response carries the report day.
- The stock title is now "<colony>·库存日报" in Chinese; the status line shows the report day, scanned buildings, item types and skipped unloaded containers. With no stored report yet, a hint explains that one is generated at sunrise each day.
- A search bar was added to the stock page: it first does a case-insensitive name substring match (and item ID match), then softly calls Just Enough Characters 5.x `Match.contains` through reflection for pinyin and initial search. Without JEC (or if its API changes) it falls back to plain substring search. `neoforge.mods.toml` now declares an optional client dependency on `jecharacters`.
- The stock list is now a five-column grid showing only item icon and count, with no inline names; hovering a cell still shows the full item name and count.
- The stock grid scrollbar supports click-to-jump and drag. The existing planner target, builder/formation and HutPicker scrollbars were reviewed and already supported click-drag.

## 0.4.2 — 2026-12-28

### 中文

- 编队训练容量：服务端在同步/创建编队时检查“编队训练”研究是否已在玩家所属且拥有管理权限的殖民地完成；完成后玩家编队容量至少提升到 2（对应研究消耗的两个集结旗帜，前两个编队无需再消耗旗帜）。此前通过消耗旗帜扩充到 2 以上的容量不会被降低；容量只增不减并写回编队存档。
- 新增研究“信息筛选 / Information Filtering”（行政分支，根节点沙盘）：描述“优秀的领袖会忽略一些特定的事物。”，效果“允许精简地图上的显示内容”，父节点沙盘，深度 2，1 级图书馆（`minecolonies:library`）前置，1 个 `minecolonies:build_goggles`。接入实际门控：
  - 普通地图的小屋过滤（关闭/主要/完全三态，主要模式）需要该研究；未研究时固定为“完全”，不能切换到“主要”或“关闭”。
  - 规划模式的图标过滤模式（过滤/完全/隐藏）需要该研究；未研究时非部署模式固定为“完全”，“过滤”模式不可用，规划列表中的行内“隐藏/显示”（眼睛）按钮也不显示且不生效。
  - 为保证“战场指挥”独立可用：部署模式且已完成“战场指挥”时，即使未研究“信息筛选”，仍允许在“完全”和“隐藏”之间切换（隐藏图标后框选卫兵实体），不开放“过滤”和普通地图“主要”模式。
- 新增研究“物资调度 / Logistics Dispatch”（行政分支根节点，无父节点）：描述“妈妈，我的那个东西在哪里？”，效果“在地图上显示仓库物资总览”，深度 1，2 级仓库（`minecolonies:warehouse`）前置，1 个 `minecolonies:clipboard`。
  - 地图左上角新增与“规划”同级的“库存 / Stock”按钮，从左到右为“规划、库存”；进入库存模式后该栏显示“退出、库存”（库存高亮），按 ESC 或退出按钮返回。
  - 库存模式使用与规划模式相同的暗色地图蒙版；屏幕左侧显示大型可滚动列表（鼠标悬停显示完整名称与数量），每行包含物品图标、物品名和殖民地库存总数。
  - 服务端通过新消息 `RemoteStockRequestMessage`/`RemoteStockCancelMessage`/`RemoteStockResponseMessage` 扫描：优先扫描仓库，然后扫描殖民地内其它带容器的小屋；每服务器 tick 处理 2 个建筑，将仓库优先的物品逐步增量发送给客户端（每个物品发送最新总量）。只统计货架（`TileEntityRack`）库存，与 MineColonies 原生“所有库存”窗口一致；不强制加载区块，未加载容器会被跳过并在列表头部显示跳过数量。退出库存模式时通知服务端取消扫描，服务器停止时清理所有扫描。
  - 研究门控已按接入点统一设计（`StockView.isUnlocked()`，所有入口都会调用），但目前 `ENFORCE_RESEARCH_GATE = false`，不要求完成“物资调度”即可测试；后续将该常量改为 `true` 即启用研究门控。服务端始终校验殖民地成员身份与 `ACCESS_HUTS` 权限。

### English

- Formation Training capacity: the server checks the research when syncing/creating formations. For a player who is a member with hut access in any colony that has completed Formation Training, the formation capacity is raised to at least 2 (the two rally banners spent on the research become two free formation slots). Capacities already purchased above 2 are kept; the value only increases and is saved with the formation store.
- New Administration research "Information Filtering" (root-child of Sand Table): "A good leader ignores certain things." / "Allows simplifying what is shown on the map"; depth 2, level 1 library prerequisite, 1 `minecolonies:build_goggles`. Its gate is enforced:
  - Ordinary map hut filter (Off / Main / Full; Main mode) requires the research; without it the button stays on Full and cannot select Main or Off.
  - Planner icon filter (Filter / Full / Hidden) requires the research; without it non-Deploy planner pages stay on Full, Filter is unavailable, and the per-row Hide/Show (eye) button is hidden and inactive.
  - To keep Battlefield Command independently usable: in Deploy mode with Battlefield Command completed, Full <-> Hidden remains available without Information Filtering (so guards can be box-selected after hiding building icons); Filter and ordinary-map Main stay locked.
- New Administration root research "Logistics Dispatch" (no parent): "Mom, where's that thing of mine?" / "Shows a stockpile overview on the map"; depth 1, level 2 warehouse prerequisite, 1 `minecolonies:clipboard`.
  - A peer "Stock" button appears next to "Plan" on the map's top-left toolbar, in the order Plan, Stock. Entering Stock mode shows Exit and a highlighted Stock button and returns on ESC/Exit.
  - Stock mode uses the same dark map mask as the planner and a large scrollable list on the left showing item icon, item name and colony-wide count; hovering a row shows the full name and amount.
  - The server scans through new `RemoteStockRequestMessage` / `RemoteStockCancelMessage` / `RemoteStockResponseMessage` payloads: warehouses first, then other colony buildings with containers; two buildings per server tick with incremental item updates carrying each item's latest total. Only rack (`TileEntityRack`) stock is summed, matching MineColonies' own "all inventory" window. Chunks are not force-loaded; unloaded containers are counted and reported as skipped. Exiting cancels the scan server-side, and server stop clears all scans.
  - The Logistics Dispatch gate is wired through `StockView.isUnlocked()` at every entry point, but `ENFORCE_RESEARCH_GATE = false` for now so the feature can be tested without completing the research; set it to `true` to enforce the research. Colony membership and `ACCESS_HUTS` permission are always validated by the server.

## 0.4.1 — 2026-12-28

### 中文

- 新增 7 个“行政 / Administration”研究节点，全部沿用原生三行 Tooltip（名称、描述、效果，无效果 `subtitle`）：
  - 维修订单 / Repair Orders：描述“新三年，旧三年……”，效果“解锁维修模式，批量发送维修订单”；父节点市政规划（深度 4），4 级建筑工小屋（`minecolonies:builder`）前置，4 个 `minecraft:iron_axe`；解锁规划-维修子模式。
  - 战争艺术 / The Art of War：描述“你的士兵需要命令。”，效果“解锁部署模式，在地图上直接指挥士兵”；父节点市政规划（深度 4），3 级兵营（`minecolonies:barracks`）前置，16 个 `minecolonies:colony_banner`；解锁规划-部署子模式。
  - 职业介绍 / Job Placement：描述“劳动使人快乐。”，效果“解锁雇佣模式，在地图上快速安排工作”；父节点市政规划（深度 4），4 级图书馆（`minecolonies:library`）前置，8 个 `minecraft:bookshelf`；解锁规划-雇佣子模式。
  - 住房福利 / Housing Welfare：描述“大庇天下寒士俱欢颜。”，效果“解锁住房模式，在地图上快速安置公民”；父节点市政规划（深度 4），5 级住宅（`minecolonies:residence`）前置，4 个 `minecraft:white_bed`；解锁规划-住房子模式。
  - 长期工程 / Long-term Projects：描述“我们会把它建好的。”，效果“可对连续升级任务自动下达建造指令”；父节点市政规划，5 级建筑工小屋前置，4 个 `minecolonies:assistanthammer_iron`。原定深度 5，但 MineColonies 原生 `ResearchListener` 强制要求子节点深度 = 父节点深度 + 1（否则该节点会被移出研究树），而市政规划受信使链约束深度为 3，因此实际深度设为 4。解锁升级模式的连续升级队列、右侧等级选择滑条和自动后续建造指令；未研究时滑条隐藏且不可点击/拖动/滚轮调整，每次指派只向当前等级 +1 下达一次升级指令，不创建连续升级任务，也不处理已有的自动后续队列。
  - 编队训练 / Formation Training：描述“左右左，左右左。”，效果“编制部队，统一命令”；父节点战争艺术（深度 5），5 级兵营前置，2 个 `minecolonies:banner_rally_guards`；解锁部署模式的编队系统。未研究时部署模式左侧菜单标题为“卫兵 / Guards”，显示选中建筑内的卫兵列表；编队菜单、数字编队快捷键与编队状态轮询关闭。
  - 战场指挥 / Battlefield Command：描述“二队弩手向右移动三寸。”，效果“隐藏建筑图标后，可以在地图上直接选中士兵下令”；父节点战争艺术（深度 5），无建筑前置，4 个 `minecraft:spyglass`；解锁部署模式在隐藏建筑图标后直接框选卫兵实体（映射到其所属卫兵建筑）的功能；未研究时该框选路径禁用。
- 规划工具栏只显示已经解锁的子模式按钮（升级始终可见；维修、部署、雇佣、住房分别由上述研究解锁），未解锁模式不能进入；部署左侧卫兵列表与隐藏建筑图标后的实体框选分别受编队训练、战场指挥控制。
- 英文翻译：Repair Orders（“A stitch in time saves nine.”）、The Art of War、Job Placement、Housing Welfare（杜甫诗句英文译法）、Long-term Projects、Formation Training、Battlefield Command 及对应效果描述已写入 `en_us.json`。

### English

- Added seven Administration research nodes, all using the native three-line tooltip (name, description, effect, with no effect `subtitle`):
  - Repair Orders: "A stitch in time saves nine." / unlocks Repair Mode for sending batch repair orders; parent Urban Planning (depth 4), level 4 builder's hut, 4 `minecraft:iron_axe`.
  - The Art of War: "Your soldiers need orders." / unlocks Deploy Mode to command soldiers directly on the map; parent Urban Planning (depth 4), level 3 barracks, 16 `minecolonies:colony_banner`.
  - Job Placement: "Work brings happiness." / unlocks Hire Mode for quickly assigning jobs on the map; parent Urban Planning (depth 4), level 4 library, 8 `minecraft:bookshelf`.
  - Housing Welfare: "How gladly I would build ten thousand spacious mansions to shelter all the poor scholars of the world!" / unlocks Housing Mode for quickly settling citizens on the map; parent Urban Planning (depth 4), level 5 residence, 4 `minecraft:white_bed`.
  - Long-term Projects: "We'll get it built." / automatically issues build orders for chained upgrades; parent Urban Planning, level 5 builder's hut, 4 `minecolonies:assistanthammer_iron`. Requested depth 5 was reduced to 4 because native `ResearchListener` requires child depth = parent depth + 1 and Urban Planning is depth 3 under Messenger. Unlocks the upgrade queue, the level slider and automatic follow-up orders; without it the slider is hidden and non-interactive, and each assignment orders exactly one level (current + 1) with no queued follow-ups.
  - Formation Training: "Left, right, left. Left, right, left." / organize troops and command them as one; parent The Art of War (depth 5), level 5 barracks, 2 `minecolonies:banner_rally_guards`. Unlocks the deploy-mode formation system; without it the deploy left menu is titled "Guards" and lists guards in the selected building, and formation menus, number hotkeys and formation polling stay off.
  - Battlefield Command: "Second crossbow squad, three inches to the right." / after hiding building icons, select soldiers directly on the map to give orders; parent The Art of War (depth 5), no building requirement, 4 `minecraft:spyglass`. Unlocks right-drag selection of guard entities into their owning guard buildings when building icons are hidden; the path is disabled without the research.
- Planner toolbar buttons now appear only for unlocked sub-modes (Upgrade is always available; Repair, Deploy, Hire and Housing are unlocked by the new researches), and unlocked modes cannot be entered otherwise. The deploy guard list and hidden-icon entity box selection are gated by Formation Training and Battlefield Command respectively.
- English translations for all seven nodes and effects were added to `en_us.json`.

## 0.4.0 — 2026-12-28

### 中文

- 双端化重构：主类从 `dist = CLIENT` 改为 common `@Mod`，专用服务器与物理客户端都会加载。
  - 公共入口只注册 payload、服务端停止清理，并在 `FMLEnvironment.dist.isClient()` 分支调用客户端引导。
  - 新增 `client/ClientBootstrap`：客户端配置、ClientTick/Screen 事件以及 S2C 客户端处理器只在物理客户端注册；专用服务器不会加载 Diorama/GUI/BlockUI 客户端类。
  - 新增 common `network/ClientMessageRouter`：8 个 S2C 响应/状态消息不再直接 import `client.*`，而是通过无客户端依赖的回调路由；客户端启动时由 `ClientBootstrap` 设置实际处理器，专用服务器保持 no-op。
  - `neoforge.mods.toml` 的 neoforge/minecraft/minecolonies 依赖改为 BOTH，Diorama 保持 CLIENT-only；版本提升为 0.4.0。
  - 已有服务端逻辑（FormationService、GuardCommandService、RemoteBuildingService/ChunkLoader、服务端 Mixin，以及德鲁伊仇恨修复）现在在专用服务器上也可加载；既有存档编队文件格式不变。
- “市政规划 / Urban Planning”父节点由“沙盘”改为“信使 / Messenger”，避免只解锁规划模式却因未研究信使而远程操作距离为 0；为满足原生子节点深度必须比父节点大 1 的规则，深度从 2 调整为 3，前置建筑与成本不变。

### English

- Dual-side refactor: the main class is now a common `@Mod` instead of `dist = CLIENT`, so dedicated servers and physical clients both load the mod.
  - The common entry point only registers payloads, server-stop cleanup, and calls the client bootstrap inside an `FMLEnvironment.dist.isClient()` branch.
  - New `client/ClientBootstrap` registers client config, ClientTick/Screen events and S2C client handlers only on the physical client, keeping Diorama/GUI/BlockUI classes off dedicated servers.
  - New common `network/ClientMessageRouter`: the eight S2C response/state messages no longer import `client.*`; they dispatch through a client-free callback router configured by `ClientBootstrap` on the client (no-op on dedicated servers).
  - `neoforge.mods.toml`: neoforge/minecraft/minecolonies dependencies are now BOTH; Diorama remains CLIENT-only. Version bumped to 0.4.0.
  - Existing server-side logic (FormationService, GuardCommandService, RemoteBuildingService/ChunkLoader, server mixins and the Druid aggro fix) now also loads on dedicated servers; the existing formation JSON format is unchanged.
- Urban Planning's parent is changed from Sand Table to Messenger to prevent unlocking the planner with zero remote-operation range. Its depth is changed from 2 to 3 because native tree validation requires child depth = parent depth + 1; building prerequisite and cost are unchanged.

## 0.3.14 — 2026-12-28

### 中文

- 德鲁伊仇恨修复（Mixin `DruidCombatAIMixin`，兼容 MineColonies 1.1.1448）：`DruidCombatAI.isAttackableTarget` 不再把同殖民地公民/德鲁伊当作目标（即使对方 `ThreatTable` 有当前目标）；非敌对、非有效殖民地攻击者的玩家一律返回 false，不再因为“最近 600 tick 被任何生物伤害过”或 buff 药水的瞬发 HEAL 标记消失而被德鲁伊锁定。敌对权限或真正攻击殖民地的玩家仍按原生 `AbstractEntityAIGuard.isAttackableTarget` 判定。
- 研究 Tooltip 格式统一为原生三行：研究名称（橙）、研究描述（灰色斜体）、效果描述（白色）。移除效果节点的 `subtitle`（不再产生第四行灰字/短横线）；“沙盘”描述末尾加句号，效果描述改为“在地图上查看殖民地信息”。新节点全部采用相同格式。
- 新增研究节点（行政分支）：
  - 信使 Messenger：描述“向公民宣布你的决定。”，效果“利用地图进行远程管理”，深度 2，父节点沙盘，3 级快递员小屋（`minecolonies:deliveryman`）前置，1 `minecraft:leather_boots`。
  - 传令兵 Herald：描述“速度更快，声音更大。”，效果“扩展远程管理的范围”，深度 3，父节点信使，5 级快递员小屋前置，1 `minecraft:iron_boots`。
  - 赫尔墨斯 Hermes：描述“你能想到的最好的传信者。”，效果“远程管理不再受距离限制”，深度 4，父节点传令兵，5 级市政厅前置，1 `minecraft:diamond_boots`。
  - 市政规划 Urban Planning：描述“总不能乱建一通吧？”，效果“解锁规划模式，用于批量建造”，深度 2，父节点沙盘，3 级建筑工小屋（`minecolonies:builder`）前置，4 `minecraft:writable_book`。
- 分层解锁：沙盘研究只控制本模组在地图上的查看内容显示；未研究信使/传令兵/赫尔墨斯时，点击地图图标打开 GUI、规划模式点击选择或框选小屋会按目标殖民地研究等级检查。未研究信使：Tooltip“需要研究‘信使’”2 秒；信使范围 100 格，超距 Tooltip“太远，需要研究‘传令兵’”并用 Diorama AREA 绘图围绕玩家绘制 100 格红色方形 2 秒；传令兵范围 200 格，超距 Tooltip“太远，需要研究‘赫尔墨斯’”并绘制 200 格红色方形 2 秒；赫尔墨斯取消距离限制（仍只对殖民地范围内的小屋生效）。规划模式入口及所有子模式由“市政规划”解锁（本次迭代所有子模式均已开放）；仅完成沙盘时可查看地图图标/信息与过滤按钮，但规划入口隐藏，直到完成市政规划。

### English

- Druid aggro fix (`DruidCombatAIMixin`, targeting MineColonies 1.1.1448): DruidCombatAI no longer treats same-colony citizens/druids as attackable just because their threat table has a target; non-hostile players who are not valid colony attackers always return false (no more recent-hurt-by-any-mob clause or dependence on lingering HEAL/support effects). Hostile-rank players and actual colony attackers still use native `AbstractEntityAIGuard.isAttackableTarget`.
- Research tooltips now match native three-line format: name (orange), description (gray italic), effect description (white). Removed effect `subtitle` entries so no fourth dash-prefixed line is shown; Sand Table description ends with a period and effect is “View colony information on the map”. All new nodes use the same format.
- Added Administration research nodes: Messenger (depth 2, Sand Table parent, level 3 deliveryman hut, 1 leather boots), Herald (depth 3, Messenger parent, level 5 deliveryman hut, 1 iron boots), Hermes (depth 4, Herald parent, level 5 town hall, 1 diamond boots), Urban Planning (depth 2, Sand Table parent, level 3 builder hut, 4 writable books), with Chinese/English names, descriptions and effect lines.
- Tiered unlocks: Sand Table only shows the mod's map information; clicking a hut GUI or selecting/box-selecting huts in planner is checked against the target colony's Messenger/Herald/Hermes level. No Messenger: tooltip “Requires the Messenger research” for 2s. Messenger range 100, distant click shows “Too far. Requires the Herald research” and draws a red 100-block Diorama AREA square around the player for 2s; Herald range 200 with red 200-block square and Hermes tooltip; Hermes removes the distance cap within colony targets. The planner entry and all sub-modes are unlocked by Urban Planning (all sub-modes intentionally enabled in this iteration); with only Sand Table completed, map info/filter buttons are visible but the planner entry stays hidden until Urban Planning.

## 0.3.13 — 2026-12-26

### 中文

- 新增 MineColonies 原生研究类别“行政 / Administration”（分支 ID `coloniestrivia:administration`，位于“科技”之后），根节点“沙盘 / Sand Table”：建筑前置为 3 级市政厅，消耗 8 张空地图（`minecraft:map`），研究深度 1，效果为“在地图上管理你的殖民地”。节点/效果/分类的中文及英文文本均已补齐；研究分支沿用默认基础时间倍率 1.0。
- “沙盘”研究门禁：只有当前玩家是某殖民地成员、拥有该殖民地 `ACCESS_HUTS` 权限，且该殖民地研究树已完成 `coloniestrivia:administration/sandtable` 时，模组地图内容才显示。未解锁/非管理人员时：规划入口、子模式按钮、左侧编队/公民/建筑工菜单、右侧选择菜单、所有本模组地图图标、图钉悬停/提示、图标过滤按钮、选择框/高亮、移动与防线覆盖层、快捷键及鼠标交互全部隐藏/停用；Diorama 与 MineColonies 原生内容不受影响。解锁后自动恢复（检查缓存最多 200ms）。
- 删除临时 `/minecoloniest fire` 命令：移除 `TemporaryFireCommand.java`、事件总线注册、import 以及所有相关语言键；命令不再存在。
- 规划模式各子模式隐藏状态独立：`HiddenIcons` 由单一全局集合改为按 `BuildPlanner.Mode`（升级/维修/部署/雇佣/住房）分开保存。升级模式隐藏某建筑不会再影响维修、部署、雇佣或住房模式，切回升级模式时仍保持该子模式自己的隐藏集合；离开规划器后普通地图沿用最后使用的子模式隐藏集合。

### English

- Added native MineColonies research category “Administration” (branch `coloniestrivia:administration`, after Technology) and root “Sand Table”: Town Hall level 3 requirement, cost 8 empty maps (`minecraft:map`), research depth 1, effect “Manage your colony on the map”. All category/node/effect texts are provided in Chinese and English; branch base-time uses default 1.0.
- “Sand Table” gate: the mod map UI is shown only if the player is a colony member with `ACCESS_HUTS` in at least one colony whose research tree has completed `coloniestrivia:administration/sandtable`. Before unlock or for non-managers, the planner entry, mode buttons, left formation/citizen/builder menus, right selection menu, all mod map icons, icon tooltips, filter buttons, selection frames, highlights, movement/defense overlays, hotkeys and mouse handling are hidden/disabled. Native Diorama and MineColonies content is untouched. Once researched the UI reappears (gate cache max 200ms).
- Removed the temporary `/minecoloniest fire` command entirely (source file, listener registration, import and lang keys).
- Hidden icon state is now per planner sub-mode in `HiddenIcons` (Upgrade/Repair/Deploy/Hire/Housing each have their own set). Hiding a building in Upgrade no longer affects the other modes and returns when switching back to Upgrade; outside the planner the last-used mode's set remains active for ordinary-map hidden backgrounds.

## 0.3.12 — 2026-12-26

### 中文

- 编队成员改为严格独占：服务端 `FormationService.setMembers` 在覆盖或追加成员后，会把本次归属于目标编队的成员建筑从所有其他编队中移除；因此把原属于编队 A 的卫兵建筑加入编队 B（快捷键或详情页选择编辑）后，它会自动从 A 剔除，并随下一次状态同步反映到客户端。
- 旧存档可能已有同一建筑同时属于多个编队；加载时按编号较高的编队优先保留，清理低编号编队中的重复成员并写回存档。
- 研究系统规则确认与设计规划（尚未写入代码）：理解并约定 MineColonies 原生研究为殖民地共享，待用户提供具体科技树内容后接入。

### English

- Formation membership is now strictly exclusive server-side: after replace or append in `FormationService.setMembers`, members owned by the target formation are removed from every other formation. Adding a guard building from formation A to B (hotkey or detail selection editing) automatically removes it from A and syncs both to clients.
- Legacy saves with duplicate membership are repaired on load: the higher-numbered formation keeps the building, lower-numbered formations drop the duplicate, and the save is rewritten.
- Research rules confirmed/planned only (not implemented yet): native MineColonies research is colony-shared; implementation awaits the concrete tree design from the user.

## 0.3.11 — 2026-12-26

### 中文

- 修复重命名输入框文字偏左上：Minecraft `EditBox` 在 `setBordered(false)` 时文本按控件的 `(x, y)` 直接绘制、不带边框内边距；现在把 EditBox 以 `(+4, +4)` 内嵌到自绘输入框内（宽高同步缩小），文本/选区/光标居中显示，外框仍由对话框绘制。
- 防线（部署 → 驻守 → 防线）原先只设置原生 `GUARD_TASK=GUARD` 与建筑级 `guardPos`，并**没有**像普通驻守那样安装逐卫兵移动辅助；因此部分卫兵只依赖原生 guardMovement 的概率轮询/自身 AI 状态，可能不移动。现在设置防线后同时为每个卫兵安装一次性的服务端 MOVE 辅助槽位（各自指向所属建筑分配到的防线岗位），全部使用同一个逐卫兵槽位组；到达后仍释放辅助，保留原生防线任务与 guardPos 作为持久状态。客户端仍只发送一条 `RemoteGuardDefenseLineMessage`，不是每个卫兵单独一个网络包。
- 建筑工队列繁忙统计现在包含本地连续升级链中尚未提交的后续任务：`builderQueueLength()` 会把分配给该建筑工小屋的 `PENDING_UPGRADES` 剩余等级数（扣除已经存在的、属于该小屋的该建筑工作订单）计入队列。两个卫兵塔升到 5 级等连续任务队列达到 9 个后会正确显示“繁忙”而不是“工作中”；装饰升级链按记录的剩余等级同样计入。
- 左侧菜单行悬停/选中高亮右边界改为与右侧菜单一致：减去滚动条区域宽度，不再延伸到滚动条下方；名称文本也预留详情箭头位置并截断。
- 左侧菜单悬停任意公民条目时，右端显示与右侧建筑列表一致的绿色 `→` 详情按钮；鼠标悬停该按钮的 Tooltip 为“公民信息”；点击后打开 MineColonies 原生 `WindowInteraction`（与世界点击公民相同的公民信息窗口及交互层），不再触发拖动/选中。

### English

- Fixed rename input text sitting at the top-left: a borderless Minecraft `EditBox` draws text at its raw `(x, y)` without inset. The EditBox is now inset by `(+4, +4)` inside the custom field (with matching reduced width/height), so text/selection/caret are centred; the outer border stays custom-drawn.
- Defense line previously only wrote native `GUARD_TASK=GUARD` and the building-level `guardPos` without the per-guard MOVE assist used by plain HOLD, so some guards relied only on native guardMovement's probabilistic polling/AI state and could fail to move. It now also installs a one-shot per-guard server-side MOVE assist slot group (each guard's slot points to its building's assigned defense post); after arrival the assist is released while native GUARD/guardPos stay persistent. The client still sends one `RemoteGuardDefenseLineMessage`, not one network packet per guard.
- Builder busy status now counts the not-yet-submitted tail of local chained upgrades: `builderQueueLength()` adds the remaining levels of `PENDING_UPGRADES` assigned to that builder hut (minus matching work orders already claimed by that hut at that building). A chain of 9 tasks for two guard towers up to level 5 now reports Busy instead of Working; decoration chains use their recorded remaining levels too.
- Left menu hover/selection highlight now ends before the scrollbar exactly like the right menu, and names reserve room for the detail arrow.
- Hovering any citizen row in the left menu shows the same green `→` details button at the right edge as the right building list; its tooltip is “Citizen information”. Clicking opens MineColonies' native `WindowInteraction` (the citizen info window/overlay opened by clicking a citizen in the world) instead of starting a drag/selection.

## 0.3.10 — 2026-12-25

### 中文

- 重命名输入改为 Minecraft 原生 `EditBox`（作为 MapScreen 子控件并设置焦点），修复中文输入法（IME）组合/提交输入；同时保留原生文本编辑：光标/选区、Shift+方向键、Home/End、Ctrl+A 全选、Ctrl+C 复制、Ctrl+X 剪切、Ctrl+V 粘贴、Backspace/Delete、Enter 确认、ESC 取消。对话框绘制后手动渲染 EditBox，保证它显示在遮罩/对话框之上；关闭时从 Screen 移除。
- 编队总览页移除绿色 `→` 按钮；直接点击编队条目（名称行或职业统计行）进入详情。悬停时仅显示 `edit.png` 重命名按钮与红色 `×` 删除按钮，并分别显示“重命名编队”“删除编队”Tooltip。
- 编队详情页标题栏右侧用黄色 `←` 返回按钮替换原来的 `+/-` 折叠按钮，详情页不提供折叠功能（即使列表此前处于折叠状态，详情仍完整展开）；移除原先职业小标题旁的 `←`。
- 雇佣模式选中任意公民（包括失学儿童）时，除绿色高亮工作小屋外，也用橙色高亮其当前居住地（若存在）。工作小屋可为空（如无业公民）时仍可高亮居住地。
- 将公民拖拽到只提供外部职业分配模块的建筑（典型：仓库的快递员模块）时：不直接分配，进入“选择实际工作小屋”状态；Tooltip 显示“请选择公民工作的%实际工作小屋%，右键取消”（仓库场景为快递员小屋）；地图上隐藏所有图标，仅保留该职业对应且工作人员未满的实际工作小屋；左键点击其中一个小屋后先将其分配到实际工作小屋，再关联到原目标建筑（仓库）的对应分配模块；右键点击地图任意点或 ESC 取消。若没有已建成的同职业小屋，仓库场景回退显示“快递员小屋”并允许取消。
- 雇佣模式新增“失学儿童”分组：未成年且当前不是学童（`minecolonies:pupil`）的公民单独列出（包括无业/学生等非学童未成年）。拖拽该条目时地图仅显示还有学童空位的学校；放下时检查目标模块确实是学童模块（`PupilBuildingModuleView` + `pupil` 职业）且未满，然后直接作为学童分配，不弹出教师/学童多职业菜单。普通成年人不再被提供学童职业模块；拖拽到学校时属性预览仅取学童模块显示。

### English

- Rename input now uses a real Minecraft `EditBox` widget added to MapScreen and focused, restoring Chinese IME composition/commit; native editing supports cursor/selection, Shift+arrows, Home/End, Ctrl+A/C/X/V, Backspace/Delete, Enter confirm and ESC cancel. The EditBox is rendered again after the dialog backdrop/panel so it stays on top, and is removed from the Screen when the dialog closes.
- Formation overview drops the green → button; clicking a formation name or count row enters detail directly. Hover shows only the edit.png rename button and red × delete button, each with a tooltip (“重命名编队” / “删除编队”).
- Formation detail replaces the +/- collapse button at the title's right with a yellow ← back button; detail has no collapse (it stays fully expanded even if the list was collapsed), and the former ← beside the first job heading is removed.
- Hire mode now orange-highlights the selected citizen's residence in addition to the green work hut, for every citizen including out-of-school children (even when the work hut is null).
- Dropping a citizen on a building that only offers external assignment modules (e.g. Warehouse's courier module) enters an actual-work-hut selection state: tooltip “请选择公民工作的%实际工作小屋%，右键取消” (“快递员小屋” for Warehouse); all map icons are hidden except understaffed actual work huts for that job. Left-clicking one assigns the citizen to that work hut and links them to the original target building's assignment module; right-click anywhere on the map or ESC cancels. If no such hut exists, Warehouse falls back to showing “快递员小屋” and remains cancellable.
- Hire mode adds an “失学儿童 / Out-of-school children” group for minors who are not pupils (including non-pupil placeholders/students). Dragging them shows only schools with pupil vacancies; dropping verifies the target module is the pupil module (PupilBuildingModuleView, `minecolonies:pupil` job) and assigns directly as pupil without the multi-job menu. Adults are no longer offered pupil modules; school attribute previews use the pupil module for children.

## 0.3.9 — 2026-12-25

### 中文

- 编队容量持久化：`FormationService` 新增按玩家 UUID 存储的 `capacities`（写入 `coloniestrivia-formations.json`）。生存模式下，当前编队数 < 容量时新建编队不消耗物品且 Tooltip 为“新建一个编队”；达到容量时才显示“消耗集结旗帜新建一个编队”，成功消耗 1 个 `banner_rally_guards` 后容量 +1。创造模式新建不请求/消耗旗帜，若新建后编队数超过容量则自动把容量扩到新数量。旧 0.3.8 存档无容量字段时，首个访问存档的玩家按现有编队数迁移容量。
- 编队编号：新建编队分配最小可用正整数编号（id 与默认名“编队N”一致），删除后编号可复用；编队列表始终按编号升序排列。快捷键数字对应编队编号（id）而非列表位置。
- 进入编队详情页自动选中该编队全部成员建筑；详情页内的点击图标选中/取消、框选/框选删除、右侧删除、过滤模式隐藏按钮、隐藏模式实体框选、中键清除等选择变更都会实时同步回该编队的成员建筑（经 `RemoteFormationStateMessage` 新增的 members 成员列表与 `RemoteFormationActionMessage` 的 SET_MEMBERS）。返回箭头会清空选择并回到编队列表。快捷键 `Ctrl+数字` / `Shift+数字` 修改成员后立即进入对应编号编队详情页。
- 空编队不再特殊处理：`→` 保持正常绿色可点击，可进入详情页并通过选择地图建筑添加成员；不再有深绿禁用态。
- 所有规划子模式支持鼠标中键点击地图清除全部已选建筑（清除时若在编队详情页同步更新编队），底部帮助文本追加“中键清除选择 / MMB clear selection”。
- 编队重命名按钮改用 AI 工作区 `edit.png`（复制为 `assets/coloniestrivia/textures/gui/edit.png`）作为 12×12 图标。重命名输入框支持光标/选区（Shift+方向键、Home/End）、`Ctrl+A` 全选、`Ctrl+C` 复制、`Ctrl+X` 剪切、`Ctrl+V` 粘贴、Backspace/Delete、Enter 确认、ESC 取消，并带选区高亮与光标显示。

### English

- Persistent per-player formation capacity stored by UUID in `coloniestrivia-formations.json` (`capacities`). In survival, creating when formation count < capacity costs nothing and shows “Create a new formation”; only at capacity does it show “Consume a rally banner to create a formation”, consuming one `banner_rally_guards` and increasing capacity by 1. Creative creates never request a banner and expand capacity automatically when the new count exceeds it. Legacy 0.3.8 saves without capacities migrate the first accessing player's capacity to the current formation count.
- New formations reuse the smallest free positive integer id, so default names remain 编队N after delete/recreate; list order is id ascending. Number hotkeys target formation ids, not list positions.
- Entering formation detail auto-selects all member buildings; selection edits there (icon click, box select/delete, row delete, filter-mode hide, hidden-mode entity selection, middle-click clear) sync back to the formation's members. Back clears selection and returns to the list. Ctrl/Shift number edits jump directly into that formation's detail page after updating members.
- Empty formations now have normal green clickable → arrows and can be edited from the detail page.
- Middle-click on the map clears all selected buildings in every planner sub-mode (and updates the active formation detail); help text now includes “MB clear selection”.
- Rename button uses AI workspace `edit.png` (copied to `assets/coloniestrivia/textures/gui/edit.png`) as 12×12 icon. Rename field supports cursor/selection (Shift+arrows, Home/End), Ctrl+A/C/X/V, Backspace/Delete, Enter confirm, ESC cancel, with selection highlight and caret.

## 0.3.8 — 2026-12-25

### 中文

- 住房模式：选中长程通勤公民时额外用橙色高亮其当前居住地（工作地仍为绿色高亮）；拖拽到 LivingBuildingView 时将提示改为新住房与工作地点的距离；允许长程通勤公民通过原生 AssignUnassignMessage 搬家（避免拖回当前住房造成解雇）。
- 升级/维修模式：拖拽建筑工到目标时提示建筑工小屋到目标的距离。
- 临时命令 `/minecoloniest fire`（需 OP/权限等级 2）：从玩家准星方向做 64 格实体 AABB 射线检测，解雇指向的 `AbstractEntityCitizen` 的当前工作模块，并在聊天栏反馈成功/未就业/没有目标。代码隔离在 `command/TemporaryFireCommand.java`，下次迭代可整文件删除。
- 规划子模式记忆：退出规划时把当前子模式记录在内存 `lastPlanningMode`，下次进入直接恢复（含 Repair 扫描/Upgrade 目标刷新）；游戏启动后第一次进入仍默认升级。
- 新增服务端持久化编队系统：`FormationService` 将编队（id、名称、成员建筑列表）写入存档目录的 `coloniestrivia-formations.json`；支持创建、重命名、删除、覆盖成员、增量成员；同步消息 `RemoteFormationStateMessage` 向客户端发送编队名和服务端聚合的卫兵姓名/职业列表。
- 部署模式未选中建筑（或详情页）时左侧显示“编队”菜单：按编队名分组显示各职业数量（每行最多 3 种、0 不显示），无编队显示灰色“没有可显示的编队”；底部“新增”按钮跟随滚动，消耗 1 个 `minecolonies:banner_rally_guards` 新建空编队，缺少时显示 1 秒“缺少集结旗帜”Tooltip。
- 编队行悬停显示绿色“→”、黄色“R”、红色“×”：空编队箭头为深绿且无法点击；非空进入详情页（按骑士/首领侍卫/弓箭手/德鲁伊/神射手/骑兵分组的姓名列表），第一个小标题右侧有黄色“←”返回；R 打开重命名输入框（支持逐字符输入、退格、回车确认、ESC取消），× 打开二次确认删除对话框。
- 编队快捷键（部署模式）：`Ctrl+1..9` 用当前所选建筑列表覆盖对应编号编队，`Shift+1..9` 增量追加；编号按当前编队列表顺序。客户端只发送成员建筑引用，服务端校验殖民地和 RALLY_GUARDS 权限后持久化。

### English

- Housing: selected long-commute citizens additionally orange-highlight their current residence (work building remains green); dragging over a LivingBuildingView shows the distance from the candidate home to the work building; long-commute citizens can now be moved with native AssignUnassignMessage (dropping on the current home is ignored to avoid native unassignment).
- Upgrade/Repair: dragging a builder shows the distance between the builder hut and the target.
- Temporary `/minecoloniest fire` (OP/permission level 2): 64-block AABB ray from the player's eye fires the pointed-at `AbstractEntityCitizen` from its current work module and reports success/not-employed/no-target in chat. Isolated in `command/TemporaryFireCommand.java` for deletion next iteration.
- Planning sub-mode memory: exiting planning stores the current mode in memory `lastPlanningMode`; entering restores it (including Repair scan/Upgrade target refresh); first entry after game launch remains Upgrade.
- Persistent server-side formation system: `FormationService` stores formations (id, name, member buildings) in save-root `coloniestrivia-formations.json`; supports create/rename/delete/replace members/add members; `RemoteFormationStateMessage` syncs names and server-aggregated guard names/job paths.
- Deploy mode with no selected building (or formation detail) shows the Formations left menu: formation names with per-job counts (max 3 kinds per line, zero omitted), gray “No formations to display” when empty; scrollable bottom Add button consumes one `minecolonies:banner_rally_guards` to create an empty formation and shows “Missing rally banner” for 1 second when unavailable.
- Hovered formation rows show green →, yellow R, red ×: empty formations have a dark-green unclickable arrow; non-empty opens the detail page (guard names grouped Knight/Huscarl/Archer/Druid/Marksman/Cavalry) with a yellow ← beside the first group heading; R opens an inline rename text dialog (character input, backspace, Enter confirm, ESC cancel) and × opens a second-confirmation delete dialog.
- Formation hotkeys (Deploy): `Ctrl+1..9` replaces that indexed formation with the currently selected buildings, `Shift+1..9` appends them; index follows current list order. Client sends building refs; server validates colony and RALLY_GUARDS permission before saving.

## 0.3.7 — 2026-12-25

### 中文

- 雇佣/住房左侧标题改为“可用公民 / 需要住房”；住房模式除无家可归者外，额外列出有家且工作地点与居住地点欧氏距离超过 80 格的“长程通勤”公民。
- 左侧菜单取消姓名前的职业/状态前缀，改为分组小标题（完整职业名/状态名）：升级维修按 闲置→工作→繁忙；部署按 骑士→首领侍卫→弓箭手→德鲁伊→神射手→骑兵；雇佣按 无业→学生→骑士学徒→弓箭手学徒；住房按 无家可归→长程通勤。姓名缩进 1 个字符；滚动与折叠按“标题行 + 姓名行”的显示行数计算。
- 升级/维修再次点击已选公民可取消选择；部署/雇佣/住房的公民条目同样可选中，并像升级/维修一样用绿色框高亮其工作方块（若有；部署为所属卫兵塔）。
- 雇佣拖拽幽灵在悬停合法小屋时改为显示该小屋当前可雇模块的主属性（绿色）与副属性（黄色）及数值，不再显示姓名；拖拽任何公民条目（升级/维修、雇佣、住房）时，一旦该建筑的 Tooltip 出现，幽灵显示位置移至 Tooltip 上方避免重叠。
- 雇佣候选过滤所有未成年公民（`ICitizenDataView.isChild()`），`assignHireDrop` 与选择职业弹窗点击处也再次拒绝儿童，修复学童被拖入工作小屋后无法管理的问题。
- 雇佣拖入多职业小屋时，只要开放的职业模块数量 >1 就一律弹出工作选择菜单，列出该小屋所有开放职业；不再因为 `canAssign` 只命中一个职业而自动分配。单职业小屋仍直接雇佣。此规则让骑士/弓箭手学徒进入卫兵塔等多职业建筑也能选择职业。

### English

- Hire/Housing left titles now “Available Citizens” / “Needs Housing”; Housing also lists “Long commute” citizens whose home and work buildings are more than 80 blocks apart (Euclidean), in addition to homeless citizens.
- Removed name prefixes from left menu rows and render small group headers with full labels instead: Upgrade/Repair Idle→Working→Busy; Deploy Knight→Huscarl→Archer→Druid→Marksman→Cavalry; Hire Unemployed→Student→Knight trainee→Archer trainee; Housing Homeless→Long commute. Names are indented by one character; scrolling/collapse count header rows plus citizen rows.
- Clicking the selected Upgrade/Repair citizen again deselects it; Deploy/Hire/Housing rows are selectable too and green-highlight the citizen's work building when present (Deploy highlights the assigned guard tower).
- Hire drag ghost now shows only the target hut's primary skill (green) and secondary skill (yellow) with levels instead of the citizen name; for every citizen drag (builder/worker/housing) the ghost moves above the building tooltip once that tooltip is visible, preventing overlap.
- Hire candidates exclude all child citizens (`ICitizenDataView.isChild()`); assignHireDrop and the hiring popup click re-check to reject children, fixing schoolchildren appearing as assignable staff.
- Dragging a citizen into a multi-job hut now always opens the job selection menu whenever more than one open job module exists, listing all open jobs instead of auto-assigning the single `canAssign` match; single-job huts still hire directly. Knight/archer trainees entering guard towers therefore get the job selection menu.

## 0.3.6 — 2026-12-25

### 中文

- 部署实体选择模式（图标隐藏 + 公民开启）高亮：在蒙版后方显示全部卫兵实体的基础上，把工作建筑属于当前已选建筑的卫兵实体额外 `Radar.draw` 到蒙版上方，保持正常亮度；其余卫兵实体仍在蒙版后方，入侵者仍按原逻辑显示在上方。
- 左侧公民菜单加入 12px 展开/折叠按钮（展开为 `-`，折叠为 `+`），位于标题行右上角：折叠后只保留标题行（部署模式为“卫兵”行）与按钮，隐藏行、空状态提示、滚动条与分隔线；再次点击展开。状态在同一次规划会话内跨子模式保留，重新进入规划时默认展开。
- Diorama 进入绘制模式时隐藏非规划状态下的“规划”入口按钮，并屏蔽其点击命中，避免与绘制模式控件冲突；通过 `MapScreenAccessor` 读取 `MapScreen.draw.active()` 判断。
- 左侧公民排序：升级/维修按工单状态 闲置（0）> 工作（1–4）> 繁忙（≥5）；部署按职业 骑士 > 首领侍卫 > 弓手 > 德鲁伊 > 神射手 > 骑兵；雇佣按 无业 > 学生 > 骑士训练 > 弓手训练；同级按名称不区分大小写、殖民地和公民 ID 稳定排序。住房列表未改动。
- Diorama 依赖使用上一条提交中的 `[0.15.0,)`，本轮针对实例实际 Diorama `0.16.0` 编译并通过目标断言。

### English

- Deploy entity-selection highlight (hidden icons + citizens on): guards whose work building is currently selected are additionally redrawn above the planner mask with normal brightness; other guards remain behind the mask and raiders keep their original above-mask display.
- Added a 12px expand/collapse button (`-` expanded / `+` collapsed) at the top-right of the left citizen menu title row. Collapsed leaves only the title row (Guards row in Deploy) and the button; rows, empty text, scrollbar and separator are hidden. State persists across sub-modes in one planning session and resets to expanded when re-entering planning.
- The non-planner “Plan” entry button is hidden and its click hit ignored while Diorama drawing mode is active, avoiding conflict with draw controls (`MapScreenAccessor` reads `MapScreen.draw.active()`).
- Left citizen sorting: Upgrade/Repair idle > working (1–4 orders) > busy (≥5); Deploy by job knight > huscarl > ranger > druid > marksman > cavalry; Hire unemployed > student > knight trainee > archer trainee; ties by case-insensitive name, colony and citizen ID. Housing list unchanged.
- Diorama dependency remains `[0.15.0,)`; compiled and target-checked against Diorama `0.16.0`.

## 0.3.5 — 2026-12-25

### 中文

- 防御线多卫兵建筑节点从顺序 `i % X` 改为均匀布置：完整轮次仍覆盖全部 `X` 个节点，最后一轮未满时按 `floor((j+0.5)*X/partialRound)` 均匀取节点（例如 `Y=2, X=6` → 节点 1、4）；单卫兵组填入该轮剩余的实际空节点，而不是假定尾部连续节点；空节点不足时均匀铺开。
- 部署标签新增 **跟随 / Follow**（位于解散左侧）：`RemoteGuardFollowMessage` → `GuardCommandService.follow`，把所选建筑设为原生 `GUARD_TASK=FOLLOW` 并调用 `setPlayerToFollow(玩家)`、`markDirty()`，清除临时 MOVE 订单与旧的驻守/防线显示状态。
- 部署标签文字缩短：中文 `移 / 守 / 巡 / 随 / 解散`，英文 `M / H / P / F / Dismiss`；菜单宽度公式按 5 个标签计算。
- 操作说明 Tooltip 移回五个部署标签按钮上并加入模式全称：移动/驻守/巡逻/跟随/解散对应文案已更新。合法下达/太远的 1 秒结果 Tooltip 保留。
- 仅部署模式：图标模式由完全/过滤扩展为 **完全/过滤/隐藏**（`IconMode.HIDDEN`）；其他页面及普通地图把 HIDDEN 视为 FILTER，不参与该第三态。隐藏模式下只显示当前所选的建筑图标。语言键新增 `coloniestrivia.map.icons.hidden`（图标：隐藏 / Icons: Hidden）。
- 部署模式 + 隐藏图标 + 公民显示开启时：雷达过滤返回所有卫兵职业公民（不限所选建筑），它们由 Diorama 画在规划半透明蒙版后方（不重复绘制到蒙版上方，入侵者仍保持原来的上方重绘）；右键拖动（含 Shift+右键拖动删除）改为按框内的卫兵实体映射到其工作建筑图标并进行选择/移除，多卫兵建筑去重只选一次。

### English

- Multi-guard buildings on a defence line are now evenly spread: complete rounds still cover all `X` nodes; an incomplete last round uses `floor((j+0.5)*X/partialRound)` (e.g. `Y=2, X=6` → nodes 1 and 4); single groups fill the actual unused nodes of that round, spread evenly when fewer groups than free nodes.
- Added **Follow** tab left of Dismiss: `RemoteGuardFollowMessage` → `GuardCommandService.follow` sets native `GUARD_TASK=FOLLOW`, calls `setPlayerToFollow(player)` and `markDirty()`, removes transient MOVE orders and old hold/defence display state.
- Shortened Deploy labels: Chinese `移 / 守 / 巡 / 随 / 解散`, English `M / H / P / F / Dismiss`; panel width formula now accounts for five tabs.
- Mode instruction tooltips moved back onto the five tab buttons with full mode names; the 1-second success / Too far notice tooltips remain.
- Deploy-only icon mode now cycles Full / Filter / **Hidden** (`IconMode.HIDDEN`); other pages and the ordinary map treat HIDDEN as FILTER. Hidden shows only currently selected building icons. Added `coloniestrivia.map.icons.hidden`.
- In Deploy with hidden icons and citizens on, Diorama's filtered blips include all guard-job citizens (not just selected buildings) and are drawn behind the planner mask; raiders keep their above-mask redraw. Right-drag (and Shift+right-drag removal) maps guard entities inside the box to their work building icon, deduplicating buildings with multiple guards.

## 0.3.4 — 2026-12-25

### 中文

- 防线动态节点上限：设折线总长度 `L` 格，最多节点数 `X = max(1, ceil(L / 8))`；节点仍是等长分段中点 `(k+0.5)/X`。
- 多卫兵建筑（数量 `Y`）按 `i % X` 顺序轮询占据节点；整轮可重复占用同一批 `X` 个节点。
- 单卫兵分组数按确认公式计算：余数 `r = Y % X`；`r == 0`（含 `Y=0` 或恰为整数倍）时视为开启新一轮 `freeSlots = X`，否则 `freeSlots = X - r`；`G = min(freeSlots, max(M, R))`（`M/R` 为单卫兵近战/远程建筑数）。单卫兵分组优先填入当前轮剩余节点；若 `G` 小于剩余节点数，则在剩余节点上均匀铺开而不是全部挤在一端。
- 单卫兵组构成改为满足“不同时存在纯近战组和纯远程组”：所有组先各放一个多数类别成员；少数类别放入 `min(G, minorityCount)` 个组；再把多余成员逐个放到当前人数最少的组平衡规模。若 `G` 大于少数类别数量，多余组为多数类别的纯组，不会同时出现两种纯组。
- 多卫兵组和单卫兵组都使用 `(nodeIndex+0.5)/X` 对应节点；多卫兵同节点多轮共享时仍各自保留建筑级原生 guardPos；单卫兵在组内近战向外、远程向内偏移保持不变。

### English

- Defence node capacity is now dynamic: `X = max(1, ceil(L / 8))` for polyline length `L`; node positions remain equal-section midpoints `(k+0.5)/X`.
- Multi-guard buildings (`Y`) occupy nodes round-robin via `i % X`; complete rounds may reuse the same `X` nodes.
- Single-guard group count follows the confirmed formula: `r = Y % X`; if `r == 0` (including `Y=0` or an exact multiple), open a new round with `freeSlots = X`, else `freeSlots = X - r`; `G = min(freeSlots, max(M, R))` (`M/R` single-guard melee/ranged counts). Single groups fill the remaining nodes of the current round; when `G` is smaller than the free tail, they are spread evenly instead of clustering at one end.
- Single-guard group composition now guarantees pure-melee and pure-ranged groups never coexist: every group gets one majority-category member; minority members go into `min(G, minorityCount)` groups; surplus members are repeatedly added to the currently smallest group. If `G` exceeds the minority count, extra groups are pure majority-category groups, so both pure kinds never appear together.
- Both multi and single groups use `(nodeIndex+0.5)/X` nodes; multi buildings sharing a node across rounds keep building-level native guardPos; single-group melee-outward/ranged-inward offsets stay unchanged.

## 0.3.3 — 2026-12-25

### 中文

- 巡逻显示增加工作模式检查：`BuildingState`（服务端状态同步）新增 `manualPatrol`，仅当 `GUARD_TASK=PATROL` 且 `PATROL_MODE=MANUAL` 时才允许显示原生 `patrolTargets`；守卫/自动巡逻模式下不再显示旧巡逻路线。服务端普通右键追加判断也要求当前所有选中建筑都是手动巡逻，否则清空旧节点开始新路线。
- 取消实体→目的地连线（移动与驻守均不再画实体到目标的线）；保留移动路径点之间的连线、驻守防线折线、巡逻闭合路线。
- 移动命令解除时限：最终点兜底超时从 1200 tick（1 分钟）改为 6000 tick（5 分钟）；整体 6000 tick（5 分钟）上限保留；10 秒路径点门控与最终 10 秒等待寻敌期不变。
- 防线单卫兵混合分组：最大限度分组；组数 = `min(近战单卫兵建筑数, 远程单卫兵建筑数)`，每组至少 1 近战 + 1 远程，余量按轮询均匀分配到各组；仅存在单一类别时退化为一组。多卫兵建筑仍各自成组；各组仍按折线投影排序、按等长分段中点内缩占节点；组内近战向外、远程向内偏移。
- “编队”按钮改为“解散 / Dismiss”：点击后向服务端发送 `RemoteGuardPatrolMessage(clearAuto=true)`，将所有选中建筑设为原生 `GUARD_TASK=PATROL` + `PATROL_MODE=AUTO`，清空巡逻节点并解除临时移动/驻守覆盖；不再有编队占位按钮。

### English

- Patrol display now checks work mode via new `BuildingState.manualPatrol`: native `patrolTargets` are shown only with `GUARD_TASK=PATROL` and `PATROL_MODE=MANUAL`; GUARD/AUTO mode cannot display stale routes. Server append logic also requires all selected buildings to be in manual patrol, otherwise it resets old nodes and starts a new route.
- Removed entity→destination lines for both Move and Hold; kept waypoint-to-waypoint lines, defence polyline and closed patrol cycle.
- Final-waypoint fallback timeout increased from 1200 ticks (1 minute) to 6000 ticks (5 minutes); the overall 6000-tick (5 minute) cap remains; 10-second waypoint gate and final 10-second enemy-search wait unchanged.
- Defence mixed grouping now maximizes group count: `groups = min(melee single-guard buildings, ranged single-guard buildings)`, each group has at least one melee and one ranged building, surplus buildings are spread round-robin for balance; if only one category exists, falls back to one group. Multi-guard buildings still each own a group; groups ordered by polyline projection, placed at midpoints of equal sections; inside groups melee offsets outward and ranged inward.
- Replaced `Form` with `Dismiss / 解散`: clicking sends `RemoteGuardPatrolMessage(clearAuto=true)` for all selected buildings, setting native `GUARD_TASK=PATROL` + `PATROL_MODE=AUTO`, clearing patrol nodes and transient Move/Hold orders.

## 0.3.2 — 2026-12-25

### 中文

- 部署辅助键全部改为 **CTRL**：移动 `CTRL+右键` 追加路径点；驻守 `CTRL+右键拖动` 设置防线；巡逻 `CTRL+右键` 清空节点并设自动巡逻。`SHIFT+右键拖动` 恢复为框选删除。Tooltip 改为鼠标位于地图区域时按当前子模式显示；合法下达显示 `指令下达至 X 名卫兵` 1 秒（客户端估算 X），非法区域显示 `太远` 1 秒。
- MOVE 轨道升级为路径点队列（`GuardCommandService` 的 `MoveGroup` / `WaypointState`）：普通右键替换路线，CTRL 追加；每路径点独立槽位；非终点首个到达启动 10 秒门控（全部到达则立即前进，否则 10 秒后已到达者继续，落后者到达后继续）；最终点全部到达后 10 秒等待寻敌期后释放；最终/整组超时兜底。
- HOLD 在写入原生 `GUARD_TASK=GUARD` / `setGuardPos` / `markDirty` 后，同时建立一个单路径点临时 MOVE 组（槽位即驻守点）加速应答；临时组 10 秒等待结束后释放，原生驻守持久化不受影响。
- PATROL 去除快照/撤销：普通右键在所选建筑没有共同非空原生 `patrolTargets` 时清空旧路线并开始新路线，有共同显示节点时追加；CTRL+右键清空并设 `PATROL_MODE=AUTO`。不再使用 `PATROL_SNAPSHOTS`。
- 新增 `RemoteGuardDefenseLineMessage`：CTRL+右键拖动期间用 Diorama `DrawingOverlay` 临时预览，每约 3 GUI 像素采样，松手后 RDP 简化并经 `RemoteGuardDefenseLineMessage` 发给服务端。服务端分组：多卫兵建筑各自成组/节点；单卫兵建筑分近战组（骑士/首领侍卫/骑兵）与远程组（弓箭手/神射手/德鲁伊）各占一个节点；各组按折线投影排序，节点取等长分段中点 `(i+0.5)/N`（中点内缩）；单卫兵组内近战沿远离殖民地中心偏移、远程沿靠近殖民地中心偏移（分行 + 横向错开）。
- 重新用 Diorama `DrawingOverlay` 绘制折线/任务线：移动连接路径点、巡逻按序闭合成环、驻守/防线绘制折线，实体→下一目的地按 32 GUI 像素聚类取离目的地最近者；标记 PNG 在线条之后绘制（位于上方）。
- 新增 `RemoteDeployStateRequestMessage` / `RemoteDeployStateResponseMessage` 与 `RemoteGuardState` 状态：每 20 tick 或选择变化时请求所选建筑状态（moveWaypoints、nextMoveAnchor、holdAnchor、defenseLine、guardPos），切回子模式时显示共同目标/防线/驻守点；巡逻共同节点来自原生 `View#getPatrolTargets()`。
- `GuardPatrolAccessor` 增加 `guardPos` accessor 以供状态显示读取原生守护点；`nudgeAll` 仅尝试停止当前寻路（不修改原生 guardMovement 概率）。

### English

- All Deploy auxiliary shortcuts moved to **CTRL**: Move `CTRL+right-click` appends a waypoint; Hold `CTRL+right-drag` sketches a defence line; Patrol `CTRL+right-click` clears nodes and enables native auto patrol. `SHIFT+right-drag` is selection-delete again. Tooltips are shown over the map for the active sub-mode instead of on tabs; valid orders show `Order sent to X guards` (client estimate) for 1 s; invalid territory shows `Too far` for 1 s.
- MOVE is now a waypoint queue: plain right-click replaces the route, CTRL appends; independent slots per waypoint; non-final gate waits 10 s after the first guard arrives (advances immediately if all arrived, otherwise arrived guards continue after 10 s and laggards continue when they arrive); final waypoint waits 10 s for enemy search after everyone arrived; safety timeouts apply.
- HOLD writes native `GUARD_TASK=GUARD` / `setGuardPos` / `markDirty`, then also creates a one-waypoint transient MOVE assist with slots equal to the guard posts to avoid the long native guardMovement random delay. Once the assist waits/finishes, native persistent guard behaviour remains.
- PATROL snapshot/undo removed: plain right-click resets old routes and starts a new one if selected buildings have no common non-empty native `patrolTargets`, otherwise appends; CTRL+right-click clears nodes and sets `PATROL_MODE=AUTO`. `PATROL_SNAPSHOTS` removed.
- Added `RemoteGuardDefenseLineMessage`: Diorama `DrawingOverlay` live preview during CTRL+right-drag, samples about every 3 GUI pixels, RDP-simplifies on release and sends anchors. Server groups: each multi-guard building is its own group/node; single-guard buildings form one melee group (knight/huscarl/cavalry) and one ranged group (ranger/marksman/druid), each on one node. Groups are ordered by projection onto the polyline and placed at midpoints of equal sections `(i+0.5)/N`; inside single-guard groups melee offsets away from colony centre, ranged offsets toward it (rows plus lateral stagger).
- Diorama `DrawingOverlay` restored for routes: Move connects waypoints; Patrol connects nodes in a closed cycle; Hold/defence draws the defence polyline and entity→destination links. When entities are within 32 GUI pixels, the closest entity to the destination represents the cluster. PNG markers render after lines (above them).
- Added `RemoteDeployStateRequestMessage` / `RemoteDeployStateResponseMessage`: polls selected building state every 20 ticks or on selection changes (`moveWaypoints`, `nextMoveAnchor`, `holdAnchor`, `defenseLine`, `guardPos`) so shared targets/defence/hold posts display when switching sub-modes; shared patrol nodes come from native `View#getPatrolTargets()`. `GuardPatrolAccessor` now also exposes `guardPos`.

## 0.3.1 — 2026-12-24

### 中文

- **驻守改为原生持久逻辑**：`GuardCommandService.issue(HOLD)` 不再创建临时 `ORDERS`；对每个选中守卫建筑设置 `GUARD_TASK=GuardTaskSetting.GUARD`，`setGuardPos(建筑内最高优先级卫兵分到的偏移槽位)` 并 `markDirty()`；Mixin 不再覆盖 HOLD 移动，原生 `guard()`/`getGuardPos` 生效，建筑 NBT 持久化跨重启。
- **巡逻模式**：部署右键菜单新增 `巡逻 / Patrol`，与移动/驻守/编队并列。`RemoteGuardPatrolMessage` → `GuardCommandService.patrol`：`SHIFT+右键` 首次为建筑保存 `GUARD_TASK/PATROL_MODE/patrolTargets` 快照并清空原节点，设 `GUARD_TASK=PATROL`、`PATROL_MODE=MANUAL`、`addPatrolTarget`；后续 SHIFT+右键追加节点。`CTRL+右键` 恢复快照；重启后快照丢失时清空巡逻点并设回 `GUARD_TASK=GUARD`。`GuardPatrolAccessor` 读取服务端 `patrolTargets`。
- **非法点击 Tooltip**：去掉服务端动作栏消息；客户端在点击位置不在殖民地/未加载/无可用卫兵时设置 `deployNotice` 由 `Screen#setTooltipForNextRenderPass` 绘制，非法位置显示 `太远/Too far` 1 秒。移动/驻守/巡逻顶部标签悬停 Tooltip 分别为“右键点击目的地”/“右键点击驻守位置”/“SHIFT+右键点击巡逻节点，CTRL+右键点击取消”。
- **偏移范围随规模缩放**：槽位随机半径 = `total<=1 ? 0 : max(1, round(8*sqrt(total/40)))`（40 个目标仍约 8 格，1 个目标偏移为 0）；合法性只检查点击中心，槽位越界时沿原方向向目标中心收紧到殖民地内，而不是拒绝整条命令。
- **地图标记替换 Diorama 绘图**：部署模式移除命令直线/`DrawingOverlay`；用 `target.png`（移动）、`guard.png`（驻守）、`patrol.png`（巡逻）12×12 图标作地图标记；巡逻节点来自当前所选建筑原生 `AbstractBuildingGuards.View#getPatrolTargets()`。资源放入 `assets/coloniestrivia/textures/gui/`。

### English

- **Hold now uses native persistent logic**: `GuardCommandService.issue(HOLD)` no longer creates transient `ORDERS`; each selected guard building gets `GUARD_TASK=GuardTaskSetting.GUARD`, `setGuardPos(slot assigned to its highest-priority guard)` and `markDirty()`. The AI mixin no longer overrides HOLD, native `guard()`/`getGuardPos` runs and building NBT persists it across restarts.
- **Patrol mode**: Deploy menu now has `Move / Hold / Patrol / Form`. `RemoteGuardPatrolMessage` → `GuardCommandService.patrol`: first `SHIFT+right-click` snapshots `GUARD_TASK/PATROL_MODE/patrolTargets`, clears old nodes, sets `PATROL`, `MANUAL`, `addPatrolTarget`; subsequent SHIFT+right-click appends. `CTRL+right-click` restores the snapshot; after restart with no snapshot it clears nodes and sets `GUARD_TASK=GUARD`. `GuardPatrolAccessor` reads server `patrolTargets`.
- **Invalid-click tooltips**: removed server action-bar messages; client sets `deployNotice` rendered via `Screen#setTooltipForNextRenderPass`, showing `Too far/太远` for 1 second on invalid colony/chunk target. Hover tooltips for Move/Hold/Patrol tabs: “Right-click destination” / “Right-click guard position” / “SHIFT+RMB: add patrol node, CTRL+RMB: cancel”.
- **Offset scaling**: random slot radius = `total<=1 ? 0 : max(1, round(8*sqrt(total/40)))` (40 targets ~8 blocks, 1 target zero offset). Only the clicked centre is validated; out-of-colony offsets are pulled toward the target centre inside the colony rather than rejecting the whole order.
- **Map marker images instead of Diorama drawing**: Deploy mode no longer draws a line/`DrawingOverlay`; uses 12×12 `target.png`, `guard.png`, `patrol.png` at the command target / native patrol nodes (`AbstractBuildingGuards.View#getPatrolTargets()`), placed under `assets/coloniestrivia/textures/gui/`.

## 0.3.0 — 2026-12-24

### 中文

- 部署模式右侧菜单上方新增 **移动 / 驻守 / 编队** 标签（英文 `Move / Hold / Form`）；编队暂不生效，默认移动。
- 部署模式右键区分：移动 <3 GUI 像素的**右键单击**下达移动/驻守命令；右键拖动仍框选卫兵建筑。目标通过 `MapScreenAccessor` 调用 Diorama 的 `roughSpot` 取得世界 BlockPos；客户端检查目标区块加载/殖民地范围/守卫存在，服务端用 `Action.RALLY_GUARDS`、殖民地范围与已加载区块再校验并重新计算地表 y。
- 新增 `RemoteGuardOrderMessage`（C2S）与 `GuardCommandService`（服务端瞬态命令）：按所选卫兵建筑收集在职守卫，按 骑士→首领侍卫(huscarl)→弓手(ranger)→德鲁伊→神射手→骑兵 优先级排序；目标周围 8 格半径内随机生成不同槽位、按离殖民地中心距离降序分配（骑士拿最远）。不使用传送，不改变原职业/建筑设置。
- 新增 `GuardCommandMixin`（`AbstractEntityAIGuard.decide` 头部）与 `GuardWorkerAccessor`（继承 worker 字段）：有命令时调用 `GuardCommandService.targetFor` 并使用 `EntityNavigationUtils.walkToPos` 走向分配槽位；战斗/威胁/寻路仍由 MineColonies 自身状态机处理。
- **移动**：全部预期守卫进入目标 5 格水平范围后从到达时刻起保留 200 tick（10 秒）的命令覆盖，到期后移除并恢复原 AI；60 秒未全员到达则自动释放。**驻守**：保留直到同一批卫兵收到新命令/被替换或服务器停止；没有独立召回按钮。服务端内存命令在 `ServerStoppedEvent` 清空，不跨重启持久化。
- 新增 Diorama `DrawingOverlay` 临时黄色直线：从活动命令匹配的卫兵实体实时平均位置到目标点；客户端视图在退出规划/切换模式时清除。
- 未实现巡逻按钮/Shift+右键巡逻，也未修改卫兵塔原生 `GUARD_TASK`；另确认原生 `banner_rally_guards` 的 `setRallyLocation` 是建筑级临时移动/战斗点，无按职业的逐实体槽位或自动到期，故本实现采用逐卫兵命令覆盖。

### English

- Added **Move / Hold / Form** tabs above the Deploy right menu; Form is a no-op placeholder, Move is default.
- Right-click in Deploy now distinguishes a <3 GUI pixel click (move/hold command) from right-drag selection. `MapScreenAccessor` invokes Diorama's private `roughSpot` to get a world BlockPos; the client checks loaded chunk/colony/guards, the server revalidates `Action.RALLY_GUARDS`, colony membership and loaded chunk and recomputes surface Y.
- Added `RemoteGuardOrderMessage` (C2S) and server-side `GuardCommandService`: guards from selected guard buildings are sorted knight → huscarl → ranger → druid → marksman → cavalry; distinct random slots within radius 8 around the target are sorted by distance from the colony centre descending and assigned in that order (knight farthest). No teleport, no job/building setting changes.
- Added `GuardCommandMixin` at `AbstractEntityAIGuard.decide` HEAD and `GuardWorkerAccessor`: active orders call `GuardCommandService.targetFor` and `EntityNavigationUtils.walkToPos`; MineColonies combat/threat/pathfinding remains in charge.
- **Move**: after every expected guard is within 5 blocks horizontally of its slot, the override stays for 200 ticks (10s) from the arrival then is released back to normal AI; after 60s without full arrival the order auto-expires. **Hold** persists until those guards receive another order or the server stops; no dedicated recall button yet. The server-side in-memory orders are cleared on `ServerStoppedEvent` and do not persist across restarts.
- Added a temporary yellow Diorama `DrawingOverlay` line from the live average position of matching guard entities to the target; cleared on leaving planning/mode switch.
- Patrol button / Shift+right-click patrol and native guard-building `GUARD_TASK` changes are not implemented. The native `banner_rally_guards` rally mechanism is a building-level temporary movement/combat point with ±3 random offsets and no per-entity class slots or automatic expiry, so this implementation uses per-guard command overrides instead.

## 0.2.9 — 2026-12-24

### 中文

- 部署模式实体过滤扩展到 Diorama 雷达全部实体：只保留 **MineColonies 活跃入侵者**（`AbstractEntityMinecoloniesRaider` 的各 barbarian/pirate/norsemen/egyptian/amazon/drowned 变体）与受公民开关/所选建筑限制的公民卫兵；动物、村民、其它怪物、掉落物、其它玩家及访客等全部隐藏。`minecolonies:mercenary` 属于殖民地友方佣兵而非 Raider，未包含在入侵者集合中。
- 部署模式在规划黑色蒙版之后、建筑图标之上重绘 `screen.blips()` 中的过滤后实体图标（`Radar.draw(graphics, view, blips, true, false)`），使卫兵和入侵者不再被蒙版压暗。
- 雇佣模式英文骑士学徒/弓箭手学徒前缀改为 `KNGT` / `RANG`（复用战斗职业缩写）；普通无业/图书馆学生继续为 `UNEM` / `STUD`。
- 英文界面规划模式按钮改为短标签 `Exit / Upg / Rep / Dep / Hire / Home`，避免与右上角 `Citizens / Huts / Decor` 三个筛选按钮重叠；中文标签不变。

### English

- Deploy-mode entity filtering now covers every Diorama radar blip: only **active MineColonies raiders** (`AbstractEntityMinecoloniesRaider` variants for barbarian/pirate/norsemen/egyptian/amazon/drowned) and the citizen guards limited by the citizen toggle and selected buildings remain; animals, villagers, other mobs, item markers, other players and visitors are hidden. `minecolonies:mercenary` is a colony-friendly mercenary rather than a Raider, so it is not part of the invader set.
- In Deploy mode the filtered `screen.blips()` are redrawn after the dark planner mask and above building icons via `Radar.draw(graphics, view, blips, true, false)` so guards and invaders are no longer dimmed by the mask.
- Hire-mode English prefixes for knight/archer trainees are now `KNGT` / `RANG` (reusing the combat job abbreviations); ordinary unemployed/library student stay `UNEM` / `STUD`.
- English planner mode buttons now use short labels `Exit / Upg / Rep / Dep / Hire / Home`, preventing overlap with the top-right `Citizens / Huts / Decor` filter buttons; Chinese labels stay unchanged.

## 0.2.8 — 2026-12-24

### 中文

- 显隐按钮恢复 **12×12**，替换为工作区根目录新的 12×12 `visible.png` / `invisible.png` 素材；隐藏图标的红色半透明背景外扩从 3px 缩为 2px（缩小 1 GUI 像素）。
- **Shift+右键拖动删除**：改用 `Screen.hasShiftDown()` 物理 Shift 判定（`Options.keyShift.isDown()` 在打开 GUI 时不可靠，导致 0.2.7 删除框不触发）；帮助文字改为“Shift+右键拖动移除目标”。
- **修复升级模式地图图标拖拽**：直接拖建筑工到地图上的小屋时，如果该小屋等级 ≥ 当前滑块目标等级会被 `getBuildingLevel() >= target` 跳过（右侧菜单条目通常是选中最低等级的小屋，所以只有菜单拖拽有效）。现在直接拖拽使用 `forceNextLevel=true`，强制目标至少为当前等级+1（受最大等级/装饰上限 5 限制）；菜单拖拽和“分配”按钮保持原目标等级逻辑。
- **雇佣多职业弹窗**：拖拽到有多个未满可分配职业模块的小屋时弹出“选择职业”菜单，按 `JobEntry#getTranslationKey()` 显示职业名；点击选择后调用对应 `IAssignmentModuleView.addCitizen`，点外部或 ESC 关闭；单一职业直接分配。
- 中文职业 `德鲁伊` 简称改为 **小德**；雇佣界面图书馆学生显示 `学生` 而非 `无业`；普通无业/图书馆学生/骑士学徒/弓箭手学徒英文前缀统一 4 字母：`UNEM / STUD / KTRN / ATRN`。
- 修复部署模式卫兵雷达：客户端使用 `AbstractEntityCitizen.getCitizenDataView()`（而不是可能为空的 `getCivilianData().getColony()`）读取殖民地/市民 ID，再匹配当前所选建筑中工作的卫兵。
- 右侧菜单最大行数移除旧 8 行上限，按可用屏幕高度增长，和左侧名单使用同一最大高度预算。
- 新增 `DepthGaugeMixin`：在 Diorama `DepthGauge.layout` TAIL 将 `top=44` 提到至少 58；洞穴高度条上箭头从 y=30 移到 y=44，整体缩短约 14px，不再与右上角“装饰”筛选按钮重叠。

### English

- Visibility button restored to **12x12**, using the new 12x12 `visible.png` / `invisible.png` from the workspace root. Hidden-icon red translucent backdrop now expands 2px instead of 3px (1 GUI pixel smaller).
- **Shift + right-drag deletion** now uses `Screen.hasShiftDown()`; `Options.keyShift.isDown()` was unreliable with a GUI open and caused the 0.2.7 delete box not to trigger. Help text is now “Shift+RMB drag: remove”.
- **Fixed Upgrade-mode map-icon drops**: dragging a builder onto a hut icon could be skipped when that hut's level was >= the current slider target (menu entries usually contain the lowest-level selected huts, which is why menu drops worked). Direct drag now passes `forceNextLevel=true`, making the target at least current level +1 (still capped by max level / decoration cap 5); menu drops and the Assign button keep normal target-level logic.
- **Hire multi-job popup**: dropping onto a hut with multiple non-full assignable job modules opens a “Choose a job” menu using `JobEntry#getTranslationKey()` labels; clicking invokes that module's `IAssignmentModuleView.addCitizen`, clicking outside or ESC closes. A single job is assigned directly.
- Chinese `德鲁伊` abbreviation changed to **小德**. Library students show `学生` instead of `无业`; the four Hire English prefixes are all 4 letters: `UNEM / STUD / KTRN / ATRN`.
- Fixed Deploy guard radar: client now reads colony/citizen IDs from `AbstractEntityCitizen.getCitizenDataView()` (the prior `getCivilianData().getColony()` path could be null on the client) before matching guards working in selected buildings.
- Removed the old 8-row cap from the right menu so it grows to the available screen height using the same maximum-height budget as the left list.
- Added `DepthGaugeMixin`: after Diorama `DepthGauge.layout`, raises `top` from 44 to at least 58; the cave height gauge up-arrow moves from y=30 to y=44 and the bar is ~14px shorter, no longer overlapping the top-right Decorations filter button.

## 0.2.7 — 2026-12-24

### 中文

- 整合用户提供的 16×16 RGBA 图标 `visible.png` / `invisible.png` 到 `assets/coloniestrivia/textures/gui/`；显隐按钮扩大为 16×16，蓝底显示 `visible.png`、黄底显示 `invisible.png`（不再绘制“√/の”文字）。
- 新增潜行+右键拖动删除框：使用原版潜行键位 `Options.keyShift.isDown()`（默认 Shift，跟随玩家改键），删除框为红色；松开后从右侧选择列表移除中心落在框内的图标，不改变隐藏状态；底栏帮助加入“潜行+右键拖动移除目标”。
- 左侧名单扩展到全部五种模式：升级/维修显示建筑工并标注 `闲置/工作/繁忙`（按殖民地工单 `getClaimedBy()` 等于建筑工小屋的队列数：0 / <5 / ≥5）；雇佣显示无业/图书馆学生(无业)、骑士学徒(骑士)、弓箭手学徒(弓手)；住房显示无家可归；部署显示右侧所选建筑中工作的卫兵（职业+姓名，英文四字母等长缩写）。
- 部署模式雷达公民过滤：公民开启时 MineColonies 雷达只保留右侧所选建筑中工作的卫兵，其它市民隐藏；公民关闭时全部市民（含卫兵）隐藏且左侧卫兵名单不显示。
- 支持左键拖拽左侧名字到右侧条目或地图图标：升级/维修把指定建筑工用于该目标的原生升级/维修分配（沿用目标等级/连续升级）；雇佣把公民加入未满且可分配的 `IAssignmentModuleView`（学徒优先对应职业模块）；住房通过 `AssignUnassignMessage` 分配合适的未满住宅。拖动超过 4 GUI 像素才进入拖拽，显示浮动名称；无效目标不做任何事。
- “维修”模式的 **分配** 按钮改为与“升级”模式相同：42 GUI 像素宽、右对齐、同高。

### English

- Bundled the user-provided 16x16 RGBA `visible.png` / `invisible.png` under `assets/coloniestrivia/textures/gui/`; visibility button is now 16x16, blue background + `visible.png` when shown and yellow background + `invisible.png` when hidden (no more √/の text).
- Added sneak + right-drag erase box using the vanilla sneak key binding (`Options.keyShift.isDown()`, default Shift, follows rebinding). The rectangle is red; releasing removes selected targets whose centres fall inside without changing hidden state. Bottom help now includes “Sneak+RMB drag: remove”.
- Left list now exists in all five modes: Upgrade/Repair builders with `Idle/Working/Busy` prefix (queue length from colony work orders whose `getClaimedBy()` equals the builder hut: 0 / <5 / ≥5); Hire unemployed/library student (Jobless), knight trainee (Knight), archer trainee (Archer); Housing homeless citizens; Deploy guards working in the currently selected right-hand buildings (profession + name; English four-letter equal-length abbreviations).
- Deploy radar filter: with citizens enabled, MineColonies radar keeps only guards working in the selected buildings; with citizens disabled all citizen blips are hidden and the left guard list is hidden too.
- Drag left-list names onto right-hand rows or map icons: Upgrade/Repair assigns that builder to the target using native messages (target-level/chain rules apply); Hire adds the citizen to a non-full assignable `IAssignmentModuleView` (trainees prefer their matching job module); Housing sends `AssignUnassignMessage` to a non-full living building. Drag starts after 4 GUI pixels and shows a floating name; invalid/full/no-work-order targets do nothing.
- Repair mode **Assign** now matches Upgrade mode: 42 GUI pixels wide, right-aligned, same height.

## 0.2.6 — 2026-12-23

### 中文

- 连续升级队列持久化改为**按存档作用域分文件**：`config/coloniestrivia-pending-upgrades/<scope>.txt`。
- 单人存档作用域为 `singleplayer_<存档文件夹名>_<存档绝对路径 SHA-256 前12位>`，精确区分不同存档文件夹；多人服务器为 `server_<服务器地址>_<地址 SHA-256 前12位>`（同一服务器上的多个服务端世界无法区分）。
- 进入另一存档/服务器时（同一客户端会话内）会先把旧队列写回旧作用域文件，清空内存队列，再加载新作用域文件；退出到标题界面再进入同一存档会复用内存队列。
- 旧的全局 `config/coloniestrivia-pending-upgrades.txt` 会在新作用域文件不存在时首次迁移到当前作用域，并将旧文件重命名为 `.migrated`。

### English

- Pending upgrade queues are now persisted **per save scope**: `config/coloniestrivia-pending-upgrades/<scope>.txt`.
- Singleplayer scope: `singleplayer_<save folder>_<first 12 hex chars of SHA-256 of absolute save path>`. Multiplayer scope: `server_<address>_<first 12 hex chars of SHA-256 of address>` (multiple server-side worlds on the same server cannot be distinguished).
- When joining a different save/server in the same client session, the old queue is saved to its old scoped file, memory cleared, then the new scoped file loaded. Leaving to title and re-entering the same save keeps the in-memory queue.
- The legacy global `config/coloniestrivia-pending-upgrades.txt` is migrated once to the current scope when no scoped file exists, then renamed `.migrated`.

## 0.2.5 — 2026-12-23

### 中文

- **普通地图恢复旧三态**：`hutModeSurface/Cave`（关闭/主要/完全）控制普通地图和点击选择菜单；规划模式才使用独立的 `iconModeSurface/Cave`（过滤/完全，默认过滤）。中间筛选按钮在普通地图循环旧三态、在规划模式切换图标过滤；两套配置同时保存。
- **显隐按钮样式**：可见状态蓝底“√”，隐藏状态黄底“の”。
- **Tooltip**：显隐按钮 Tooltip 跟随当前状态显示“显示”（可见时）或“隐藏”（已隐藏时）。
- **规划模式隐藏行为**：过滤模式点击隐藏 → 移出列表并从地图消失；完全模式点击隐藏 → **保留在列表**，不删除，图标继续显示；从完全切到过滤时隐藏条目被清理。
- **红色半透明背景**：规划模式且图标模式为“完全”时，隐藏且未被选中的图标周围绘制红色半透明背景；若该图标已选中，蓝色选中框优先，不画红色背景。
- **装饰连续升级**：升级模式下装饰也进入 `PendingUpgrade`（`UpgradeKind.DECORATION`）；通过殖民地工单与每 100 tick 装饰元数据刷新判断工单完成/等级提升，未达目标（滑块上限 5）则自动发下一级 `DecorationBuildRequestMessage`。工单取消/未升级超时移除。
- **连续升级持久化**：队列保存到 `config/coloniestrivia-pending-upgrades.txt`，重开游戏后加载并继续；新增 `PendingUpgrade` 的 kind/colonyId/sawWorkOrder 等字段。装饰待办会额外触发装饰元数据刷新。切换存档可能按维度+位置误匹配，建议切换前删除文件。
- **建筑工菜单滚动**：左侧列表增加滚动条与滚轮支持；记录 `builderScrollOffset`，可拖动滚动条；行点击/Hover 按滚动后的索引计算。

### English

- Restored the ordinary map's old three-state switch (`hutModeSurface/Cave`: Off/Primary/Full, defaults Full surface / Off cave). The planner-only `iconModeSurface/Cave` filter (Filtered/All, default Filtered) is independent; the middle button cycles the old three-state on the normal map and toggles icon mode in planning. Both sets are persisted.
- Visibility button now uses blue “√” when shown and yellow “の” when hidden.
- Its tooltip follows the current state: “Shown” when visible, “Hidden” when hidden (Chinese: 显示 / 隐藏).
- In Filtered mode hiding removes the entry and hides the map icon; in All mode hiding **keeps the entry in the list** and the icon remains visible; switching All → Filtered prunes hidden entries.
- In planner All mode, hidden unselected building icons get a red translucent backdrop; a selected hidden icon keeps its blue selection highlight with no red backdrop.
- Decorations now chain upgrades too via `UpgradeKind.DECORATION`: work-order state comes from colony work orders, decoration levels from refreshed metadata; after completion the next `DecorationBuildRequestMessage` is sent until the slider target (max 5) or timeout/cancellation.
- Pending upgrade queues (huts and decorations) persist to `config/coloniestrivia-pending-upgrades.txt` and reload after a game restart; decoration pending tasks trigger metadata refresh. A different save with coincidentally identical dimension+position can cause a false match—delete the file before switching saves.
- Left builder list now has a scrollbar and wheel scrolling; row selection/hover uses scrolled indices.

## 0.2.4 — 2026-12-23

### 中文

- 规划状态按钮行新增最左侧 **退出** 按钮（紧挨“升级”），退出规划同 Esc；修复退出后 Diorama 部分右侧控件永久不可见的问题：`zoomIn` / `zoomOut` / `recenter` / `drawButton` 在 Diorama `placeControls` 中不会自动重置 visible，现由我们的 TAIL 钩子在非规划状态恢复为可见，其余导出/朝向/昼夜/切片仍由 Diorama 每帧自行恢复。
- 规划模式中允许点击右上角三个按钮：公民/装饰开关即时生效（装饰开关现也控制规划中的装饰图标）；鼠标经过它们不再被当作地图框选/普通点击。
- 旧“小屋：关闭/主要/完全”三态替换为 **图标：过滤/完全**，地表/洞穴默认均为过滤，配置键 `iconModeSurface` / `iconModeCave`；旧 `hutMode*` 键忽略。过滤模式隐藏通过菜单显隐按钮标记的图标；完全模式显示它们。普通地图不再使用旧小屋/子建筑模式总开关，所有主/子小屋、农田默认参与显示（仍按普通重叠规则）。
- 右侧条目在绿色 `→` 与红色 `×` 之间新增显隐按钮：可见状态蓝底“显”，隐藏状态黄底“隐”；点击到隐藏立即移出右侧列表，过滤模式下同时从地图隐藏，切到完全模式后重新出现（可再加入列表并取消隐藏）。隐藏状态在本次客户端会话内、退出规划后仍保留。
- 为三个条目按钮安排原版 Tooltip：`→`=“详情”，显隐=“显示/隐藏”，`×`=“删除”。使用 `Screen#setTooltipForNextRenderPass` 在规划 TAIL 绘制阶段设置，以覆盖 Diorama 已安排的空提示。
- 维修差异比较已支持装饰与种植园农田（0.2.2 基础；0.2.4 补齐装饰元数据到达后自动重扫、并将装饰开关/图标过滤接入规划布局）。
- 升级/维修模式左侧新增建筑工单选菜单（所有 `ModJobs.BUILDER_ID` 在职建筑工姓名）；选中行及对应小屋绿色高亮（强制显示该小屋图标），右侧有目标时通过 Diorama `DrawingOverlay` 以临时 `Drawing` 从建筑工小屋向每个目标画绿色直线；相同 16×16 GUI 像素格内的目标合并到中心平均点；退出规划后清除，切换升级/维修保留。
- 升级模式右侧菜单上方新增 1–5 目标等级滑块（点击/拖动/滚轮）与“分配”按钮；默认目标为当前已选建筑/装饰最低等级+1（clamp 1–5）；维修模式只有“分配”。分配按原生消息下单：小屋 `BuildRequestMessage`，装饰 `DecorationBuildRequestMessage`，种植园农田维修 `PlantationFieldBuildRequestMessage`，使用选中的建筑工小屋或 `BlockPos.ZERO` 自动分配。
- 升级的小屋在后台按目标等级连续下单：`PendingUpgrade` 每个客户端 tick 检查工单，完成且等级提升后自动发下一级，直到目标等级或建筑最大等级；取消/超时移除。任务不随退出规划清除。装饰单步升级，种植园农田仅维修；维修扫描响应扩展了农田元数据供分配使用。

### English

- Added an **Exit** button at the far left of the planning mode row (next to Upgrade); exiting works like Esc. Fixed incomplete Diorama control restoration after exit: Diorama's `placeControls` never resets `zoomIn`/`zoomOut`/`recenter`/`drawButton` visible after we hid them; our TAIL hook now restores them when planning is inactive. Export/facing/day-night/slice remain restored by Diorama every frame.
- The three top-right filter buttons are now clickable during planning: citizen/decor toggles apply immediately (decor now also gates decoration icons in planning), and clicks on them no longer get intercepted as map/selection clicks.
- Replaced the old hut three-state button with **Icons: Filter / All**; both layers default to Filter, config keys `iconModeSurface`/`iconModeCave`; old `hutMode*` keys are ignored. Filter hides icons marked hidden by the menu visibility button; All shows them. Normal map no longer uses the old hut/child mode master switches; all main/child huts and fields are included by default (normal overlap rules still apply).
- Added a visibility button between green `→` and red `×`: blue “显” when visible, yellow “隐” when hidden. Clicking to hidden immediately removes the entry from the right list and (in Filter mode) hides it from the map; switch to All to see hidden icons again, then re-add to the list and click the yellow “隐” button to unhide. Hidden state persists for the client session across planner exits.
- Added vanilla tooltips for the three row buttons: `→` = Details, visibility = Show/Hide, `×` = Delete, via `Screen#setTooltipForNextRenderPass` at the planner TAIL render stage to override Diorama's empty queued tooltip.
- Repair blueprint-difference comparison covers decorations and plantation fields (introduced in 0.2.2; 0.2.4 adds automatic re-scan when decoration metadata arrives and wires the decor toggle / icon filter into planner layout).
- Upgrade/Repair mode now has a left-hand single-select builder menu listing all `ModJobs.BUILDER_ID` citizens. The selected row and their hut are highlighted green (the hut icon is forced visible); when targets are selected, a temporary Diorama `DrawingOverlay` line runs from the builder's hut to each target, grouping icons whose centres fall in the same 16x16 GUI-pixel cell to that cell's average centre. Lines clear on planner exit and persist across Upgrade/Repair switches.
- Upgrade mode now places a 1–5 target-level slider (click/drag/wheel) and **Assign** button above the right menu; Repair has only **Assign**. The default target is the minimum selected building/decoration level + 1 clamped to 1–5. Assign sends native MineColonies messages: `BuildRequestMessage` for huts, `DecorationBuildRequestMessage` for decorations and `PlantationFieldBuildRequestMessage` for plantation-field repairs, with the chosen builder hut position or `BlockPos.ZERO` for automatic assignment.
- Chained hut upgrades run in a client `PendingUpgrade` queue: every client tick watches the work order, and after completion with a level increase sends the next `BUILD` until the target or building max level (cancellation/timeout removes the task). The queue survives leaving the planner. Decorations are single-step upgrades; plantation fields only participate in repair assignment; the repair scan response now carries field metadata for assignment.

## 0.2.3 — 2026-12-23

### 中文

- 修复规划模式底栏仍透出 Diorama 原生操作提示：底栏全宽背景由半透明 `0x90000000` 改为完全不透明黑色 `0xFF000000`，覆盖原来的“拖动平移 · 滚轮缩放 · 右键查看选项”等文字。
- 修复右键拖动框选无反应：Minecraft `Screen#mouseClicked` 的按钮编号使用 GLFW 约定，**右键为 1**（0=左键，2=中键）；0.2.2 误用了 `button == 2`（中键）。0.2.3 将框选开始、右键拖动和右键松开全部改为 button 1。
- 说明：Minecraft 支持右键拖动事件；`Screen#mouseDragged` / `mouseReleased` 会收到被按住的右键。此前失败是我们的按钮编号错误，不是 MC 不支持。

### English

- Fixed Diorama's native bottom help showing through the planner bar: the full-width background changed from translucent `0x90000000` to fully opaque black `0xFF000000`, covering the original “drag to pan · wheel to zoom · right-click for options” text.
- Fixed right-drag rectangle selection doing nothing. Minecraft `Screen#mouseClicked` uses GLFW button numbering: right is **1** (0 = left, 2 = middle); 0.2.2 wrongly tested `button == 2`. 0.2.3 uses button 1 for starting, dragging and releasing the selection rectangle.
- Minecraft does support right-button drag events (`Screen#mouseDragged` / `mouseReleased` receive the held button); the previous failure was our wrong button number, not an MC limitation.

## 0.2.2 — 2026-12-23

### 中文

- 地图主界面只保留一个 **规划** 按钮；进入规划状态后按钮行变为 **升级 / 维修 / 部署 / 雇佣 / 住房** 五个同级模式（默认升级，ESC 退出）。原建造模式内部的升级/维修页签取消。
- 选中图标的蓝色边框改画在悬停金色边框内侧（金色边框尺寸不变）；底栏全宽覆盖 Diorama 原生操作提示，并加入 `ESC退出`。
- 右侧选中条目悬停时，在红色 `×` 左侧新增绿色 `→` 按钮：升级/维修打开 `WindowBuildBuilding`（装饰/种植园农田打开对应页面），部署打开 `SettingsModuleView` 设置页（无设置模块回退主界面），雇佣打开 `WindowHireWorker`，住房打开 `WindowAssignCitizen`。
- 新增 **雇佣** 模式：显示有工人/分配容量且尚未达到上限的小屋。右侧顶部 3 个按钮 默认/自动/手动 对所有已选建筑的有容量 `IAssignmentModuleView` 批量设置 `HiringMode`。
- 新增 **住房** 模式：显示所有 `LivingBuildingView` 住宅。右侧顶部 4 个按钮 默认/自动/手动/锁定 对所有已选住宅调用 `LivingBuildingView#setHiringMode` 批量设置。
- 小屋维修的蓝图差异判定（Tweaks 市政厅维修算法）扩展到 **装饰** 和 **种植园农田**：服务端按各自当前蓝图、旋转与实际世界做无 DONT_TOUCH 的 `GET_RES_REQUIREMENTS`，无差异时在维修模式隐藏；进入维修模式/装饰元数据到达后重新扫描。普通农田仍无维修/升级操作。
- 部署模式只显示有卫兵相关工作分配的建筑，并显式排除练兵场（`ModBuildings.barracks`）和靶场（`ModBuildings.archery`）；训练职业不再纳入守卫工作判定。
- 建造（升级/维修）模式下，所有己方可用图标（小屋、装饰、符合资格的农田）按当前模式资格显示，忽略普通筛选与重叠避让；部署/雇佣/住房各自按本模式条件控制显隐。

### English

- The main map now shows one **Plan** button. Entering planning shows five sibling modes **Upgrade / Repair / Deploy / Hire / Housing** (Upgrade default, ESC exits); the old in-build Upgrade/Repair tabs are removed.
- Blue selection frames now draw inside the gold hover frame (gold frame size unchanged). The bottom bar covers Diorama's native help full-width and adds `ESC to exit`.
- On a hovered right-hand row a green `→` button appears left of the red `×`: Upgrade/Repair opens `WindowBuildBuilding` (decorations/plantation fields open their corresponding page), Deploy opens the `SettingsModuleView` page (falling back to the main building GUI), Hire opens `WindowHireWorker`, Housing opens `WindowAssignCitizen`.
- Added **Hire** mode: huts with worker/assignment capacity and assigned count below capacity. Three top buttons Default/Auto/Manual apply `HiringMode` to every capacity-bearing `IAssignmentModuleView` of all selected buildings.
- Added **Housing** mode: all `LivingBuildingView` residences. Four top buttons Default/Auto/Manual/Locked batch-set housing mode through `LivingBuildingView#setHiringMode`.
- Extended the hut blueprint-difference repair check (MineColonies Tweaks town-hall algorithm) to **decorations** and **plantation fields**: the server runs a no-DONT_TOUCH `GET_RES_REQUIREMENTS` against each current blueprint/rotation and hides entries with no differences. Repair mode re-scans on entry and when decoration metadata arrives. Ordinary farm fields still have no repair/upgrade action.
- Deploy mode now excludes training buildings explicitly (`ModBuildings.barracks`, `ModBuildings.archery`); training jobs are no longer counted as guard work.
- Build (Upgrade/Repair) mode governs visibility for all eligible mod icons (huts, eligible decorations/plantation fields), ignoring ordinary filters/overlap hiding; Deploy/Hire/Housing each follow their own mode filter.

## 0.2.1 — 2026-12-23

### 中文

- 右侧选择面板紧贴屏幕右边缘（不再为 Diorama 右侧控件留出 80px 边距）；规划模式期间隐藏 Diorama 右下角的缩放、回到玩家、朝向、昼夜、切片、绘制/导出等按钮，并将它们移出可点击区域（包括直接按坐标绘制的图标）。
- 恢复 Diorama 原生左键拖动平移和滚轮缩放；框选改为右键按下并拖动。滚轮在右侧面板内滚动列表，在其他区域缩放地图。底栏操作提示改为 `左键拖动平移·滚轮缩放·右键拖动选择目标`。
- 建造模式改为按页签资格显示全部适用图标：小屋按原升级/父等级规则或维修差异判定；装饰按原生当前/下一等级蓝图主方块与无工单资格；种植园农田在维修页且无工单时显示；普通农田无升级/维修操作，不显示。忽略普通小屋三态、装饰开关、层筛选及重叠避让。
- 维修页中的小屋资格新增服务端蓝图差异比较：新增 `RemoteRepairStatusRequestMessage` / `RemoteRepairStatusResponseMessage`，按 MineColonies Tweaks 市政厅“维修建筑”的算法对当前等级蓝图与真实服务端世界执行 `GET_RES_REQUIREMENTS`（`StructurePlacer`、无 DONT_TOUCH 排除）；无差异或加载失败的蓝图不显示该小屋。切换到维修页触发批量扫描并清空旧状态。
- 部署模式改为只显示有卫兵相关工作分配的建筑（检查已分配市民的职业：`ranger`、`knight`、`marksman`、`huscarl`、`cavalry`、`druid`、`archertraining`、`combattraining`）；农田与装饰不显示，仍不提交部署动作。
- 装饰资格蓝图探测在客户端异步读取（包路径按玩家 UUID 清理），结果按 pack/path 缓存；Build 模式会主动刷新装饰元数据，不受普通“装饰：开/关”限制。

### English

- Docked the right selection panel to the screen's right edge (no 80px right-side margin for Diorama controls). While planning, Diorama's right-bottom zoom/recenter/facing/day-night/slice/draw/export buttons are hidden and moved out of hit-testing, including icons Diorama draws directly from button positions.
- Restored Diorama's normal left-drag panning and wheel zooming. Rectangle selection is now right-button drag. The wheel scrolls the right-hand list when over the panel and zooms the map elsewhere. Planner bottom help now reads "LMB drag: pan · Wheel: zoom · RMB drag: select targets".
- Build mode now shows every eligible marker by page: huts via upgrade eligibility/blueprint repair differences; decorations via native current/next blueprint primary-block checks without active work orders; plantation fields on Repair when no work order exists; ordinary farm fields have no upgrade/repair action and stay hidden. Ordinary hut modes, decoration toggles, layer filtering and overlap hiding are ignored.
- Repair eligibility for huts now uses a server-side blueprint-vs-world comparison. New `RemoteRepairStatusRequestMessage` / `ResponseMessage` mirror MineColonies Tweaks' town-hall Repair buildings scan: current-level blueprint, `LoadOnlyStructureHandler` + `StructurePlacer GET_RES_REQUIREMENTS`, increment predicate always false (no DONT_TOUCH exclusions); only buildings with positive required items are shown. Entering Repair triggers a batch scan and clears stale status.
- Deploy mode now only shows buildings with assigned guard-related jobs (`ranger`, `knight`, `marksman`, `huscarl`, `cavalry`, `druid`, `archertraining`, `combattraining`). Farm fields and decorations stay hidden; no deployment action is sent.
- Decoration eligibility probes blueprints asynchronously on the client (UUID-stripped pack path) and caches by pack/path; Build mode forces decoration metadata refresh regardless of the normal Decor toggle.

## 0.2.0 — 2026-12-23

### 中文

- 新增地图“建造 / 部署”规划模式，按钮位于 Diorama 左上角“地表 / 洞穴”页签正下方并对齐；再次点击激活按钮或按 Esc 退出并清空选择。
- 激活后以黑色半透明蒙版压暗地图内容区，隐藏/拦截 Diorama 地图的雷达、路径点、列车、坐标提示、平移、滚轮缩放与右键菜单；已方可用建筑图标仍可悬停显示原 Tooltip 并点击选择。Diorama 顶部页签与侧边控制按钮仍可使用。
- 右侧建筑选择面板：无标题，沿用选择菜单的深色面板与条目背景高亮；条目显示建筑图标和名称+等级，悬停时右侧出现红色 `×` 删除按钮；点击条目仅设置焦点高亮。支持可拖动滚动条和滚轮。
- 框选：在空白地图拖动蓝色矩形，松开后把图标中心落在矩形内的当前可用建筑追加到列表并去重；单击建筑图标切换其加入/移除；已选图标绘制蓝色方框，焦点图标使用更粗更亮的蓝框。
- 建造模式右侧顶部有“升级/维修”页签，默认“升级”，切换时清空选择。升级页按 MineColonies `WindowBuildBuilding#canBeUpgraded`（含父建筑等级规则及等级 0 初始建造）并排除有进行中工作订单/已拆除的建筑；维修页显示等级 >0、无进行中工作订单、未拆除的建筑。模式内按页面过滤只显示符合条件的己方建筑图标，忽略普通的小屋三态过滤与重叠隐藏。
- 部署模式按确认只做占位界面：相同的暗化、拦截、右侧列表、框选、删除交互，显示当前维度全部小屋，不进行升级/维修筛选，也不提交部署动作。
- 新增 `MapScreenAccessor`（`overControls`、页签布局）、`BuildPlanner` 及对应 `MapScreenMixin` 钩子；`MapTooltips`、`MapIcons` 配合规划模式过滤/渲染；新增中英文界面文案。

### English

- Added the map Build / Deploy planner mode, with buttons directly below and aligned to Diorama's top-left Surface / Caves tabs. Clicking the active button again or pressing Esc exits and clears the selection.
- An ARGB black mask darkens the map content while the planner is active. Diorama radar/waypoint/train/coordinate tooltips, panning, wheel zoom and the right-click menu are intercepted; available mod building icons keep their Tooltip and remain clickable. Diorama's top tabs and side control buttons remain usable.
- Right-hand selection panel styled like the existing picker: title-less dark panel, row hover background, building icon and name+level, red `×` delete button on the hovered row, draggable scrollbar and wheel scrolling. Clicking a row only gives its marker focus highlight; it does not open a GUI or send orders.
- Rectangle selection: dragging on empty map draws a blue rectangle and appends buildings whose icon centres fall inside (deduplicated); clicking a building icon toggles it in the list. Selected icons get a blue outline; the focused icon gets a thicker, brighter frame.
- Build mode has Upgrade / Repair tabs at the panel top, Upgrade default; switching tabs clears the selection. Upgrade matches MineColonies `WindowBuildBuilding#canBeUpgraded` including the parent-level rule and level-0 initial builds, excluding buildings with an active work order or deconstructed ones. Repair shows built (level >0), non-deconstructed buildings without an active work order. Only matching mod building icons are exposed while a page is active, ignoring normal hut-mode filters and overlap hiding.
- Deploy is intentionally only the same selection shell for now: all current-dimension huts are available, with no upgrade/repair filtering and no deployment action.
- Added `MapScreenAccessor`, `BuildPlanner` and `MapScreenMixin` hooks; updated `MapTooltips` and `MapIcons` for planner filtering/rendering plus English/Chinese labels.

## 0.1.4 — 2026-12-22

### 中文

- 修复 0.1.3 远端农田群系仍总是平原的问题。`LevelReaderBiomeMixin` 已经正确应用到 `LevelReader`，但判断“客户端区块是否已加载”时误用了 `ClientLevel.hasChunk(int,int)`——该客户端方法恒返回 `true`，导致注入每次都提前返回，缓存的服务端群系从未被使用。现改为 `level.getChunkSource().hasChunk(cx, cz)`（客户端区块缓存真实状态）。
- `RemoteFarmFieldRequestMessage` 的群系注册名解析新增回退：`Holder.unwrapKey()` 为空时使用 `registryAccess().registryOrThrow(Registries.BIOME).getKey(holder.value())`，确保服务端总能发送可解析的群系 ID。
- 0.1.4 起，远离的未加载区块农田在 `WindowField` 与 Pathfinding Edition / Colony Pathing Edition 的 `WindowCropRotation` 选种窗口中均应读取真实服务端群系（温度、湿度、气候标签与可种植过滤）；已加载区块继续使用原始客户端群系。

### English

- Fixed the 0.1.3 far-field biome still always being plains. `LevelReaderBiomeMixin` was applied to `LevelReader`, but the loaded-chunk check used `ClientLevel.hasChunk(int,int)`, which is hard-coded to return `true` on the client. The injection therefore returned early every time and never used the cached server biome. It now checks `level.getChunkSource().hasChunk(cx, cz)` (the real client chunk cache).
- `RemoteFarmFieldRequestMessage` now falls back to `registryAccess().registryOrThrow(Registries.BIOME).getKey(holder.value())` when `Holder.unwrapKey()` is empty, so the server always sends a resolvable biome ID.
- From 0.1.4, far-away unloaded-chunk farm fields should read the real server biome in both `WindowField` and Pathfinding Edition / Colony Pathing Edition's `WindowCropRotation` seed picker (temperature, humidity, climate tags and plantability filtering); loaded chunks keep the original client biome.

## 0.1.3 — 2026-12-22

### 中文

- 农田与种植园农田图标改为当前作物，而不是固定显示 Scarecrow / Plantation Field 方块物品。普通农田每次图标刷新读取 live `FarmField#getSeed()`，种植园农田读取 `IPlantationModule#getItem()`，因此 Pathfinding Edition（Colony Pathing Edition）的季节轮作会在当前季种子变化后自动更新图标；没有作物时才回退原方块图标。
- 新增公开可扩展 API：`com.derunation.coloniestrivia.api.FieldCropIcons` / `FieldCropIconProvider` / `FieldCropIconContext`。其它模组可注册自定义 provider 并设置优先级（越大越先执行，空返回表示继续回退）。内置 `resolveCropFromSeed` 支持 MineColonies `ItemCrop`，并按 `xxx_seeds → xxx` 通用规则映射原版及大量模组作物（如小麦、甜菜根、西瓜、南瓜、火把花等），额外处理 `pitcher_pod → pitcher_plant`；映射不到时显示种子。
- `FieldCropTooltip` 的普通农田名称同步显示解析后的作物名（例如小麦），与图标一致。
- 修复远离农田时“设置作物”界面的气候读取：Pathfinding Edition 的 `WindowCropRotation.addSeed()` 直接调用 `Minecraft.level.getBiome(fieldPos)`，绕过 `WindowField`，所以旧的仅重定向 `WindowField` 的 Mixin 无法影响轮作选种窗口。0.1.3 改用 `LevelReaderBiomeMixin` 在 `LevelReader#getBiome(BlockPos)` 入口为**未加载客户端区块**的缓存农田位置返回服务端同步的真实 `Holder<Biome>`；已加载区块完全走原逻辑。该入口覆盖 `WindowField`、Pathfinding Edition 的轮作选种窗口以及其它调用方，使生物群系、温度、湿度、气候标签和 `ItemCrop.canBePlantedIn` 判定在远处与近处一致。

### English

- Farm and plantation field icons now show the current crop instead of the fixed Scarecrow / Plantation Field block item. Farm fields read live `FarmField#getSeed()` on each icon refresh and plantation fields read `IPlantationModule#getItem()`, so Pathfinding Edition (Colony Pathing Edition) seasonal rotation updates the icon automatically when the current-season seed changes. The original block icon is used only when no crop is set.
- Added a public extension API: `com.derunation.coloniestrivia.api.FieldCropIcons` / `FieldCropIconProvider` / `FieldCropIconContext`. Other mods can register custom providers with priorities (higher runs first; an empty stack defers to the next provider). The built-in `resolveCropFromSeed` handles MineColonies `ItemCrop`, maps `xxx_seeds → xxx` in the same namespace for vanilla and many modded crops (wheat, beetroot, melon, pumpkin, torchflower, etc.), explicitly maps `pitcher_pod → pitcher_plant`, and falls back to the seed stack when no produce item can be found.
- `FieldCropTooltip` now shows the resolved crop name for farm fields (e.g. Wheat) so the text matches the icon.
- Fixed climate data for setting crops at far-away fields. Pathfinding Edition's `WindowCropRotation.addSeed()` calls `Minecraft.level.getBiome(fieldPos)` directly and bypasses `WindowField`, so the old WindowField-only redirect could not affect the rotation picker. 0.1.3 uses `LevelReaderBiomeMixin` at `LevelReader#getBiome(BlockPos)` to return the server-sent real `Holder<Biome>` for cached field positions whose client chunk is not loaded; loaded chunks keep the original client logic. This covers `WindowField`, Pathfinding Edition's rotation seed picker and other callers, restoring biome, temperature, humidity, climate tags and `ItemCrop.canBePlantedIn` behaviour at distance.

## 0.1.2 — 2026-12-22

### 中文

- **农田远端 GUI 修复**：仅用占位 `TileEntityScarecrow` 不足以让 `WindowField` 加载 `FarmField` 视图，因为 `getCurrentColony()` 走客户端 `getIColony → getColonyView(w,pos)`，未加载区块返回 null，导致农夫/种子/按钮缺失。新增 `TileEntityScarecrowAccessor` / `TileEntityPlantationFieldAccessor`，把已同步的 `IColonyView` 写入占位实体的 `currentColony`，使农夫、种子、四向半径、选种和 +/- 范围调整可用。
- **远端农田真实生物群系**：新增 `RemoteFarmFieldRequestMessage` / `RemoteFarmFieldResponseMessage`，服务端发送 `TileEntityScarecrow.getFieldSize()` 与 `serverLevel.getBiome(pos)` 的 ID；`WindowFieldMixin` 重定向构造与 `selectSeed` 的 `ClientLevel.getBiome(BlockPos)`，优先从缓存返回真实 `Holder<Biome>`，使生物群系、气候和可种种子过滤与近处一致。失败时先尝试本地 `FarmField` 半径占位，再回退所属农场建筑界面。
- **纠正远处装饰“离殖民地太远”的原因**：日志参数/格式证明本次提示来自客户端 `WindowBuildDecoration.updateBuilders()` 的 `IColonyManager.getIColony(level,pos)`；未加载区块导致 `getColonyView` 返回 null，窗口误报并关闭。`WindowBuildDecorationMixin` 现重定向该调用，在原查找为 null 时用 MineColonies 自带的 `getClosestColonyView` 回退。殖民地内、超过约 220 格的装饰不再误报。
- 保留说明：真正的 `WorkManager.addWorkOrder → isWorkOrderWithinColony` 仍会检查蓝图整个占地是否都属于殖民地；仅当蓝图跨出殖民地声明时才由服务端拒绝。上一版把本次提示全部归因于该检查是不正确的。

### English

- **Remote field GUI fix**: a placeholder `TileEntityScarecrow` alone does not make `WindowField` load its `FarmField` view because `getCurrentColony()` uses client `getIColony → getColonyView(w,pos)`, which returns null for an unloaded chunk. Added `TileEntityScarecrowAccessor` / `TileEntityPlantationFieldAccessor` to set the placeholder's `currentColony` to the synced `IColonyView`, restoring farmer, seed, radii, seed selection and +/- resize controls.
- **Real far-field biome**: added `RemoteFarmFieldRequestMessage` / `RemoteFarmFieldResponseMessage`; the server sends `TileEntityScarecrow.getFieldSize()` and `serverLevel.getBiome(pos)` ID. `WindowFieldMixin` redirects `ClientLevel.getBiome(BlockPos)` in the constructor and `selectSeed`, returning the cached real `Holder<Biome>` so biome, climate and seed filtering match a nearby field. On failure the local `FarmField` radii placeholder is tried before the owner-building fallback.
- **Corrected the cause of the far decoration "outside colony" message**: argument layout proves the observed message came from the client `WindowBuildDecoration.updateBuilders()` calling `IColonyManager.getIColony(level,pos)`. The unloaded client chunk made `getColonyView` return null, so the window closed. `WindowBuildDecorationMixin` now redirects that lookup and falls back to MineColonies' `getClosestColonyView` when it returns null. Decorations inside the colony at 220+ blocks no longer get this false rejection.
- Still documented: the server `WorkManager.addWorkOrder → isWorkOrderWithinColony` genuinely checks whether every chunk of the blueprint footprint belongs to the colony; only a footprint that actually crosses the colony claim is rejected there. Attributing the whole message to that check in the previous version was incorrect.

## 0.1.1 — 2026-12-22

### 中文

- 子建筑菜单条目缩进从 8 GUI px 改为 **4 px**；滚动条整体向右移动 **1 px**，悬停背景仍截止于滚动条左侧。
- 农田与种植园农田改为与其它图标一致的两步点击：先打开无标题选择菜单（8px 指针候选、可滚动、悬停菜单行背景 + 地图图标高亮），再次点击条目才打开对应的农田 GUI。
- 普通农田无可加载方块实体时，用 `FarmField` 扩展视图同步的半径构造占位 `TileEntityScarecrow` 并打开远端 `WindowField`；种植园农田新增 `remote_plantation_field_request/response` 获取 pack/path/schematicName/rotation 与 field tags，构造占位 `TileEntityPlantationField` 后打开 `WindowPlantationField`。请求失败或窗口构造失败仍回退打开所属农场/种植园建筑界面。
- 装饰建造/维修材料预览改由服务端计算：新增 `RemoteDecorationPreviewRequestMessage` 与 `WindowBuildDecorationMixin`，在服务端世界按交付的 RotationMirror 执行 `StructurePlacer GET_RES_REQUIREMENTS`（不套用建筑的 DONT_TOUCH），成功回填资源并显示 build 按钮；失败回退原客户端预览。
- 调查并记录两个 MineColonies 原有行为：`WindowDecorationController` 构造时探查当前/下一等级蓝图，缺失蓝图会产生 Structurize `NoSuchFileException`/`Error loading blueprint` 日志（与距离/区块无关）；装饰下单提示“离你的殖民地太远”来自 `WorkManager.addWorkOrder → isWorkOrderWithinColony` 对蓝图占地每个区块的殖民地归属检查，不是玩家距离检查，0.1.1 不绕过殖民地边界规则。

### English

- Child rows in the picker are now indented **4 GUI px** (was 8); the scrollbar moves **1 px right**, while hover backgrounds still stop left of it.
- Farm and plantation fields now use the same two-step click flow: title-less selectable menu first (8 px pointer candidates, scrolling, row background hover + matching map-icon highlight), then the field GUI from the selected row.
- Far farm fields build a placeholder `TileEntityScarecrow` from the synced `FarmField` radii and open `WindowField`. Plantation fields use the new `remote_plantation_field_request/response` for pack/path/schematicName/rotation and field tags, build a placeholder `TileEntityPlantationField`, and open `WindowPlantationField`. Failures still fall back to the owner farm/plantation building GUI.
- Decoration build/repair resource preview now runs on the server: `RemoteDecorationPreviewRequestMessage` + `WindowBuildDecorationMixin` execute `StructurePlacer GET_RES_REQUIREMENTS` against the server world with the supplied RotationMirror (without the building DONT_TOUCH predicate), then fill the resources and reveal the build button; failures fall back to the original local preview.
- Documented two MineColonies behaviours found in this investigation: `WindowDecorationController` probes the current/next-level blueprint and logs Structurize errors when the selected pack lacks one (independent of distance/chunks); the chat rejection for decoration work orders comes from `WorkManager.addWorkOrder → isWorkOrderWithinColony`, which checks every blueprint-footprint chunk belongs to the colony and is not a player-distance check. 0.1.1 does not bypass that colony-boundary rule.

## 0.1.0 — 2026-12-21

### 中文

- **悬停高亮转移到地图图标**：菜单行悬停只保留背景（去掉金色边框），亮色外框 `HOVER_BORDER` + 背景 `HOVER_BACKGROUND` 改画在对应的全屏地图小屋/装饰图标周围；悬停图标最后绘制，背景和边框不会先前一个图标遮挡；隐藏小屋悬停时临时显示并高亮。
- **菜单层级与缩进**：子建筑条目图标与文字右缩进 8px，并紧跟所属主建筑条目下方。菜单候选组按主建筑+后代排序；被点击组排最前；任何候选子建筑的祖先主建筑会自动补入。若点击的是子建筑，组内主建筑仍在其上方，被点击子建筑排在其后第一位。
- **滚动条避让**：条目背景、图标、文字限制在 `contentRight`（滚动条及其间隙左侧）；悬停背景不再与滚动条重叠。
- **装饰图标完整交互**：`remote_decorations_response` 现在同时发送每个控制器的 pack、blueprintPath、schematicName 与 RotationMirror；新增 `DecorationTooltip`（“装饰：名称”）；点击装饰图标打开与 huts 相同的无标题可滚动选择菜单（8px 候选、悬停行仅背景、地图图标亮色外框高亮），点击条目打开 `WindowDecorationController`。
- **远端装饰 GUI**：新增 `DecorationControllerWindowMixin`，当客户端区块没有真实方块实体时，用服务端同步的元数据构造客户端占位 `TileEntityDecorationController`，使 `WindowDecorationController` 的标题、按钮、蓝图加载与请求发送在远处可用；真实服务端方块实体不变。选择装饰时仍先发送临时区块票据。
- 版本 0.0.9 的三按钮对齐、小屋三态、公民/装饰开关和 5 行滚动菜单保留。

### English

- **Hover highlight moved to the map icon**: hovering a menu row now shows only its background (no gold row border). The bright `HOVER_BORDER` frame + `HOVER_BACKGROUND` fill are drawn around the corresponding map hut/decoration icon. The hovered icon is drawn last so its frame/background is not hidden by earlier icons; hidden huts are revealed and highlighted while hovered.
- **Menu hierarchy/indentation**: child rows are indented by 8 px and follow their main building. Candidate groups are ordered main building followed by all listed descendants; the clicked group comes first; ancestor main buildings required by any candidate are added automatically. When a child was clicked, its main building is still above it and the clicked child is first among the children.
- **Scrollbar avoidance**: row background, icon and text are clipped to `contentRight` (left of the scrollbar and its gap), so hover highlights never overlap the scrollbar.
- **Decorations fully interactive**: `remote_decorations_response` now includes each controller's pack, blueprint path, schematic name and RotationMirror. Added `DecorationTooltip` (“Decoration: name”); clicking a decoration opens the same title-less scrollable picker (8 px candidates, background-only row hover, map-icon bright frame), and clicking an entry opens `WindowDecorationController`.
- **Remote decoration GUI**: added `DecorationControllerWindowMixin`; when the client chunk lacks the real block entity, a client-only placeholder `TileEntityDecorationController` populated from the server metadata lets `WindowDecorationController` show its title/buttons, load blueprints and send requests at a distance. The real server block entity is untouched. Selecting a decoration still requests a temporary chunk ticket first.
- Kept the 0.0.9 Diorama-aligned tri-state buttons, citizen/decoration toggles and the five-row scrollable picker.

## 0.0.9 — 2026-12-21

### 中文

- **三按钮重整**：完成与 Diorama 顶部“地图 / 路径点 / 设置”对齐——固定 64 GUI 像素宽、2px 间距、相同的右对齐 x 坐标，位于第二行 y=20。左为公民、中为小屋三态、右为装饰。
- **公民**：保留开关与全屏地图 `minecolonies:citizen` 过滤；默认改为地表开、洞穴关，使用新的 `citizensSurface`/`citizensCave` 配置键；旧版地表关闭状态保留，洞穴默认关闭。
- **小屋三态**：中间按钮循环 `关闭 → 主要 → 完全 → 关闭`，标签 `小屋：关闭/主要/完全`；完全=全小屋，主要=禁用所有子建筑，关闭=隐藏小屋与农田。默认地表完全、洞穴关闭，保存 `hutModeSurface`/`hutModeCave`，并从旧 `showHuts*`/`showChildren*` 迁移。
- **装饰建筑**：右侧按钮“装饰：开/关”，默认关闭；开启后服务端扫描殖民地已加载区块的 `TileEntityDecorationController`，客户端以 `minecolonies:decorationcontroller` 方块物品为图标显示（最底层，仅显示），每 5 秒或在打开开关时刷新。新增 `remote_decorations_request` / `remote_decorations_response`（均校验 `ACCESS_HUTS`）。
- **点击范围与主建筑子建筑**：菜单候选的指针半径从 16 降至 8 GUI 像素；若被点击的是主建筑，额外包含其全部直接/间接子建筑，不受 8px 限制（只受当前小屋三态与维度过滤）。
- **菜单改造**：去掉“选择小屋”标题；最多显示 5 行，超过时出现可点击/拖动的滚动条，并支持鼠标滚轮；拖动滚动条时可滚动到全部条目。
- **悬停高亮与临时显示**：鼠标移到条目时显示亮色外框+背景高亮；若该条目对应的图标因重叠被隐藏，会在全屏地图上临时显示该图标（悬停结束或关闭菜单后恢复隐藏），并且悬停时不再被地图 Tooltip 覆盖。
- 探针已移除，无 `PROBE` 日志；0.0.7 的建筑选项、空格子、库存概要修复保持。

### English

- **Aligned buttons**: the second-row buttons now use the same 64 GUI px width, 2 px gap and right-aligned x coordinates as Diorama's Maps / Waypoints / Settings buttons (y=20). Left: citizens; middle: huts tri-state; right: decorations.
- **Citizens**: same fullscreen-map `minecolonies:citizen` filter; defaults are now surface on and cave off, stored in `citizensSurface` / `citizensCave`. An explicit old surface off state is kept, but cave defaults to off.
- **Huts tri-state**: the middle button cycles `Off → Main → Full → Off` with labels `Huts: Off/Main/Full`. Full shows all huts; Main disables all children; Off also hides farm fields. Defaults: surface Full, cave Off. Stored as `hutModeSurface`/`hutModeCave`, migrated from old `showHuts*`/`showChildren*`.
- **Decorations**: right button `Decor: On/Off`, default off. When on, the server scans loaded colony chunks for `TileEntityDecorationController`; the client displays them with the `minecolonies:decorationcontroller` block item at the bottom layer, display-only. Refreshes about every 5 seconds and immediately when enabled. New `remote_decorations_request`/`remote_decorations_response` packets (both enforce `ACCESS_HUTS`).
- **Picker radius and main-building children**: pointer radius reduced from 16 to 8 GUI pixels; when the clicked hut is a main building, all its direct/indirect children are included regardless of distance (still subject to dimension and hut-mode filters).
- **Picker layout**: removed the title; at most five rows are shown, with a clickable/draggable scrollbar and mouse-wheel scrolling when there are more entries.
- **Hover feedback**: hovering an entry draws a bright outline/background; if that icon is hidden by overlap it is temporarily shown on the fullscreen map while hovered and hides again afterwards. Map tooltips are suppressed beneath an open picker.
- All `PROBE` logs remain removed; the 0.0.7 build-options, slot-count and inventory-summary fixes are untouched.

## 0.0.8 — 2026-12-21

### 中文

- **全小屋重叠避让**：不再只检查子建筑；主建筑与子建筑都按“主建筑优先，其次 X/Z、Y 从高到低”的统一顺序去重，和任一已保留小屋在 `overlapPadding` 扩展矩形内相交就隐藏。修复同 X/Z、仅高度不同的炼金实验室/住宅、门房/卫兵塔等图标仍重叠的问题。
- **小屋选择菜单**：第一次左键点击小屋图标改为在鼠标旁打开选择菜单（标题“选择小屋”，图标 + 名称 + 等级），列出被点击的小屋、指针 16px 内及因重叠隐藏的小屋；第二次点击条目才请求区块并打开建筑 GUI。点击外部/右键/Esc 关闭，农田仍直接打开。
- **Tooltip 第二行**：新增 `HutStateTooltip`，显示 `工作中 / 闲置中 / 有需求` 与 `工人 X/Y` 或 `居民 X/Y`。`有需求` 对应进入玩家请求解析器的请求；`工作中` 对应至少一名已分配工人处于 `VisibleCitizenStatus.WORKING`；其余有工人模块的小屋为 `闲置中`。住宅显示居民数量，不判定工作状态。
- **公民图层按钮**：右上角新增第三个筛选按钮“公民：开/关”，按地表/洞穴分别保存 `showCitizensSurface` / `showCitizensCave`（默认开），关闭时从全屏地图的 `Radar.collect` 结果过滤 `minecolonies:citizen`，同时移除其悬停/Tooltip；不影响小地图或 Diorama 自身设置。
- **移除探针**：删除 0.0.5–0.0.7 的全部 `PROBE` 信息日志，保留失败告警。
- 版本 0.0.7 的空格子统计（126/8019）、建筑选项与库存概要回包派发保持；0.0.7 已通过用户测试确认“物品栏检测通过”。

### English

- **All-hut overlap avoidance**: the rule now covers main huts as well as children. Huts are ordered main-first, then X/Z and Y descending; any hut intersecting the padded rectangle of an already kept hut is hidden. Fixes same-X/Z, different-height cases such as Alchemist's Lab/House and Gatehouse/Guard Tower.
- **Hut picker**: the first left-click on a hut icon opens a map popup at the pointer titled "Choose a building" (icon + name + level). It lists the clicked hut, huts within 16 px of the pointer and huts hidden by overlap; a second click on an entry requests chunk loading and opens the building GUI. Outside click/right-click/Esc closes it; fields still open directly.
- **Second tooltip line**: new `HutStateTooltip` shows `Working / Idle / Needs attention` plus `Workers X/Y` or `Residents X/Y`. Needs attention means requests assigned to the player resolver; Working means at least one assigned worker has `VisibleCitizenStatus.WORKING`; remaining worker buildings are Idle. Homes show residents only.
- **Citizen layer button**: third filter button `Citizens: On/Off`, persisted separately for surface/cave as `showCitizensSurface` / `showCitizensCave` (default on). When off, `minecolonies:citizen` is filtered from the fullscreen map's `Radar.collect` result and its hover/tooltip is gone; the minimap and Diorama settings are untouched.
- **Probe removal**: all `PROBE` info logs from 0.0.5–0.0.7 are removed; failure warnings remain.
- Kept the 0.0.7 fixes for slot stats (126/8019), build options and BOScreen response dispatch. The user confirmed inventory testing passed on 0.0.7.

## 0.0.7 — 2026-12-21

### 中文

- **修复 BlockUI 窗口回包派发**：`Minecraft.screen` 在 BlockUI 窗口打开时是 `com.ldtteam.blockui.BOScreen` 包装层，真正的窗口是 `BOScreen#getWindow()`。0.0.6 的 `handleResponse` 直接判断 `screen instanceof RemoteInventoryReceiver/RemotePreviewReceiver`，因此日志出现 `PROBE [remote response] not applied: screen=com.ldtteam.blockui.BOScreen`，库存概要（以及远端预览回包）从未写入窗口。现在先解包 `BOScreen#getWindow()`，再匹配接收接口。
- 0.0.6 的空格子统计使用独立缓存（不经过 Screen），日志确认已正常工作：`empty=126 total=8019`，`containers=149`。
- 保留 0.0.6 的请求 ID 竞态修复、服务端预览、`hasChunk` 修复与全部诊断日志；`not applied` 日志现在同时显示 `screen` 和解包后的 `window` 类型。

### English

- **Fixed BlockUI response dispatch**: while a BlockUI window is open, `Minecraft.screen` is the `com.ldtteam.blockui.BOScreen` wrapper; the real window is `BOScreen#getWindow()`. 0.0.6's `handleResponse` tested `screen instanceof RemoteInventoryReceiver/RemotePreviewReceiver`, producing `PROBE [remote response] not applied: screen=com.ldtteam.blockui.BOScreen`; inventory summary (and remote preview responses) never reached the window. Responses are now unwrapped via `BOScreen#getWindow()` before matching the receiver interface.
- 0.0.6 slot stats do not use `Minecraft.screen`, and logs confirm they work: `empty=126 total=8019`, `containers=149`.
- Kept the 0.0.6 request-id race fix, server preview, `hasChunk` fix and all diagnostics; the `not applied` log now prints both the `screen` and unwrapped `window` class.

## 0.0.6 — 2026-12-21

### 中文

- **按钮遮挡**：0.0.5 的 `RenderSystem.clear(256, Minecraft.ON_OSX)` 已修复深度缓冲遮挡，用户确认所有按钮恢复正常。
- **所有库存概要（WindowHutAllInventory）**：修复请求 ID 竞态。窗口每秒刷新会立刻发下一笔请求，而回包约 1.1 秒才到；旧代码要求回包 ID 等于最新请求 ID，因此会丢弃每一笔响应。现在同一窗口/建筑收到的服务端快照直接应用，并记录 `PROBE [inventory apply]`。
- **建筑选项（WindowBuildBuilding）**：修复远端预览从未触发的问题。`ClientLevel.hasChunk(int,int)` 在 1.21.1 **始终返回 true**，旧判断以为客户端区块已加载而回到本地扫描。单人游戏中现在总是向服务端请求当前风格/目标等级的预览；服务端在服务端世界对照蓝图，包含物品展示框、展示框物品、盔甲架等实体，返回缺失方块和实体物品。修复了远处整栋建筑看似消失以及实体缺失。
- **仓库主信息空格子统计**：`MineColonies Tweaks` 的 `BuildingEmptySlotCounter` 从客户端方块实体计数，远处显示 0/0。新增 `remote_slots_request` / `remote_slots_response` 和可选 `BuildingEmptySlotCounterMixin`，由服务端按与 Tweaks 相同的容器集合统计空格子/总槽位。
- 新增 `PROBE [preview request]`、`[preview apply]`、`[slots request]`、`[slots server]`、`[slots response]`、`[inventory apply]` 与 `[remote response] not applied` 诊断日志。
- 0.0.5 的日志分析确认：830 个已加载区块全部有 MineColonies 票据，点击目标的方块实体真实存在；因此远处问题不在服务端区块加载。

### English

- **Button occlusion**: 0.0.5's real `RenderSystem.clear(256, Minecraft.ON_OSX)` depth clear fixed the overlay; confirmed by the user.
- **All-inventory summary (WindowHutAllInventory)**: fixed the request-id race. The window queues a new request every second while its response takes about 1.1 seconds; requiring the response id to equal the newest pending id discarded every response. The current window now applies the latest server snapshot for its building and logs `PROBE [inventory apply]`.
- **Build options (WindowBuildBuilding)**: fixed remote preview never triggering. `ClientLevel.hasChunk(int,int)` **always returns true** in 1.21.1, so the old condition never requested the authoritative server preview. In singleplayer the preview now always comes from the server, which compares the blueprint with the server world including item frames, items inside frames, armor stands etc. This fixes missing blocks and entities at far distances.
- **Warehouse main-page empty slots**: `MineColonies Tweaks`' `BuildingEmptySlotCounter` counted client block entities and showed 0/0 far away. Added `remote_slots_request` / `remote_slots_response` plus an optional `BuildingEmptySlotCounterMixin`; the server counts the same containers as Tweaks.
- Added `PROBE [preview request]`, `[preview apply]`, `[slots request]`, `[slots server]`, `[slots response]`, `[inventory apply]` and `[remote response] not applied` diagnostics.
- 0.0.5 log analysis confirmed all 830 loaded chunks had MineColonies tickets and clicked target block entities existed; the far-building failures were not server chunk loading.

## 0.0.5 — 2026-12-21

### 中文

- 修正 0.0.4 的 GUI 深度重置无效问题：`RenderSystem.clearDepth(1.0)` 只是设置 glClear 的深度清除值，并不会清空深度缓冲。现在改为 `graphics.flush()` → `RenderSystem.depthMask(true)` → `RenderSystem.clearDepth(1.0)` → `RenderSystem.clear(256, Minecraft.ON_OSX)`（256 = `GL_DEPTH_BUFFER_BIT`），在图标及重绘路径点之后真正清空 GUI 深度缓冲，让 Diorama 按钮和筛选按钮正常显示。
- 调查并记录 MineColonies 1448 的强制加载逻辑：`forceLoadTimer` 初值 0，只有管理员成为 close subscriber 时才重置；仅对“已有足够 claiming buildings 数量（`colonyloadstrictness`）”的已加载区块加票据，票据有递减计时器并会过期。实例 `forceloadcolony=true`、`loadtime=1440`、`colonyloadstrictness=1`。
- 在 `/coloniestrivia` 中加入 `PROBE` 诊断日志：记录客户端点击、服务端收到区块票据请求、殖民地 closeSubscribers/importantPlayers/loadedChunks/ticketedChunks、是否有 MineColonies 票据、中心区块加载前后状态、方块实体类型，以及远端统计响应。
- 保留 0.0.4 的实时点击区块加载、自动建筑消息前加载、子建筑扩展重叠判定及配置 `overlapPadding=4`。

### English

- Fixed the ineffective GUI depth reset from 0.0.4: `RenderSystem.clearDepth(1.0)` only sets the depth clear value and does not clear the buffer. It now does `graphics.flush()` → `RenderSystem.depthMask(true)` → `RenderSystem.clearDepth(1.0)` → `RenderSystem.clear(256, Minecraft.ON_OSX)` (256 = `GL_DEPTH_BUFFER_BIT`) after the icons/redrawn pins, actually clearing the GUI depth buffer so Diorama's and our buttons render on top.
- Documented MineColonies 1448 force-load logic after source inspection: the force-load timer starts at 0 and is only reset while a colony manager is a close subscriber; only already-loaded chunks with enough claiming buildings (`colonyloadstrictness`) get tickets, and timers decay/expire. Instance config: `forceloadcolony=true`, `loadtime=1440`, `colonyloadstrictness=1`.
- Added `PROBE` diagnostics: client icon clicks, server ticket requests, colony closeSubscribers/importantPlayers/loadedChunks/ticketedChunks, MineColonies ticket state for the target chunk, chunk load before/after, block entity type, and remote statistics responses.
- Kept the 0.0.4 on-click chunk loading, automatic loads before building actions, expanded child-overlap detection and `overlapPadding=4`.

## 0.0.4 — 2026-12-20

### 中文

- 修复图标仍遮挡地图按钮的根因：`GuiGraphics.renderItem` 会写入 GUI 深度缓冲，现在在图标及重绘路径点绘制后显式执行 `graphics.flush()` + `RenderSystem.clearDepth(1.0)`，使 Diorama 自带按钮、两个筛选按钮、仪表与菜单能正常绘制在最上层。
- 重写子建筑重叠过滤：
  - 先保留全部主建筑，再把子建筑按稳定顺序逐个与**所有已保留的小屋图标**比较（父建筑、其他主建筑、先前保留的子建筑）；
  - 相交即隐藏，扩大判定范围：每边增加可配置 `overlapPadding`（默认 4 GUI 像素）；
  - 新增配置项 `overlapPadding`；`suppressChildOverlap` 语义扩展为对所有已保留小屋的判定。
- 点击图标时主动加载对应区块：
  - 新增 `remote_chunk_ticket` 数据包，服务端校验 `ACCESS_HUTS` 后，为被点击的小屋加载中心周围 5×5 区块、农田加载 3×3 区块，并为其所属建筑加载 5×5 区块；
  - 使用自建 `TicketType` 临时票据（约 10 分钟），中心区块同步加载，票据过期后正常卸载；只在点击或相关建筑操作时触发，不为所有图标预加载；
  - `AbstractBuildingServerMessage`、`OpenInventoryMessage#doHutInventory`、`FarmFieldPlotResizeMessage` 处理前也会调用 `RemoteChunkLoader.loadAround`，使远处库存、制作、升级、田地操作不再依赖殖民地全域加载设置或票据是否仍有效；
  - 新增 `RemoteChunkLoader` 客户端请求入口与 `RemoteChunkTicketMessage` 服务端处理。
- 构建脚本补充 `buildingId`、`tePos`、`position` 等新 Mixin 目标字段检查。

### English

- Fixed icons still covering map buttons at the root: `GuiGraphics.renderItem` writes to the GUI depth buffer. After drawing icons and redrawn waypoint pins, call `graphics.flush()` and `RenderSystem.clearDepth(1.0)` so Diorama's own buttons, the two filter buttons, the gauge and menus draw above them.
- Reworked child-building overlap filtering:
  - all main buildings are kept first; each child is then compared, in a stable order, against every already kept hut icon (its parent, unrelated main huts and previously kept children);
  - any intersection hides the child, with an expanded margin controlled by `overlapPadding` (default 4 GUI pixels per side);
  - added the `overlapPadding` config key; `suppressChildOverlap` now applies to all kept hut icons.
- Load the clicked building's chunks on demand:
  - added the `remote_chunk_ticket` payload; after validating `ACCESS_HUTS`, the server loads a 5×5 chunk area around a clicked hut, a 3×3 area around a farm field, and a 5×5 area around its owner building;
  - uses a custom `TicketType` temporary ticket (about 10 minutes); the centre chunk is loaded synchronously and the area unloads normally after expiry. It runs only on clicks or related building actions, never for all map icons;
  - `AbstractBuildingServerMessage`, `OpenInventoryMessage#doHutInventory` and `FarmFieldPlotResizeMessage` also call `RemoteChunkLoader.loadAround` before processing, so far-away inventory, crafting, upgrades and field actions no longer depend on MineColonies' colony force-load setting or an unexpired ticket.
- Build checks now cover the new Mixin target fields `buildingId`, `tePos` and `position`.

## 0.0.3 — 2026-12-20

### 中文

- 提高图标 Tooltip 优先级：与 Diorama 实体/雷达图标重叠时优先显示小屋/农田提示，不再被实体提示覆盖；路径点、控件提示仍保持更高优先级。
- 调整图标渲染层级：画在 Diorama 的实体/玩家箭头上方，并保持在路径点、深度仪表、顶/底栏和地图按钮下方；筛选按钮画在图标之上。
- 不再渲染 MineColonies 的信箱（`postbox`）与储藏箱（`stash`）建筑图标。
- 地图右上角新增两个筛选按钮：“小屋方块”（本模组图标层总开关）与“子建筑”；地表/洞穴层各自保存状态，默认地表开、洞穴关，子建筑默认开；状态写入 `config/coloniestrivia-filters.properties`。
- 增加按需服务端统计数据包：
  - `WindowHutAllInventory` 的“所有库存”改由服务端汇总建筑全部容器的物品，远处未加载区块不再导致列表缺失；
  - `WindowBuildBuilding` 在远处（客户端未加载建筑中心区块）时由服务端读取蓝图并对照服务端世界计算修理/升级所需资源，避免把远处建筑方块全部统计为缺失；
  - `ContainerBuildingInventory` 在客户端区块未加载时使用最小占位 `TileEntityColonyBuilding` 构造库存界面，服务端仍使用真实方块实体并执行权限/物品操作，修复远处建筑库存容器打不开的问题；
  - 请求在打开窗口时按需发起，没有常驻全局扫描或为地图图标预载远处区块。
- 构建脚本增加 Diorama `Markers`/`Radar`、MineColonies 筛选建筑字段及两个库存/建造窗口成员的目标检查；编译数据包序列化代码时加入 Minecraft 1.21.1 对应的 Netty 4.1.82 依赖。

### English

- Raised icon tooltip priority: when overlapping Diorama entity/radar markers the hut/field tooltip now wins; waypoint and control tooltips keep higher priority.
- Lowered the icon layer: icons are drawn above Diorama entities and the player arrow but below waypoint pins, the depth gauge, top/bottom bars and map buttons. The new filter buttons are drawn above icons.
- Stopped rendering MineColonies post-box (`postbox`) and stash (`stash`) building icons.
- Added two map buttons in the top-right: "Hut Blocks" (master switch for this mod's icon layer) and "Sub-buildings". Surface and cave layers keep independent states; defaults are surface on, cave off, children on. State is persisted in `config/coloniestrivia-filters.properties`.
- Added on-demand server statistics packets:
  - `WindowHutAllInventory` now gets a server-side summary of all building containers, so far unloaded chunks no longer make the list incomplete;
  - `WindowBuildBuilding` asks the server to evaluate the blueprint against the server world for upgrade/repair preview when the client has not loaded the building's centre chunk, avoiding counting every block in a far building as missing;
  - `ContainerBuildingInventory` uses a minimal placeholder `TileEntityColonyBuilding` to build the screen when its chunk is not loaded on the client; the server still uses the real block entity and performs permission/item operations, fixing far building inventory containers that previously could not open;
  - Requests are made only when the corresponding window is opened; there is no persistent global scan or map-wide preloading.
- Build checks now cover Diorama `Markers`/`Radar`, MineColonies' filtered building fields and the two inventory/build window members; Netty 4.1.82 (matching Minecraft 1.21.1) is on the compile classpath for packet codecs.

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
