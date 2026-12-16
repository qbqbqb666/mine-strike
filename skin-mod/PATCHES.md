# skin-mod 补丁索引

按目标模组和功能查找源码。每个文件对应一个 Mixin 类，加载顺序以[注册表](src/main/resources/minestrike-skins.mixins.json)为准。通用项放在 `mixins`，客户端专用项放在 `client`。

当前注册 84 项，其中通用 40 项，客户端专用 44 项。

## 右键切镜

在点击开镜模式下，AWP（含渐变之色、巨龙传说）与 SSG 69 使用第一档、第二档、关镜的右键循环。重新开镜回到第一档。SSG 69 装备原配镜具时，两个档位与 AWP 一致，当前为 4× 和 12×。其他枪械、按住开镜和手柄保留原有输入方式。

[SsgScopeView](src/main/java/dev/minestrike/skins/SsgScopeView.java) 按游戏物品 ID 区分 `daffas_arsenal:ssg69` 和 `daffas_arsenal:scope_ssg69`。第一人称开镜到位后，视角定位与绘制共用 `mcs2:awp_scope` 的显示资源。保留原物品数据和未开镜模型。逻辑不读取地图名称，缺少 AWP 镜具时回退到原镜具。

从 [AimKeyMixin](src/main/java/dev/minestrike/skins/mixin/tacz/aim/AimKeyMixin.java) 进入 [AimActions.zoomPress](src/main/java/dev/minestrike/skins/AimActions.java)，由 [AimReturnState](src/main/java/dev/minestrike/skins/AimReturnState.java) 判断是否切档。TaCZ 使用递增计数表示当前档位，第二档关镜后保留计数，下次开镜时回到第一档。客户端调用 TaCZ 原生切档入口后立即更新本地显示，服务端负责同步最终计数。

## GeckoLib　`geckolib`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 护甲渲染 | [`PlayerArmorShapeMixin`](src/main/java/dev/minestrike/skins/mixin/geckolib/armor/PlayerArmorShapeMixin.java) | 客户端 | 针对 LR Armor 的渲染器调整玩家护甲骨骼，完成后还原 |

