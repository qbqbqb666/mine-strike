# Mine-Strike Bot 参数文档

> 适用版本：`mine-strike-bots-0.1.0`  
> 依据源码：`bot-mod/src/main/java/dev/minestrike/bots/`  
> 本文只列当前源码中已经存在的参数。  
> 参数名后括号中的标记表示该参数对 Bot 水平的影响力。

## 影响力标记

| 标记 | 含义 |
|---|---|
| （★★★） | **明显影响**：单独调整即可明显改变命中、先手、生存或对枪结果 |
| （★★） | **有影响**：通常与其他参数组合后明显，或在特定距离／场景下影响较大 |
| （★） | **轻微／局部影响**：只在少数场景或间接影响结果 |
| （—） | **不影响水平**：主要用于展示、身份、网络同步，或当前 AI 基本不使用 |

---

## 1. 身份与展示模块

| 参数（影响力） | 当前取值／来源 | 说明 |
|---|---|---|
| `id`（—） | Bot 席位／UUID | 实体或席位唯一标识 |
| `name`（—） | 正式比赛：`MatchSeats.Bot.name`；练习模式：`Bot+UUID` | Bot 显示姓名 |
| `team`（—） | `t` / `ct` | 阵营，决定出生、装备和任务；属于规则而非水平参数 |
| `agent`（—） | 按阵营选择的探员 | 外观 |
| `skin`（—） | 席位皮肤选择 | 皮肤外观 |
| `portrait`（—） | 客户端头像 | 资料头像 |
| `mvpMusic`（—） | 席位选择的音乐 key | 个人 MVP 音乐 |

---

## 2. 身体与生存模块

| 参数（影响力） | 当前取值／来源 | 说明 |
|---|---|---|
| `maxHealth`（★★★） | 实体属性默认 `20`；正式／演示读取地图 `CombatSettings.health()` | 生命上限，直接决定容错和需要几枪击杀 |
| `armor`（★★★） | 装备、地图套装和 `CombatStats` | 护甲值、韧性和护甲减伤 |
| `movementSpeed`（★★★） | `0.25` | 实体 `MOVEMENT_SPEED` 属性，参与 Bot 移动速度换算 |
| `followRange`（—） | `64` | 原版跟随范围属性；当前自定义 AI 不使用原版跟随目标逻辑 |
| `attackDamage`（—） | `0` | 枪械伤害由 TaCZ／Superb Warfare 计算，不使用该属性 |
| `hitboxWidth`（★★★） | 默认 `0.45` 格 | 实体被命中的宽度；有玩家链接时使用玩家姿态尺寸 |
| `hitboxHeight`（★★★） | 默认 `1.6425` 格 | 实体被命中的高度；有玩家链接时使用玩家姿态尺寸 |
| `eyeHeightStanding`（★★） | 约 `1.62` 格 | 站立视线高度；有玩家链接时跟随玩家 |
| `eyeHeightCrouching`（★★） | 约 `1.27` 格 | 蹲下视线高度；有玩家链接时跟随玩家 |
| `entityTrackingRange`（—） | `96` | 实体同步距离 |
| `entityUpdateInterval`（—） | `2 tick` | 实体同步间隔 |

说明：

- `TestBot` 默认生命上限为 20，正式比赛和演示会在 `setup/bind` 中改用地图的 `CombatSettings.health()`。
- 护甲不是 `TestBot` 的固定属性，而是由装备、地图套装和 `CombatStats` 提供。
- 当前 `Difficulty` 不按难度改变生命、移动速度或护甲。

---

## 3. 移动模块

### 3.1 交战移动权重

每次在 `20–40 tick`（约 1–2 秒）重新选择；权重合计 100%。

| 参数（影响力） | EASY | NORMAL | HARD | 说明 |
|---|---:|---:|---:|---|
| `stand`（★★） | 35% | 15% | 5% | 原地站定射击 |
| `strafe`（★★） | 35% | 40% | 35% | 左右横移 |
| `run`（★★） | 20% | 25% | 30% | 前后跑动 |
| `jump`（★★） | 10% | 20% | 30% | 跳跃换位 |

说明：

- 移动不会改变瞄准误差；站、跑、跳使用同一套枪法公式，没有额外移动精度惩罚。
- 移动方向以最后目击位置为参考，会检查碰撞、地图边界、队友距离和掩体位置。

### 3.2 移动时间与换位参数

