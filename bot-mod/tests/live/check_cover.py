"""Exercise obstructions and inventory changes on the copied map."""
import math
from check_actions import run,check
from check_decisions import ai,new,wait_for
from check_dust import add
from check_teams import start
from check_routes import xyz

def samples(ticks):
    t=run('state')['tick']
    while True:
        s=run('state')
        yield s
        if s['tick']-t>=ticks:break

def ammo(s,slot='0'):
    gun=s['bag'][slot]
    return gun['ammo']+int(gun['barrel']),gun['reserve']

def standoff():
    start_tick=run('host 55 32 45')['roomTick']
    wait_for('load both spawns',lambda s:s['roomTick']>=start_tick+40,6)
    run('demo easy')
    try:
        s=wait_for('ready',lambda st:len(st['actors'])==10 and min(b['age'] for b in st['actors'])>=18 and any(b['bombs'] for b in st['actors']),6)
        roster=s['actors']
        ids=[next(b['id'] for b in roster if b['bombs'])]
        ids+=[b['id'] for b in roster if b['side']=='t' and not b['bombs']][:2]
        ids+=[b['id'] for b in roster if b['side']=='ct'][:2]
        positions=[(96.7725,14,93.3848),(92.3884,14,94.5045),(91.6832,14,93.2702),(96.6364,11,57.7096),(92.693,11,65.9498)]
        setup='demo-standoff '+' '.join(' '.join(map(str,(i,*p))) for i,p in zip(ids,positions))
        for _ in range(42):
            initial=run(setup)
            if all(b['contact'] in ids for b in initial['actors'] if b['id'] in ids):break
        else:raise AssertionError('missing initial contacts')
        depth=[0]*5
        motion=[0]*5
        resumed=False
        reloads=set()
        while True:
            s=run('state')
            actors={b['id']:b for b in s['actors']}
            for n,i in enumerate(ids):
                bot=actors[i]
                depth[n]=max(depth[n],abs(bot['z']-positions[n][2]))
                motion[n]=max(motion[n],math.dist(xyz(bot),positions[n]))
                assert bot['fire']!='NO_AMMO',(i,bot['decision'],bot['fire'])
                if bot['reloading']:reloads.add(i)
                if n==0 and bot['decision'].split()[1] in ('move','quiet','rush','plant') and motion[n]>2:resumed=True
            if s['roomTick']-initial['roomTick']>=240:break
        print('standoff depth',list(map(round,depth)),'motion',list(map(round,motion)),'carrier resumed',resumed,'reloads',reloads)
        assert resumed and reloads
        assert min(motion)>1 and depth[0]>2 and max(depth[3:])>2
    finally:
        run('demo stop')
    check('A 坡五人持续接触，双方纵向换位、持包者恢复任务、无空弹循环')

def crate():
    start('t')
    add('observer',106.5,18,92.5)
    run('focus')
    run('face 165 0')
    ai('on')
    ai('order 1 guard N269')
    run('host 104.327 18 84.149')
    s=run('state')
    def ray(y):
        return run(f"check-view {s['id']} 104.327 {y} 84.149")['reachable']
    assert ray(19.62)=='MISS' and ray(19.17)=='BLOCK'
    before=ammo(s)
    run('side ct')
    moved=0
    for a in samples(110):
        moved=max(moved,math.dist(xyz(s),xyz(a)))
        if ammo(a)!=before:
            assert ray(19.17)=='MISS'
            break
    print('crate',moved,before,ammo(a),a['decision'],xyz(a))
    assert moved>1 and ammo(a)[0]<before[0]
    run('exit')
    check('A 平台半砖挡线，先实走换位，通视恢复后才消耗弹药')

def friend():
    new()
    add('friend',103.5,18,66.5)
    run('select solo')
    run('host 107.5 18 66.5')
    run('face 90 0')
    ai('on')
    ai('order 1 guard S')
    run('host 100.5 18 66.5')
    start=run('side ct')
    held=False
    for s in samples(85):
        held|='on hold-fire ' in s['decision'] and not s['shooting']
        if ammo(s)[0]<ammo(start)[0]:break
    print('friend',held,xyz(s),s['decision'])
    assert held and abs(s['z']-66.5)>.75 and ammo(s)[0]<ammo(start)[0]
    run('exit')
    check('队友持续挡线，先停火再换位')

