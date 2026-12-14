"""Verify actual movement, view and tracking across occlusion in the copied world."""
import math,os,time
from check_actions import run,check
from check_decisions import new,ai,wait_for
from check_watch import facing

def cover():
    new('ct')
    run('test-movement-seed 2')
    run('face 90 0')
    ai('on')
    ai('order 1 guard S')
    run('side t')
    wait_for('first contact',lambda s:s['shooting'] and facing(s,90,25))
    def direction(b):
        return math.degrees(math.atan2(66.5-b['z'],102.5-b['x']))-90
    run('wall on 104 66 1')
    try:
        start=wait_for('lost view',lambda s:not s['shooting'])
        run('test-reassign')
        samples=[]
        while True:
            s=run('state')
            b=s['actors'][0]
            samples.append((s['tick']-start['tick'],round(b['yaw']),round(direction(b)),round(b['x'],2),b['decision'].split()[1]))
            assert facing(b,direction(b),23) and abs(b['x']-start['x'])<.6,samples
            assert not b['tracking'] and not b['shooting'] and b['contact']==-1,samples
            if s['tick']-start['tick']>=20:break
        print('cover + competing orders',samples[::3])
    finally:
        run('wall off 104 66 1')
    wait_for('visible again',lambda s:s['shooting'] and facing(s,direction(s),25),2)
    run('side ct')
    s=wait_for('latest order',lambda s:s['x']>107 and not s['shooting'],6)
    assert ' v2 ' in s['decision']
    run('exit')
    check('短暂断视停火、解除跟踪、忽略侧后报点和改派，重新目击后再响应，脱离后执行新任务')

def demo():
    run('demo easy')
    roster=wait_for('awake roster',lambda s:len(s['actors'])==10 and min(b['age'] for b in s['actors'])>=20,5)['actors']
    ct=next(b for b in roster if b['side']=='ct')
    other=next(b for b in roster if b['side']=='t' and not b['bombs'])
    def actor(s):return next(b for b in s['actors'] if b['id']==ct['id'])
    def sees(s):return actor(s)['contact']==other['id'] and actor(s)['tracking']
    run(f"demo-pair {ct['id']} {other['id']} cover")
    wait_for('demo first contact',sees,2)
    for duration in (3,28,18):
        start=run('wall on 108 66 1')
        samples=[]
        while True:
            s=run('state')
            b=actor(s)
            t=s['roomTick']-start['roomTick']
            samples.append((t,round(b['yaw']),b['decision'].split()[1],b['contact']))
            assert samples[-1][2]=='contact-watch',samples
            assert not b['shooting'] and not b['tracking'] and b['contact']==-1
            direction=math.degrees(math.atan2(66.5-b['z'],109.5-b['x']))-90
            assert facing(b,direction,18) and not b['shifting'] and not b['glance'],samples
            if t>=duration:break
            if t==1:run('test-intel bSite')
        print('EASY repeated cover',samples[::5])
        run('wall off 108 66 1')
        wait_for('demo reacquire',sees,2)
    start=run('wall on 108 66 1')
    while True:
        s=run('state')
        b=actor(s)
        elapsed=s['roomTick']-start['roomTick']
        assert not b['shooting'] and not b['tracking'] and b['contact']==-1
        if b['decision'].split()[1]!='contact-watch':break
        assert elapsed<=41,(elapsed,b['decision'])
    print('EASY resumed',elapsed,b['decision'])
    assert 40<=elapsed<=44,(elapsed,b['decision'])
    run('wall off 108 66 1')
    run('demo stop')
    check('EASY 连续三轮遮挡、转区报点、重新确认和持续断视后解除战斗优先')

def movement(level,seed,mode):
    initial=run('demo')['actors']
    try:
        assert len(initial)==10 and all(b['difficulty']=='NORMAL' for b in initial)
        switched=run('demo '+level)['actors']
        assert {b['id'] for b in switched}=={b['id'] for b in initial}
        assert all(b['difficulty']==level.upper() for b in switched)
        assert {(b['id'],b['talent'],b['form']) for b in initial}=={(b['id'],b['talent'],b['form']) for b in switched}
        def ready(s):
            return [b for b in s['actors'] if b['side']=='ct' and b['held']==1 and b['age']>=28]
        s=wait_for('ready',ready,6)
        ct=ready(s)[0]['id']
        other=next(b['id'] for b in s['actors'] if b['side']=='t' and not b['bombs'])
        s=run(f'demo-pair {ct} {other} cover {seed}')
        start=s['roomTick']
        trace=[]
        while s['roomTick']-start<40:
            s=run('state')
            b=next(a for a in s['actors'] if a['id']==ct)
            assert b['difficulty']==level.upper()
            if b['contact']!=other:continue
            trace.append((s['roomTick'],b['x'],b['y'],b['z'],b['shots']))
            if trace[-1][0]-trace[0][0]>=18:break
        assert trace and trace[-1][0]-trace[0][0]>=18,trace
        spread=[max(abs(r[i]-trace[0][i]) for r in trace) for i in (1,2,3)]
        shots=[b for a,b in zip(trace,trace[1:]) if b[4]>a[4]]
        moving=[b for a,b in zip(trace,trace[1:]) if b[4]>a[4] and math.dist(a[1:4],b[1:4])>.08]
        print(level,mode,'displacement',[round(v,2) for v in spread],'shots',
              [(t-trace[0][0],round(x,2),round(y,2),round(z,2)) for t,x,y,z,_ in shots])
        assert shots and (mode=='stand' or moving),trace
        x,y,z=spread
        if mode=='stand':assert max(spread)<.5,trace
        if mode=='strafe':assert z>1 and x<.7 and y<.3,trace
        if mode=='run':assert x>1 and z<.7 and y<.3,trace
        if mode=='jump':assert z>1 and y>.8 and any(r[2]>18.35 for r in moving),trace
        if level=='easy' and mode=='stand':
            s=run('demo hard')
            steps=[]
            while s['roomTick']-trace[0][0]<=36:
                b=next(a for a in s['actors'] if a['id']==ct)
                assert b['difficulty']=='HARD' and b['contact']==other
                steps.append((s['roomTick']-trace[0][0],abs(b['z']-trace[0][3])))
                s=run('state')
            first=next(t for t,d in steps if d>.08)
            assert 25<=first<=28 and max(d for t,d in steps)>1,steps
            print('EASY -> HARD',ct,'first lateral movement',first,'max',round(max(d for t,d in steps),2))
            check('持续接触中切难度，保持前一次动作，下一次按困难档横移')
    finally:
        run('demo stop')
    check(level+' '+mode+' 交战动作与实测位移')