| 参数（影响力） | 当前取值 | 说明 |
|---|---|---|
| `moveReselectMin`（★★） | `20 tick` | 交战移动动作重新选择的最短间隔 |
| `moveReselectMax`（★★） | `40 tick` | 交战移动动作重新选择的最长间隔 |
| `blockedTicks`（★★） | `8 tick` | 连续被挡住后尝试换角度 |
| `stalledTicks`（★★） | `32 tick` | 僵持后尝试换角度 |
| `reangleInterval`（★★） | `14 tick` | 两次换角度尝试间隔 |
| `reangleDistances`（★★） | `1.8 / 3 / 4.5 / 5.5` 格 | 搜索新射击位置的距离 |
| `movementAccuracyPenalty`（—） | `0` | 移动对枪法的额外惩罚；当前规则为无惩罚 |

---

## 4. 视觉与反应模块

### 4.1 反应延迟参数

| 参数（影响力） | EASY | NORMAL | HARD | 说明 |
|---|---:|---:|---:|---|
| `reactionMin`（★★★） | 9 | 5 | 2 | 普通视觉反应最小 tick |
| `reactionMax`（★★★） | 16 | 10 | 6 | 普通视觉反应最大 tick |
| `slowChance`（★★） | 24% | 11% | 4% | 触发慢反应的概率 |
| `slowExtra`（★★） | 16 | 10 | 6 | 慢反应额外延迟 tick |
| `urgentMin`（★★★） | 6 | 4 | 2 | 紧急反应最小 tick |
| `urgentMax`（★★★） | 8 | 6 | 4 | 紧急反应最大 tick |
| `orientMin`（★★） | 3 | 2 | 1 | 转向等待最小 tick |
| `orientMax`（★★） | 4 | 3 | 2 | 转向等待最大 tick |
| `glanceMin`（★★） | 48 | 38 | 28 | 默认环顾间隔最小 tick |
| `glanceMax`（★★） | 85 | 75 | 65 | 默认环顾间隔最大 tick |

普通反应公式：

```text
普通反应 = reactionMin + random(reactionMax - reactionMin + 1)
           + (触发慢反应 ? slowExtra : 0)
```

紧急反应公式：

```text
紧急反应 = urgentMin + random(urgentMax - urgentMin + 1)
```

触发紧急反应的条件：受击、敌人在 6 格内、当前焦点目标。

### 4.2 视觉固定参数

| 参数（影响力） | 当前取值 | 说明 |
|---|---|---|
| `visionRange`（★★★） | `40 格` | 最大视觉识别距离 |
| `fovDot`（★★★） | `0.25` | 视线方向与目标方向的点积阈值，约左右 ±75° |
| `noticeRetention`（★★） | `6 tick` | 目标短暂遮挡后的识别进度保留时间 |
| `urgentRange`（★★） | `6 格` | 该范围内使用紧急反应 |
| `scanInterval`（★） | `4 tick` | 规划阶段的组扫描间隔 |

说明：

- 视觉距离判定使用平方距离 `1600`（40 格）。
- 视觉判定要求目标存活、同世界、不同阵营、无方块遮挡、无烟雾遮挡、未受闪光影响。
- 遮挡超过 6 tick 后重新计算发现进度。
- 失去视线后立即停止射击，并清空瞄准误差与跟踪进度。

---

## 5. 听觉模块

### 5.1 难度听觉参数

| 参数（影响力） | EASY | NORMAL | HARD | 说明 |
|---|---:|---:|---:|---|
| `rangeBonus`（★★） | -2 | 0 | +2 | 听觉距离修正，单位格 |
| `sectors`（★★） | 6 | 8 | 10 | 方向扇区数量，越多方向越精确 |
| `extraTicks`（★★） | 0 | +3 | +6 | 声音记忆加成 |

### 5.2 声音基础参数

| 声音 | 基础距离参数（影响力） | 记忆时间参数（影响力） |
|---|---|---:|
| `STEP` 脚步 | `基础距离`（★★）`14 格` | `记忆时间`（★★）`36 tick` |
| `RUN` 奔跑 | `基础距离`（★★）`20 格` | `记忆时间`（★★）`44 tick` |
| `LAND` 落地 | `基础距离`（★★）`18 格` | `记忆时间`（★★）`44 tick` |
| `FIRE` 开枪 | `基础距离`（★★）`38 格` | `记忆时间`（★★）`66 tick` |
| `RELOAD` 换弹 | `基础距离`（★★）`11 格` | `记忆时间`（★★）`32 tick` |
| `THROW` 投掷 | `基础距离`（★★）`13 格` | `记忆时间`（★★）`32 tick` |
| `INTERACT` 交互 | `基础距离`（★★）`15 格` | `记忆时间`（★★）`40 tick` |