## FPSMatch　`fpsmatch`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| JSON 编码 | [`SavePortMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/data/SavePortMixin.java) | 通用 | FPSMatch 的 ISavePort 固定用 UTF-8 读写，新建和保存 JSON 时将非 ASCII 字符转成 Unicode 转义，防止跨平台同步后地图无法加载 |
| 回合物品与拾取 | [`MatchDropMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/items/MatchDropMixin.java) | 通用 | 在接触和右键拾取比赛掉落物时检查携带限制 |
| 大厅 | [`BaseTeamMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/lobby/BaseTeamMixin.java) | 通用 | 大厅当前队伍按 5 人计算容量，在允许共享且出生点不足时复用出生点 |
| 比赛流程 | [`BaseMapMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/match/BaseMapMixin.java) | 通用 | 地图保存或恢复期间暂停该地图的比赛更新 |
| MVP 音乐 | [`MvpMusicPlayerMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/music/MvpMusicPlayerMixin.java) | 客户端 | 跟踪实际播放和停止的 MVP 音乐，供结算面板使用 |
| 商店 | [`FPSMShopMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/FPSMShopMixin.java) | 通用 | 创建、重载和同步商店时整理扩展分类、商品和行数 |
| 商店 | [`ShopAmmoResetMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/ShopAmmoResetMixin.java) | 通用 | 重置商品时按商店配置恢复弹量 |
| 商店 | [`ShopBundleSlotMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/ShopBundleSlotMixin.java) | 通用 | 处理商品弹量、套装购买凭据、回合标记、退款和重置 |
| 商店 | [`ShopDataMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/ShopDataMixin.java) | 通用 | 校验扩展商品、背包空间和道具携带量，处理套装退款 |
| 商店编辑器 | [`ShopEditorAccess`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopEditorAccess.java) | 通用 | 开放编辑器的预览物品和进入二级菜单的方法 |
| 商店编辑器 | [`ShopEditorContainerMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopEditorContainerMixin.java) | 通用 | 扩展为六列和可变行数，适配槽位、玩家背包布局及预览 |
| 商店编辑器 | [`ShopEditorScreenFactoryMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopEditorScreenFactoryMixin.java) | 客户端 | 注册自制商店编辑器和商品子编辑器 |
| 商店编辑器 | [`ShopOpenEditorMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopOpenEditorMixin.java) | 通用 | 处理打开编辑器的请求前，先准备扩展商店数据 |
| 商店编辑器 | [`ShopSlotMenuAccess`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopSlotMenuAccess.java) | 通用 | 开放商品索引、当前商品槽和物品容器，供自制编辑器使用 |
| 商店编辑器 | [`ShopSlotMenuMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopSlotMenuMixin.java) | 通用 | 调整六列索引，展开套装并在保存时校验商品数据 |
| 商店编辑器 | [`ShopToolOpenMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/shop/editor/ShopToolOpenMixin.java) | 通用 | 使用编辑工具打开商店前准备扩展数据 |
| 统计 | [`TabStatsPacketMixin`](src/main/java/dev/minestrike/skins/mixin/fpsmatch/stats/TabStatsPacketMixin.java) | 通用 | 为 TAB 统计数据包补充爆头击杀数，并在接收端读取 |

## BlockOffensive　`blockoffensive`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| C4 | [`BombBeepMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/bomb/BombBeepMixin.java) | 通用 | 调整游戏内倒计时提示音的播放范围 |
| C4 | [`BombPlantAudioMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/bomb/BombPlantAudioMixin.java) | 通用 | 将下包播报发给相应对局的玩家 |
| C4 | [`BombTimerMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/bomb/BombTimerMixin.java) | 通用 | 同步倒计时信息，覆盖对局观战者 |
| 比赛界面 | [`ArmorHudMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/hud/ArmorHudMixin.java) | 客户端 | 将头盔与身体护甲状态分开展示 |
| 比赛界面 | [`MatchOverlayMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/hud/MatchOverlayMixin.java) | 客户端 | 调整顶部头像、阵亡叉号、队友色条、装备展示和倒计时等 HUD 信息 |
| 比赛界面 | [`MatchTabMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/hud/MatchTabMixin.java) | 客户端 | 调整 TAB 数据、排序和队友色点，展示击杀、死亡、助攻、爆头率及实际伤害 |
| 比赛流程 | [`CSGameMapMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/match/CSGameMapMixin.java) | 通用 | 接管大厅开赛、回合前地图恢复、回合物品清理、外观发放和状态同步，处理单边对局的胜负判断 |
| 比赛流程 | [`MatchLifecycleMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/match/MatchLifecycleMixin.java) | 通用 | 在开赛和重置时管理统计，调整击杀、助攻归属和击杀提示中的名称 |
| MVP 音乐 | [`MvpMusicAccess`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/music/MvpMusicAccess.java) | 通用 | 开放 MVP 音乐映射表，供自制音乐盒读写 |
| MVP 音乐 | [`MvpMusicPanelMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/music/MvpMusicPanelMixin.java) | 客户端 | 在 MVP 面板显示对应的音乐盒信息 |
| 商店 | [`ShopCategoryMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/shop/ShopCategoryMixin.java) | 通用 | 新增第六个商品分类 MYSTERY |
| 商店 | [`ShopPurchaseOpenMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/shop/ShopPurchaseOpenMixin.java) | 客户端 | 接管打开商店的入口，显示自制 ShopPurchaseScreen |
| 旧商店界面 | [`ShopScreenScaleMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/shop/legacy/ShopScreenScaleMixin.java) | 未注册 | 旧商店屏幕的动态缩放 |
| 旧商店界面 | [`ShopTypeBarMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/shop/legacy/ShopTypeBarMixin.java) | 未注册 | 旧商店分类栏的动态行数 |
| 旧商店界面 | [`ShopWindowMixin`](src/main/java/dev/minestrike/skins/mixin/blockoffensive/shop/legacy/ShopWindowMixin.java) | 未注册 | 旧商店窗口的动态高度 |

