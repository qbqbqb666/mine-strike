"""Exercise personal goals and native objectives in an isolated Dust2 save."""
import math
import time
from check_actions import run, check
from check_decisions import wait_for


def spawn(name,x,z=66.5):
    run(f"host {x} 18 {z}")
    run("spawn "+name)


def start(side):
    run("enter")
    run("side "+side)


def roles(s,role):
    return [name for name,job in s["teamSeats"].items() if job.split()[0]==role]


def team_wait(label,test,timeout=15):
    try:
        return wait_for(label,test,timeout)
    except AssertionError as exc:
        raise AssertionError((label,run("state")["teamSeats"])) from exc


def held_by(name):
    run("select "+name)
    return any("MineStrikePracticeBomb" in it["tag"] for it in run("state")["bag"].values())


def t_roles():
    start("t")
    spawn("carrier",95.5)
    run("host 97 18 66.5")
    run("c4 take")
    spawn("one",99.5,67.5)
    spawn("two",98.5,66.5)
    run("host 93 18 66.5")
    run("team on")
    s=team_wait("carrier/escort/cover",lambda s:roles(s,"carrier")==["carrier"] and len(roles(s,"escort"))==len(roles(s,"cover"))==1)
    assert s["teamSeats"]["carrier"].startswith("carrier W")
    assert all("autonomous" in v for v in s["teamSeats"].values())
    run("select carrier")
    run("kill")
    s=team_wait("exactly one retriever",lambda s:len(roles(s,"recover"))==1)
    recover=roles(s,"recover")[0]
    survivor=next(n for n in ("one","two") if n!=recover)
    s=team_wait("recovery reuses dropped package",lambda s:roles(s,"carrier")==[recover] and roles(s,"escort")==[survivor])
    assert held_by(recover) and roles(s,"escort")==[survivor]
    s=team_wait("plant at B",lambda s:any(e.get("bomb") and e["x"]<99 for e in s["entities"]) and len(roles(s,"postplant"))==2,20)
    run("exit")
    check("T 按真实持包人分工、死亡后唯一回收、接包后恢复进点、B 测试点真实安装并守包")


def human_carrier():
    start("t")
    spawn("carrier",105.5)
    run("host 102.5 18 66.5")
    run("c4 take")
    spawn("far",109.5,74.5)
    run("host 104 18 66.5")
    run("team on A",0)
    run("team on")
    run("select carrier")
    run("kill")
    team_wait("recover in progress",lambda s:roles(s,"recover")==["far"])
    s=run("state")
    def package(s):
        return next((e for e in s["entities"] if "MineStrikePracticeBomb" in e.get("stack",{}).get("tag","")),None)
    # Keep the competing retriever on the far side during the human-first fixture.
    # The companion case above exercises the opposite arrival order.
    run("select far")
    limit=time.monotonic()+5
    while not s["hostBombs"] and time.monotonic()<limit:
        run("position 107.5 18 80.5")
        e=package(s)
        if e:run(f'host {e["x"]} 18 {e["z"]}')
        time.sleep(.08)
        s=run("state")
    team_wait("human took C4",lambda s:s["hostBombs"]==1 and roles(s,"escort")==["far"] and not roles(s,"recover"))
    run("team off")
    assert run("state")["teamSeats"]["far"]=="off"
    run("exit")
    check("真人取得唯一 C4 时撤销回收并自行护送，退出释放席位")


def ct_roles():
    start("ct")
    spawn("a",105.5)
    spawn("b",95.5)
    spawn("reserve",103.5,70.5)
    run("host 101.5 18 66.5")
    run("team on")
    s=team_wait("split CT",lambda s:len(roles(s,"anchor"))==2 and roles(s,"reserve")==["reserve"])
    initial={n:s["teamSeats"][n].split()[:3] for n in ("a","b")}
    run("host 150 18 66.5")
    run("side t")
    run("team intel B")
    time.sleep(.45)
    assert not roles(run("state"),"support")
    run("side ct")
    run("team intel B")
    s=team_wait("fresh intel",lambda s:roles(s,"support")==["reserve"])
    assert s["teamSeats"]["reserve"].startswith("support W") and initial=={n:s["teamSeats"][n].split()[:3] for n in ("a","b")}
    team_wait("intel expired",lambda s:roles(s,"reserve")==["reserve"])
    # Generate a real, personally observed contact and let the event reach the reserve.
    scout=run("select b")
    yaw=math.radians(scout["yaw"])
    run(f'host {scout["x"]-2*math.sin(yaw)} 18 {scout["z"]+2*math.cos(yaw)}')
    run("side t")
    team_wait("bot sighting triggers support",lambda s:roles(s,"support")==["reserve"])
    run("host 150 18 66.5")
    run("side ct")
    run("select a")
    run("kill")
    s=team_wait("replace A",lambda s:s["teamSeats"].get("reserve","").startswith("anchor S"))
    assert s["teamSeats"]["b"].split()[:3]==initial["b"]
    run("exit")
    check("CT 分守 A/B、预备队响应报点并在过期后归位、守点者阵亡后自主补位")


