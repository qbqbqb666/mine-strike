"""Drive the isolated ActionRoomCheck Forge client after it joins the copied Dust2 save."""
import json, os, sys, time
from pathlib import Path

room = Path(sys.argv[1]).resolve() / "requests"
def run(cmd, expect=1):
    key=str(time.monotonic_ns())
    deadline=time.monotonic()+(100 if room.is_dir() else 210)
    while not room.is_dir():
        if time.monotonic()>deadline: raise TimeoutError("World did not start")
        time.sleep(.1)
    tmp=room/"request.tmp"
    tmp.write_text(key+"\n"+cmd)
    os.replace(tmp,room/"request")
    reply=room/("reply-"+key)
    while not reply.is_file():
        if time.monotonic()>deadline: raise TimeoutError(cmd)
        time.sleep(.025)
    result=json.loads(reply.read_text())
    if result.get("error") or result.get("result")!=expect: raise AssertionError((cmd,result))
    return result["state"]
def slot(state, match):
    return next(int(i) for i,s in state["bag"].items() if match(s))
def check(msg): print("PASS",msg,flush=True)
def route():
    run("enter");run("side t");run("host 105.5 18 66.5")
    t=run("spawn T"); seat=t["actor"];gun_slot=t["held"]; gun=t["bag"][str(gun_slot)]
    assert "ammo" in gun
    run("host 102.5 18 66.5"); time.sleep(.4)
    run("face 90 0");s=run("track me");run("untrack");assert s["actor"]==seat
    check("独立玩家身份、原生枪械、指定目标追踪")
    run("face 0 0");start=run("state");run("walk 1 0 6");time.sleep(.5);end=run("state")
    assert abs(end["x"]-start["x"])>.12,(start["x"],end["x"])
    run("crouch");c=run("state");assert c["crouching"] and c["height"]<start["height"];run("stand");run("jump");time.sleep(.12)
    assert run("state")["y"]>18.05
    time.sleep(.6);run("goto S");time.sleep(1);run("stop")
    check("横移、蹲起、跳跃、指定测试点与停步")
    run("position 106.5 18 66.5");run("host 100.5 18 66.5");time.sleep(.3)
    run("face 90 0");start=run("state");run("walk 0 1 8");time.sleep(.6);end=run("state")
    body=end["botWalked"]
    run("position 109.5 18 66.5");run("host 106.5 18 66.5");time.sleep(.3);run("walkclient 8");time.sleep(.8)
    human=run("state")["walked"];print("同枪平地前进 8 tick 位移",round(body,3),round(human,3),flush=True)
    assert human>0 and abs(body-human)<.035,(body,human)
    run("position 105.5 18 66.5");run("host 102.5 18 66.5");time.sleep(.25)
    run("budget 0");run("buy PISTOL 1",0);run("budget 5000")
    buy=run("buy PISTOL 1");assert buy["money"]<5000
    refund=run("refund PISTOL 1");assert refund["money"]==5000
    run("refund PISTOL 1",0)
    run("budget 15000");bundle=run("buy MYSTERY 0");assert bundle["money"]==2500
    assert any(x["item"]=="crowbar" for x in bundle["bag"].values())
    assert run("refund MYSTERY 0")["money"]==15000
    armor=run("buy EQUIPMENT 0");armor_slot=slot(armor,lambda x:x["item"]=="atf_vest_chestplate")
    if armor_slot<36:run("equip "+str(armor_slot))
    assert run("state")["bag"]["38"]["item"]=="atf_vest_chestplate"
    check("原商店实际扣款、退款、余额不足与重复退款，以及购买后穿戴胸甲")
    s=run("bag");knife=slot(s,lambda x:"ct_knife" in x["tag"] or "t_knife" in x["tag"])
    run("side ct");run("slot "+str(knife));time.sleep(1);run("knife left me")
    run("slot "+str(gun_slot));time.sleep(1)
    run("aim");run("track me");before=run("state")["bag"][str(gun_slot)]
    run("fire once");time.sleep(1.4);after=run("state")["bag"][str(gun_slot)]
    assert before["ammo"]+before["barrel"]>after["ammo"]+after["barrel"],(before,after)
    run("fire on");time.sleep(.7);run("fire off")
    burst=run("state")["bag"][str(gun_slot)];assert after["ammo"]-burst["ammo"]>=2
    run("unaim");run("reload");time.sleep(3.9);s=run("state");actual=s["bag"][str(gun_slot)]
    assert actual["reserve"]<after["reserve"]
    check("近战动作、指定敌人单发、停止、真实耗弹与换弹")
    s=run("drop");time.sleep(1);s=run("state")
    item=next(d for d in s["entities"] if d.get("stack",{}).get("ammo")==actual["ammo"] and d["stack"].get("reserve")==actual["reserve"])
    run("host "+str(item["x"]+.6)+" 18 "+str(item["z"]));time.sleep(.2)
    st=run("state")
    if any(d["id"]==item["id"] for d in st["entities"]):st=run("hostgrab "+str(item["id"]))
    assert any(g.get("tag")==actual["tag"] for g in st["hostGuns"])
    run("hostgun");time.sleep(1.5);run("host 101.5 18 66.5")
    item=next(d for d in run("state")["entities"] if d.get("stack",{}).get("tag")==actual["tag"])
    run("position "+str(item["x"]+0.7)+" 18 "+str(item["z"]));time.sleep(.15)
    run("pickup "+str(item["id"]));s=run("state");assert any(i.get("ammo")==actual["ammo"] and i.get("reserve")==actual["reserve"] for i in s["bag"].values())
    check("原生掉枪、拾取与弹匣/备弹连续")
    run("budget 9999")
    for i in [0,1,2,3,4]:
        s=run("buy THROWABLE "+str(i))
        j=slot(s,lambda x:"csgrenades:" in x["item"] or x["item"] in ("flashbang","hegrenade","smokegrenade","molotov","decoy","incendiary"))
        run("slot "+str(j));run("prime 105.5 18 77.5");run("cancel");run("throw strong",0);run("prime 105.5 18 77.5")
        s=run("throw strong");assert any("Entity" in e["type"] and ("Grenade" in e["type"] or "Molotov" in e["type"] or "Flash" in e["type"]) for e in s["entities"])
        time.sleep(1.5)
    check("T 商店五种常规投掷物逐件准备、中断和生成")
    run("exit");run("enter");run("side t");run("host 105.5 18 66.5")
    t=run("spawn T");seat=t["actor"];run("host 102.5 18 66.5");time.sleep(.35)
    s=run("c4 take");run("c4 take",0)
    c4=slot(s,lambda x:"MineStrikePracticeBomb" in x["tag"])
    run("slot "+str(c4));run("c4 plant");run("c4 cancel")
    run("c4 plant");run("position 103 18 66.5");time.sleep(.2);assert not any("bomb" in e for e in run("state")["entities"])
    run("position 105.5 18 66.5");time.sleep(.25);run("c4 plant");time.sleep(4.5)
    assert any(e.get("bomb")=="TICKING" for e in run("state")["entities"])
    run("side ct");run("host 106.5 18 67.5");s=run("spawn CT");assert s["actor"]!=seat
    run("host 103.5 18 67.5");time.sleep(.3);run("c4 take",0);run("c4 defuse");time.sleep(.6)
    assert any(e.get("progress",0)>0 for e in run("state")["entities"])
    run("c4 cancel");run("c4 defuse");time.sleep(10.6)
    assert any(e.get("bomb")=="DEFUSED" for e in run("state")["entities"])
    check("唯一 C4、阵营限制、安装/拆除中断及原生读条完成")
    ct=run("state");run("select T");run("slot knife");time.sleep(1)
    run("knife right "+str(ct["id"]));time.sleep(.65);hurt=run("select CT")
    assert hurt["hp"]<ct["hp"],(ct["hp"],hurt["hp"])
    check("近距离刀击对敌方 bot 造成实际伤害")
    run("position 106.7 18 66.5");run("slot knife");time.sleep(1)
    run("knife left "+str(t["id"]));time.sleep(.6)
    run("select T");run("position 105.5 18 66.5");run("side t");run("host 102.5 18 66.5");time.sleep(7)
    run("c4 take");run("slot c4");run("face 90 65");s=run("drop");time.sleep(2)
    def package(st):
        drops=[e for e in st["entities"] if "MineStrikePracticeBomb" in e.get("stack",{}).get("tag","")]
        assert len(drops)==1,(st["hostBombs"],st["entities"],st["bag"])
        return drops[0]
    handoff=run("state")
    if handoff["hostBombs"]==0:
        d=package(handoff);run("host "+str(d["x"])+" 18 "+str(d["z"]));time.sleep(1)
    handoff=run("state");assert handoff["hostBombs"]==1 and all("MineStrikePracticeBomb" not in d.get("stack",{}).get("tag","") for d in handoff["entities"]),handoff
    run("host 105.5 18 66.5");time.sleep(.2);run("hostdrop");run("host 101.5 18 66.5");time.sleep(2.3)
    d=package(run("state"));run("position "+str(d["x"]+.5)+" 18 "+str(d["z"]));time.sleep(.25)
    run("focus");run("pickup "+str(d["id"]));run("slot primary");run("kill");time.sleep(1.4)
    drops=[e for e in run("state")["entities"] if "MineStrikePracticeBomb" in e.get("stack",{}).get("tag","")]
    assert len(drops)==1
    check("T 真人接包、主动丢包、bot 捡包切枪与阵亡唯一掉包")
    run("select CT");run("position 105.5 18 66.5");run("host 102.5 18 66.5");time.sleep(.3)
    s=run("budget 9999");s=run("buy THROWABLE 3");j=slot(s,lambda x:x["item"]=="incendiary")
    run("slot "+str(j));run("prime 105.5 18 77.5");s=run("throw weak");assert any("Incendiary" in e["type"] for e in s["entities"])
    check("CT 燃烧弹原生实体")
    s=run("exit");assert not s["entities"];check("房间清理及退出")
    run("enter");run("side ct");run("host 105.5 18 66.5");run("spawn bolt")
    run("host 102.5 18 66.5");run("side t");run("budget 12000");run("buy RIFLE 4")
    s=run("slot primary");g=s["held"];before=s["bag"][str(g)]
    run("track me");run("fire once");time.sleep(2);middle=run("state")["bag"][str(g)]
    run("bolt");time.sleep(2);run("fire once");time.sleep(2);after=run("state")["bag"][str(g)]
    remaining=lambda item:item["ammo"]+item["barrel"]
    assert remaining(before)>remaining(middle)>remaining(after)
    run("fire on");run("host 150 18 66.5");time.sleep(.3);assert not run("state")["shooting"]
    run("exit");check("栓动枪实弹、再次射击、追踪目标丢失后停火")
if __name__=="__main__":route()