## TaCZ　`tacz`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 开镜 | [`AimDrawMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/AimDrawMixin.java) | 客户端 | 切换手持物品时清除上一次开镜意图 |
| 开镜 | [`AimInputMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/AimInputMixin.java) | 客户端 | 将客户端开镜请求交给自制状态逻辑判断 |
| 开镜 | [`AimKeyMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/AimKeyMixin.java) | 客户端 | 保留原按键与手柄的开镜意图判断，为指定的 AWP 和 SSG 69 接入右键两档循环 |
| 开镜 | [`ClientAimTimingMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/ClientAimTimingMixin.java) | 客户端 | 统一客户端开镜动画进度，与服务端的 0.25 秒一致 |
| 开镜 | [`ScopeMagnificationMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/ScopeMagnificationMixin.java) | 客户端 | SSG 69 使用 AWP 的两档倍率与镜内视野参数 |
| 开镜 | [`ScopePositionMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/ScopePositionMixin.java) | 客户端 | 根据第一人称开镜动画进度选择镜框并对齐视角 |
| 开镜 | [`ScopeRenderMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/ScopeRenderMixin.java) | 客户端 | 开镜到位后使用 AWP 的圆形黑边和准星，抬镜与收镜时保留 SSG 69 原外观 |
| 开镜 | [`ServerAimTimingMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/aim/ServerAimTimingMixin.java) | 通用 | 统一服务端的开镜进度，开镜用时 0.25 秒 |
| 声音 | [`TaczAudioMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/audio/TaczAudioMixin.java) | 客户端 | 为游戏音效补充声源信息并适配距离与音量策略 |
| 声音 | [`TaczAudioPacketMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/audio/TaczAudioPacketMixin.java) | 客户端 | 记录声音数据包播放的调试信息 |
| 命中和伤害 | [`CombatDamageMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/combat/CombatDamageMixin.java) | 通用 | 将玩家命中部位接入比赛伤害结算 |
| 命中和伤害 | [`HitResultMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/combat/HitResultMixin.java) | 通用 | 构造 TaCZ 命中结果时保留部位信息 |
| 命中和伤害 | [`PlayerHitboxMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/combat/PlayerHitboxMixin.java) | 通用 | 用比赛玩家的自定义身体区域做命中检测 |
| 命中和伤害 | [`WeaponDamageMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/combat/WeaponDamageMixin.java) | 通用 | 读取自制配置中的游戏基础伤害 |
| 换弹视角 | [`AnimationTracksAccess`](src/main/java/dev/minestrike/skins/mixin/tacz/reload/AnimationTracksAccess.java) | 客户端 | 读取当前动画轨道，供视角修正使用 |
| 换弹视角 | [`HandCameraMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/reload/HandCameraMixin.java) | 客户端 | 平滑换弹期间的第一人称手部镜头动画权重 |
| 换弹视角 | [`ReloadActionMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/reload/ReloadActionMixin.java) | 客户端 | 跟踪换弹开始与取消，更新镜头状态 |
| 换弹视角 | [`ReloadAlignmentMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/reload/ReloadAlignmentMixin.java) | 客户端 | 修正第一人称物品与镜头的对齐 |
| 换弹视角 | [`WorldCameraMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/reload/WorldCameraMixin.java) | 客户端 | 平滑换弹期间的场景镜头动画权重 |
| 轨迹 | [`NativeBulletTrailsMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/trails/NativeBulletTrailsMixin.java) | 客户端 | 启用自制轨迹时避免原有轨迹重复绘制 |
| 轨迹 | [`TaczBulletTrailMixin`](src/main/java/dev/minestrike/skins/mixin/tacz/trails/TaczBulletTrailMixin.java) | 客户端 | 从生成数据和逐帧更新中采集自制轨迹信息 |

