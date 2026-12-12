# Mine-Strike 人机对战（测试阶段）0.1.0

MC 1.20.1、Forge 47.4.0、Java17；依赖本包现有 minestrike_skins 0.1.0、TaCZ、FPSMatch/BlockOffensive、ModernUI和护甲模组。客户端与房主/服务端须安装同版新JAR。测试网络协议 2。第一阶段动作由 minestrike_bots 提供，依赖本 PCL 实例现有的 minestrike_skins。

## 进入与操作

1. 完整退出、重启PCL游戏，进入 **Dust2** 存档。
2. F6顶部第三入口“人机对战（测试阶段）”。正式比赛未开始、地图恢复空闲时可进入。
3. 沿用已选阵营，未选默认CT，传送 `[105.5,18,66.5]`。M打开现有比赛选边页，商店使用 BlockOffensive 的购买键（默认 B）。
4. 手持TaCZ枪，`/csbot add` 在当前位置生成同队bot；它复制当前枪的型号、皮肤与配件，按Dust2同款商品的有限总弹量初始化，穿戴本队初始护甲，移动/射击默认关闭。
5. 走开几步、对准20格内无遮挡的本人bot，`/csbot move` 切换移动，`/csbot shoot` 切换射击。再次执行关闭，两项独立。
6. M切到敌方，bot保持生成时阵营。启用shoot的bot只射击同测试模式中可见的敌方玩家/bot；未开move时原地瞄准，不自动追击。子弹打空正常换弹/拉栓，总弹量耗尽停止射击。
7. `/csbot status` 查看被瞄准bot的状态；`/csbot clear` 清理本人bot。首版每人最多16个。
8. F6第三入口退出，也可 `/csbot exit`。退出时回收本人 bot 和关联投射物，并恢复进入前背包、位置、模式、生命及饥饿状态。同房间参赛者可按游戏规则拾取测试掉落物，最后一名玩家退出时统一清理房间掉落物。正式阵营名册不被测试换队修改。

`/csbot enter` 为菜单不可用时的诊断入口。未持TaCZ、枪包缺失或Dust2找不到对应弹量时不生成bot，给出提示。查弹量优先当前阵营商店，其次另一阵营，支持现有皮肤枪别名。

## 第一阶段动作

进入测试房间后，对准本人生成的 bot，使用 `/csbot act <动作>`。每只 bot 有独立的服务端玩家对象、原游戏背包和商店记录。移动、碰撞、受伤、渲染由场内 bot 实体承担。切枪和交易沿用同一份物品数据。用 `/csbot status` 查看状态，`/csbot actions` 查看动作入口。

| 动作组 | `/csbot act` 后的参数 |
|---|---|
| 观察与朝向 | `face 偏航角 俯仰角`、`look 目标`、`track 目标`、`untrack`。目标可填 `me` 或 `near` 列出的实体 ID。 |
| 移动与姿态 | `walk 横向 前后 tick数`，两个方向取 -1、0、1，横向正数向左，前后正数向前。支持斜移、`stop`、`crouch`、`stand`、`jump`、`goto S`。测试点有 W、S、E、L1、L2、P1、P2、G。 |
| 切换与枪械 | `slot 0～8` 或 `slot primary/secondary/knife/grenade/c4`。用 `aim`、`unaim`、`fire once/on/off`、`reload`、`bolt` 操作 TaCZ 常规枪械。先用 `track` 可指定射击目标。 |
| 近战 | `slot knife`，然后 `knife left/right 目标`。攻击使用本阵营刀具的原生距离、动作延迟和冷却。 |
| 投掷物 | `slot grenade` 或指定槽，`prime X Y Z` 对准房间内测试点，`throw weak/medium/strong` 掷出，出手前可用 `cancel` 或切槽中断。 |
| 装备与库存 | `bag` 查背包，`equip 背包槽号` 穿戴护甲，`near` 查周围物品 ID，`drop` 丢手中物品，`pickup ID` 拾取，`replace ID` 主动替换同类比赛掉落物。 |
| 指定购买与退款 | `budget 5000` 设置该 bot 的测试余额，`stock RIFLE` 查本阵营的商品编号和价格，`buy RIFLE 1` 购买，`refund RIFLE 1` 退款。分类沿用商店的 EQUIPMENT、PISTOL、MID_RANK、RIFLE、THROWABLE、MYSTERY，编号从 0 开始。 |
| C4 携带与转移 | T 用 `c4 take` 领取本房间唯一的包。可切枪带包移动，`slot c4` 后 `drop` 可交给同房间的 T 真人或 bot。阵亡时会掉包。 |
| C4 安装与拆除 | T 在测试点 S 或 W 附近落地后 `slot c4`、`c4 plant`。CT 靠近安装物后 `c4 defuse`。`c4 cancel` 中断交互。安装耗时读取 C4 物品，拆除进度和拆包钳加速由 BlockOffensive 的 C4 实体处理。测试包到期时从房间移除。 |

