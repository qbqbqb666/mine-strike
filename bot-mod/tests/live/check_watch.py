"""Exercise the guard task, perception and changes of assignment on the cloned world."""
import math,time
from check_actions import run,check
from check_decisions import new,ai,wait_for
from check_teams import start,team_wait
from check_dust import add,plant
from check_routes import data,nodes

points=dict(nodes)
zones={}
for zone,region in data['regions'].items():
    for x,y,lo,hi in region['spans']:
        for z in range(lo,hi+1):
            key='D'+str(len(zones))
            points[key]=dict(x=x+.5,y=y,z=z+.5)
            zones[key]=zone

def facing(s, yaw, tolerance=18):
    return abs((s['yaw']-yaw+180)%360-180)<tolerance

def rear():
    new()
    run('position 105.5 18 66.5')
    run('face -90 0')
    ai('on')
    ai('order 1 guard S')
    run('side ct')
    time.sleep(.45)
    before=run('state')
    assert facing(before,-90) and not before['shooting'],before['decision']
    run('hit-from-host')
    samples=[]
    limit=time.monotonic()+2.8
    while time.monotonic()<limit:
        s=run('state')
        samples.append((s['tick']-before['tick'],round(s['yaw']),s['decision'].split()[1],s['shooting']))
        if s['shooting'] and facing(s,90):break
        time.sleep(.04)
    print('rear hit',before['hp'],s['hp'],samples[:9],samples[-1])
    assert s['hp']<before['hp'] and facing(s,90) and s['shooting']
    assert any(t<=9 and abs((yaw+270)%360-180)>10 for t,yaw,_,_ in samples)
    assert all(mode!='move' for _,_,mode,_ in samples)
    reassigned=ai('order 2 move E')
    assert reassigned['shooting'] and ' v2 ' in reassigned['decision'],reassigned['decision']
    run('side t')
    wait_for('resume newest order',lambda st:st['x']>107 and not st['shooting'],5)
    check('任务版本更新时保留当前响应，目标消失后执行最新任务')
    run('exit')
    check('背后无信息时不识别，受击后转身，重新目击后进入交互')

def from_bot():
    new()
    run('position 105.5 18 66.5')
    run('face -90 0')
    ai('on')
    guard=ai('order 1 guard S')
    run('side ct')
    add('visitor',100.5,18,66.5)
    run('host 101.5 18 69.5')
    run('track '+str(guard['id']))
    run('side t')
    time.sleep(.7)
    for attempt in range(3):
        if attempt:run('select visitor')
        run('fire once')
        run('select solo')
        time.sleep(.18)
        if run('state')['hp']<guard['hp']:break
    s=wait_for('hit by another bot',lambda st:st['hp']<guard['hp'],3)
    assert s['hp']>0
    first=s['tick']
    s=wait_for('face second bot',lambda st:facing(st,90,30) and 'engage' in st['decision'],2)
    print('actual bot reaction',round(s['hp'],2),'hp',s['tick']-first,'ticks',round(s['yaw']%360))
    run('exit')
    check('独立 Bot 的游戏内伤害事件也能触发受击转头')

def reported():
    new()
    run('position 105.5 18 66.5')
    run('face -90 0')
    ai('on')
    ai('order 1 guard S')
    ai('intel W')
    run('wall on 104 66')
    run('side ct')
    a=wait_for('look at report',lambda st:facing(st,90),2)
    assert not a['shooting'] and 'guard' in a['decision']
    time.sleep(.3)
    assert not run('state')['shooting']
    run('wall off 104 66')
    wait_for('visible after wall removed',lambda st:st['shooting'],2)
    run('exit')
    check('守点任务中转向队友报点，隔墙不锁定，解除遮挡后才确认')


def assigned(actor):
    lane,key=actor['role'].split('watch=')[1].split()[0].split('@')
    p=points[key]
    expected=math.degrees(math.atan2(p['z']-actor['z'],p['x']-actor['x']))-90
    return lane,key,expected