## Superb Warfare　`superbwarfare`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 开镜 | [`AimInputMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/aim/AimInputMixin.java) | 客户端 | 同步按下和松开时的开镜意图，按状态拦截请求 |
| 开镜 | [`AimShotMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/aim/AimShotMixin.java) | 客户端 | 通知自制状态逻辑处理游戏动作后的开镜恢复 |
| 开镜 | [`AimTimingMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/aim/AimTimingMixin.java) | 客户端 | 将开镜动画接入相同的 0.25 秒进度 |
| 声音 | [`VehicleAudioMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/audio/VehicleAudioMixin.java) | 客户端 | 向载具声音实例补充声源标识接口 |
| 命中和伤害 | [`CombatDamageMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/combat/CombatDamageMixin.java) | 通用 | 将玩家命中部位接入比赛伤害结算 |
| 命中和伤害 | [`HitResultMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/combat/HitResultMixin.java) | 通用 | 构造 Superb Warfare 命中结果时保留部位信息 |
| 命中和伤害 | [`PlayerHitboxMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/combat/PlayerHitboxMixin.java) | 通用 | 用比赛玩家的自定义身体区域做命中检测 |
| 命中和伤害 | [`TaserDamageMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/combat/TaserDamageMixin.java) | 通用 | 单独适配游戏中电击类物品的伤害值 |
| 命中和伤害 | [`WeaponDamageMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/combat/WeaponDamageMixin.java) | 通用 | 在命中时应用自制配置中的游戏基础伤害 |
| 轨迹 | [`NativeBulletTrailsMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/trails/NativeBulletTrailsMixin.java) | 客户端 | 启用自制轨迹时避免原有轨迹重复绘制 |
| 轨迹 | [`SuperbBulletTrailMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/trails/SuperbBulletTrailMixin.java) | 客户端 | 逐帧更新自制轨迹信息 |
| 载具与容器 | [`ContainerToolMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/vehicle/ContainerToolMixin.java) | 通用 | 容器识别模组自带的撬棍，避免副手重复触发交互 |
| 载具与容器 | [`VehicleAmmoMixin`](src/main/java/dev/minestrike/skins/mixin/superbwarfare/vehicle/VehicleAmmoMixin.java) | 通用 | 载具识别商品时忽略商店附加标记，避免同类物品匹配失败 |

## Sound Physics Remastered　`soundphysics`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 声音 | [`BombAudioMixin`](src/main/java/dev/minestrike/skins/mixin/soundphysics/audio/BombAudioMixin.java) | 客户端 | 让指定的 C4 播报和提示音跳过环境声学处理 |
| 声音 | [`CombatReflectionMixin`](src/main/java/dev/minestrike/skins/mixin/soundphysics/audio/CombatReflectionMixin.java) | 客户端 | 对符合条件的声音保留原始声源位置，配合自制声学处理 |

## Xaero’s Minimap　`xaero`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 雷达与小地图 | [`MinimapLayerMixin`](src/main/java/dev/minestrike/skins/mixin/xaero/radar/MinimapLayerMixin.java) | 客户端 | 自制比赛地图显示时隐藏 Xaero 原小地图图层 |
| 雷达与小地图 | [`TeamRadarMixin`](src/main/java/dev/minestrike/skins/mixin/xaero/radar/TeamRadarMixin.java) | 客户端 | 按比赛可见性规则过滤雷达批量和单个实体绘制 |
| 雷达与小地图 | [`TeamRadarTrackerMixin`](src/main/java/dev/minestrike/skins/mixin/xaero/radar/TeamRadarTrackerMixin.java) | 客户端 | 过滤玩家追踪标记的绘制 |
| 雷达与小地图 | [`TeamRadarTrackerReaderMixin`](src/main/java/dev/minestrike/skins/mixin/xaero/radar/TeamRadarTrackerReaderMixin.java) | 客户端 | 在追踪标记数据读取阶段应用隐藏规则 |

## Minecraft 原版　`minecraft`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 声音 | [`CombatChannelMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/audio/CombatChannelMixin.java) | 客户端 | 管理声音通道的空间定位和声源生命周期 |
| 声音 | [`CombatLibraryMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/audio/CombatLibraryMixin.java) | 客户端 | 处理 HRTF 初始化选项和相关日志 |
| 声音 | [`CombatSoundEngineMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/audio/CombatSoundEngineMixin.java) | 客户端 | 处理音效缓冲、流式声音、音量和音效策略 |
| C4 | [`BombDamageMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/bomb/BombDamageMixin.java) | 通用 | 让比赛 C4 的游戏伤害结算适配玩家和 Bot |
| 回合物品与拾取 | [`ShopDeployItemMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/items/ShopDeployItemMixin.java) | 通用 | 将商店部署物的使用动作交给部署管理逻辑 |
| 比赛流程 | [`PlayerHealthMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/match/PlayerHealthMixin.java) | 通用 | 记录玩家实际扣血量，供比赛伤害统计使用 |
| 移动 | [`MatchMovementMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/movement/MatchMovementMixin.java) | 通用 | 处理比赛内的移动、加减速、跳跃和急停 |
| 玩家外观与体型 | [`AgentSkinMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/player/AgentSkinMixin.java) | 客户端 | 替换干员外观与手臂模型 |
| 玩家外观与体型 | [`PlayerArmorLayerMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/player/PlayerArmorLayerMixin.java) | 客户端 | 让原版护甲渲染适配玩家体型 |
| 玩家外观与体型 | [`PlayerDimensionsMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/player/PlayerDimensionsMixin.java) | 通用 | 调整比赛玩家实体的尺寸 |
| 玩家外观与体型 | [`PlayerHeadItemMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/player/PlayerHeadItemMixin.java) | 客户端 | 让头部饰品跟随修改后的模型位置 |
| 玩家外观与体型 | [`PlayerModelMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/player/PlayerModelMixin.java) | 客户端 | 调整玩家模型比例和动作姿态 |
| 玩家外观与体型 | [`PlayerModelPartMixin`](src/main/java/dev/minestrike/skins/mixin/minecraft/player/PlayerModelPartMixin.java) | 客户端 | 应用模型局部变换 |

## TaCZ 与 Superb Warfare 共用　`shared`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 命中和伤害 | [`DamageRegionMixin`](src/main/java/dev/minestrike/skins/mixin/shared/combat/DamageRegionMixin.java) | 通用 | 给两个模组的四种结果对象补充命中部位字段和接口 |