例如，依次执行 `/csbot act budget 5000`、`/csbot act stock PISTOL`、`/csbot act buy PISTOL 1`、`/csbot act bag`，可以检查指定购买的余额和实际入包物品。

## 第二阶段个人 AI

在 Dust2 人机测试房间生成 bot，对准本人 bot 执行以下指令。每只新 bot 默认手动控制。开启个人 AI 后，持包 T 会去 S 安装；其余成员默认持枪警戒。单只 CT 看见已安装的装置时可尝试拆除。测试房间的个人任务可以由房主注入。

```text
/csbot act ai on
/csbot act ai order 1 move E rush
/csbot act ai order 2 move S quiet
/csbot act ai status
/csbot act ai reports
/csbot act ai off
```

- `ai order <版本> <任务> <测试点> [normal/rush/quiet] [有效tick]` 下达或更换任务。每只 bot 的版本递增，`ai cancel <新版本>` 撤单。点名沿用 W、S、E、L1、L2、P1、P2、G，默认安装点为 S；队伍可指定 W。`move/guard/escort` 为移动、守位、护送；`recover/handoff/plant/defuse` 为取包、交接、安装、拆除。交接要求有已就位的接收者。
- `entry/cross/clear/deny/feint` 表示进点、穿越、清点、封路、佯动。AI 按目的选闪光、烟雾、高爆、阵营燃烧道具或诱饵。测试时可以先用第一阶段的购买指令备货。进点或交接用 `ai ready <任务版本>` 通知队友已就位；高爆需要近期情报。出手前会复查测试点、视线、队友挡线与影响区。
- `ai intel E [情报年龄tick]` 注入队友目击。`ai objective held S` 表示队友已取得 C4，支持 dropped、held、planted、defused。`ai utility smokegrenade@E` 表示该点已有同类效果。服务端个人收件口按测试房间、阵营、接收席位、消息 ID、时限和版本筛选输入。
- 测试余额由房主用 `/csbot act budget 5000` 设置，再开启 AI，用 `/csbot act ai budget auto 1000 200` 开放 200 tick 的个人购买窗口并保留 1000。auto、limited、save 分别表示按缺件购买、有限购买和存钱。交易沿用本阵营原商店。AI 仅读取自己的实际余额。
- `ai status` 显示当前行为和任务版本。`ai reports [上次序号]` 查看最近 64 条内的新上报，含观察时刻、事件序号、任务版本和结果。服务端也会发布个人上报事件，供后续队伍调度订阅。
- 主动执行手动动作、`/csbot move` 或 `/csbot shoot` 会交还控制权；查背包、商店、附近实体和状态可在 AI 运行时使用。死亡、退出和清房终止个人任务。再次启用用 `ai on`。

## 第三阶段队伍调度

在 Dust2 人机测试房间生成 bot 后输入 `/csbot team on`。每名测试者可以将自己已生成及之后生成的 bot 加入同一房间的调度。T、CT 分别接收本队情报，房间当前唯一的 C4 由真实物品和装置决定。首次进攻时，如果场上尚未发包，会给一只已加入的 T 发放测试包。

| 指令 | 用途 |
|---|---|
| `/csbot team on` | 加入调度。T 默认比较两个测试点的总步行距离并选定一个。 |
| `/csbot team on B`、`/csbot team site A` | T 指定或更换进攻目标。A 对应 S，B 对应 W，两处都支持真实装拆。 |
| `/csbot team intel B` | 用当前阵营身份上报测试点敌情。bot 自己的目击也会传给本队。情报有效期为 60 tick。 |
| `/csbot team buy` | 为当前阵营再开一次 200 tick 的测试购买窗口。按本队实际余额、已有装备及商店价格确定完整购买、有限购买或存钱。 |
| `/csbot team status` | 查看本队当前方案、购买方针、bot 编号、角色、任务版本和最近改派原因。 |
| `/csbot team off` | 撤出自己名下的 bot。对某只 bot 使用手动动作也可以单独接管它，再次 team on 可让它归队。 |

