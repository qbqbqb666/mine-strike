# bot-mod 补丁索引

按目标模组和功能查找源码。每个文件对应一个 Mixin 类，加载顺序以[注册表](src/main/resources/minestrike-bots.mixins.json)为准。通用项放在 `mixins`，客户端专用项放在 `client`。

当前注册 36 项，其中通用 25 项，客户端专用 11 项。

## 自制 skin-mod　`skins`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 护甲渲染 | [`BotArmorShapeMixin`](src/main/java/dev/minestrike/bots/mixin/skins/armor/BotArmorShapeMixin.java) | 客户端 | 让自制玩家体型逻辑也能处理 Bot 护甲 |
| 回合物品与拾取 | [`PracticeItemEpochMixin`](src/main/java/dev/minestrike/bots/mixin/skins/items/PracticeItemEpochMixin.java) | 通用 | 在发放物品时使用练习会话独立的回合标记 |
| 大厅 | [`PracticeLobbyMixin`](src/main/java/dev/minestrike/bots/mixin/skins/lobby/PracticeLobbyMixin.java) | 通用 | 接入大厅练习操作，地图占用时阻止正式开赛 |
| 大厅 | [`TestMenuMixin`](src/main/java/dev/minestrike/bots/mixin/skins/lobby/TestMenuMixin.java) | 客户端 | 练习时进入 F6 菜单优先展示队伍页面 |
| 比赛流程 | [`MatchMapMixin`](src/main/java/dev/minestrike/bots/mixin/skins/match/MatchMapMixin.java) | 通用 | 衔接正式 Bot 开赛准备，并让练习玩家获取个人地图 |
| 练习模式 | [`PracticeAgentsMixin`](src/main/java/dev/minestrike/bots/mixin/skins/practice/PracticeAgentsMixin.java) | 通用 | 练习时向外观系统提供正确阵营 |
| 练习模式 | [`PracticeCombatMixin`](src/main/java/dev/minestrike/bots/mixin/skins/practice/PracticeCombatMixin.java) | 通用 | 练习时使用该会话的战斗设置 |
| 雷达与小地图 | [`PracticeRadarMixin`](src/main/java/dev/minestrike/bots/mixin/skins/radar/PracticeRadarMixin.java) | 客户端 | 让雷达可见性判断考虑练习队伍及观战状态 |

## GeckoLib　`geckolib`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 护甲渲染 | [`BotGeoArmorMixin`](src/main/java/dev/minestrike/bots/mixin/geckolib/armor/BotGeoArmorMixin.java) | 客户端 | 适配 Bot 的 LR Armor 骨骼，渲染完成后还原 |

