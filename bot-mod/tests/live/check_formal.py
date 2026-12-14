from check_actions import run,check,room
from pathlib import Path
import time,shutil

def act(command="state"):
    return run("formal "+command)["formal"]

def wait(checker,seconds=100):
    end=time.monotonic()+seconds
    while True:
        s=act()
        if checker(s):return s
        if time.monotonic()>end: raise AssertionError(s)
        time.sleep(.35)

def lobby(arg):return act("lobby "+arg)
s=act()
print("Initial",s)
assert s["baseline"] and not s["panel"] and s["level"]=="normal"
lobby("seat:3")
lobby("seat:2")
lobby("seat:6")
s=lobby("seat:2")
assert s["human"]=="t"
for i in range(5):s=lobby("add:ct")
assert len(lobby("add:ct")["bots"])==5
assert lobby("seat:5")["human"]=="t"
s=lobby("add:t")
lobby("level:easy")
lobby("level:hard")
lobby("del:6:2")
lobby("add:ct")
s=lobby("del:6:2")
assert len(s["bots"])==6 and s["level"]=="hard"
assert all(b["styles"]>=4 and b["music"] for b in s["bots"])
outfits=[b["style"] for b in s["bots"]]
check("换位、两队增减、五席封顶、过期移除请求、随机外观与三档选择")
act("open")
s=wait(lambda s:s["panel"],12)
time.sleep(.7)
act("click matchTab")
time.sleep(.7)
act("click seats 4")
wait(lambda s:any(e["mine"] and e["index"]==4 for e in s["ui"]["seats"]),5)
act("click levels 0")
wait(lambda s:s["ui"]["difficulty"]=="easy",5)
act("click add 0")
s=wait(lambda s:len(s["ui"]["seats"])==8,5)
added=next(b for b in s["bots"] if b["name"]=="BOT 8")
act("click remove "+str(added["index"]))
wait(lambda s:len(s["ui"]["seats"])==7,5)
act("click levels 2")
wait(lambda s:s["ui"]["difficulty"]=="hard",5)
time.sleep(.5)
s=act("shot")
time.sleep(1)
shot=room.parent/"screenshots/lobby.png"
if shot.is_file():shutil.copyfile(shot,Path(__file__).resolve().parents[2]/"build/official-lobby.png")
assert len(s["ui"]["seats"])==7 and s["ui"]["difficulty"]=="hard" and s["ui"]["total"]==1,s
check("首次不弹窗，F6 打开，比赛页换座、添加、移除及切换难度的点击事件和网络同步")
act("click readyButton")
s=wait(lambda s:s["busy"] or s["start"],6)
act("close")
print("Starting",s["busy"])
s=wait(lambda s:s["start"] and not s["busy"])
print("Round1",s)
assert s["online"]==1 and s["ct"]==5 and s["t"]==2 and s["bodies"]==6
assert all(b["level"]=="HARD" and b["agent"] and b["alive"] and b["items"] for b in s["bots"])
assert lobby("level:easy")["level"]=="hard" and len(lobby("add:t")["bots"])==6
check("真人一票开赛、原生名册、发装和锁定")
time.sleep(3)
s=act()
assert s["faces"]==s["profiles"]==6,s
assert all(b["track"] and b["skins"]>0 for b in s["bots"]),s
check("装备实际外观与抽选项匹配，原版 MVP 音乐查询可用")
print("Economy",[(b["money"],b["items"],b["ai"]) for b in s["bots"]])
if s["wait"]:act("skip")
s=wait(lambda s:s["live"])
time.sleep(3)
s=act()
print("Playing",s)
assert all(b["ai"].startswith("on ") for b in s["bots"]),s
assert any(b["money"]<800 for b in s["bots"]),s
act("kill ct")
s=wait(lambda s:s["score"]==1)
print("Victory",s)
assert all(b["deaths"]==1 and not b["alive"] and b["money"]>800 for b in s["bots"] if b["team"]=="ct"),s
check("原版阵亡与小局胜负")
if s["winner"]:act("skip")
s=wait(lambda s:s["busy"])
assert not s["bodies"],s
s=wait(lambda s:not s["busy"] and s["bodies"]==6)
print("Restored",s)
assert all(b["alive"] and b["hp"]>0 for b in s["bots"]),s
check("过渡、地图恢复、死亡重生")
act("score 7 5")
s=act("round")
assert s["busy"] and not s["bodies"],s
s=wait(lambda s:not s["busy"] and s["bodies"]==6)
print("Switch",s)
assert s["human"]=="ct" and s["t"]==5 and s["ct"]==2
assert all(b["agent"] and b["team"]==("ct" if b["index"]<5 else "t") for b in s["bots"])
assert outfits==[b["style"] for b in s["bots"]]
check("半场只传真人，按正式比分切换阵营与探员，外观保留")
s=lobby("end")
assert not s["start"] and not s["bodies"] and all("team" not in b for b in s["bots"])
assert s["level"]=="hard" and outfits==[b["style"] for b in s["bots"]]
wait(lambda s:s["profiles"]==0,6)
check("真人一票结束，回收所有场内对象，席位难度保持")
lobby("seat:2")
for i in range(3):lobby("add:t")
lobby("level:normal")
lobby("ready")
s=wait(lambda s:s["start"] and s["profiles"]==s["faces"]==9,60)
assert s["t"]==s["ct"]==5 and s["bodies"]==9 and all(b["level"]=="NORMAL" for b in s["bots"]),s
check("同一大厅二次开赛，满员 5v5，九名 Bot 的客户端头像均与探员一致")
s=wait(lambda s:s["live"],45)
end=time.monotonic()+110
while time.monotonic()<end:
    s=act()
    if not s["start"] or s["score"] or sum(b.get("kills",0) for b in s["bots"])>=2:break
    time.sleep(1)
print("Natural",s)
assert s["damage"]>0 and any(b.get("kills",0)>0 for b in s["bots"]),s
check("自然交战产生有效伤害与原版击杀统计")
if s["busy"]:s=wait(lambda s:not s["busy"])
if s["start"]:
    act("score 13 5")
    s=wait(lambda s:not s["start"],20)
    check("原版到达胜利比分后自动结束比赛")
s=wait(lambda s:not s["profiles"] and not s["bodies"],6)
for b in s["bots"]:lobby("del:%d:%s"%(b["index"],b["name"].split()[-1]))
lobby("seat:8")
lobby("ready")
s=wait(lambda s:s["start"] and not s["busy"])
assert s["ct"]==1 and s["t"]==0 and not s["bodies"] and not s["profiles"] and not s["bots"],s
assert not lobby("end")["start"]
check("移除全部人机后，纯真人准备、单边开赛和结束正常")
run("formal done")
