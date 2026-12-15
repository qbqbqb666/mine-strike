# Mine Strike Skins

[补丁索引](PATCHES.md) 按目标模组和功能列出每个 Mixin 的源码、作用和注册范围。 [右键切镜](PATCHES.md#右键切镜) 说明 AWP 和 SSG 69 的两档输入逻辑。

## 0.8.2 开发基线（2026-12-09）

按当前 PCL 运行内容同步：移除 Simple Voice Chat 2.6.18，纳入音频与弹道客户端配置，固定现有声音增强和自己／他人统一曳光参数。剩余53个模组JAR与PCL一致，自制模组仍为0.1.0、主协议8，保留AH-6最大生命1000等现有功能。

保留仓库最新源码、三图比赛配置、玩家数值及现有地图基准；不从PCL复制旧源码、个人背包／统计／皮肤音乐选择、个人按键偏好或游玩造成的存档变化。当前尚未安装CS Bots，人机兼容性与行为测试在本基线由用户提交Git之后另行开展。本次不创建发布包，不自动提交或推送。

## AH-6 全局生命值（2026-10-18）

所有地图、所有来源的 Superb Warfare AH-6 最大生命统一为1000；复用现有载具入世界事件，仅服务端处理，已受损载具按原生命比例换算，重复加载不额外回血。其他逐实体覆盖字段保留，原伤害修正、爆炸、部件、维修与摧毁流程不改写；LAV-AD仍为150，其他载具不变。

按当前商店RPG直击300、爆炸150及AH-6原修正，机身直击扣血约500.64，附带爆炸最大约310.8；1000生命在满血、无维修且无其他伤害条件下第一发存活，两发直击即可击毁。未承诺近旁爆炸、旋翼／发动机等部件命中、额外模组改值或事件取消时仍固定两发。新增 VehicleHealthTest 检查原模组资源和字节码、原伤害修正运算、两发阈值、受损比例与加载事件接入；完整验证后备份同步仓库和PCL同名自制JAR，需完整重启实测。不修改已发布0.8.1包或地图基准。

## Mirage／Nuke 数据同步（2026-10-18）

两图商店与初始装备按当前 Dust2 完整同步，保留商品 NBT、套餐、附魔、弹量、购买限制、部署与小局清理标记，修复商品中文名称；地图关联名与队伍键名使用各自名称。分别保存生命20、头／躯干／双臂／双腿倍率4.0／1.0／0.7／0.7，四槽护甲覆盖留空。武器基础伤害、移动、瞄准、清理及其他通用机制沿用现有扩展，不新增地图专属补丁。

保留两图现有建筑、回合出生点、炸弹区、比赛边界、比赛结束点及已有基准。Mirage 世界出生点与已有个人重生点对齐 overworld [994,24,609]，Nuke 对齐 overworld [584,12,381]，朝向沿用各自结束点；个人背包和其他玩家数据保留原值。基准不重新保存、不从 Dust2 复制。

完整自动验证与地图数据检测后，备份并按差异同步仓库数据到 PCL；PCL 个人背包、进度、统计等不从仓库覆盖，仅按授权调整其已有重生点。地图恢复、多人购买退款及实际重生仍需完整重启后游戏验收。检测与部署记录见 build/mirage-nuke-sync-report.json，不更新发布包。

## C4 安装播报静音修正（2026-10-17）

实测日志确认服务端发送和客户端接收正常。静音来自 Sound Physics 兼容层：`setDefaultEnvironment(int, boolean)` 的布尔值表示辅助反射声，传入 true 会把直达声滤波增益设为 0，并非表示相对位置。安装播报改传 false，保留无距离衰减、主音量和增强语音；滴声及其他战斗音频不变。真实 Mixin 转换回归检查此参数必须为 false，避免只有收发日志却没有声音。自动验证后仍需完整重启游戏实测播报。

## 摔落／BOCEK／安装播报／TAB 统计修正（2026-10-17）

- 玩家摔落伤害在此前减半基础上再减半，最终乘原始伤害0.25，维持原来的全局玩家范围、起伤高度和原生防御流程。
- 通过 FPSMUtil.addMainWeaponPredicate 将 Superb Warfare BOCEK 精确注册为主武器，排序到快捷栏第1格，并沿用原主武器数量、替换／丢弃、拾取和原子退款规则；不另写一个覆盖物品的入槽分支。Dust2两队购买总弹量由15改20，其余NBT、价格、伤害及其他武器不变。
- 安装成功通知改为扩展的独立 match_feedback 通道版本1，只向本场加入者（含观战）发送一次；客户端直接播放已增强的 c4_planted_loud，使用MASTER、相对位置和无衰减，不再依赖FPSMatch的VOICE声音包及播放事件替换链。保留原事件兼容回退、滴声、40格范围和伤害；增强资源缺失时回退到原安装音。服务端记录 `[c4] planted send` 的通知ID、地图与人数，客户端记录同ID的 `receive/play`、声音资源及主音量。相同通知去重，退出清理；客户端静音仍被尊重。尚无实战收发日志证明旧链路具体在哪一环断开，不将增大素材音量等同于修复无声。
- TAB伤害栏独立记录同一场CS比赛中对敌方参赛玩家的实际生命扣减，按每次扣血／受击者当时最大生命值×100累计，显示和排序同源。记录点在原Player.actuallyHurt护甲、附魔、吸收及Forge伤害事件之后的真实setHealth调用后；致命超额、取消、纯吸收、治疗、比赛外、热身／倒计时／暂停／回合已结算、跨地图、队伤、自伤及观战队伍不计。每场成功开始清零，小局不清零，TaCZ／Superb普通和穿甲分量分别按实际扣血累计。原PlayerData伤害、助攻、击杀和MVP流程不修改；只替换TAB读取。仅变更时向本图玩家同步，离图、断线及服务器停止清理显示状态。

主协议仍为8、模组版本0.1.0；新增独立反馈通道需房主／服务端与所有客户端同步同版扩展。完整验证后备份同步仓库与PCL，保留最近两套开发备份，不覆盖已发布0.7.1包。需完整重启实测摔落、弓与现有主武器互换／退款、20发总量、双方及观战近远安装播报，以及TAB满血100单位、护甲／爆炸／致命伤害和跨小局累计；自动验证不代替游戏实测。

## 头盔／胸甲穿戴状态 HUD（2026-10-17）

比赛参赛者原血量左侧增加两个独立 MC 像素图标：头盔、胸甲。装备槽中实际穿戴相应 ArmorItem 时亮白，未穿戴时灰色，背包里的物品不计入；购买并穿上、脱下、退款移除、丢弃、损坏消失、死亡和新回合均随原装备同步实时更新，不记录“曾经购买过”。默认护腿和靴子不会点亮胸甲图标。只替换 CSGameHud.renderArmorBar 的旧额外防弹状态显示，不显示虚拟耐久数值、不赋予防弹状态，也不改变任何装备、护甲、附魔或伤害。沿用原参赛者 HUD 的显示开关与生命周期，比赛外和观战界面不新增显示。

入口为仅客户端注册的 ArmorHudMixin，图标使用方块绘制，无额外图片、网络包或持久状态。真实 Mixin 回归检查原健康／弹药／观战绘制保留、只接管护甲显示、直接读取 HEAD／CHEST 槽及四种穿戴组合的离线像素绘制。验证后备份同步两处自制 JAR；完整重启后实测两队购买、穿脱、退款、死亡、新小局与不同 GUI 缩放。离线预览与自动检查不等于游戏实测。

## 表格武器伤害与四肢倍率（2026-10-17）

按“头盔同步”表格的计算基础伤害应用27种武器，沙鹰10、AK6、BOCEK10、电击枪首击20。WeaponDamage 按表格新值／原近距整发伤害缩放原生结果，全局生效；不依赖参赛、目标或地图。TaCZ 在 getDamage 原生距离曲线、配件与射击分量计算后缩放，霰弹枪整发36仍保留原7／9颗弹丸分摊，不再次乘弹丸数。F6已登记的枪械皮肤款使用相应基础武器数值。未知武器保持原结果。

Superb普通弹丸在 performOnHit 的直击分量缩放，保留速度衰减、穿透、击退、头腿标记及后续护甲拆分；BOCEK原48缩至10。电击枪仅首击5缩至20，电击后续效果不变。RPG直击300与原值一致，不改其爆炸150／半径11或其他爆炸。原模组JAR、枪包、配件、弹速、射速、价格、弹量和护甲均不修改。

Dust2已保存的战斗设置改为头4.0／躯干1.0／双臂0.7／双腿0.7，生命值20及四槽护甲沿用装备。此部位倍率仍仅该地图比赛内T／CT生效，在下一小局读取；其他地图、比赛外及爆炸沿用原机制。验证核对27种表格值、距离比例、弹丸合计、皮肤别名、实际Mixin转换及原生事件／穿甲／爆炸调用保留。验证后备份同步两处自制JAR及Dust2配置；完整重启后仍需实测近远距离、皮肤、霰弹与四肢命中。

## 玩家数值编辑器（2026-10-17）

新增创造模式“工具与实用物品”栏中的 **玩家数值编辑器**，独立像素平板图标，也可通过 `/give @s minestrike_skins:combat_editor` 获取。右键打开；服务端同时检查创造模式和管理员权限等级 2，保存请求不能绕过检查。版本仍为 0.1.0，原主协议仍为 8；编辑器使用独立 combat 通道版本 1，服务端与客户端需使用同版自制模组。

界面为 MC 灰色方块面板及原生按钮／输入框，上方依次为实际最大生命点和头盔、胸甲、护腿、靴子提供的护甲点；中间为双臂稍抬的方块人物，两侧四个输入框及箭头分别指向头部、躯干、双臂、双腿。倍率限制为一位小数。地图左右按钮切换当前服务端已加载的 CS 比赛地图。

- 默认实际生命值 20；头／躯干／臂／腿倍率为 4.0／1.0／1.0／1.0。未保存的地图保持原机制；打开界面不创建配置、不启用倍率覆盖。
- 护甲槽默认留空，沿用每件装备原护甲值；手动填写并保存后覆盖对应槽。填 0 表示该槽装备不提供护甲点，留空与 0 不同；必须实际穿戴对应槽的护甲才提供设置值。同槽不同护甲使用相同设置值，护甲韧性、附魔、耐久、穿甲及其他属性维持原流程；最终护甲仍受原版属性上限约束。原 FPSMatch 虚拟防弹衣 HUD 与实际装备护甲是不同系统，此编辑器调整实际护甲属性，不创建虚拟防弹衣。
- 数据以“维度 ID＋比赛地图名”为键，分别存入当前存档 `mine-strike-data/combat-settings/`，不写回 FPSMatch 地图 JSON，不改商店、商品 NBT 或地图基准。保存采用临时文件与原子替换；生命值 1–1024，单槽护甲 0–30，部位倍率 0.0–100.0，服务端校验非有限值、范围与精度。
- 每张地图在比赛／小局开始时读取并锁定一份设置；比赛中保存只影响下一小局。该地图 T／CT 共用，仅比赛内参赛者生效，观战与比赛外保留原机制。小局开始按配置满血，普通更新不持续回血；离场移除本扩展的临时属性修饰，不覆盖其他模组属性。重生、更换玩家实体与装备变更会重新核对，扣血前也校准装备属性，避免装备切换一帧内使用旧护甲修正。
- 两种模组普通枪弹统一使用配置倍率，替代原部位倍率，不在原倍率上叠乘。六个旋转受击盒保留，双臂新增独立部位标记；标记随每个命中结果传递，避免多目标穿透或多发弹丸串用部位。TaCZ 在原 Pre 事件后接管倍率，包括替代 FPSMatch 的玩家爆头 4 倍；Superb 替代原头部和腿部系数。原基础伤害、衰减、穿甲拆分、事件及爆头标记保留；复杂姿态仍为既有代理受击盒。
- 爆炸、近战与摔落不套用枪弹部位倍率。C4 仍使用最大生命值 × 10 × (1−距离/56)²，调整生命值会同步改变 C4 的原始伤害；摔落减半及其他既有机制保持。

入口：CombatEditorItem、CombatEditorScreen、CombatNetwork、CombatSettings、CombatStats、CombatDamageMixin，以及 PlayerVolumes／PlayerHitboxMixin 的部位传递。verify.py 增加数据精度与存档隔离、真实 AttributeInstance 装备槽替换／空槽／临时属性恢复、实际编辑器控件布局、真实 Mixin 转换和 TaCZ Tweaks 联合转换检查。`build/combat-editor-preview.png` 为执行实际界面绘制代码生成的离线预览，输入框和按钮作示意绘制，并非游戏截图。

验证通过后备份并同步仓库与 PCL 自制 JAR，各保持单份，不更新发布包。需完整退出重启游戏后实测：创造栏取物、地图切换与重新打开读值、保存后下一小局满血／倍率生效、两队及观战／离场、穿脱不同护甲与空槽／0 值，以及两种枪械四部位伤害和穿甲。自动验证不等于游戏实测通过。

## 倒计时解除后持续按键恢复（2026-10-17）

原 BlockOffensive BOClientEvent.lockMove 在 isWaiting 或 isPause 且处于 CS 非观战状态时，每个客户端 tick 阶段将前后左右和跳跃共五个 KeyMapping 强制设为 false。解除冻结后没有按实体键盘状态补回；倒计时前已持续按住 W 时不会再次产生 PRESS 事件，导致必须松开再按才能走。

MatchMovement.Client 以 LOWEST 优先级观察原冻结条件，冻结期间保留原锁定，只在同一玩家／世界从冻结转为可移动后于 END 阶段同步一次五个按键的实体状态。按当前键位绑定读取普通键盘键或鼠标键，遵循 Forge 按键冲突上下文及组合修饰键；没有生成点击、攻击、换弹或切换类输入。窗口失焦或界面未关闭时延后同步；重新冻结覆盖待处理状态，断线、更换玩家／世界、离开 CS 或成为观战者时清空。

该修复不改倒计时时长、原暂停／冻结流程、地面速度、连跳、视野、枪械和战斗数值。MatchMovementTest 以实际 JAR 字节码核实原锁定的五个键位，并回归持续按 W、已松键、只恢复一次、窗口／界面延迟、再次冻结、重复小局／暂停以及上下文切换。完整验证通过后备份同步两处自制 JAR；完整重启后实测倒计时结束前按住 W，无需松开重按即可正常移动。

## 原版疾跑连跳衔接（2026-10-17）

按用户确认恢复比赛内 T／CT 的原版疾跑连跳，保留蹲下、持枪／枪重、开镜、换弹及状态效果减速。地面单档速度、前后左右等速、普通启停 0.10 秒、0.25 秒开镜、商店与战斗数值保持。下方此前“空中完全沿用原分支”的说明由本节更新。

原版 jumpFromGround 起跳时 onGround 仍可能为 true，地面控制会在同 tick 的移动阶段削弱原生起跳动量。新增 Jumps 状态：实际起跳帧和持续按住跳跃的奔跑链使用原生相对摩擦／移动流程，不经过地面目标速度平滑；原跳高、Forge 跳跃事件、重力、摩擦、碰撞和 10 tick 跳跃冷却不改写。松开跳跃、停止前进、蹲下、使用物品或瞄准／瞄准过渡会结束连续奔跑链，正常地面重新沿用原启停逻辑；死亡、离场、世界切换等清理状态。

无需额外按 Ctrl／双击 W，符合原奔跑条件的前进起跳可进入原生疾跑起跳分支；原来已经疾跑的玩家只走一次原生加速。起跳／连跳中的地面加速度按既有属性统一疾跑基准归一化，未按疾跑键的空中加速度补到原生疾跑分支；保留原枪重／瞄准属性和输入缩放。蹲下、瞄准、使用物品、饥饿不足及失明等条件不会被本扩展强行判定为奔跑。没有持续写死水平速度，也没有新增跳跃次数、跳高或冷却参数。前进起跳仍沿用原版方向规则。

快档移动 FOV 延续至符合参与条件的普通空中移动，避免起跳后因地面专用 FOV 退出而突然缩回普通视野；蹲下、开镜及过渡仍使用原有处理。服务端瞄准状态与客户端实际进度共同限制虚拟奔跑，Superb 使用其原 zooming 状态及客户端 zoom／zoomTime。

回归增加 1000 tick 连续跳跃的原疾跑参考轨迹与不按 Ctrl 的衔接轨迹对比（含多档枪重）、原生空中加速度不重复叠加、起跳／落地／冷却间隙／松键／瞄准和蹲下取消，以及真实 LivingEntity Mixin 中起跳分支、加速度返回、原方法调用和字段写入保留。自动检查不等于游戏实测；完整重启后检查按住空格及有节奏连按、Ctrl 有无、普通／重武器、蹲下／开镜、落地松键、低顶碰撞、观战与比赛结束恢复。验证后备份同步两处自制 JAR。

## 统一快档视野补充（2026-10-17）

用户复测后选择沿用双击 W 后的快档视野。上一版保留原生疾跑信号，原版 AbstractClientPlayer 的移动属性 FOV 及 TaCZ CameraSetupEvent 的独立疾跑 1.15 倍 FOV 仍会随 Ctrl／双击 W 切换；原版地面位移加成已经被统一速度计算抵消，不能把视觉变化直接当成实际再次加速。

MatchMovement.Client 在客户端 ComputeFovModifierEvent 的 LOWEST 优先级中，对比赛内正常地面移动统一为原双击 W 快档的移动 FOV。TaCZ 启用 DisableMovementAttributeFov（当前为 true）时，统一采用原生 1.15 因子；其他情况使用除去原疾跑修饰后再乘一次疾跑系数的原属性 FOV。只替换移动视野分量，按比例保留已有额外 FOV 效果。静止、蹲下、瞄准及瞄准过渡、比赛外／观战及原空中等排除条件保留原流程；不修改设置文件、开镜倍率或既有 0.25 秒开镜时间。实际地面速度仍为此前统一的原版疾跑基准，不额外猜测并增加百分比。

回归新增普通移动／Ctrl／双击 W 两种输入下的同一快档 FOV、TaCZ 禁用属性 FOV 时的独立分支、枪重及额外 FOV 效果和仅客户端注册检查。完整验证后备份同步两处自制 JAR；仍须重启游戏，用固定距离和实际耗时核对位移速度，并检查不再出现疾跑视野切换、开镜／蹲下保持原效果。

## 比赛地面统一移动（2026-10-17）

仅对比赛开始后的 T／CT 参赛玩家生效，复用 AgentPlayers.active 的客户端名单与服务端队伍判定。比赛外、观战、死亡，以及游泳／熔岩、攀爬、乘坐、飞行／鞘翅和空中移动沿用原流程；退出范围时清除本扩展移动状态，不持久修改玩家属性或发送新移动包。版本 0.1.0、协议 8 保持。

地面主动移动采用原版疾跑基础速度：读取原最终移动属性，除去已存在的原版疾跑修饰，再统一乘原版 1＋0.3 加成。原有枪重、持枪、开镜、换弹及效果属性修饰继续生效，蹲下等输入缩放继续保留。前后左右与斜向按输入最大轴幅度归一化，斜向不额外加速；以原摩擦与加速度公式的稳定速度作为目标。普通地面空手稳定速度约 5.61 格／秒，实际速度仍受上述减速和地面摩擦影响。原生疾跑状态信号继续提供给跳跃、空中控制和枪械动画，但不会给比赛地面速度再加一次速。

起步、松键停止和反向在 2 个逻辑 tick（正常 20 TPS 时约 0.10 秒）内线性过渡到目标。仅跟踪主动移动分量，运行期间新增的击退等速度差保留并继续经过原生摩擦；垂直速度不改写。初次接管及落地以现有水平速度衔接，避免额外叠加一份移动速度；墙体碰撞后清理被阻挡方向的主动分量。仍执行原生碰撞、爬梯检查、重力、着地和移动包流程，不取消整段 travel。

入口为 MatchMovement、MatchMovementMixin；Mixin 公共注册，客户端预测与可执行原生移动的服务端实例使用同一计算。verify.py 覆盖原版疾跑稳定速度、八方向与视角、斜向、蹲下／开镜输入、真实 AttributeInstance 枪重及瞄准修饰叠加、启停／反向 100ms、稳定行进、水平冲量、垂直速度、碰墙重启与落地衔接；使用实际 LivingEntity 字节码转换核对原生方法调用保留。既有瞄准、商店、外观、比赛、声音与弹道验证继续执行。

需完整退出重启后在比赛内外分别实测：空手／持枪、机瞄／高倍镜、蹲下、按住／松开疾跑键、前后左右及斜向、反复启停／反向、碰墙、跳跃落地、受击／爆炸击退、回合冻结和观战／比赛结束恢复。自动验证不能代替实际联机与手感验收。验证后备份同步仓库与 PCL 自制 JAR，不修改枪包、地图、商店或战斗数值。

## 瞄准／拉栓／换弹行为与统一开镜时间（2026-10-17）

按用户最新确认，TaCZ（含皮肤款）与 Superb Warfare 可瞄准枪械的开镜进度时间统一为 **0.25 秒**。TaCZ 客户端 getAlphaProgress 与服务端 tickAimingProgress 同时接入，Superb 只替换 handleWeaponZoom 开镜分支，按原帧间隔推进；保留原退镜速度、瞄准条件、动画曲线、倍率和后坐力。原 MCS2 三款 AWP 枪包仍为 0.15 秒，这是未改动原包的历史基准，不是当前有效开镜时间。版本 0.1.0、协议 8 保持。

射击后需要拉栓／泵动的武器，若射击前正在瞄准，射击后通过原生瞄准入口退出真实 ADS，并发送原生状态包，待原动作时间和本地／同步拉栓及动画收尾全部结束后恢复 ADS；腰射不主动开镜。TaCZ 根据 bolt_action_time 与脚本 bolt_time 识别动作，避免仅凭 manual_action 枚举把 M107 连狙误判；M870 脚本泵动和 MCS2 AWP 合并在 shoot 内的拉栓均覆盖。Superb 根据原 BOLT_ACTION_TIME 和实际 bolt.needed 判定，不修改射击包里的瞄准值、弹药或枪机计时。

换弹退出 ADS，回到普通第一人称；完成后保持普通视角，需要手动重新开镜。换弹期间阻止重新进入 ADS；按住瞄准键时需松开再按。换弹优先取消拉栓自动恢复；主动取消瞄准、切枪、死亡、切换世界／玩家或视角都会清除恢复请求。TaCZ 按住／切换瞄准输入使用暂存的用户意图，防止临时退镜被自动按键逻辑立即覆盖；Superb 继续调用原按下／释放入口及其原发包和锁定清理。

保留此前切枪及动作收尾的瞄具几何补偿、相机清理、独立手部／弹匣／枪栓动画和只读轨道 accessor。开火、换弹、拉栓、切枪冷却及战斗数值不变；不修改原 JAR、加密枪包、地图基准、商品价格或弹量。入口：AimActions、AimReturnState、`mixin/tacz/aim`、`mixin/superbwarfare/aim`、AimTiming、AimAnimations，以及 TaczReloadView 和已有补偿层。

verify.py 覆盖拉栓退镜与单次恢复、腰射、主动取消、换弹覆盖、完成后手动重瞄、按住／切换输入及上下文清理；真实 Mixin 转换验证 TaCZ 瞄准／按键／切枪、Superb 射击／瞄准接入和原包／动画／音效调用保留。原枪包基准、250ms 不同帧率推进、原退镜速度、300 组骨骼矩阵、TaCZ Tweaks／TACZ-addon 联合转换及既有商店、比赛、外观、音频与曳光检查继续执行。

完整退出并重启游戏后验收：AWP 各皮肤和泵动霰弹枪的自动退镜／拉栓后恢复，M107 连狙持续瞄准，空仓／战术换弹后保持普通视角，动作中松开瞄准及切枪取消恢复，Superb 对应武器以及两种瞄准输入。自动验证不能代替实际画面与网络实测。通过后备份同步仓库及 PCL 自制 JAR，各保留单份，不更新发布包。

## 历史：TaCZ 开镜换弹视图兼容（2026-10-17，后续范围见上节）

统一处理所有 TaCZ 枪械在第一人称瞄准换弹时的视图衔接，不改开镜速度。保留瞄准状态、放大倍率、原换弹请求／时长／扣弹／音效及动画状态机，不强制退镜或自动重新开镜，不修改原模组 JAR、枪包与 CameraOverhaul／TACZ-addon 配置。

客户端每帧根据实际瞄准进度、原同步换弹状态（含空仓／战术换弹及收尾）和本地已接受的换弹动作计算统一权重。动作到服务端同步之间最多保留 0.5 秒等待窗口，结束／取消平滑退出；切枪槽位或枪 ID、更换玩家／世界、第三人称和断线清空状态。过渡使用 0.12 秒的视图权重，不改变任何换弹或开镜时间。

开镜换弹期间世界与手持模型使用同一权重衰减枪包 camera 动画旋转，仍保留相机动画清理、原射击后坐力及其他镜头模组流程。在原第一人称动画约束入口之后，用武器瞄具安装路径（机瞄使用 iron sight、安装／内置瞄具使用 scope mount）的静态矩阵乘动态矩阵逆，补偿整体枪体运动；缺少瞄具路径时尝试原约束路径，无路径或奇异矩阵时保留原约束结果。手部、弹匣等独立子骨骼继续播放，不持久修改共享模型；同步更新绘制法线，枪口渲染缓存沿用同一最终绘制矩阵。

入口：ReloadViewState、ReloadAlignment、TaczReloadView、`mixin/tacz/reload`（仅 client 注册）。适用于已安装 TaCZ 1.1.8-hotfix；其他自定义枪包的瞄具内部独立动画、异常骨骼布局、切换倍率、光影和第三方额外位移仍需实测，不能根据几何检查声称所有穿模已完全消除。

自动检查验证进出换弹／取消／上下文切换／瞄准权重、不同帧率、300 组与实际 BedrockPart 变换一致的骨骼路径补偿、完整瞄具位置及旋转、法线、左手镜像及不修改骨骼；真实 Mixin 引擎检查换弹／取消、世界／手持镜头和第一人称约束接入，逐方法核对原模组所有原调用保留（约束调用通过包装保留）。另使用安装包内嵌的 MixinExtras，对 TaCZ Tweaks 和 TACZ-addon 换弹 Mixin 做联合转换，确认各自接入共存。完整 verify.py 同时回归商店弹量、比赛、外观、音频和曳光等已有功能。

游戏验收：完整退出并重启。AWP、普通步枪与手枪分别在站立／蹲伏、机瞄／红点／高倍镜下开镜按 R，测试空仓和非空仓换弹、主动退镜、取消、切枪、切第三人称及退出重进；确认倍率保留、镜头与瞄具对齐、弹匣／手部动画及实际扣弹正常，结束无突然跳动。自动检查不能代替游戏画面实测。验证后备份同步仓库和 PCL 的同名自制 JAR，各保留单份；不更新发布包或地图基准。

## 商店主武器总弹量（2026-10-16）

商品编辑器统一设置主武器总弹量（含膛内／已装填与备用），支持当前 TaCZ 与 Superb Warfare 的 GunItem，包括 BOCEK 和 RPG。自动沿用武器原弹种、容量和换弹机制：例如 BOCEK 填 30，得到 1 发已装填和 29 发原生虚拟备弹；RPG 填 2，得到 1＋1。背包供弹武器全部计入虚拟备弹。数值为 0～1000000；无弹药接口的物品修改该字段时明确报错。

已配置总量以 `MineStrikeShopTotalAmmo` 保存在商品 NBT，并通过 ShopSlot.process 的 Mixin 在商品模板复制后恢复，防止 TaCZ 原生复制流程将低于弹匣容量的设置补满。准备商店模板，并在原有 TaCZ 回合补弹入口结束后恢复配置总量，避免下一回合被补成完整弹匣；不增加补弹时机，不在射击、持有、丢弃或拾取时补弹。未修改弹药字段的旧商品保留原 NBT 与弹量；回显包含当前已装填、膛内与备用弹药，不再只显示 TaCZ 备弹。编辑主物品时也重新读取总量。

不新增实体弹药、不修改地图商品数值、伤害、弹种或原模组 JAR；套餐、退款、本局标记沿用原流程。接口按已安装 TaCZ 1.1.8-hotfix 与 Superb Warfare 0.8.9 适配，不代表任意未来模组自动兼容。自动检查覆盖总量守恒、零发、膛内弹、超弹匣总量、背包供弹、整数持久化、保存／回显调用和真实 Mixin 接入，不能替代游戏实测。重启后分别保存并重开 BOCEK、RPG、TaCZ 商品，购买检查总量及换弹扣备弹，测试单件／套餐退款与回合清理。

## 当前人物比例与 MVP 音乐看板（2026-10-16）

按用户确认：躯干只将左右宽度改为 85%，前后厚度保持 75%；双臂、双腿宽厚保持 75%；躯干及四肢长度恢复原版 100%；方头／帽子层保持三轴 65%。总视觉高度为 `(24 + 8 × 0.65) / 32 = 91.25%`，本次不再拉长身体补足原版总高度。躯干单独标记为 TORSO，腿部继续使用 BODY；肩关节按躯干宽度向外移动，腿部位置不变。原版护甲／LRArmor 的躯干仅横向加宽，厚度、四肢和头部按对应部位适配；武器本身大小不变。

比赛内六部位旋转受击箱使用相同躯干宽度、深度、四肢长度及肩部位置。移动 AABB 宽度继续为原版 75%；站立／蹲伏高度随当前总模型高度乘 91.25%（普通站立约 0.45×1.6425 格），游泳／趴伏厚度不变，继续使用原姿态高度。比赛外仍保留原移动／受击判定；相机高度、生命值、C4、护甲和伤害倍率不改。基础姿态代理与复杂 IK／动画之间的限制仍然存在，游戏中需检查转头、持枪、换弹、蹲伏与趴伏。

F6 原看板新增“MVP 音乐”类别，与武器／探员一同保存。列表在服务端从 BlockOffensive 的 `assets/blockoffensive/sounds.json` 读取所有 `subtitle: music.for.mvp` 项，按 JSON 键原样命名：organism、withu、jimi、sail、drum、otto、sorrow。显示事件名称而非 audio1～audio6 文件名；新增 JSON 项后重启可加载。通过原选择状态包传给客户端，没有新增网络消息；版本仍 0.1.0、协议 8。

“沿用原设置”不改原模组音乐记录，已有已识别音乐会在看板中回显；“不播放”仅清除本人记录。选择具体曲目后通过原 `MVPMusicManager` 更新该玩家 UUID，并调用原 `FPSMDataManager` 保存 `fpsmatch/global/MvpMusicData/data.json`，保留其他 UUID、未知／在线音乐记录及现有音量设置。自制玩家外观数据同时保存音乐选择，登录时恢复已保存选择；开赛后看板沿用原锁定规则，原比赛根据当轮 MVP 的 UUID 播放音乐，无额外重播。

MVP 面板下增加同宽音乐信息条：像素音乐盒 logo 后显示“正在播放：<JSON 名称>”。通过原 `FPSClientMusicManager` 实际交给 SoundManager 的 SoundInstance 记录曲目，只在音频仍活跃且 MVP 面板内容已展开时显示；停止、新曲、声音自然结束或退出连接后隐藏／替换。不根据观看者自己的选择推测曲名，不改音量、声音构造、播放类别和原停止流程。无音乐或未知曲目不显示该行。

logo 使用内置 imagegen 制作，资源为 `assets/minestrike_skins/textures/gui/mvp-music-box.png`，原提示词与来源见 `art/mvp-music/icon-generation.json`。MusicBoxes 负责 JSON 列表及原玩家音乐记录；MvpMusicHud、MvpMusicPlayerMixin、MvpMusicPanelMixin 负责实际播放状态和 MVP 面板附加行，MvpMusicAccess 提供原音乐表访问。只在自制扩展新增代码和资源，不改原模组 JAR。

完整 verify.py 验证旧功能、音乐列表／名字／UUID 隔离／默认保留与不播放、播放标签状态、常见分辨率布局，以及真实 Mixin 对原音乐表、播放／停止、MVP 面板的接入和原调用保留；自动检查不等于画面及听感验收。完成后备份并同步仓库和 PCL 的自制 JAR，不覆盖各自个人音乐记录，不保存地图基准，不提交或推送。

## 历史：探员选择、恢复人物总高度与比赛内命中区域（比例已由上节替代）

当前全局人物外观为身体／四肢宽厚 75%、方头 65%。脚底到头顶恢复原版模型的 32 模型像素高度；纵向长度使用 `(32 - 8 × 0.65) / 24 = 1.1166667`，并保留脚底、颈部、髋部和持枪连接补偿。原版／LRArmor 装备沿用统一比例。相机、生命值、伤害倍率、护甲机制和移动速度不变。

原 F6 看板新增 T、CT 两个探员类别，各 5 款，带实际贴图生成的人物缩略图，和武器外观一起保存。CT：SAS、Ava、KSK、Ricksaw、Chem-Haz；T：Phoenix、Muhlik、Osiris、Romanov、Number K。两边分别选择，默认 SAS／Phoenix。开局沿用本局外观快照锁定，换边使用另一阵营保存的选择。服务端同步参赛者 UUID 与探员 ID，其他客户端显示同一形象，已选宽臂纹理固定使用原版宽臂模型；迟加入、重连、重生亦会同步。比赛外、旁观者和未入队玩家保留本人皮肤。

只在正在进行的 CS 比赛中，对 T／CT 队内且非旁观者的玩家调整判定。移动碰撞使用原版每种姿态尺寸的 75% 宽度、高度不变，普通站立为约 0.45×1.8 格；尺寸查询本身也生效，避免窄通道中切换姿态仍使用原宽度。服务器及客户端在进出比赛、死亡观战、重生时刷新尺寸。移动使用原生整体 AABB，不是逐肢体的网格碰撞；伸出的手臂不扩大移动箱。

TaCZ／Superb Warfare 普通枪弹在原命中方法内将最终 AABB 射线检测改为头、躯干、双臂、双腿的六个旋转包围盒，使用同一 PlayerMetrics 比例，取最近交点并确定头／腿标志。宽肩和抬起的手臂可在移动箱外被击中；原大头边缘空处不算命中。转身／抬头、基础行走、持枪、蹲伏及游泳／趴伏有姿态近似。保留原候选筛选、墙体截断、穿透、伤害、护甲、爆头／腿部倍率、命中爆炸与其他副作用；仅比赛玩家进入此路径，其他实体和比赛外沿用原射线。

延迟补偿保留原模组历史包围盒和速度计算，将原补偿箱中心相对当前箱中心的位移用于各部位；姿态使用当前服务端姿态，并非历史骨骼重放。第三人称 TaCZ IK、PlayerAnimator／其他模组的自定义动作没有服务端完整骨骼，此版部位箱是基础姿态代理，不是渲染网格的逐像素碰撞。贴图及头盔外观不直接决定受击范围。动态动作、转头、趴伏、网络延迟与护甲遮挡仍需游戏实测验收，自动几何检查不能替代。

源码入口：PlayerMetrics、AgentSkins、AgentPlayers、AgentClient、PlayerVolumes、PlayerHitboxes 及 AgentSkinMixin／PlayerDimensionsMixin／PlayerHitboxMixin。新增客户端探员同步消息编号 16，原消息布局不变；模组仍为 0.1.0、协议仍为 8，联机两端须使用同一完整构建。

贴图在 `assets/minestrike_skins/textures/entity/agents/`，看板预览在 `textures/gui/agents/`。离线预览 `build/agents-current-preview.png`，可用带 NumPy／Pillow 的 Python 执行 `tests/render_agent_previews.py` 重绘。`art/agents-v1/` 保留第一版创作记录与旧比例预览，实际游戏资源以 src/main/resources 为准。

本次按用户要求只备份并更新本地仓库 mods 中的同名自制 JAR，不更新 PCL、不重新发布、不保存地图基准、不提交或推送。完整 verify.py 检查已有功能、探员校验／持久化／包边界、基础姿态命中区域及真实 Mixin 接入；游戏验收尚待进行。

## 历史比例：65% 宽厚、85% 身体长度、55% 方头（已由上节替代）

按用户确认，躯干、双臂、腿及对应皮肤外层的宽度／厚度统一为原版 65%，躯干和四肢的纵向长度为原版 85%，方形头部与帽子层保持 55%。以模型脚底 Y=24 为纵向基准，颈部、肩部、髋部随长度同步移动；站立脚底不抬高，身体、腿和肩部衔接保持。85% 指躯干及四肢的纵向比例，头部不再额外压缩，因此整个人物总视觉高度不是原来的恰好 85%。

手持物品的连接位置沿手臂局部方向补偿缩短距离，使用原版持物变换中的 10 模型像素握持基准；武器本身不缩放。原版护甲和 LRArmor 对应躯干、手臂、腿、靴子同步采用 65% 宽厚／85% 长度，头盔与面罩保留原生造型并采用 55% 比例。LRArmor 在 GeckoLib 动画计算完成后临时调整骨骼位置及缩放，绘制返回时恢复包括 Y 坐标在内的完整状态。

继续使用玩家实际皮肤，比赛内外的所有玩家模型生效，没有新增 T／CT 角色形象。保留原旋转、可见性、皮肤外层、颜色、透明度、照明及动作流程。TaCZ 第一人称专用枪械／手臂模型保留原流程；第三人称握持、瞄准、换弹、蹲伏及爬行的最终贴合仍需游戏验收。

保留此前经游戏日志定位的 Oculus 兼容：其 `copyEntity.ModelPartMixin.onRender` 会取消原方法并转向 Embeddium 缓存长方体绘制，原方法内部的比例处理会被绕过。已标记的玩家与玩家原版护甲部件先走独立绘制入口，非玩家部件仍走原快速路径，不改 Oculus／Embeddium 配置或 JAR。首次绘制每种部件输出一次 `[player-shape] shape=... route=scoped-modelpart bodyScale=0.65 armScale=0.65 bodyHeight=0.85 headScale=0.55 head=cube`，用于验收核对。

`PlayerShape.java` 集中定义比例、脚底基准及持物补偿，`mixin/minecraft/player` 接入玩家模型／部件／原版护甲／头戴物品，`PlayerArmorShapeMixin` 适配 LRArmor。本次只改视觉，不改相机高度、真实碰撞箱、受击／爆头判定、生命值或移动速度；版本仍为 0.1.0，协议仍为 8。

完整 verify.py 保留已有检查，并验证方头六面和 55% 大小、身体与双臂 65% 宽厚／85% 纵向、两侧肩部衔接、颈部／髋部移动、实际绘制的腿脚保持 Y=24、躯干与腿在同一髋部连接、握持位置补偿且武器坐标基不缩放、隐藏状态和矩阵恢复。联合应用安装版 Oculus、PlayerAnimator 与 TaCZ 模型 Mixin，并用支持 Embeddium VertexBufferWriter 的消费者执行绘制，避免快速路径绕过。自动检查不是游戏画面验收。

`build/player-shape-preview.png` 是读取当前验证比例、原版立方体几何及 Steve 贴图的离线预览，非游戏截图，不包含装备和动作。带 NumPy／Pillow 的 Python 可执行 `tests/render_player_shape.py --libraries ...` 重新生成。

游戏验收：完整重启，F5／背包预览检查本人及他人的正面、侧面和背面，确认身体更紧凑、方头大小保持、站立脚底贴地且关节无缝隙；检查宽臂／细臂皮肤、原版护甲和 LRArmor 装备，再检查持枪、瞄准、换弹、蹲伏、爬行、比赛内外及死亡观战。验证后备份同步 PCL，仓库 mods、发布包与地图基准不更新。

## 当前弹道显示：可辨识的移动亮头（2026-10-16）

普通子弹使用小型封闭六面立体亮头和最多 6 格短尾迹，起点沿路径前移约 2 格，保留淡色、细线和弱光晕。亮头朝前的位置不超过已裁剪路径末端，封闭端面让正面观察也有面积；依据当前投影和窗口高度保留约 2～3 像素尺寸，不使用方形摄像机贴片，每发路径只绘制一个亮头。

显示时钟从首次绘制对齐，避免整数游戏时间导致首帧已经跳过飞行。首段视觉播放至少约 0.12～0.18 秒，后续分段沿实际已知路径延续；真实飞行更久时保留实际时长。到达后仍按原 0.15 秒淡出。此视觉放慢不改变真实弹速、命中时刻、伤害、墙体遮挡或物理位置，命中特效仍由原模组触发。

保留 TaCZ 在生成数据解码后立即记录首段的兼容，支持首次客户端 tick 前已经移除的子弹；Superb Warfare 沿用原普通弹移动观察入口。预算仍按整发可见分段选择，模块关闭或未接管时保留原生回退。旧 `length` 字段不参与当前动画。

自动检查覆盖分数首帧、30/60 FPS 下多帧近到远推进、预览时钟衔接、曲线路径、墙面末端、六格尾迹及淡出；对闭合亮头的实际三角网格在 720p/1080p/2160p、45/70/100 度视野和 4～128 格距离做正面投影面积检查。自动检查不等于游戏画面验收，构建后备份同步 PCL，再重启测试。

## 连射子弹没有客户端 tick 时的首段显示（2026-10-16）

游戏诊断已复现：一组 AK 连射 `shootEvents=30 / spawned=30 / ticked=0 / recorded=0 / submitted=0`，另一组只有 2 发进入客户端 tick。旧实现只在 tick 结束后记录轨迹，因此收到后在首个 tick 前就移除的子弹没有自制光迹，之前的首帧及枪口偏移修正无法解决这一情况。

现在 TaCZ 的 `readSpawnData` 完成后，立即用原始位置和解码后的完整速度建立首段显示，复用墙体裁剪、枪口视觉偏移、长度及淡出规则，不移动实际子弹。若随后发生客户端移动更新，实际轨迹会替换该子弹的首段预览，避免叠加；即使实体在首次 tick 前消失，已记录的首段仍按原时长消退。没有生成数据的子弹不会被凭空补造，不修改原弹速、命中或伤害。诊断新增 `spawnRecordedMask`，用于实测确认每发生成数据是否进入显示链路。

自动检查验证生成数据解析保持原样、生成回调不依赖 tick、初始及实际轨迹共用裁剪入口、实际轨迹替换预览，并保留原几何及其他功能检查。尚需游戏内复测同一把 AK 连射：生成、首段记录及提交数量应覆盖每发，画面可见性仍以实测为准。

适用于本包 Minecraft 1.20.1、Forge 47.4.0、FPSMatch 1.2.5、BlockOffensive 1.2.5.1。

## 管理员增加比赛资金

需要管理员权限等级 2，目标必须已在进行中的 CS 比赛中拥有个人商店：

```mcfunction
/minestrike money add @s 12500
/minestrike money add 玩家名 5000
/minestrike money add @a 12500
```

金额为正整数，沿用 FPSMatch 的 16000 余额上限，反馈实际增加金额与新余额，并立即同步原资金数据包。未参赛、没有个人商店或正在恢复基准的玩家跳过并提示原因。资金仍随原比赛规则重置，命令不修改开局金额、商店价格或地图基准。服务端／房主需要新版自制模组；默认验证后备份并同步 PCL。

## Superb Warfare 比赛弹药兼容（2026-10-16）

LAV-AD 配套的 `small_shell_aa` 与 `medium_anti_air_missile` 类型符合原载具数据，但商店发放时会附带本局清理及整套退款的 NBT。Superb Warfare 0.8.9 的 `AmmoConsumer.isAmmoItem` 使用 `MinecraftUtil.isSameItemStack` 严格比较 NBT，导致这些带标记的弹药与原弹药模板不匹配。

`VehicleAmmoMixin` 只接入该弹药匹配入口：先使用原比较；失败且物品类型相同时，在副本中移除 `MineStrikeRoundOnly`、`MineStrikeIssuedRound`、`MineStrikeBundleReceipt`、`MineStrikeBundlePart` 再使用原比较。实际库存物品不删除或修改标记，弹药其他 NBT、物品类型及能力数据仍由原比较约束，其他未知 `MineStrike` 字段也不忽略。此入口由 Superb Warfare 多种武器共用，除 LAV-AD 外也兼容使用相同比赛标记的该模组弹药，不修改全局物品相等规则。

不改变原弹量、装填时间、扣弹、弹丸和伤害。装填消耗原库存，未消耗物品继续支持原回合清理与退款检查；已经消耗的配套弹药仍按原整套退款规则处理，不凭空补发。旧比赛物品无需重购去标记，安装补丁后可按新匹配使用，但仍受本轮有效性检查。

自动验证复现“业务 NBT 相同、仅四项标记不同”的不匹配，检查规范化只操作副本、空标签处理、不同弹种和嵌套数据保持区分、未知字段保留、原物品仍可过期清理；真实 Mixin 引擎检查原匹配入口接入一次，其余原计数／扣弹／回收方法保持原样。自动检查未启动世界；需重启后实测比赛购买的 64 发炮弹和 4 枚导弹装填／射击时数量下降，错误弹药不被接受，并检查下一回合清理、整套退款及普通模式弹药。默认验证后备份并同步 PCL，房主／服务器也需同版自制模组。

## 安装与操作

1. 关闭游戏，把 `mods/mine-strike-skins-0.1.0.jar` 复制到实际启动的版本目录的 `mods`。
2. 把 `config/mine-strike-skins.json` 复制到同一版本的 `config`。如果没有该文件，模组会在启动世界时生成默认配置。
3. 客户端、房主及独立服务器均需要安装新增模组；保留原来的枪包、刀包、Modern UI、FPSMatch 和 BlockOffensive。
4. 按 F6 打开选择界面。进入世界和赛前加入队伍时只同步数据。按键可在游戏的按键绑定中修改。
5. 按分类选皮肤，点击“保存选择”，等到显示“已保存”，再返回游戏并按原流程开始比赛。
6. 比赛开始后锁定，期间不能修改；新回合、换边、重连都继续使用本局选择。中途加入的玩家锁定其加入时已保存的选择。
7. 选择“默认外观”会恢复地图配置本身的装备。没有选择时也沿用地图原配置。

## 配置与保存位置

`config/mine-strike-skins.json` 为全地图共用皮肤列表，按 `skin.txt` 逐项生成，共五类、23 个外观。

- `key`：类别的稳定标识，已有玩家数据后不要随意改名。
- `name`：界面分类名称。
- `item`：物品类型，枪为 `tacz:modern_kinetic_gun`，刀为 `lrtactical:melee`。
- `tag`：枪用 `GunId`，刀用 `MeleeWeaponId`。
- `baseIds`：地图商店或初始装备中需要替换的基础 ID。
- `skins`：名称与对应 ID 列表。界面使用这些 ID 对应物品的实际图标。

新增皮肤时修改配置并重启世界/服务器即可。新增武器类别时同样可加一个 group，无需重新编译 UI。
M4A4 分类按用户清单提供；地图商店中没有 M4A4 商品时，选择外观不会自动新增该商品。
用户清单没有手枪皮肤，本版本不新增手枪选项；将手枪类别加入配置后，初始装备和商店同样支持替换。
资源索引不存在的皮肤显示“资源未加载”，禁止选择；服务端也会校验。

玩家选择存于实际游戏目录的 `mine-strike-data/player-skins/<UUID>.json`。
单人/局域网由房主保存，独立服务器由服务器保存；客户端不决定其他人的装备。
本局快照保存在服务器内存，服务器重启会结束本局锁定，长期选择仍保留。

## 源码位置

- `SkinSelectionFragment.java`：Modern UI 布局、卡片、真实物品图标和选择交互。

界面布局为顶部分类、左侧当前选择的大图预览与三列皮肤卡片、右侧已选装备清单、底部保存与返回。
按钮与卡片使用方形石块纹理、立体边缘和悬停/按压反馈，整块区域均可点击。
背景位于 `src/main/resources/assets/minestrike_skins/textures/gui/skin-background.png`，左侧保留人物展示，右侧包含皮肤选择和已选装备栏。
卡片使用较亮的石板底色，选中显示金色边框与“已选”标记；点击沿用 Minecraft 原版按钮音效。
文字使用 `assets/minestrike_skins/font/pixel.json` 引用 Minecraft 的 Unicode 位图字体。
`PreviewGeometry.java` 计算图标与滚动窗口的交集，防止绘制覆盖底部操作区；切换分类会回到列表顶部。
枪械读取 `TimelessAPI.getGunDisplay(item).getSlotTexture()`，刀具读取 `LrTacticalAPI.getMeleeDisplay(item).getSlotTexture()`。
Modern UI 给出的预览区域尺寸是物理像素，绘制前除以 GUI scale，防止图标偏移到裁剪区域外。
- `SkinClient.java`：F6 按键和客户端打开界面。
- `SkinNetwork.java`：客户端选择请求与服务端状态同步。
- `SkinCatalog.java`：分类、ID 白名单与基础装备匹配。
- `SkinStore.java`：按 UUID 保存 JSON，原子替换文件。
- `MineStrikeSkins.java`：服务器数据、个人商店、退款匹配、比赛快照。
- `mixin/blockoffensive/match/CSGameMapMixin.java`：开局锁定、重置解锁、每回合初始装备替换。

死亡后新回合及换边走 `CSGameMap.lambda$cleanupMap$66` 中的 `GiveStartKitsMap.givePlayerKits`。
补丁在原方法清空并发完初始装备后应用玩家皮肤，再同步背包；存活玩家保留装备的分支不会重染拾取的武器。

地图、公共商品 JSON 和原有模组 JAR 不修改。只在生成个人商店时复制商品并替换物品，购买和扣款继续使用 FPSMatch。
捡起其他人的武器不替换其皮肤；修改自己的选择不会改变公共商店。
替换 GunId/MeleeWeaponId 使用的是对应枪包/刀包中的实际变体，其属性由原资源决定，本模组不重写枪械或刀的伤害数据。

## 构建

本工程针对现有包的 SRG 运行时编译，不需要下载或重新映射其他模组。
使用 Java 17 的 `javac` 和 Python 3，指定启动器的 libraries 目录：

```sh
python3 skin-mod/build.py --libraries "/Users/qbqb/Library/Application Support/minecraft/libraries"
```

Windows 示例（在包根目录执行，安装好 Java 17 并把 javac 加入 PATH）：

```bat
python skin-mod/build.py --libraries "D:\Game\MC\.minecraft\libraries"
```

构建结果：`skin-mod/build/libs/mine-strike-skins-0.1.0.jar`。修改源码后重新构建，再替换 mods 中的 JAR。
本地检查命令：`python3 skin-mod/verify.py --libraries "/Users/qbqb/Library/Application Support/minecraft/libraries"`。
如果启动器没有安装 Forge 47.4.0 的 client 运行时 JAR，构建脚本会明确报错，需要先用该启动器安装/启动一次对应版本。
Mixin 接入精确匹配 BlockOffensive 1.2.5.1 的方法，更新比赛模组后需重新检查接入点。

## 游戏内验收

1. 两名玩家选不同 AK，分别购买，核对外观、价格、备弹与配件。
2. 买枪后不使用立即退款，确认退款金额和商品状态。
3. 选刀，开局及下一回合核对；T/CT 换边后继续核对。
4. 开局后按 F6，确认选项锁定；整场结束后重新选择。
5. 保存退出、再次进入，确认长期选择保留；断线重连确认本局选择保留。
6. 捡另一名玩家的枪，确认保留对方外观。

本地可验证编译、资源包结构、配置清单和数据持久化；实际 UI、枪包图标、购买及退款效果需要启动 Minecraft 检验。
此前 Modern UI 的 Emoji 字体崩溃未在本任务中修改；如仍发生，需按新的崩溃报告单独定位。


## 比赛阶段看板

2026-10-14 看板修正：PixelTile 绘制前使用 isShown() 检查自身及父页面，避免隐藏页的 Minecraft 独立绘制层叠到当前页。
PageVisibilityTest 在真实 Modern UI 视图层级上交替切页 20 次，验证 GONE、INVISIBLE 和已脱离层级的按钮不进入绘制。
CT 背景调整为接近 T 的身高比例，并改为举枪向斜前方瞄准；T 背景保持不变。使用内置 imagegen，最终编辑提示词：

> Edit ONLY the far-left SAS counterterrorist in image 1. Image 2 is scale reference only: make CT have roughly the same full-body height and visual prominence as the terrorist in image 2. Enlarge CT by about 22 percent, boots at approximately existing ground position and helmet/hood higher, entire body still fully inside far-left quarter. Preserve gas mask with TWO round blue/gold reflective lenses, circular mouth respirator and blue-rimmed side filter, navy uniform, olive tan tactical pouch vest, gray-green knee pads, dark combat boots; genuine cubic Minecraft anatomy/pixel textures. CHANGE POSE to tactical rifle aiming diagonally forward toward viewer's right: rifle shouldered, butt firmly at shoulder, cheek/head behind sights, both hands supporting rifle, muzzle raised to about shoulder level, facing three-quarter front, slight forward lean, knees flexed in steady staggered stance. Do NOT point weapon down. Do not crop character or barrel, do not extend gun beyond left 26 percent menu-free area. Preserve image 1 entire background architecture, A marking, sky, lighting, 16:9 framing and all open menu area unchanged. Image 2 must not affect background or CT identity. No text or UI.

F6 打开看板，顶部切换“皮肤选择 / 比赛阶段”。沿用原卡片、像素字体、半透明面板和 Minecraft 按钮音效。
“比赛阶段”使用当前存档唯一的 CSGameMap；不跨存档、不提供地图选择。靶场等没有 CS 配置的存档禁用比赛操作。

- 在 T 或 CT 的空位点「＋」加入或换位。每队五席，显示当方探员和名字。已占用的位置不可替换。
- Dust2 大厅中，任意真人可为两队增加人机，点人机右上角的「×」移除。简单、普通、困难全场统一，默认普通。开赛后锁定席位和难度。
- 真人按已保存外观显示。人机添加时从可用目录随机选取一整套外观，换边切换到对应阵营探员。结束比赛保留人机和难度，关闭世界时清空。
- 游戏准备：准备 / 取消准备。全体在线玩家均选边并准备后立即调用原开赛流程，允许单人、单边或人数不均。
- 原计时自动开赛已由准备逻辑接管；原命令方块或命令也无法跳过全员准备检查。
- 真人和人机合计每队最多 5 人。在线人数、准备和结束投票只统计真人。
- 单边模式避免因另一队无人立即触发团灭胜利，炸弹和时间结束仍沿用原逻辑。
- 结束投票：未开赛禁用，开赛后发起 / 同意 / 撤回。服务器全部在线玩家同意后立即调用 resetGame，执行原清理与传送。
- 换队清除该玩家的准备；断线清除其准备与结束投票。重连需要重新准备或同意。比赛结束清除所有准备与投票。
- 比赛状态每秒同步；选边和投票后立即同步。通信协议为 8，多人客户端和服务端须使用同版 JAR。

核心实现：MatchLobby.java（服务端）、MatchSeats.java（席位、难度与外观）、MatchVotes.java（人数与投票）、SkinNetwork.java（通信）、
SkinSelectionFragment.java（界面）、CSGameMapMixin.java / BaseTeamMixin.java（原逻辑接入）。

### 自动检测与游戏验收

verify.py 新增 MatchVotesTest，覆盖未选边玩家、单边/单人/人数不均、新玩家加入、换队、断线重连、
准备取消、全体结束同意和撤回。通信测试新增比赛操作与中文比赛状态的编解码检查。
同时检查原模组自动开赛、团灭判断、出生点分配、队伍容量方法及新背景资源。
这些检查不等同于游戏内验证 Mixin 加载、绘制、音效或多人流程。

游戏内验收：
1. 重启后 F6，切换双页；检查新背景、按钮音效、缩小窗口滚动、切页不丢失当前页面。
2. 两名玩家入服，只一人选边并准备时不得开赛；两人同边并准备后开赛。
3. 三人按 2T / 1CT 准备后开赛；未选边第三人必须阻止开赛。
4. 断线重连后准备/同意不保留；选择其他阵营后重新准备。
5. 开赛前结束按钮禁用；一人发起结束不结束，全体同意后立即清理、解锁皮肤并回到原结束传送点。
6. 检查原皮肤保存、购买、死亡后装备、换边装备和退款。

### 比赛背景生成记录

2026-10-14：按 IMG_9562.JPG 的防毒面具 CT 和 IMG_9561.JPG 的头套 T 调整人物，使用内置 imagegen 编辑。
保留两张原背景的场景、人物位置和菜单留白。更新后的最终提示词如下：

**CT / skin-background.png**

> Edit image 1 (the Minecraft menu background). Image 2 is CHARACTER APPEARANCE reference only, a photograph of a screen; ignore its photographed monitor, interface, real room and background. Replace ONLY the far-left soldier's appearance with a faithful Minecraft voxel interpretation of the image 2 SAS counterterrorist: full dark charcoal gas mask with TWO large round blue/gold reflective glass eyepieces, circular mouth respirator, large cylindrical side filter with blue rim, dark hood, navy blue full uniform, olive/tan tactical vest with several rectangular ammo pouches, green belt and thigh straps, gray-green hard knee pads, black combat boots and gloves. These gas mask features are essential; NO helmet with goggles, NO exposed eyes or face. Keep the character completely cubic block-built with pixel textures to match image 1; circular goggles should be stepped pixel circles on a cubic gas-mask head, not a realistic human. Preserve original image 1 character size, far LEFT position, full body and boots, original rifle held across chest pointed down and pose; image 2 controls clothing and identity, not its pistol pose. Preserve image 1 entire desert courtyard, A marking, sky, lighting, geometry, colors, exact wide 16:9 framing and empty central/right space for menu. No UI, no words, no new figures.

**T / match-background.png**

> Edit image 1 (Minecraft menu background). Image 2 is CHARACTER APPEARANCE reference only, photograph of a screen; ignore its photographed monitor, UI, real room and background. Replace ONLY the far RIGHT terrorist with a faithful Minecraft cubic voxel interpretation of this reference terrorist: dark olive green knitted BALACLAVA fully covering the square head, with TWO separate eye holes and a distinct mouth hole, exposed skin only within those openings. No cap, no headband, no uncovered head or scarf covering the mouth. Pink/dusty rose plaid short-sleeve collared shirt, light gray-beige body armor vest with green shoulder straps, olive green cargo trousers with thigh pockets, dark tactical gloves, tan combat boots and green belt with pouches. Maintain image 1 full-body far-right position, same size and silhouette footprint, slight head tilt, fierce defiant eyes, cigarette through the mouth hole. Preserve original image 1 pose: anatomical RIGHT arm hanging vertically (viewer's left), anatomical LEFT hand holding the AK resting on LEFT shoulder (viewer's right). Convert reference outfit into genuine block-built Minecraft character anatomy and pixel textures, no realistic curved human anatomy. Keep image 1 background courtyard, wooden door, walls, palm trees, sky, lighting, wide 16:9 composition and open left 70 percent exactly unchanged. No extra characters, no UI, no text.


使用内置 imagegen，旧背景仅作风格参考；新资源为 assets/minestrike_skins/textures/gui/match-background.png。
最终提示词：

> Generate a NEW wide 16:9 Minecraft voxel game menu background. Reference image is STYLE REFERENCE ONLY: match bright warm sandy block-built Counter Strike desert map, blue sky, crisp Minecraft pixel textures, cubic character anatomy, polished in-game rendering. Different coherent location: sunlit desert alley courtyard with low sandstone walls, a modest wooden double door and crates, not the same arch or A graffiti. Left 70 percent is open uncluttered scenery for menu overlays, no text/UI. On far RIGHT 25 percent place one full-body adult male Minecraft blocky terrorist character facing camera, boots visible with margin, similar size to the reference character, brown jacket, pale shirt, dark trousers and scarf. His anatomical RIGHT arm hangs vertically relaxed at his side (viewer's left); his anatomical LEFT hand holds a blocky AK resting over his LEFT shoulder (viewer's right), barrel angled up safely. Slightly tilted square head, defiant fierce scowling face, cigarette held in corner of mouth, small curl of smoke. Character stands entirely within rightmost quarter leaving generous blank space to left. No counterterrorist, no extra people, no logos, no words, no interface. Preserve exact requested pose.


## 地图基准与回合恢复

没有保存/更新基准的界面按钮。只提供原版管理员权限等级 2 的指令：

```text
/minestrike baseline save
/minestrike baseline restore
/minestrike baseline status
```

`save` 用于首次保存和后续更新：先进入对应存档，结束比赛，完成地图编辑，离开载具，再执行。
保存期间不要修改地图，等待聊天中的“地图基准保存完成”。每个存档独立保存。
`status` 显示当前地图、是否有基准、保存/恢复任务状态及完整文件路径。
`restore` 在未开赛时读取已有基准，恢复当前地图比赛区域；要求管理员权限等级 2，且没有其他保存/恢复任务。
恢复前所有玩家下车并传送到比赛结束点；完成后清除准备状态、保持未开赛，不自动开始比赛，也不覆盖已有基准。
未保存基准时拒绝恢复；与自动回合恢复一样，不恢复地图比赛区域之外的建筑。
单人 1.20.1 可通过“对局域网开放 → 允许作弊”取得指令权限；独立服务器由 OP 执行。

文件位于实际服务端当前存档内部的 `mine-strike-data/map-baselines/`，地图名经 URL-safe Base64 编码后加 `.nbt`。
例如 Dust2 为 `ZHVzdDI.nbt`。文件包含压缩 NBT：版本、地图名、维度、三维区域、方块状态调色板、
含空气的完整方块索引、方块实体 NBT（例如箱内物品）和持久实体 NBT。
更新采用临时文件写入后替换；上一份保留为 `.nbt.previous`。JAR 更新不会覆盖这些文件。

恢复范围严格采用当前 FPSMatch 的 `mapArea` 三维坐标，不恢复整个存档、天气或游戏规则。
新增建筑必须处于该范围内；需要更高、更大的战场时，先按实际玩法调整比赛区域，再重新保存基准。
普通方块建筑统一恢复。普通实体及支持标准实体 NBT 的模组对象重新生成；Superb Warfare 原载具的
Health、Energy、Inventory 等由该模组自身 NBT 序列化处理，具体型号仍需游戏内测试。
玩家、临时掉落物、弹药抛射物和 C4 不纳入初始实体基准。基准载具必须无人乘坐。

每场比赛和每个小回合开始前都读取基准；分批加载区块、清理新增对象、恢复方块/容器及初始实体。
完成前暂停原比赛 tick，并禁止玩家干扰保存/恢复。恢复前玩家下车并传送到原比赛结束点；
完成后才进入原装备发放、出生点传送和开局流程。临时加载区块会释放，原强制加载区块保持原样。
未保存基准时不能准备开赛，会提示保存指令；不自动记录任何基准。

地图内出现的实体带持久比赛标记，移出比赛范围的已加载对象也会清理；旧对象所在区块以后才加载时，
按恢复代次拒绝旧对象回到游戏。更新基准后新一轮按更新后的快照恢复。
恢复期间取消该维度 Explosion Overhaul 的旧异步挖坑任务，并清理区域内残留方块/流体计划 tick。
该功能不处理其他模组在外部数据库、独立物理世界等处存储的状态；后续新增此类模组需针对适配。
恢复失败不会继续开始新回合，聊天和服务器日志会显示原因。

### 验收步骤

1. 重启并进入已编辑好的比赛存档；比赛未运行时执行 `save`，等待完成，用 `status` 确认路径。
2. 测试前记录一段墙、一块原空气位置、一只箱子的内容和一辆无人载具的初始位置/状态。
3. 破坏墙，在原空气处放方块，改变箱内物品，新增载具或移动初始载具。
4. 所有人选边准备：恢复完成后检查墙补回、新方块清除、箱内物品及初始载具恢复。
5. 比赛中再次破坏/新增，进入下个小回合后重复检查；旧掉落物及新增载具不应残留。
6. 把新增载具移出比赛区域后测试重置；对卸载区块的对象，返回并重新加载该区块确认旧对象不再出现。
7. 结束比赛，再执行 `save` 更新，确认后续恢复采用新基准，上一版文件仍存在。

自动检测新增 BaselineDataTest，验证区域索引、边界隔离、压缩存储、空气/方块/容器/载具 NBT 保留、
更新生效、上一版备份、非法索引/格式/过大区域拒绝以及失败不覆盖有效基准。
verify.py 同时核查 startGame / startNewRound / BaseMap.mapTick 的接入目标。
自动检测没有启动真实 Forge 世界，不能替代上述地形、载具、多人及性能验收。


## 六分类商店与独立商品编辑

2026-10-15：自制模组通信协议升级为 **8**，服务器和所有客户端必须更新本 JAR。
原 FPSMatch / BlockOffensive / TaCZ JAR 不改动。

- 商店固定六列：装备、手枪、中型武器、步枪、投掷物、神秘武器。
- 原五分类的商品、顺序、空槽、价格、NBT、购买上限、组 ID 和监听器保留；旧配置在内存中补入空的 MYSTERY 分类。
- 打开商店编辑工具，点击右上角“编辑模式”。各分类末尾有独立的“+ 添加商品”；已有方格右上角“×”删除该方格。
- 删除后仅该分类下方商品上移；其他分类不变。不再追加整行、不补齐其他分类，每类可有 0–32 个方格。
- 普通模式点击商品进入单品编辑；编辑模式同样可点卡片修改，只有右上角删除区域执行删除。
- 单品编辑可连续点击自己的背包物品，逐项加入商品，不移动或消耗背包物品；完整保留其 NBT。
- 可编辑名称、价格、组 ID、购买上限和原虚拟弹药输入；恢复默认名称将移除自定义名称。监听模块保留并显示。
- 新增、删除、保存商品都会立即保存当前地图配置，返回无需再执行 `/fpsm save`。新增后取消编辑会留下空方格，可在编辑模式删除。
- T / CT 配置分别编辑，要求管理员权限等级 2、比赛未开始且地图无保存/恢复任务。
- 多管理员编辑使用菜单版本检查；商店已被其他操作修改时拒绝旧菜单提交，返回总览后重新打开商品即可。

总览与单品编辑使用自制独立面板，不触发 JEI 容器搜索覆盖层；总览滚轮浏览，不分页。
购买页六列在同一页整体缩放，使用原商品购买/退款网络与扣款流程。
三个页面共用阵营背景：CT 蓝色夜景、T 金黄色沙漠场景。
图片资源为 `assets/minestrike_skins/textures/gui/shop-ct.png` 和 `shop-t.png`，
生成提示词保存在 `art/shop-background-prompts.md`。

### 虚拟弹药说明

原 `getAmmoCount()` 读取的是最大备用弹药；原保存函数 `setTotalDummyAmmo` 却将输入按总数分配到弹匣和备用。
例如标准弹匣 30、输入 90，原函数写入弹匣 30、备用 60（枪膛和扩容弹匣仍由原模组处理）。
本次保留该输入与分配算法；未改动弹药输入时不重新分配，避免只改名或价格就改变原商品弹药。

### 验证与验收

`verify.py` 覆盖独立增删/上移、不同分类长度、六列索引、空分类、上限、中文名称和编辑消息往返。
`ShopMixinTest` 用实际 Forge 0.8.5 Mixin / ASM 9.7.1 引擎应用十五个商店、回合、冒险模式与雷达目标，
验证第六枚举初始化、MYSTERY 名称查找，以及旧五分类补入第六类时保留原商品和各分类长度。
自动检查不启动真实世界，不等同于界面和多人验收。

游戏内仍需确认：普通右键打开、T/CT 背景、搜索层无覆盖、每列独立增删、删除后上移、
背包物品复制和 NBT、改名/默认名、保存和取消、多管理员旧菜单拒绝、神秘武器购买退款、
皮肤替换、换边/死亡/重连和重启后的配置持久化。


### 删除后的界面切换与视觉修正（2026-10-15）

修复原先把关闭操作放入 `Screen.removed / m_7861_` 引发的递归关闭和栈溢出。
移除通知沿用原版空实现；仅显式返回 / Esc 走 `onClose / m_7379_`，单品页只在用户主动返回时发返回请求。
`ShopLifecycleTest` 在三个实际界面类上执行共 3000 次移除通知，防止删除、保存、切换页面再次触发关闭或网络操作。
面板改为 CT 蓝灰 / T 暖棕半透明，卡片和按钮增加高光及暗边，统一像素字体并增大标题，移除重复提示和计数。
背景通过渲染位置略向右调整并留出覆盖余量，不修改五人群像图片本身。


### 多物品商品（2026-10-15，协议 5）

- 单品编辑左侧显示物品列表：第一项为主物品，其余为副物品。点击背包连续添加，点击每项右上角 × 删除；删除主物品后下一项自动成为主物品。最多 36 项，超过显示区域可在列表内滚动。
- 复制背包中该格的完整数量和 NBT，原物品不消耗；名称和弹药字段仅修改主物品，副物品保持复制时的属性。副物品也支持按 GunId/MeleeWeaponId 应用个人皮肤。
- 套餐只按商品价格扣一次钱、计算一次购买次数。主副物品全部放入背包，避免多把枪互相替换；背包无法容纳整套时不发放、不扣款。原单物品商品仍沿用原购买行为。
- 退款须符合原锁定、购买次数和分组条件，并找齐同一购买批次的全部物品及数量。服务端校验整套 NBT（包括弹药、附件、皮肤和数量），整套回收成功才退全款。缺失、消耗或改动物品后不支持部分退款；同类旧物品不能代替缺少的套餐物品。
- 多物品保存在原商品主 ItemStack 的 `MineStrikeBundleItems` NBT 中，原地图商品 JSON 的格式和位置不变；只有点击“保存商品”才提交列表修改，返回取消本次修改。没有副物品时移除该 NBT，继续兼容原单物品配置。
- `InventoryPlanTest` 验证空间不足不产生部分交易、完整退款、不同 NBT/购买批次隔离、堆叠拆分及 1000 次购买/退款数量守恒。网络测试增加列表删除、空列表、列表上限和套餐退款状态；真实 Mixin 测试增加 ShopSlot 发放、退款与回合重置目标。
- 游戏内仍需验证多物品编辑及取消、保存后重启、数量和附件 NBT、主副皮肤、背包不足、整套退款、使用/丢弃/拾取后的退款、多人与小回合重置。自动检查不等同于游戏验收。


### 每项物品仅本小局使用（2026-10-15，协议 6）

- 在单品编辑的每项主／副物品卡片底部，点击“原有规则”切换为“仅本小局”，再次点击可关闭。默认关闭；需点击“保存商品”提交，返回取消本次修改。套餐各项独立设置，单物品商品同样支持。
- 配置标记为 ItemStack NBT 的 `MineStrikeRoundOnly`。实际购买发放时增加 `MineStrikeIssuedRound` 随机局编号，商品模板不带编号；未标记的物品不改变原发放、保留和清理逻辑。
- 在原模组 `roundVictory`（含刀局）结算、`cleanupMap` 及 `resetGame` 节点作废该地图局编号，立即清理所有在线玩家物品栏、护甲／副手、末影箱、鼠标持有物品和打开容器内过期物品，并移除已加载的原版掉落物和 FPSMatch 枪械掉落实体。转交其他玩家也随原局到期。
- 离线玩家重新登录及每个服务端玩家 tick 检查过期物品；未加载掉落物在重新加载时拒绝生成。存进关闭箱子的过期物品再次进入玩家物品栏或打开菜单后清理，不能带到后续小局使用。只处理带已发放局编号的过期物品，不按物品 ID 批量删除同类正常物品。
- 局编号只保留当前运行中的有效局，结算即移除，不累计历史列表；服务端重启后旧编号也视为过期。商店配置仅保存开关，不会随清理被删除。已放置方块仍由地图基准恢复处理。
- `RoundItemsTest` 验证默认关闭、模板保护、跨地图隔离、掉落／转交副本、离线压缩 NBT、下一局与重启过期、关闭开关恢复原标签；网络测试验证每项开关，实际 Mixin 引擎验证胜负结算、地图清理和原单物品购买发放拦截。
- 游戏内还需验收同一套餐混合设置、保留与清除、刀局／胜负结算／结束比赛、离线重连、FPSMatch 掉落物、转交、打开容器以及保存后重启。自动检查不等同于游戏验收。


### 商店方块部署（2026-10-15，协议 7）

- 方块物品的卡片底部新增“禁止部署／允许部署”开关，默认关闭，主副物品分别设置，保存商品后生效。与“仅本小局”相互独立：允许部署决定是否可放到地图上，仅本小局决定未放置的剩余物品是否在结算时清除。
- 仅接入继承 `BlockItem`、走标准 `ItemStack.useOn → ForgeHooks.onPlaceItemIntoWorld` 流程的方块。车辆、实体炮台、生成蛋或其他自行生成实体的部署器不在此接口内，需要按具体物品适配；编辑器不为非方块显示部署开关。
- 比赛仍使用原冒险模式；只对带 `MineStrikeAllowDeploy` 开关、并在购买发放时取得 `MineStrikeDeployMap` 标记的方块放开 CanPlaceOn 检查。普通同类方块、商品模板均不自动获得权限，CanDestroy 检查不改动，也不切换玩家模式。
- 服务端要求已开始比赛、玩家属于购买物品时的地图、维度一致且地图无恢复任务；只允许空气位置，禁止替换原地图方块。全部位置须在地图整数坐标范围内，避开包点区域和每个 T/CT 出生点附近（水平各 2 格、竖直各 3 格，含边界）。
- 多格放置逐个检查 Forge 快照。任何一个位置不符就取消整次放置，沿用 Forge 的方块与数量回滚，不强行解除其他模组的取消事件；所有事件处理完成且放置成功后才记入清理列表。
- 小局胜负结算、地图清理、结束比赛和强制新局前清除记录的位置，清空可清理的方块容器并以不产生掉落的方式置为空气；基准恢复继续负责整个地图及附带变化。记录不积累历史；异常退出后依靠下次开赛的基准恢复，不新增地图存档或覆盖基准。
- `ShopDeploymentsTest` 覆盖默认关闭、仅购买授权、模板隔离、地图与包点边界（含反向坐标）、出生点保护；实际 Mixin 验证 ItemStack 冒险放置与 Forge 入口、并检查破坏权限未注入自制调用。
- 游戏内仍需验收具体模组方块、主副物品、放置消耗与失败回滚、门／床等多格方块、区域拒绝、服务器取消、结算清理与基准恢复；自动检查不等同于游戏验证。
- 本轮按用户要求只更新源码、文档和仓库 `mods/mine-strike-skins-0.1.0.jar`，PCL 自制 JAR 暂不更新。之后联机需将客户端和服务端统一升级到协议 7。


### 比赛中小地图仅显示队友（2026-10-15，协议 8）

- 自制模组兼容已安装 Xaero Minimap 25.3.13，不修改其 JAR 或雷达配置。比赛运行时，服务端按 CSGameMap 的 T/CT 实际队伍为每位玩家同步本队 UUID 白名单；不依赖名称、颜色、客户端好友或 Xaero 分类规则。
- 只显示自己与本队玩家，敌方圆点、头像、名称及独立远距离追踪标记统一过滤。观战仍按本地玩家的阵营判断，不按摄像机跟随的敌方实体判断；未选 T/CT 的玩家不显示其他玩家。非玩家雷达实体沿用原逻辑。
- 服务端每 tick 检查阵营及比赛状态，仅状态变化时发包；开赛和结束时立即同步。队伍切换替换名单，比赛外恢复 Xaero 原显示规则。客户端连接与断线默认隐藏其他玩家，直到收到本次连接的服务端状态，避免复用旧服务器名单。
- 三个仅客户端的可选 Mixin 覆盖 RadarRenderer 的普通／单独绘制，以及 PlayerTracker 的渲染与隐藏检查；没有 Xaero 时不加载这些目标，不增加服务端 Xaero 依赖。
- `RadarPolicyTest` 验证队友／敌方、未知追踪 UUID、观战身份、换边、未选阵营、比赛外和重连初始策略；网络测试验证 UUID 名单与人数上限；真实 Mixin 引擎验证当前 Xaero 的全部四处过滤注入。
- 自动检查不等同于游戏验收。仍需两名玩家分别加入 T/CT，检验圆点／头像／名称、好友与远距离追踪、死亡观战、换边、重连和结束比赛后的恢复。
- 本轮按用户授权备份并更新仓库及 PCL 的自制 JAR；联机客户端和服务端需统一协议 8。


### 玩家摔落伤害减半（2026-10-15）

- 自制模组在服务端 `LivingDamageEvent` 的 LOWEST 优先级处理玩家的 `minecraft:fall` 伤害，将即将扣除的生命伤害乘以 0.5，保留小数，不改变原来的起伤高度。
- 整个存档生效，包括比赛内外和各维度；只处理服务端玩家。枪械、爆炸、火焰、撞墙、被落下的方块砸伤，以及非玩家实体的伤害保持原逻辑。已被取消的伤害事件不处理。
- 本次没有新增网络消息，通信协议仍为 8。更新自制 JAR 后重启游戏／服务器生效；实际摔落扣血仍需游戏内验收。


### LAV-AD 血量调整（2026-10-15）

- 当前 Superb Warfare 0.8.9 的 LAV-AD 默认最大血量为 300；自制模组仅针对 `superbwarfare:lav_ad`，使用原模组的实例 Override 将最大血量改为 150（v0.5.1 从先前的 75 翻倍）。
- 商店载具箱展开及已有载具重新加载时生效。保留载具原有受损比例，不在每次加载时继续翻倍；维修上限也为 150。其他实例 Override、武器、装甲、弹药、能量及其他车型保持原值。
- 使用原模组的载具数据同步与保存机制，不修改 Superb Warfare 原 JAR、商店配置或地图基准，通信协议仍为 8。更新自制 JAR 后重启游戏，实际部署及维修显示仍需游戏内验收。

### v0.5.1 商品数值

- Dust2 T/CT 的 Superb Warfare RPG 商品均为 8000；`GunData.Ammo=1`、`VirtualAmmo=1`，购买时总计 2 发。装填状态同步设为非空、击锤打开，其他商品属性保留。
- RPG 使用 Superb Warfare 的原生弹药逻辑，不使用 TaCZ 虚拟弹药字段。背包里额外的兼容弹药仍可按原模组逻辑补给。
- 发布包及同步后的 Dust2 JSON 使用 ASCII Unicode 转义，字段值保持不变，避免 Java 17 不同默认编码导致地图读取失败。

## 竞技音频模块（候选版，2026-10-15）

模块集成在原自制 JAR 中，仍为 0.1.0、协议 8，不修改原模组 JAR、不新增网络消息。
本次交付为 `skin-mod/build/libs/mine-strike-skins-0.1.0.jar`。2026-10-15 经用户授权，已备份并替换仓库 `mods` 和 PCL 的同名自制 JAR，两处 SHA-256 均为 `3ddbed0ade7f9b6ac41e93a6b8e5280f5fdfd5692fecf86ba077c7452558ba19`；备份位于 `backups/audio-module-deploy-20261015-223919/`。未重新打包发布，实际听感待用户验收。
原反射方向测试已恢复，两处 Sound Physics 配置仍保持 `sound_direction_evaluation=true`。

首次使用此候选 JAR 启动客户端时生成 `config/mine-strike-audio-client.toml`。所有设置修改后完整重启 Minecraft，确保 HRTF、现有声源和衰减状态一起重新初始化。无新增按键或界面。

| 配置 | 默认值 | 作用 |
|---|---|---|
| enabled | true | 模块总开关；false 时恢复原声音处理路径 |
| preferHrtf | true | 请求原版 OpenAL 的 HRTF，不写入 options.txt；设备实际启用状态记录在日志 |
| directPosition | true | 选中的脚步、远处枪声和载具保留真实声源位置，覆盖 Sound Physics 的反射位置 |
| spatializeStereo | true | 使用 AL_SOFT_source_spatialize 对远处双声道声源进行空间化；有距离时由 OpenAL 下混为单声道再做双耳定位，不改音频资源或缓存 |
| adjustAttenuation | true | 启用脚步范围和远处 TaCZ 枪声衰减调整 |
| footstepRange | 32.0 | 客户端脚步最小衰减范围；保留原队友/敌人音量差，不扩大服务端发送范围 |
| taczFalloffExponent | 1.0 | TaCZ 远处开火按线性下降，范围沿用该枪声包原值；原逻辑为平方下降 |
| footstepVolume / gunVolume | 1.0 / 1.0 | 独立响度乘数，不通过放大原始音量间接改变传播范围 |
| vehicleVolume | 0.7 | 降低远处引擎、履带等连续声音对战斗声的掩盖；自己乘坐的载具排除 |
| dryCombatSounds | true | 去除选中脚步和远处枪声的辅助混响发送，保留直接声的遮挡滤波；引擎不做此处理 |
| limitShotTails | true | 针对能识别射手的 TaCZ 枪声限制旧尾音；不同玩家、不同声音分开计数 |
| maxShotTails | 3 | 旧尾音软上限，150 毫秒内的攻击声不裁剪，新枪声不因上限而拒绝播放 |
| diagnostics | false | 输出声音请求、声源开始及 TaCZ 已收到的声音包信息，用于定位遗漏环节 |

定位与空间化覆盖玩家类别的原版方块脚步、TaCZ 的 shoot/silence 类远处声音，以及 Superb Warfare 的第三人称/远处枪声、LAV-AD 开火和引擎/履带等声音。语音、菜单、换弹、第一人称枪声及自己乘坐的载具不走这些单独的处理规则。HRTF 是设备级请求，不局限于某一种声音。

声音实例不替换，不改变 TickableSoundInstance 的身份、tick、暂停、停止或循环逻辑；载具继续由原模组更新坐标。混音增益施加在原声音分类音量之后，分类静音不会被重新放大。辅助混响和位置在原声学计算完成后按已登记的声源处理；以实际 OpenAL 上下文（含线程本地上下文）和声源编号配对，避免游戏与语音 context 的同号声源互相影响。声源销毁和退出世界时清理登记。

TaCZ 的例子：基础音量为 1、范围 64 时，32 格处从原来的 0.25 改为 0.5，48 格从 0.0625 改为 0.25，64 格仍为 0。消音枪声仍使用它原来的范围，不统一扩成普通枪的范围。Superb Warfare 保留原来的传播及衰减曲线，第一版处理其方向、空间化、辅助混响和独立响度；没有证据时不统一重写该模组的远/极远声层。

只有 TaCZ 声音实例当前能可靠取得射手身份，因此尾音限制首先适用于 TaCZ。未可靠标识射手的 Superb Warfare 枪声不按坐标猜测合并，不跨玩家删声，也不截断载具循环。原模组原有的并发上限仍然存在。

### 自动验证

仍运行：

```sh
python3 skin-mod/verify.py --libraries "/Users/qbqb/Library/Application Support/minecraft/libraries"
```

新增 AudioPolicyTest 覆盖声音分类、第一人称/换弹排除、距离曲线单调性、消音范围边界、静音保持，以及不同射手/武器的尾音隔离、攻击声保留和清理。
真实 Mixin 引擎检查 Forge 47.4.0 SoundEngine 的缓冲/流式播放两条路径、起始/持续响度、Channel 首次 alSourcePlay 前的设置、Library HRTF、TaCZ 构造和收到声音包的入口、Superb Warfare 载具身份、Sound Physics 处理回调。
macOS 额外加载已安装的 OpenAL 原生库进行 SOFT_loopback 离线渲染，检验双声道空间化、转身 180°、24/32 格衰减以及恢复默认空间化，不播放到实际耳机。其他平台此离线原生测试会明确跳过，Java/字节码检查继续执行。

自动检查没有启动 Forge 世界，不代表耳机听感、所有模组联合运行或服务器远处声音发送已经验收。

### 双人游戏验收

1. 关闭游戏，备份旧自制 JAR 后安装候选 JAR。其他音频模组及其配置保持原样。启动后核对日志 `[audio] OpenAL HRTF` 的实际状态：1 表示启用，-1 表示扩展不支持，其他状态需按原生状态继续排查。
2. 总开关 enabled=false 与 true 分别完整重启做对照；之后每次仅改变一个模块开关。
3. 在同一地面、同一队伍关系下，另一玩家于固定位置走动；分别在 4/8/16/24/32 格监听，原地转身 180° 后方向应正确交换。再用现有墙体测试遮挡；不保存地图基准。
4. 分别测试默认 AK、第三人称素材为双声道的枪、消音枪、Superb Warfare RPG、LAV-AD 与移动载具。区分自己开火和另一玩家开火，按 16/32/48/64 格记录方向、响度和可闻性。
5. 两个敌人在不同方向同时开火，再加入载具引擎和移动脚步。检查每个敌人新开火的攻击声仍保留，同一人的旧尾音减少；检查引擎随车移动、熄火/离车/断线后能正常停止。
6. 检查语音、自己的第一人称枪声、换弹、分类音量为 0 时静音，以及退出重进、F3+T 资源重载、声音设备重载。
7. 如果仍有远处枪声消失，打开 diagnostics：TaCZ packet 行确认客户端处理到包，loaded=false 表示本机尚未加载射手实体，原模组会提前返回；packet 有但 request/source 无时排查枪包解析或加载。没有 packet 日志只能作为未进入该处理入口的线索，不能单独证明服务端未发送。第一版不伪造未收到的位置或枪声。

回退：将模块 enabled=false 并完整重启，或恢复备份的自制 JAR。现有 Sound Physics 的无效混响亮度参数问题仍单独记录，本模块未改写该配置，也不声称已经解决所有声音异常。

## 短曳光与近身擦弹强调（候选版，2026-10-15）

在已有音频版本上增加客户端弹道特效，JAR 仍为 `mine-strike-skins-0.1.0.jar`，协议仍为 8。本次只生成仓库构建，未替换仓库 `mods` 或 PCL 的已安装音频 JAR，未发版。

- TaCZ 普通子弹与 Superb Warfare `ProjectileEntity` 普通枪械/机枪子弹，在原生 tick 前后读取实际客户端位移，生成暖白色短光迹。头部较亮、尾部透明，并带窄光晕；不再绘制面向摄像机的方形头部贴片。
- 默认最长 6 格，约 0.15 游戏秒（3 tick）消退；观察距离最多 128 格。不一次画出枪口到落点的完整长线。
- 运动线段经过摄像机 3 格以内时，在最近经过位置附近保留一小段更醒目的光迹，宽度约为普通情况的 1.8 倍，让单 tick 内快速擦过的子弹也能看见方向。它是短暂视觉残影，不是弹速变化或伤害提示。
- 使用世界深度测试、仅颜色写入与原版位置颜色着色器，不使用穿墙或屏幕覆盖绘制。轨迹在首个碰撞方块截断，此弹之后不再添加新光迹，避免客户端弹丸等待服务器移除时产生墙后延伸。
- 截断按方块碰撞形状，玻璃等也会截断增强光迹；穿透弹出墙后的后续增强光迹暂不处理。原弹丸穿透、弹速、伤害、实体命中与移除仍由原模组决定。
- 爆炸弹药、RPG、火箭、炮弹使用原特效。自己与他人的普通子弹默认使用同一套增强光迹；自制效果开始记录后，按同一支持条件暂停对应原生曳光，避免叠加。
- 每帧最多绘制 256 条，按离摄像机的距离优先选择；缓存最多为绘制预算的四倍。退出、切换世界、总开关关闭后清理缓存。没有新增屏幕边缘提示、按键或图片资源。

首次安装候选 JAR 启动客户端后生成 `config/mine-strike-tracers-client.toml`，修改后完整重启：

| 设置 | 默认值 | 作用 |
|---|---|---|
| enabled | true | 弹道增强总开关 |
| tacz / superbWarfare | true / true | 两种弹丸独立开关 |
| showOwnShots | true | 自己的子弹也使用同一增强光迹；关闭时已识别为本机射手的子弹恢复原显示 |
| length | 6.0 | 最大短光迹长度，单位格 |
| lifetime | 0.15 | 消退时间，单位游戏秒 |
| width | 0.025 | 核心光迹基础半宽，单位格 |
| nearRadius / nearBoost | 3.0 / 1.8 | 近身擦过的识别距离与宽度倍率 |
| maxDistance | 128.0 | 客户端绘制距离 |
| maxStreaks | 256 | 每帧绘制预算，优先附近轨迹 |

### 验证与实战验收

执行原 `skin-mod/verify.py --libraries ...`：新增 TrailGeometryTest 检查方向、6 格长度上限、插值/消退、近身高速弹的局部强调、零位移/无效坐标、沿视线/垂直方向退化，以及截断后不会绘制到终点之外。真实 Mixin 引擎检查 TaCZ 和 Superb Warfare 弹丸 tick 接入，并核对原 tick 的所有调用仍按原顺序保留；检查效果代码不调用移动、删除、伤害或修改方块的方法。已有音频和比赛检查继续执行。

自动检查不能替代真实世界的渲染验收，尤其是 Oculus 光影、Embeddium、Fabulous 模式与世界深度缓冲：

1. 两名玩家在无遮挡靶场，分别用 TaCZ 与 Superb Warfare 普通枪、机枪，在 8/24/48 格射击；侧面、斜向与正面观察短光迹，头部较亮的一端应沿实际飞行方向前进。
2. 让子弹从身体附近经过，检查近身短残影可见、没有屏幕闪烁或满屏长线；转身观察不同来弹方向。
3. 对着现有厚墙和玻璃射击：增强光迹应在碰撞面结束，墙后的不可见部分不透出。不要修改或保存地图基准。
4. 检查 RPG、炮弹和爆炸弹药仍使用原特效；检查自己的第一人称曳光、瞄准、音频、原弹速与伤害流程。
5. 多人持续扫射，检查帧率、近处光迹优先级、停火后及时消退；分别开启/关闭光影，测试资源重载、退出重进与跨维度没有残留。

仅增强客户端实际观察到的弹丸运动，不通过开火声音推测弹道，也不恢复从未同步到本机的弹丸。回退可关闭本配置 enabled 并重启，或恢复之前已备份的音频版 JAR。

## C4 安装播报与滴滴声增强（构建版，2026-10-15）

保留已有音频与短曳光功能。只构建验证，未替换仓库 `mods` 或 PCL 的已安装 JAR，未发版；版本仍为 0.1.0，协议仍为 8。

- 安装成功后使用 FPSMatch 现有声音包向本场全部加入者（含观战）播报一次，替换原来安装位置的距离声音，不重复叠加。客户端使用无方向、无距离衰减的 MASTER 播报；2026-10-17 按用户选择，仅此语音相对此前增强版提高平均电平约 6 dB（实测 −18.22 → −12.30 dBFS），通过动态限幅保留峰值余量（解码峰值 −1.30 dBFS），不靠提高声音实例音量绕过原生音量钳制。保持原单声道、22050 Hz 和 2.209 秒时长；滴声素材、40 格范围及其他战斗音频不变，仍遵守游戏主音量和静音设置。
- C4 滴滴声使用增强约 9 dB 的单声道素材。实战反馈后，服务端发送基础范围与客户端衰减范围先从 96 格缩为 32 格，再按反馈增加至 40 格，保留炸弹真实位置、左右方向与距离衰减；40 格是衰减终点，不保证边缘处仍清晰可闻。
- 仅对这两种 C4 声音绕过 Sound Physics 墙体低通、反射与方向重算，使其不会被墙体压得过轻。其他声音仍按现有音频设置处理。
- 不改变安装/拆除时间、滴滴频率、倒计时、爆炸伤害、HUD 或地图基准。不修改 BlockOffensive/FPSMatch 原 JAR；增强素材放在自制模组的独立资源命名空间。
- 服务端/房主需要新自制 JAR 才能扩大广播与发送范围，客户端需要同版 JAR 才能使用增强素材与播放方式。客户端播放处理与公共 Mixin 分离，公共接入不加载客户端播放类。

自动验证使用真实 Mixin 引擎检查两处音频调用各接入一次、其余炸弹方法保持原样、本场广播包含观战，并检查单声道 Vorbis 资源和 Sound Physics 接入。离线测得增强素材峰值约为：播报 -1.0 dBFS、滴滴 -9.9 dBFS，未发现削波；这些检查不代表实战听感已验收。

游戏验收：两队及观战分别在安装点附近和地图远端确认播报只响一次、响度不随位置变化；在 8/16/24/32/40/48 格测试滴滴声，原地转身 180° 检查方向交换，再隔墙对比可闻性；确认拆除、爆炸与计时正常。检查游戏主音量为 0 时仍静音，不保存新地图基准。

## 已安装 C4 顶部脉冲标志（构建版，2026-10-15）

安装后将顶部中央红色 `--:--` 替换为像素 C4：炸药棒、绑带、控制器、显示屏和状态灯，暗红常显、亮红脉冲并带轻微红晕。沿用原计时文字的中心点和缩放，其他头像、人数、比分、金钱与拆除进度保持原样。使用 GUI 几何绘制，无新增图片或光影依赖。

脉冲以服务端实际炸弹剩余 tick 和总时长计算，频率从约 0.8 Hz 连续加快至 3.2 Hz；最后几秒最急促。客户端在一 tick 内插值，使用连续相位，避免切换快慢档时跳闪。不显示额外数字倒计时。原模组仅向观战同步 `BombFuseS2CPacket`，本补丁把该现有数据包的接收者扩大到本场两队与观战，保留计时数值、发送节奏和原协议。

只在比赛进行、原计时为 `--:--`、炸弹剩余时间大于 0 且未进入回合结算时绘制；拆除/爆炸/回合结束后按原状态恢复，下一回合正常计时。修改不写入炸弹计时、不改滴滴频率和爆炸逻辑。服务端/房主与客户端均需新自制 JAR；未安装新服务端时参赛者可能收不到计时数据，此时保留原 `--:--`。

自动检查覆盖连续加速、亮度范围、状态切换，使用真实 Mixin 引擎验证 HUD 绘制接入、普通文字回退，并核对 `setFuse` 除接收者查询外的指令不变、其余炸弹方法保持原样。此前音频与弹道检查继续执行。`build/c4-hud-preview.png` 为几何绘制的放大预览，不是游戏截图。

实际验收需分别从 CT、T、观战视角检查安装后的图标位置、不同 GUI 缩放下的可读性、临近爆炸的闪烁加速，以及拆除、爆炸和下一回合及时恢复。当前仅构建验证，未同步仓库 `mods`、PCL 或发布包。

## C4 距离伤害与滴滴声范围调整（构建版，2026-10-16）

滴滴声基础范围先由 96 格缩为 32 格，再按反馈增加至 40 格。C4 玩家伤害范围由 40 格扩大到 56 格，峰值倍率仍为 10，延长距离衰减曲线。素材响度、左右方向、安装成功全员播报、顶部 C4 脉冲、既有音频和弹道功能保留。按用户偏好，验证后默认备份并同步 PCL；仓库 `mods` 与发布包未更新。PCL 安装版本以备份目录的 `deployment.json` 校验记录为准。

原 C4 调用原版爆炸：原始伤害同时受距离和方块曝光系数影响，曝光接近零时近距离也可能只剩极低伤害。已确认代码路径和护甲/状态减伤入口；没有在真实世界记录到本次用户反馈的曝光、护甲和最终伤害数值，因此不把具体实战根因视为已证实。

新计算仅替换 C4 爆炸对服务端玩家的一次原生伤害调用，按炸点到玩家脚部坐标的三维距离 `d` 计算：`最大生命值 × 10 × (1 - d / 56)²`，56 格及以外为 0。方块曝光不参与此玩家伤害计算，隔墙也按相同距离曲线；其他爆炸与 C4 对非玩家实体的伤害仍使用原计算。原爆炸视觉、声音、击退、地图处理和计时流程保留。

距离 0/8/16/24/32/40/48 格的原始伤害约为最大生命值的 10/7.347/5.102/3.265/1.837/0.816/0.204 倍，随距离严格递减。8 格内按普通护甲最多 80% 减伤、再叠加 15% 重甲减伤的保守下界仍超过满血。伤害继续通过原 `Entity.hurt`，护甲、抗性、爆炸保护、吸收生命、创造/观战免疫以及伤害事件仍生效；特殊保护或伤害取消不属于普通护甲致命保证。不直接改生命值或强制死亡，不额外补打一轮爆炸伤害。

自动验证覆盖距离单调性、8 格内普通护甲余量、不同最大生命值、56 格边界、原 40 格边界之外仍有伤害、峰值倍率不变和双端 40 格声音范围；真实 Mixin 引擎核对 C4/服务端玩家条件、一次原生伤害调用、原爆炸其余调用顺序和其他方法保留。游戏验收需在现有场地分别以无甲/普通护甲，记录 4/8/16/24/32/40/48/56/64 格的生命值变化，并对比隔墙同距离、CT/T、创造/观战，以及手雷/RPG 等其他爆炸。不保存地图基准；自动检查不能替代完整模组联合运行的掉血与听感验收。

## 载具箱撬棍识别与死亡补发护甲（2026-10-16）

- Superb Warfare 0.8.9 的载具箱先按 `forge:tools/crowbar` 标签检查交互手里的物品。用户报告的换工具提示来自这一检查，说明交互已经进入箱子逻辑；代码未显示此检查按冒险模式排除原生撬棍。实战为何识别失败尚无运行时记录，不能把标签丢失或游戏模式视为已证实根因。
- `ContainerToolMixin` 保留原工具标签匹配；仅当撬棍标签未匹配时，补充识别注册的 `superbwarfare:crowbar` 原生物品。其他标签和自定义撬棍仍走原逻辑，箱子内容、展开空间、开箱过程、地图/游戏模式权限不改写。
- 原载具箱在展开空间不足等失败时返回 PASS，游戏可能继续尝试副手，导致副手的“换工具”提示覆盖主手的真实失败提示。因此仅当主手已经持有效撬棍、副手不是有效工具时，跳过该次副手检查，保留主手原提示。主手不是工具而副手是撬棍时仍可按原流程使用。此覆盖路径已由代码确认，本次实战是否由此引起仍需日志和游戏验证。
- 当服务端标签不匹配或跳过无关副手时，输出 `[vehicle] container tool=... player=... hand=... item=... mode=... pos=...`。`native-crowbar-fallback` 表示兜底识别生效，`rejected` 表示实际交互物品仍不匹配，`ignored-offhand` 表示保留主手结果而跳过了无关副手。日志保留交互手、实际物品、模式和位置，供下一次实战核对。
- FPSMatch 首次开局发装备会穿戴护甲，但 `givePlayerKits` 的死亡补发路径只把物品放进背包。自制模组在原死亡／换边补发及外观应用后，将背包中的护腿和靴子各移动一件到对应空装备槽，再沿用原背包同步。使用原物品的拆分接口保留 NBT，已有装备不替换；不持续强制穿戴玩家主动脱下的装备，不改头盔、胸甲或装备模板。

自动验证用真实 Mixin 引擎检查载具箱工具判断和副手提示保护接入，保留原开箱和空间检查调用；检查原标签支持、精确原生物品和交互日志。字节码检查护甲只处理 LEGS/FEET、空槽判断、每次转移一件且无复制调用，并确认同步在穿戴之后。未启动世界，这些检查不等于开箱和复活已通过游戏验收。

实战验收：CT/T 分别购买 12500 的 LAV-AD，在现有空旷场地放箱，主手持随商品发放的撬棍普通右键；确认箱子正常展开，空间不足时仍被原检查阻止。再测试空手/其他工具、潜行与副手交互，若仍失败，读取上述日志核对实际手持物品。两队死亡并进入下一回合、换边后检查裤子鞋子在装备栏、背包无重复、NBT 保留；已有装备不被替换。默认构建验证后备份并同步 PCL，保留原音频、弹道、C4 40 格滴滴声及 56 格伤害功能；不更新发布包或地图基准。

## 自己与他人统一曳光（2026-10-16）

`showOwnShots` 默认改为 true，本次部署同步把 PCL 已有配置的该项设为 true，保留其他参数。TaCZ 和 Superb Warfare 普通子弹按客户端实际观察到的位移生成同一套暖白短光迹，不读取原生曳光弹标记或枪包的曳光间隔；自己与其他射手的区别只保留在可选开关中。

客户端弹丸通过 `BulletTrails.Source` 提供支持状态和射手，增强记录与原生渲染替换共用同一套开关及归属判断。原生接管与实际绘制共用可见几何和预算选择，只对本帧选中有效光迹的弹丸取消 TaCZ 的 `renderTracerAmmo` 或 Superb Warfare `ProjectileEntityRenderer` 的原生弹丸光迹。尚未记录、超出范围、模块/分类关闭、自己增强关闭或爆炸弹药等不受支持的情况保留原生流程；关闭自制效果不修改 TaCZ 原配置。

保持 6 格短光迹、0.15 秒消退、近身强调、128 格范围、绘制预算和墙体深度/碰撞截断。没有改弹丸移动、同步、伤害或爆炸参数；没有用开火事件伪造未收到的弹丸，所以不能承诺所有网络/帧率条件下每发都可见。两名玩家都需使用新客户端自制模组及自己的增强配置，才能分别获得一致的显示策略。

自动检查验证两类弹丸共同接口、原 tick 调用保留、两处原生渲染接入、回退渲染的原调用保留，并继续执行弹道几何、原音频和比赛测试。未启动真实世界进行 GPU 渲染。重启后应双人测试自己/对方的单发和连续射击，检查第一/第三人称无双层曳光，墙体遮挡正常；关闭 enabled 或对应模组分类测试原生恢复，检查 RPG、炮弹继续用原效果。默认验证后备份并同步 PCL，不修改发布包。


## 曳光方格与首帧／接管时序修正（2026-10-16）

上一版每条光迹额外绘制一个无纹理、面向摄像机的头部四边形，自己的出膛轨迹也触发近身放大，可能出现用户照片中的方格。现已完全删除该头部四边形，使用头亮尾淡的细窄六面渐细光迹及窄光晕，避免单个平面在正面视角退化为零投影面积；自己的光迹不再使用近身擦弹裁段或宽度放大，并裁除摄像机周围 1 格球形区域内的部分。其他玩家的近身擦弹强调保留。

原实现将已经完成的位移重新从零长度插值，导致出生帧无光迹；同时曾记录过轨迹就持续压制原生渲染，即使当帧几何为空、过期或预算未选中也可能被压制。修正为直接在已观察到的位移末端生成最多 6 格短段并随时间消退，出生帧即有非零长度，不绘制未同步的未来位移。原生接管和自制绘制按相机、游戏时间、配置及记录版本共用同一份帧选择缓存；只有经过几何、距离、寿命和预算选择的真实光迹才接管对应弹丸，空帧保持原生回退。缓存随世界切换、退出和关闭清理，不再依赖弹丸的“曾记录”标志。

回归检查覆盖首帧非零长度、自己的摄像机区域排除、取消自身近身放大、穿过摄像机的线段、过期及退化轨迹；检查径向基向量正交、正面视角截面非零，字节码检查每个渐细侧面使用 4 个顶点调用、没有额外方形头部面，接管与绘制均使用相同的可见帧准备过程。继续验证原弹丸 tick、原生渲染回退、音频、商店及比赛功能。自动检查未启动世界，不能替代 Oculus/Embeddium/光影下的实际画面验收。

重启后在同一固定位置单发、连发与扫射，分别朝近墙和远处射击，检查屏幕中央方格消失、首帧和持续显示；双人从侧面、正面及擦身方向观察，确认没有重复曳光与穿墙。短距离完全处在摄像机排除区、未同步到客户端的弹丸或预算限制仍可能没有增强光迹，不通过枪声或开火事件伪造弹道。保留 0.15 秒消退、原弹速/伤害、RPG/炮弹原效果；默认验证后备份并同步 PCL。