def wall():
    new('ct')
    run('face 90 0')
    ai('on')
    ai('order 1 guard S')
    run('side t')
    wait_for('first contact',lambda s:s['shooting'])
    initial=run('wall on 104 66')
    try:
        lost=wait_for('occluded',lambda s:not s['shooting'])
        for s in samples(80):
            if s['shooting']:break
            assert not s['actors'][0]['tracking'] and ammo(s)==ammo(lost)
        print('wall',s['tick']-initial['tick'],xyz(s),s['decision'])
        assert s['shooting'] and abs(s['z']-66.5)>.6
        wait_for('resumed',lambda s:ammo(s)[0]<ammo(lost)[0],2)
    finally:
        run('wall off 104 66')
    run('exit')
    check('持续断视后绕开遮挡，重新目击后才恢复射击')

def empty_primary():
    new('ct')
    run('wall on 104 67')
    try:
        run('position 105.5 18 66.5 90')
        run('host 102.5 18 66.5')
        run('face 90 0')
        run('slot primary')
        run('ammo 0 0 60')
        initial=run('side t')
        ai('on')
        s=wait_for('cover when empty',lambda st:'reload-cover' in st['decision'],4)
        assert s['held']==0 and ammo(s)[0]==0
        s=wait_for('reload behind cover',lambda st:st['reloading'] and math.dist(xyz(initial),xyz(st))>.65,3)
        s=wait_for('finish behind cover',lambda st:ammo(st)[0]>0 and ammo(st)[1]<60,6)
        assert s['held']==0 and ammo(s,'1')==ammo(initial,'1')
    finally:
        run('wall off 104 67')
        run('exit')
    check('有可达遮挡时打空主槽，移动补弹且未消耗副槽')
    start('t')
    add('carrier',65.5,15,.5)
    run('host 63 15 .5')
    run('budget 0')
    run('ammo 0 0 60')
    run('slot secondary')
    run('host 55 32 45')
    s=run('team dust2')
    first=s['tick']
    s=wait_for('moving carrier selects empty primary',lambda st:st['held']==0,1.5)
    assert s['tick']-first<=10 and s['actors'][0]['bombs']==1
    s=wait_for('carrier reload',lambda st:st['reloading'],3)
    before=xyz(s)
    s=wait_for('carrier refilled',lambda st:ammo(st)[0]>0 and ammo(st)[1]<60,6)
    print('carrier',ammo(s),s['decision'],math.dist(before,xyz(s)))
    assert s['actors'][0]['bombs']==1 and math.dist(before,xyz(s))>.5
    run('exit')
    check('T 持包移动时空主槽立即补弹，途中保留任务')

    for side,other in [('t','ct'),('ct','t')]:
        new(side)
        run('face 90 0')
        run('slot primary')
        run('ammo 0 1 60')
        run('side '+other)
        ai('on')
        s=wait_for('last shot then secondary',lambda st:st['held']==1 and st['shooting'],4)
        assert ammo(s)==(0,60)
        lost=run('side '+side)
        s=wait_for('return to primary',lambda st:st['held']==0,1.5)
        assert s['tick']-lost['tick']<=6
        print('return',side,s['tick']-lost['tick'])
        wait_for('start refill',lambda st:st['reloading'],3)
        run('side '+other)
        s=wait_for('interrupt for new contact',lambda st:st['held']==1 and st['shooting'],2)
        assert ammo(s)==(0,60)
        run('side '+side)
        s=wait_for('resume refill',lambda st:ammo(st)[0]>0 and ammo(st)[1]<60,6)
        assert s['held']==0
        run('exit')
    check('双方交战使用副槽，脱战立即切回空主槽，再次接敌中断，脱战后完成补弹')

    new('t')
    run('ammo 0 0 0')
    run('slot secondary')
    ai('on')
    for s in samples(35):
        assert s['held']==1 and not s['reloading']
    run('exit')
    check('主槽没有备弹时保留可用副槽')