### 5.3 墙体遮挡参数

| 参数（影响力） | 当前取值 | 说明 |
|---|---|---|
| `fireWallDistanceMultiplier`（★★） | `0.72` | 开枪声穿墙时的距离倍率 |
| `otherWallDistanceMultiplier`（★★） | `0.54` | 其他声音穿墙时的距离倍率 |
| `wallSectors`（★★） | `5` | 有墙时的方向扇区数 |
| `wallOrientExtraTicks`（★★） | `+2 tick` | 有墙时的额外转向延迟 |
| `wallMemoryReduction`（★★） | `-5 tick` | 有墙时的声音记忆减少量 |

补充规则：

- 开枪声可以共享给附近队友；其他声音在满足条件时也会向队友发送方向提示。
- 受击方向使用更粗的扇区，并触发紧急转向逻辑。
- 声音方向按扇区离散化，不记录精确坐标。

---

## 6. 瞄准与准度模块

### 6.1 难度准度参数

| 参数（影响力） | EASY | NORMAL | HARD | 说明 |
|---|---:|---:|---:|---|
| `initial`（★★★） | 1.8 | 1.0 | 0.55 | 刚获得目标时的误差倍率 |
| `steady`（★★★） | 1.5 | 1.0 | 0.65 | 稳定后的误差倍率 |
| `settleMin`（★★★） | 12 | 7 | 3 | 误差稳定最短 tick |
| `settleMax`（★★★） | 18 | 11 | 6 | 误差稳定最长 tick |
| `lagMin`（★★★） | 4 | 2 | 1 | 目标跟踪最小延迟 tick |
| `lagMax`（★★★） | 6 | 4 | 2 | 目标跟踪最大延迟 tick |
| `individual`（★★） | 0.15 | 0.10 | 0.05 | 个人天赋误差修正幅度 |
| `round`（★★） | 0.08 | 0.05 | 0.03 | 当局状态误差修正幅度 |
| `base`（★★★） | 0.05 | 0.069 | 0.11 | 水平基础误差 |
| `perBlock`（★★★） | 0.022 | 0.023 | 0.0215 | 水平每格距离误差增长 |

### 6.2 个人天赋与当局状态

| 参数（影响力） | 取值 | 保存周期 | 说明 |
|---|---|---|---|
| `talent`（★★） | `[-1, 1]` 均匀随机 | 按 Bot／席位跨回合保留 | 个人天赋；正值减小误差，负值增大误差 |
| `form`（★★） | `[-1, 1]` 均匀随机 | 每个 `Difficulty.Aim` 重新抽样 | 当局状态；正值发挥更好，负值发挥更差 |

说明：

- `talent` 和 `form` 只影响误差倍率，不影响反应、移动、射速、后坐力、瞄准高度或伤害。
- 同一回合中切换难度不会重新抽取 `talent` 和 `form`，只按新难度的 `individual` 和 `round` 重新计算。
- 目标切换、丢失视线、切换难度或连续 tick 不连续时，`settle`、`lag` 和当前误差 `x`、`y` 会重新初始化。

### 6.3 误差公式

```text
error = initial + (steady - initial) * min(1, age / settle)

scale = error / ((1 + individual * talent) * (1 + round * form))
```

水平偏移：

```text
offset = x * scale * (base + perBlock * distance) / horizontalDistance
```

垂直偏移：

```text
offsetY = y * scale * 0.22
```

其中：

- `x`、`y` 是持续平滑的高斯误差，不是每枪完全独立随机。
- 误差使用带惯性的平滑噪声更新，`settle` 越长，沿用上一次偏移的时间越久。
- 跟踪历史最多保存 8 帧；瞄准使用 `age - lag` 的延迟位置。
- 水平方向根据相邻延迟帧的位移外推 `lag` tick；垂直方向不额外预测。
- 丢失视线、换目标或切难度后，跟踪进度重新开始。

---

## 7. 爆头与瞄准点模块

| 参数（影响力） | EASY | NORMAL | HARD | 说明 |
|---|---:|---:|---:|---|
| `aimHeight`（★★★） | 0.61 | 0.78 | 0.84 | 瞄准点占目标身高的比例 |
| `aimPointFallback`（★） | 0.65 | 0.65 | 0.65 | 无 AI Aim 或手动模式时的默认瞄准点比例 |

瞄准点计算：

```text
瞄准点 Y = 目标脚底 Y + 目标身高 × aimHeight
```

说明：

