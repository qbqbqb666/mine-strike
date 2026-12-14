from check_actions import run, check
import time

def act(cmd="state"):
    return run("formal "+cmd)["formal"]

def wait(predicate,seconds=25):
    end=time.monotonic()+seconds
    while True:
        s=act()
        if predicate(s):return s
        if time.monotonic()>end:raise AssertionError(s)
        time.sleep(.15)

def attackers(s):return [b for b in s["bots"] if b.get("team")=="t"]
def bags(s):return sum(b["carried"] for b in attackers(s))
def roles(s):return [b["role"].split()[0] for b in attackers(s)]

act("lobby seat:8")
for side in ("ct","t","t","t"):act("lobby add:"+side)
act("lobby ready")
s=wait(lambda s:s["start"] and not s["busy"] and s["bodies"]==4,100)
assert bags(s)==1,s
s=act("stale")
assert bags(s)>1 and all(b["expired"] for b in attackers(s)),s
act("round")
s=wait(lambda s:not s["busy"] and s["bodies"]==4 and bags(s)==1)
assert all(not b["expired"] for b in attackers(s)),s
check("跨回合残留包清理、单一持包者和到期物品回收")
if s["wait"]:act("skip")
s=wait(lambda s:s["live"],40)
s=wait(lambda s:"carrier" in roles(s))
act("loose")
s=wait(lambda s:roles(s).count("recover")==1 and roles(s).count("recover-cover")==2,5)
check("掉包时一人回收，另外两人接应，无人继续转点")
s=wait(lambda s:bags(s)==1 and "carrier" in roles(s) and "recover" not in roles(s))
check("拾取延迟结束后恢复单人持包")
act("site")
s=wait(lambda s:s["planted"],18)
assert bags(s)==0,s
check("正式 Bot 通过原版接口下包，背包物品消耗")
s=act("stats t")
s=wait(lambda s:s.get("assist") and any(b.get("tabHeads")==1 for b in attackers(s)),6)
print("Stats",s,flush=True)
helper=next(b for b in attackers(s) if b["name"]==s["assist"])
killer=next(b for b in attackers(s) if b["heads"]==1)
assert helper["assists"]==helper["tabAssists"]==1 and helper!=killer,s
assert sum(b["tabAssists"] for b in attackers(s))==1 and killer["tabKills"]==killer["tabHeads"]==1,s
assert "yellow" in s["assistStyle"].lower(),s["assistStyle"]
check("正式击杀事件的助攻归属、黄色队友名、客户端本回合击杀与爆头同步")
act("score 7 5")
act("round")
s=wait(lambda s:not s["busy"] and s["bodies"]==4 and s["human"]=="t",45)
if s["wait"]:act("skip")
s=wait(lambda s:s["live"],40)
s=act("stats ct")
s=wait(lambda s:"blue" in s.get("assistStyle","").lower() and
       any(b["team"]=="ct" and b.get("tabAssists",0)>0 and b["name"]==s["assist"] for b in s["bots"]),7)
check("半场换边后原 T 队员以 CT 蓝色显示助攻，客户端记分正确")
act("lobby end")
run("formal done")