T 有持包者、护送者和掩护者。掉包时只指定一人回收，真人先取得包就改为护送。安装路线确认受阻时尝试另一测试点，安装完成后转为守包。CT 优先分守两个点，有预备队时只派一人响应有效报点；确认安装后安排一人拆包、其余掩护。当前负责人阵亡或任务失败时重新选择；真人开始拆包后由 bot 掩护。房间日志中的 `[bot-team]` 记录每次改派，包含服务端 tick、阵营、bot 编号和任务版本。

## 首版规则

- 独立测试房间使用自己的 C4 和交易记录。测试期间阻止正式比赛开赛。
- 真人能被敌方命中，有原受击反馈，但不扣生命、不死亡；bot正常受伤死亡。同队不伤害，测试之外的玩家不作为bot目标。
- 沿用正式人物视觉和碰撞尺寸，复用六部位代理判定及Dust2生命/部位/护甲配置。当前生命20，头4、躯干1、四肢0.7；复杂动画仍是代理判定。
- bot使用本阵营**初始**护甲，不自动购买头盔/胸甲。换队重发真人本队初始护甲，保留当前枪和弹药。
- 显示原 CSGameHud 的血量、护甲、弹药、侧面武器栏和阵营存活人数。当前槽、上次武器键、人物移动、开镜及换弹沿用现有操作。原 HUD 时钟在测试中显示 ∞。
- B 打开正式六分类购买页。每位测试玩家按 Dust2 的 T / CT 商品模板分别建立临时 FPSMShop，价格为零，沿用原始物品、购买限制、套餐、退款、发放和槽位排序。M 换队刷新界面、商品、敌我识别和雷达，已生成的人机仍留在原队。
- 退出或断线时撤销临时商店、客户端比赛数据和回合物品标记。正式队伍名册和玩家的正式购买记录独立保留。购买不开放地形改写和容器交互。
- 测试状态不能放置/破坏方块或使用方块容器；爆炸不破坏地形。原地图和已保存基准不改写/重存。
- bot不进入区块持久化。进入前先原子落盘快照，正常退出保存恢复后的玩家数据再删除快照；异常断线/崩溃后下次登录恢复，失败时保留快照，可再次执行exit。

## 局部导航

范围为方块列X=94～111、Z=64～84，脚底Y=18。W `[95.5,18,66.5]`、S `[105.5,18,66.5]`、E `[109.5,18,66.5]`；左L1/L2 `[103.5,18,70.5]`/`[103.5,18,74.5]`，右P1/P2 `[109.5,18,70.5]`/`[109.5,18,74.5]`，汇合G `[107.5,18,80.5]`。

从小型双向通路图随机选下一个节点目标，用图搜索选择分支，Minecraft PathNavigation计算每段实际路径。路径越界或不可达、约3秒未明显前进时暂停并重选，暂时避开失败连接；约10秒后允许重新尝试。没有传送脱困。超出区域的bot保持原地并提示状态，不宣称已经覆盖全图。

## 构建与验证

```sh
python3 bot-mod/verify.py --libraries "/Users/qbqb/Library/Application Support/minecraft/libraries"
python3 skin-mod/verify.py --libraries "/Users/qbqb/Library/Application Support/minecraft/libraries"
```

产物 `bot-mod/build/libs/mine-strike-bots-0.1.0.jar`。验证包括Java17编译、路径图分支/无路、快照NBT往返、真实Mixin客户端/服务端转换与现有扩展叠加。自动检查包括测试阵营名册、商店页面、输入和正式客户端/服务端接口的联合转换。自动检查不能证明游戏内模型、枪械脚本、命中反馈和导航手感，须完整重启实测。

本阶段在测试房间执行个人购买决策；团队经济方针由下一阶段调度器提供。

在本机 PCL 实例目录执行 `python3 bot-mod/tests/live/run.py` 可复跑房间验收。脚本使用独立的 Dust2 临时副本和离线测试身份，依次执行原指令并检查背包、耗弹、扣款、目标实体和安装物的真实状态。