def refill():
    for remaining,duty in [(3,True),(0,True),(0,False)]:
        new('ct')
        run('ammo 0 '+str(remaining)+' 60')
        run('slot secondary')
        ai('on')
        if duty:ai('order 1 guard S')
        for s in samples(135):
            if ammo(s)[0]>remaining and ammo(s)[1]<60:break
        print('guard' if duty else 'idle',remaining,ammo(s),s['held'],s['decision'])
        assert s['held']==0 and ammo(s)[0]>remaining and ammo(s)[1]<60 and (not duty or ' v1 ' in s['decision'])
        run('exit')
    check('守位及空闲状态下，主槽余量低和为空时均真实消耗备弹')
    new('ct')
    run('ammo 0 3 60')
    run('face 90 0')
    ai('on')
    ai('order 1 guard S')
    start=wait_for('active reload',lambda s:s['reloading'],4)
    run('side t')
    def fired_primary(s):
        assert s['held']==0 and ammo(s,'1')==ammo(start,'1')
        return not s['reloading'] and sum(ammo(s))<sum(ammo(start))
    wait_for('primary fire after contact',fired_primary,5)
    run('exit')
    check('换弹遇敌时主槽仍有余弹，保留主槽且副槽未消耗')

def urgent():
    new('ct')
    run('ammo 0 15 60')
    ai('on')
    ai('order 1 guard S')
    for s in samples(30):
        assert not s['reloading'] and ammo(s)==(15,60)
    run('ammo 0 3 60')
    wait_for('active reload',lambda s:s['reloading'],4)
    initial=ai('order 2 withdraw E')
    s=wait_for('withdraw',lambda s:s['x']>107.5,3)
    print('withdraw',s['tick']-initial['tick'],xyz(s),s['decision'])
    assert s['tick']-initial['tick']<30 and ' v2 ' in s['decision']
    run('exit')
    check('守位超过半弹不补，低弹量补弹期间仍能及时执行撤离')

def ramp():
    goal=(114.5,18.5,87.5)
    for x,y,z in [(104.642,17.249,95.187),(106.674,16,95.574),(105.551,15.5,95.790)]:
        start('t')
        add('walker',x,y,z)
        run('host 111 24 99')
        run('guard-cell N029 D5581')
        for s in samples(240):
            if math.dist(xyz(s),goal)<.85 or 'failed' in s['decision']:break
        print('ramp',x,s['decision'],xyz(s))
        assert math.dist(xyz(s),goal)<.85
        run('exit')
    check('从日志三处受阻位置走到原 A 平台目标 D5581')

def occluded():
    from check_utility import release
    for item,entity,index,x in [('smokegrenade','SmokeGrenadeEntity',1,95.5),('flashbang','FlashBangEntity',0,102.5)]:
        target=109.5 if index else 104.5
        dropped=release(index,item,entity,1)
        assert run(f'ray {x} 19.62 66.5 {target} 19.62 66.5')['reachable']=='MISS'
        while True:
            s=run(f'position {x} 18 66.5 -90')
            if index and run(f'test-smoke {target} 19.62 66.5')['reachable']=='SMOKE':break
            if not index and s['actors'][0]['blinded']:break
            assert s['roomTick']-dropped<140
        run(f'host {target} 18 66.5')
        start=run('side t')
        while True:
            s=run(f'position {x} 18 66.5 -90')
            b=s['actors'][0]
            if not index and not b['blinded']:break
            assert b['contact']==-1 and not b['tracking'] and not b['shooting'] and b['shots']==start['actors'][0]['shots']
            if s['roomTick']-start['roomTick']>=15:break
        assert s['roomTick']-start['roomTick']>=5
        if index:run('host 97.5 18 66.5')
        for _ in range(160):
            s=run(f'position {x} 18 66.5 -90')
            if s['actors'][0]['contact']>=0:break
        assert s['actors'][0]['contact']>=0,(item,b['blinded'],s['actors'][0]['decision'],s['actors'][0]['yaw'],s['hostY'])
        run('exit')
        check(item+' 生效期间正面敌人无法锁定或射击，恢复视野后重新识别')

if __name__=='__main__':
    for case in (standoff,empty_primary,crate,friend,wall,refill,urgent,ramp,occluded):case()