def accuracy(level):
    start=run('demo '+level)
    try:
        old={b['name']:b for b in start['actors']}
        assert len(old)==10 and len({b['talent'] for b in old.values()})==10
        deadline=time.monotonic()+210
        last=-1
        while time.monotonic()<deadline:
            time.sleep(.5)
            s=run('state')
            bots=s['actors']
            elapsed=s['roomTick']-start['roomTick']
            shots,hits,heads=(s[k]-start[k] for k in ('projectiles','hits','heads'))
            if elapsed//300!=last:
                last=elapsed//300
                print(level,'tick',elapsed,'alive',len(bots),'projectiles',shots,'hits',hits,'heads',heads)
            if len(bots)!=10 or any(b['id']==old[b['name']]['id'] for b in bots):continue
            assert all(b['difficulty']==level.upper() and b['talent']==old[b['name']]['talent']
                       and b['form']!=old[b['name']]['form'] for b in bots)
            assert 0<hits<=shots and 0<=heads<=hits,(shots,hits,heads)
            def counts(key):return [a-b for a,b in zip(s[key],start[key])]
            bands=list(zip(counts('shotsByRange'),counts('aimedByRange'),counts('hitsByRange')))
            assert sum(n for n,_,_ in bands)==shots and sum(h for _,_,h in bands)==hits
            print(level,'near/mid/far (shots, aim intersects, actual hits)',bands)
            print(f'ROUND {level} ticks={elapsed} hits={hits}/{shots} ({hits/shots:.1%}) head={heads}/{hits} ({heads/hits:.1%})')
            check(level+' 自然回合结束，十个席位保留个人精度并重新抽取当局状态')
            return
        raise AssertionError((level,'round timed out'))
    finally:
        run('demo stop')

def compare(level):
    run('demo '+level)
    try:
        roster=wait_for('ready roster',lambda s:len(s['actors'])==10 and min(b['age'] for b in s['actors'])>=28,6)['actors']
        positions=[]
        for side,z in [('ct',-12.5),('t',1.5)]:
            ids=[b['id'] for b in roster if b['side']==side]
            for i,actor in enumerate(ids):positions.append(f'{actor} {90.5+2*i} 14 {z}')
        stationary=os.getenv('BOT_ACCURACY_COMPARE')=='static'
        start=run(('demo-static ' if stationary else 'demo-compare ')+' '.join(positions))
        s=wait_for('comparison',lambda s:s['roomTick']-start['roomTick']>=160,16)
        shots,hits,heads=(s[k]-start[k] for k in ('projectiles','hits','heads'))
        assert 0<hits<=shots and 0<=heads<=hits,(shots,hits,heads)
        if stationary:
            targets=[b for b in s['actors'] if b['side']=='t']
            assert len(targets)==5 and all(not b['shots'] and b['decision'].startswith('off') for b in targets)
        aimed=sum(s['aimedByRange'])-sum(start['aimedByRange'])
        view=s['viewAligned']-start['viewAligned']
        spawn=s['spawnAligned']-start['spawnAligned']
        print(f'CHECK {level} view={view}/{shots} spawn={spawn}/{shots}')
        print(f'COMPARE {level} aligned={aimed}/{shots} ({aimed/shots:.1%}) hits={hits}/{shots} ({hits/shots:.1%}) head={heads}/{hits} ({heads/hits:.1%})')
    finally:
        run('demo stop')

if __name__=='__main__' and os.getenv('BOT_ACCURACY_COMPARE'):
    for level in ('easy','normal','hard'):
        for _ in range(3):compare(level)
elif __name__=='__main__':
    cover()
    demo()
    for level,seeds in [('easy',(3,0,17,13)),('normal',(2,3,0,1)),('hard',(18,2,15,17))]:
        for seed,mode in zip(seeds,('stand','strafe','run','jump')):
            movement(level,seed,mode)
    for level in os.getenv('BOT_ACCURACY_ROUNDS','').split():
        accuracy(level)
