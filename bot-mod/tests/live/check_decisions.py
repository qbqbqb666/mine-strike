"""Observe autonomous decisions in a fresh instance of the Dust2 practice session."""
from check_actions import run, check
import time


def wait_for(label, predicate, timeout=12):
    limit = time.monotonic() + timeout
    while time.monotonic() < limit:
        state = run("state")
        if predicate(state):
            return state
        time.sleep(.08)
    raise AssertionError((label, state.get("decision"), state.get("x"), state.get("z"), state.get("bag")))


def held(s):
    return s["bag"].get(str(s["held"]), {})


def new(side="t", name="solo"):
    run("enter")
    run("side " + side)
    run("host 105.5 18 66.5")
    run("spawn " + name)
    run("host 102.5 18 66.5")
    time.sleep(.25)


def ai(line, expect=1):
    return run("ai " + line, expect)


def has_item(s, name):
    return any(x["item"] == name for x in s["bag"].values())


def decisions():
    new()
    run("position 95.5 18 66.5")
    ai("on")
    ai("order 1 move E rush")
    wait_for("safe rush knife", lambda s: "knife" in held(s).get("tag", ""))
    wait_for("switch before boundary", lambda s: "ammo" in held(s) and s["x"] < 109.4)
    wait_for("arrived", lambda s: s["decision"].startswith("on guard ") and s["x"] > 108)
    run("focus")
    ai("order 2 move S quiet")
    wait_for("quiet section", lambda s: s["crouching"])
    wait_for("stance restored", lambda s: not s["crouching"] and s["x"] < 107)
    check("01 安全路段切刀、边界前切枪、短段蹲下和到达后起身")

    run("focus")
    run("slot knife")
    run("face 90 0")
    run("host 102.5 18 66.5")
    run("side ct")
    ai("on")
    wait_for("surprise", lambda s: "engage" in s["decision"] and "ammo" in held(s))
    before = run("state")
    wait_for("native shot", lambda s: held(s).get("ammo", 999) < held(before)["ammo"])
    run("host 150 18 66.5")
    wait_for("lost", lambda s: not s["shooting"] and not s["decision"].startswith("on engage "))
    check("02–04 持刀遭遇敌人、切枪实弹与目标离开后停火")
    run("exit")

    new()
    run("budget 15000")
    ai("on")
    ai("budget auto 1000 400")
    s = wait_for("buy vest and helmet", lambda s: s["money"] < 15000 and {"38","39"} <= s["bag"].keys())
    balance = s["money"]
    time.sleep(.6)
    assert run("state")["money"] == balance
    ai("budget save 12000 100")
    time.sleep(.3)
    assert run("state")["money"] >= balance
    check("05 购买窗口自动补甲、保留余额、重复 tick 不重复扣款")
    run("exit")

    for side, cases in [
        ("t", [(0,"entry","flashbang"),(1,"clear","hegrenade"),(2,"cross","smokegrenade"),(3,"deny","molotov"),(4,"feint","decoy")]),
        ("ct", [(3,"deny","incendiary")]),
    ]:
        for version, (index,goal,item) in enumerate(cases, 1):
            new(side)
            run("position 95.5 18 66.5")
            run("host 93 18 66.5")
            run("budget 30000")
            run("buy THROWABLE " + str(index))
            ai("on")
            ai(f"order {version} {goal} E")
            if goal in ("entry", "clear"):
                wait_for("hold", lambda s: "hold-utility" in s["decision"] and has_item(s,item))
                if goal=="entry":ai(f"ready {version}")
                else:
                    ai("intel E 70",0)
                    ai("intel E")
            wait_for("native throw "+item,lambda s: not has_item(s,item) and "ammo" in held(s))
            run("exit")
    check("06 六种道具按目标和时机，经原物品消耗后切回枪")

    new()
    run("c4 take")
    run("position 103.5 18 70.5")
    ai("on")
    wait_for("T autonomous planting",lambda s:any(e.get("bomb") for e in s["entities"]))
    run("side ct")
    run("host 105.5 18 66.5")
    run("spawn defuser")
    run("host 102.5 18 66.5")
    run("select solo")
    run("position 150 18 66.5")
    run("select defuser")
    ai("on")
    ai("order 1 defuse S")
    wait_for("CT starts",lambda s:"defuse" in s["decision"])
    wait_for("CT completes",lambda s:any(e.get("bomb")=="DEFUSED" for e in s["entities"]),18)
    check("07、08、11 单只 T 自主运包安装，另一席 CT 按授权完成原生拆除")
    run("focus")
    ai("order 2 move G quiet")
    ai("cancel 3")
    ai("order 2 move W",0)
    ai("intel E 70",0)
    s=run("state")
    time.sleep(.6)
    assert abs(run("state")["x"]-s["x"])<.35
    run("face 0 0")
    assert run("state")["decision"].startswith("off")
    run("exit")
    new()
    assert run("state")["decision"].startswith("off")
    check("09–10 旧任务与情报拒收、撤单停止、手动接管、重入清理")
    run("exit")


if __name__=="__main__":
    decisions()
