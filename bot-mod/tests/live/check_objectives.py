"""Objective transitions and interrupted navigation in the isolated practice save."""
import time
from check_actions import run, check
from check_decisions import ai, new, wait_for, held


def planted(s):
    return any(e.get("bomb") for e in s["entities"])


def setup_device(kit=False):
    new()
    run("c4 take")
    ai("on")
    wait_for("planted",planted)
    run("position 150 18 66.5")
    run("host 105.5 18 66.5")
    run("side ct")
    run("spawn ct")
    run("host 102.5 18 66.5")
    if kit:
        run("budget 3000")
        run("buy EQUIPMENT 3")
    ai("on")
    ai("order 1 defuse S")
    active=wait_for("native defuse progress",lambda s:any(e.get("progress",0)>.08 for e in s["entities"]))
    assert next(e["required"] for e in active["entities"] if e.get("progress",0)>0)==(100 if kit else 200)
    return active


def objectives():
    new()
    run("c4 take")
    ai("on")
    wait_for("plant",lambda s:s["decision"].startswith("on plant "))
    run("injure")
    wait_for("interrupted",lambda s:s["decision"].startswith("on evade ") and "ammo" in held(s))
    wait_for("resume and complete",planted)
    check("07 运包者安装中受击，切枪避让后恢复并真实安装")
    run("exit")

    new()
    run("c4 take")
    run("host 102.5 18 66.5")
    run("slot c4")
    run("face 90 65")
    run("drop")
    time.sleep(.8)
    s=run("state")
    if not s["hostBombs"]:
        drop=next(e for e in s["entities"] if "MineStrikePracticeBomb" in e.get("stack",{}).get("tag",""))
        run(f'host {drop["x"]} 18 {drop["z"]}')
    wait_for("human owns package",lambda s:s["hostBombs"]==1)
    run("focus")
    ai("on")
    ai("order 1 recover S")
    wait_for("release recovery role",lambda s:"ally carries" in s["decision"] and s["hostBombs"]==1)
    run("exit")
    check("07 真人先接到唯一 C4 后撤销 bot 回收任务")

    new()
    run("c4 take")
    ai("on")
    ai("order 1 handoff S")
    ai("ready 1")
    def dropped(s):
        return next((e for e in s["entities"] if "MineStrikePracticeBomb" in e.get("stack",{}).get("tag","")),None)
    transfer=wait_for("bot drops for ready T",lambda s:s["hostBombs"]==1 or dropped(s))
    if not transfer["hostBombs"]:
        # Let the thrown item reach the floor before positioning the human receiver.
        time.sleep(1)
        transfer=run("state")
        if not transfer["hostBombs"]:
            e=dropped(transfer)
            run(f'host {e["x"]} 18 {e["z"]}')
    wait_for("actual handoff",lambda s:s["hostBombs"]==1 and "ally received" in s["decision"])
    run("focus")
    ai("order 2 recover S")
    run("hostdrop")
    run("host 101.5 18 66.5")
    # Issue a fresh assignment if the bot observed ownership before the drop occurred.
    ai("order 3 recover S")
    wait_for("autonomous pickup",lambda s:s["hostBombs"]==0 and any("MineStrikePracticeBomb" in i["tag"] for i in s["bag"].values()))
    run("exit")
    check("07 就位后主动交包、真实持有人确认、重新拾回同一个包")

    setup_device()
    run("injure")
    wait_for("can restart",lambda s:s["decision"].startswith("on evade ") and any(e.get("progress")==0 for e in s["entities"]))
    wait_for("restart",lambda s:any(e.get("progress",0)>.30 for e in s["entities"]))
    run("fuse 155")
    run("injure")
    wait_for("last chance",lambda s:any(e.get("bomb")=="DEFUSED" for e in s["entities"]),12)
    run("exit")
    setup_device(True)
    run("fuse 8")
    wait_for("not enough time",lambda s:"deadline" in s["decision"])
    run("exit")
    check("08 充足时间遇险中断，临界坚持至拆成，持钳而时间仍不足时结束")

    new()
    ai("on")
    run("wall on 109 66")
    ai("order 1 move E")
    wait_for("blocked",lambda s:"blocked" in s["decision"],30)
    ai("cancel 2")
    ai("order 1 move E",0)
    run("wall off 109 66")
    ai("order 3 move E")
    wait_for("fresh route",lambda s:"arrived E" in s["decision"],15)
    run("exit")
    check("09 真实阻塞、有限重试、旧任务拒收、解除阻塞后新任务到达")

    new()
    run("c4 take")
    ai("on")
    wait_for("plant",lambda s:s["decision"].startswith("on plant "))
    run("kill")
    time.sleep(1)
    s=run("state")
    assert not planted(s) and len([e for e in s["entities"] if "MineStrikePracticeBomb" in e.get("stack",{}).get("tag","")])==1
    run("exit")
    check("10 正在安装时阵亡取消读条，只掉落一份 C4")


if __name__=="__main__":
    objectives()