## FPSMatch　`fpsmatch`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 回合物品与拾取 | [`PracticeDropMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/items/PracticeDropMixin.java) | 通用 | 给练习掉落物附加归属信息 |
| 回合物品与拾取 | [`PracticePickupMapMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/items/PracticePickupMapMixin.java) | 通用 | 拾取时查询练习玩家所属地图 |
| 回合物品与拾取 | [`PracticePickupMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/items/PracticePickupMixin.java) | 通用 | 隔离练习掉落物的碰撞拾取和右键拾取 |
| 回合物品与拾取 | [`PracticePickupTeamMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/items/PracticePickupTeamMixin.java) | 通用 | 拾取时查询练习玩家所属队伍 |
| 正式 Bot 比赛 | [`BotRosterMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/official/BotRosterMixin.java) | 通用 | 以 UUID 查找正式比赛的 Bot 玩家对象 |
| 正式 Bot 比赛 | [`BotTransferMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/official/BotTransferMixin.java) | 通用 | 为 Bot 适配背包清理，跳过不适用的真人传送和网络发包 |
| 正式 Bot 比赛 | [`BotVotersMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/official/BotVotersMixin.java) | 通用 | 创建投票时排除 Bot |
| 正式 Bot 比赛 | [`TeamCapacityMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/official/TeamCapacityMixin.java) | 通用 | 在正式比赛加入队伍时计入 Bot 席位 |
| 练习模式 | [`PracticeGameDataMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/practice/PracticeGameDataMixin.java) | 客户端 | 为练习客户端提供独立的对局数据 |
| 练习模式 | [`PracticeLobbyUpdatesMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/practice/PracticeLobbyUpdatesMixin.java) | 客户端 | 隔离后台大厅发来的模式、TAB 和资金更新 |
| 商店 | [`PracticeReplaceGunMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/shop/PracticeReplaceGunMixin.java) | 通用 | 练习时按个人地图处理同类商品替换 |
| 商店 | [`PracticeShopPacketMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/shop/PracticeShopPacketMixin.java) | 通用 | 将练习购买和退款请求路由至个人商店 |
| 商店 | [`PracticeShopSyncMixin`](src/main/java/dev/minestrike/bots/mixin/fpsmatch/shop/PracticeShopSyncMixin.java) | 通用 | 防止同步覆盖个人练习商店，跳过对正式 Bot 的无效发送 |

## BlockOffensive　`blockoffensive`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 正式 Bot 比赛 | [`BotMvpMusicMixin`](src/main/java/dev/minestrike/bots/mixin/blockoffensive/official/BotMvpMusicMixin.java) | 通用 | 处理 Bot 获得 MVP 时的音乐查询 |
| 正式 Bot 比赛 | [`OfficialRoundsMixin`](src/main/java/dev/minestrike/bots/mixin/blockoffensive/official/OfficialRoundsMixin.java) | 通用 | 衔接正式 Bot 的开赛、回合、目标状态和重置，将阵亡与击杀归到对应的比赛玩家 |
| 练习模式 | [`PracticeRoundClockMixin`](src/main/java/dev/minestrike/bots/mixin/blockoffensive/practice/PracticeRoundClockMixin.java) | 客户端 | 练习时显示无限时间并隐藏正式回合的资金文字 |
| 练习模式 | [`PracticeRoundInputMixin`](src/main/java/dev/minestrike/bots/mixin/blockoffensive/practice/PracticeRoundInputMixin.java) | 客户端 | 练习时跳过正式回合的移动与交互冻结 |
| 商店 | [`PracticePlayerShopMixin`](src/main/java/dev/minestrike/bots/mixin/blockoffensive/shop/PracticePlayerShopMixin.java) | 通用 | 练习时使用个人商店，丢弃及拾取时按个人地图处理 |
| 商店 | [`PracticeShopKeyMixin`](src/main/java/dev/minestrike/bots/mixin/blockoffensive/shop/PracticeShopKeyMixin.java) | 客户端 | 适配练习模式的商店按键，限制演示观战中的购买 |

## TaCZ　`tacz`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 命中和伤害 | [`BotHitMixin`](src/main/java/dev/minestrike/bots/mixin/tacz/combat/BotHitMixin.java) | 通用 | 在命中处理前后记录与清理 Bot 命中部位 |
| 命中和伤害 | [`BotTraceMixin`](src/main/java/dev/minestrike/bots/mixin/tacz/combat/BotTraceMixin.java) | 通用 | 接入 Bot 实体命中检测 |

## Superb Warfare　`superbwarfare`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 命中和伤害 | [`BotHitMixin`](src/main/java/dev/minestrike/bots/mixin/superbwarfare/combat/BotHitMixin.java) | 通用 | 接入 Bot 命中判定、部位传递和对应游戏伤害计算 |

## Minecraft 原版　`minecraft`

| 功能 | 源码 | 范围 | 作用 |
| --- | --- | --- | --- |
| 护甲渲染 | [`BotArmorContextMixin`](src/main/java/dev/minestrike/bots/mixin/minecraft/armor/BotArmorContextMixin.java) | 客户端 | 在原版护甲渲染前后标记并清理 Bot 渲染上下文 |
| 回合物品与拾取 | [`PracticePickupContextMixin`](src/main/java/dev/minestrike/bots/mixin/minecraft/items/PracticePickupContextMixin.java) | 通用 | 在玩家接触物品时记录练习拾取上下文 |
| 正式 Bot 比赛 | [`BotPortraitMixin`](src/main/java/dev/minestrike/bots/mixin/minecraft/official/BotPortraitMixin.java) | 客户端 | 给 Bot 的玩家资料提供头像纹理 |
| 练习模式 | [`PlayerSaveAccess`](src/main/java/dev/minestrike/bots/mixin/minecraft/practice/PlayerSaveAccess.java) | 通用 | 开放玩家数据保存方法，用于练习状态的保存和恢复 |
| 练习模式 | [`PracticeHealthMixin`](src/main/java/dev/minestrike/bots/mixin/minecraft/practice/PracticeHealthMixin.java) | 通用 | 保护练习会话中的真人玩家血量 |