- EASY 瞄准位置偏下，爆头机会较少。
- HARD 瞄准位置更靠上，头颈区域命中概率更高。
- 实际爆头率还受误差抖动、目标移动、距离、枪械散布和后坐力影响。
- 当前 Bot 没有直接的概率型爆头参数。

参考测试值（不是代码参数）：

| 难度 | 爆头占命中比例参考 |
|---|---:|
| EASY | 5%～10% |
| NORMAL | 15%～22% |
| HARD | 25%～35% |

---

## 8. 枪械操作模块

### 8.1 当前枪械逻辑参数

| 参数（影响力） | 当前取值／逻辑 | 说明 |
|---|---|---|
| `usableGunCheck`（★★★） | 快捷栏 0–8 中，弹匣有弹或非开膛枪有膛内弹 | 当前可用枪判定 |
| `reloadCallInterval`（★★） | `12 tick` | `PersonalAI.reload` 的调用节流 |
| `reloadCover`（★★） | 可在附近 5×5 范围内搜索、最多 5 格 | 换弹时寻找掩体 |
| `adsWhileFiring`（★★） | 开火时调用 `IGunOperator.aim(true)` | 开火时固定进入瞄准状态 |
| `autoFireBehavior`（★★★） | `AUTO` 枪持续开火，受枪械射速限制 | 自动武器输出方式 |
| `semiAutoBehavior`（★★★） | 每次成功射击后只打一发，再重新判断 | 非自动武器输出方式 |
| `boltHandling`（★★） | `ShootResult.NEED_BOLT` 时调用 `operator.bolt()` | 拉栓处理 |
| `drawHandling`（★★） | `ShootResult.NOT_DRAW` 时调用 `operator.draw()` | 举枪处理 |
| `fireCondition`（★★★） | 有可见敌方、视线无遮挡、无队友挡线、枪已装填 | 合法开火条件 |
| `allyBlockCheck`（—） | 瞄准线穿过队友时不射击 | 友军保护规则 |
| `meleeFallbackRange`（★） | 敌人约 `3 格`内可考虑切刀 | 无可用枪时的近战补刀范围 |
| `movementAccuracyPenalty`（—） | `0` | 当前没有移动精度惩罚 |

### 8.2 由枪械模组提供的参数

以下参数来自 TaCZ／Superb Warfare，不是 `bot-mod` 内定义的 Bot 参数，但会明显影响 Bot 的实际枪法。

| 参数（影响力） | 来源／说明 |
|---|---|
| `recoil`（★★★） | 枪械后坐力与回复 |
| `spread`（★★★） | 武器基础散布与移动散布 |
| `fireRate`（★★★） | 射速 |
| `fireMode`（★★★） | `AUTO`／半自动等开火模式 |
| `magazineCapacity`（★★） | 弹匣容量 |
| `reserveAmmo`（★★） | 备弹量 |
| `reloadTime`（★★） | 换弹时间 |
| `boltTime`（★★） | 拉栓时间 |
| `drawTime`（★★） | 举枪／开镜时间 |
| `ballisticsAndDamage`（★★★） | 弹道、穿甲和伤害 |
| `attachments`（★★） | 配件带来的属性变化 |

---

## 9. 伤害与护甲模块

| 参数（影响力） | 当前来源 | 说明 |
|---|---|---|
| `health`（★★★） | 地图 `CombatSettings.health()`／默认 `20` | Bot 生命上限；与身体模块的生命值对应 |
| `armor`（★★★） | 装备、地图套装、`CombatStats` | 护甲值和护甲减伤 |
| `headMultiplier`（★★★） | 地图 `CombatSettings` | 头部伤害倍率 |
| `headshotMultiplier`（★★★） | 地图／游戏配置 | 爆头伤害倍率 |
| `torsoMultiplier`（★★★） | 地图 `CombatSettings` | 躯干伤害倍率 |
| `armsMultiplier`（★★） | 地图 `CombatSettings` | 双臂伤害倍率 |
| `legsMultiplier`（★★） | 地图 `CombatSettings` | 双腿伤害倍率 |
| `enemyGunDamage`（★★★） | TaCZ／Superb Warfare／地图规则 | 敌方枪械造成的实际伤害 |
| `friendlyFire`（—） | 固定关闭 | Bot 不会对同队造成伤害；属于规则 |

伤害处理规则：

- `BotEvents.gunDamage` 根据命中部位把倍率应用到 Bot 受伤计算。
- 爆头使用地图／游戏的爆头倍率。
- 队友伤害在 `BotEvents.hurt` 中取消。
- Bot 的实际受伤倍率来自地图 `CombatSettings`，不是写死在 `Difficulty` 中。