def aligned(actor):
    if 'watch=' not in actor['role'] or not actor['decision'].startswith('on guard '):return False
    return facing(actor,assigned(actor)[2],15)

def site(name,places,entrances):
    start('t')
    add('owner',*places[0])
    run('host 52 16 40')
    run('team dust2')
    team_wait('installed '+name,plant,24)
    for i,place in enumerate(places[1:]):
        add('mate'+str(i),*place)
    run('host 52 16 40')
    s=team_wait('5 assigned '+name,lambda st:len(st['actors'])==5 and all(b['role'].startswith('postplant ') and 'watch=' in b['role'] for b in st['actors']),4)
    actors=s['actors']
    print(name,'directions',[b['role'] for b in actors])
    assert len({b['role'].split()[1] for b in actors})==5
    assert {assigned(b)[0] for b in actors}==entrances
    assert sum('shielded' in b['role'] for b in actors)>=2
    until=time.monotonic()+21
    observed=set()
    while time.monotonic()<until:
        actors=run('state')['actors']
        visible=[]
        for b in actors:
            if not aligned(b):continue
            lane,key,_=assigned(b)
            point=points[key]
            if run(f"check-view {b['id']} {point['x']} {point['y']+1.62} {point['z']}")['reachable']=='MISS':
                visible.append(lane)
                observed.add(b['id'])
        if len(observed)==5 and set(visible)==entrances and len(visible)>=4:break
        time.sleep(.1)
    print(name,'clear lines',visible,'confirmed',observed)
    assert set(visible)==entrances and len(visible)>=4 and len(observed)==5
    version={b['id']:b['role'].split()[2] for b in actors}
    travelled=set()
    scanned=set()
    origin={b['id']:(b['x'],b['z']) for b in actors}
    before=run('state')['roomTick']
    while True:
        snapshot=run('state')
        for b in snapshot['actors']:
            i=b['id']
            if i not in origin or version[i]!=b['role'].split()[2]:continue
            if b['shifting'] and math.dist(origin[i],(b['x'],b['z']))>1.1:travelled.add(i)
            if b['glance'] and not facing(b,assigned(b)[2],22):scanned.add(i)
        if len(scanned&travelled)>=2 or snapshot['roomTick']-before>=145:break
        time.sleep(.09)
    print(name,'same-order movement',travelled,'angle changes',scanned)
    assert len(scanned&travelled)>=2
    region='aLong' if name=='A' else 'bDoor'
    x,y,z,_=data['regions'][region]['spans'][0]
    run('team intel '+region)
    def oriented(b):
        yaw=math.degrees(math.atan2(z+.5-b['z'],x+.5-b['x']))-90
        return facing(b,yaw,18) and version.get(b['id'])==b['role'].split()[2] and not b['shooting']
    team_wait('relay without task churn',lambda st:sum(oriented(b) for b in st['actors'])>=2,2)
    time.sleep(3)
    team_wait('back to assigned views',lambda st:sum(aligned(b) for b in st['actors'])>=4,3)
    jobs=run('state')['teamSeats']
    lane=min(entrances,key=lambda a:sum('watch='+a+'@' in v for v in jobs.values()))
    removed=0
    for actor,job in jobs.items():
        if 'watch='+lane+'@' not in job:continue
        run('select '+actor)
        run('kill')
        removed+=1
    team_wait('unwatched entrance reassigned',lambda st:len(st['actors'])==5-removed and
        {assigned(b)[0] for b in st['actors'] if 'watch=' in b['role']}==entrances,4)
    run('exit')
    check(name+' 区五人独立站位、分看不同入口、报点过期后恢复和缺员补位')

if __name__=='__main__':
    rear()
    from_bot()
    reported()
    site('B',[(111.5,15,3.5),(104.5,15,-2.5),(97.5,14,4.5),(103.5,14,6.5),(113.5,15,2.5)],{'bDoor','bUpper'})
    site('A',[(103.5,18,82.5),(105.5,18,82.5),(103.5,19,85.5),(105.5,19,85.5),(101.5,18,83.5)],{'aRamp','aShort'})