def retake():
    start("t")
    spawn("planter",95.5)
    run("host 92.5 18 66.5")
    run("team on")
    team_wait("initial carrier plants B",lambda s:any(e.get("bomb") and e["x"]<99 for e in s["entities"]))
    run("kill")
    run("side ct")
    spawn("ct1",96.5)
    spawn("ct2",105.5)
    run("host 99.5 18 66.5")
    s=team_wait("one defuser",lambda s:len(roles(s,"defuser"))==len(roles(s,"retake-cover"))==1 and any(e.get("progress",0)>0 for e in s["entities"]))
    first=roles(s,"defuser")[0]
    run("select "+first)
    run("kill")
    s=team_wait("replacement starts native progress",lambda s:len(roles(s,"defuser"))==1 and first not in roles(s,"defuser") and any(e.get("progress",0)>.04 for e in s["entities"]))
    # The native device grants an idle interaction to one player only.
    # Move the current bot out of range before the real player begins using it.
    run("select "+roles(s,"defuser")[0])
    run("position 109.5 18 66.5")
    run("host 95.5 18 66.5")
    time.sleep(.18)
    run("human-defuse")
    s=team_wait("human has defuse",lambda s:len(roles(s,"retake-cover"))==1 and not roles(s,"defuser"))
    team_wait("objective resolved",lambda s:len(roles(s,"hold"))==1 and any(e.get("bomb")=="DEFUSED" for e in s["entities"]),16)
    run("exit")
    check("B 点回防、拆包者阵亡后接替、真人接管原生读条时留一人掩护、拆成后清理任务")


def blocked_site():
    start("t")
    spawn("carrier",99.5)
    run("host 111.5 18 66.5")
    run("wall on 95 66")
    run("team on")
    team_wait("initial B",lambda s:s["teamSeats"]["carrier"].startswith("carrier W"))
    team_wait("B blocked, change to A",lambda s:s["teamSeats"]["carrier"].startswith("carrier S"),30)
    team_wait("real installation at alternate site",lambda s:any(e.get("bomb") and e["x"]>102 for e in s["entities"]),20)
    run("wall off 95 66")
    run("exit")
    check("B 目标确实不可达时，T 更换为 A 并实际装包")


def economy():
    start("ct")
    spawn("one",105.5)
    run("host 107.5 18 66.5")
    run("budget 12000")
    spawn("two",95.5)
    run("host 93.5 18 66.5")
    run("budget 12000")
    run("team on")
    team_wait("CT purchases",lambda s:s["money"]<12000 and {"38","39"}<=s["bag"].keys())
    run("select one")
    s=team_wait("other seat purchases",lambda s:s["money"]<12000 and {"38","39"}<=s["bag"].keys())
    balance=s["money"]
    time.sleep(.6)
    assert run("state")["money"]==balance
    run("team off")
    assert all(v=="off" for v in run("state")["teamSeats"].values())
    run("team on")
    team_wait("resume same epoch",lambda s:len(roles(s,"anchor"))==2)
    run("exit")
    start("ct")
    spawn("one",105.5)
    assert run("state")["teamSeats"]=={"one":"off"}
    run("exit")
    check("团队购买窗口触发真实个人交易、同房重新启用、退出重入清理个人目标")


def individual_money():
    start("ct")
    spawn("low",95.5)
    spawn("other",103.5,70.5)
    spawn("rich",105.5)
    run("test-wallet 0")
    run("host 108.5 18 66.5")
    rich=run("budget 8000")["id"]
    run("team on")
    s=team_wait("single rich seat",lambda st:any(b["id"]==rich and b["main"] and b["vest"] for b in st["actors"]),4)
    for b in s["actors"]:
        assert "autonomous" in b["role"]
        if b["id"]==rich:assert b["budget"] in ("auto","sniper") and 0<b["money"]<8000
        else:assert b["budget"]=="save" and not b["main"] and b["money"]==0
    run("exit")
    check("同队两人余额为零不影响第三人自行购买")

def constrained_buy():
    for money,spend in [(1000,True),(0,False)]:
        start("ct")
        spawn("one",105.5)
        run("host 107.5 18 66.5")
        run("removeguns")
        run("budget "+str(money))
        run("team on")
        run("team site B",0)
        team_wait("personal post",lambda s:s["teamSeats"]["one"].startswith("anchor "))
        if spend:
            s=team_wait("limited loadout",lambda s:s["money"]<money and "38" in s["bag"])
            guns=[item for item in s["bag"].values() if "ammo" in item]
            assert len(guns)==1 and "ammo" in s["bag"].get("1",{}) and s["money"]>=0
        else:
            time.sleep(.45)
            s=run("state")
            assert s["money"]==0 and all("ammo" not in x for x in s["bag"].values())
        run("exit")
    check("低预算下真实有限购买或存钱，CT 无法改写 T 目标")


if __name__=="__main__":
    retake()
    blocked_site()
    economy()
    individual_money()
    constrained_buy()
    t_roles()
    human_carrier()
    ct_roles()
