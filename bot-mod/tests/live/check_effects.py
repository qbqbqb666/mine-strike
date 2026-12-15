"""Compare native effects on a player and a bot in a disposable formal match."""
import time
from check_actions import run,check

def act(cmd="state"):
    return run("formal "+cmd)["formal"]

def hp(s):
    return s["humanHp"],next(b["hp"] for b in s["bots"] if b.get("team")=="ct")

def wait(test,seconds):
    timeout=time.monotonic()+seconds
    while time.monotonic()<timeout:
        s=act()
        if test(s):return s
        time.sleep(.08)
    raise AssertionError((s["start"],s["live"],s["humanHp"],[(b.get("team"),b.get("hp")) for b in s["bots"]]))

act("lobby seat:8")
for side in ("ct","t","t"):act("lobby add:"+side)
act("lobby ready")
wait(lambda s:s["start"] and not s["busy"] and s["bodies"]==3,100)
for kind in ("he","fire","molotov","c4"):
    if act()["wait"]:act("skip")
    wait(lambda s:s["live"],40)
    s=act("effect "+kind)
    maximum=s["humanMax"]
    if kind!="c4":s=wait(lambda st:max(hp(st))<maximum,5)
    a,b=hp(s)
    print(kind,"player",a,"bot",b,"max",maximum,flush=True)
    assert max(a,b)<maximum and abs(a-b)<.01,(kind,a,b)
    check(kind+" 正式比赛同条件真人与 Bot 扣血一致")
    if kind!="c4":
        act("round")
        wait(lambda s:not s["busy"] and s["bodies"]==3 and min(hp(s))>=maximum,40)
act("lobby end")
run("formal done")
