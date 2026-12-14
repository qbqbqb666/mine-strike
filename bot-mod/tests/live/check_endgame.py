"""Run the actual practice inventory exchange and final countdown in a copied world."""
import time,math
from check_actions import run,check
from check_teams import start,team_wait,roles
from check_dust import add,plant
from check_decisions import ai,wait_for

def actor(s,key):
    return next(b for b in s['actors'] if b['id']==key)

def upgrade():
    start('ct')
    who=add('collector',105.5,18,66.5)['id']
    run('host 107.5 18 66.5')
    run('test-wallet 10000')
    before=actor(run('buy MID_RANK 0'),who)['main']
    run('side t')
    donor=add('donor',101.5,18,66.5)
    better=actor(donor,donor['id'])['main']
    run('host 99.5 18 66.5')
    run('kill')
    run('side ct')
    run('select collector')
    run('host 107.5 18 66.5')
    run('face 90 0')
    run('wall on 104 66 1')
    ai('on')
    ai('order 1 guard S')
    time.sleep(1)
    s=run('state')
    print('trade',before,better,[(d['x'],d['z'],d.get('stack',{}).get('ammo')) for d in s['entities']])
    assert before and better and before!=better and actor(s,who)['main']==before
    run('wall off 104 66 1')
    s=wait_for('swap',lambda s:actor(s,who)['main']==better,6)
    assert s['x']<105 and any(before in d.get('stack',{}).get('tag','') for d in s['entities'])
    s=wait_for('resume',lambda s:abs(s['x']-105.5)<1 and 'guard' in s['decision'].lower(),6)
    time.sleep(1)
    assert actor(run('state'),who)['main']==better
    run('exit')
    check('隔墙不捡、实走替换对方掉落物、旧装备留在地面、恢复原任务')

def install():
    start('t')
    add('planter',103.5,18,82.5)
    run('host 90 18 66')
    run('team dust2')
    p=plant(team_wait('plant',lambda s:plant(s) and roles(s,'postplant'),25))
    return p['x'],p['z']

def kit():
    x,z=install()
    run('kill')
    run('side ct')
    run('fuse 185')
    add('close',x,18,z)
    run('focus')
    team_wait('cannot finish',lambda s:'close' in roles(s,'save'),1)
    run('budget 3000')
    run('buy EQUIPMENT 3')
    ai('on')
    run('host 90 18 66')
    s=team_wait('can finish',lambda s:plant(s) and plant(s)['progress']>0 and 'close' in roles(s,'defuser'),3)
    assert plant(s)['required']==100
    done=team_wait('defused',lambda s:'close' in roles(s,'hold'),8)
    assert not plant(done) or plant(done)['bomb']=='DEFUSED'
    run('exit')
    check('相同倒计时下，无钳先保枪，获得拆包钳后重新评估并完成拆除')

def cover_late():
    install()
    run('kill')
    run('side ct')
    able=add('able',92.5,11,38.5)['id']
    cover=add('cover',112.5,16.5,10.5)['id']
    run('host 55 32 45')
    run('fuse 775')
    start=team_wait('support still possible',lambda s:'able' in roles(s,'defuser') and 'cover' in roles(s,'retake'),2)
    progressed=team_wait('approaching',lambda s:s['roomTick']>=start['roomTick']+46,4)
    print('late support',progressed['teamSeats'])
    assert 'cover' in roles(progressed,'retake')
    for who in (able,cover):
        a,c=actor(start,who),actor(progressed,who)
        distance=math.hypot(a['x']-c['x'],a['z']-c['z'])
        print('movement',who,round(distance,2),round(c['x'],1),round(c['y'],1),round(c['z'],1))
        assert distance>3
    run('select able')
    run('kill')
    team_wait('no one can finish',lambda s:'cover' in roles(s,'save'),2)
    run('exit')
    check('远端 CT 赶得上协助时实际回防，能完成的队友阵亡后转保枪')

def countdown():
    x,z=install()
    print("countdown site",x,z)
    full=add('healthy',x+1,18,z)['id']
    victim=add('stationary',x,18,z)['id']
    run('side ct')
    late=add('late',105.5,15,2.5)['id']
    run('side t')
    run('host 90 18 66')
    run('select stationary')
    run('test-disable')
    run(f'position {x} 18 {z}')
    low=run('select planter')['id']
    run(f'position {x} 18 {z+1}')
    run('test-health 2')
    begin=run('fuse 180')
    s=team_wait('escape/save',lambda s:'planter' in roles(s,'escape') and 'late' in roles(s,'save'),2)
    print('countdown',s['teamSeats'])
    assert 'healthy' in roles(s,'postplant')
    team_wait('near retreat window',lambda s:s['roomTick']>=begin['roomTick']+48,4)
    run('select healthy')
    run(f'position {x} 18 {z}')
    team_wait("full follows",lambda s:"healthy" in roles(s,"escape"),5)
    def distance(b):return math.hypot(b['x']-x,b['z']-z)
    s=team_wait('escape movement before detonation',lambda s:plant(s) and distance(actor(s,low))>5,4)
    print('after retreat',[(b['id'],b['role'],b['hp'],distance(b)) for b in s['actors']])
    s=team_wait('detonate',lambda s:not plant(s),9)
    alive={b['id'] for b in s['actors']}
    print('survived',alive,'low/full/control/CT',low,full,victim,late)
    assert victim not in alive and {low,full,late}<=alive and begin['hostHP']==s['hostHP']
    run('exit')
    check('低血先撤、满血守包后撤离、远端 CT 保枪、近处 Bot 受伤、房主血量不变')

def b_start(fuse,positions=None):
    start('t')
    add('planter',109.5,15,.5)
    run('host 55 32 45')
    run('team dust2')
    team_wait('holder',lambda st:roles(st,'carrier')==['planter'],4)
    run('test-disable')
    run('position 109.5 15 0.5')
    run('focus')
    run('slot c4')
    time.sleep(.25)
    run('c4 plant')
    s=team_wait('B installed',plant,10)
    print('B',plant(s))
    run('kill')
    run('side ct')
    run('fuse '+str(fuse+10))
    ids=[add(name,x,y,z)['id'] for name,x,y,z in positions or [('one',99.5,14,14.5),('five',99.5,14,15.5),('three',98.5,12,33.5)]]
    run('host 55 32 45')
    return ids,run('fuse '+str(fuse))

def door():
    _,s=b_start(356)
    start_tick=s['roomTick']
    owners=set()
    progress=0
    saving=set()
    while s['roomTick']-start_tick<356 and plant(s) and plant(s)['bomb']!='DEFUSED':
        active=roles(s,'defuser')
        assert len(active)<=1,s['teamSeats']
        owners.update(active)
        progress=max(progress,plant(s)['progress'])
        if plant(s)['progress']>0:
            assert not saving.intersection(roles(s,'retake')),s['teamSeats']
            saving.update(roles(s,'save'))
        time.sleep(.06)
        s=run('state')
    print('B door',owners,'peak',progress,s['roomTick']-start_tick,'ticks',s['teamSeats'])
    assert len(owners)==1 and progress>.9 and s['roomTick']-start_tick<356
    assert not plant(s) or plant(s)['bomb']=='DEFUSED'
    team_wait('successful defuse',lambda st:len(roles(st,'hold'))==3,2)
    run('exit')
    check('B 门 17.8 秒，同一个 CT 通过门口并完成任务')

def dispersed():
    ids,s=b_start(170)
    begin=s['roomTick']
    origin={i:actor(s,i) for i in ids}
    watch=set()
    moved={i:0 for i in ids}
    def pos(b):return tuple(b[k] for k in 'xyz')
    turns={i:set() for i in ids}
    while s['roomTick']-begin<140:
        for i in ids:
            a=actor(s,i)
            moved[i]=max(moved[i],math.dist(pos(origin[i]),pos(a)))
            if a['decision'].startswith('on guard '):
                watch.add(i)
                turns[i].add(round(a['yaw']/10))
        time.sleep(.07)
        s=run('state')
    peak=[round(moved[i],1) for i in ids]
    gap=math.dist(pos(actor(s,ids[0])),pos(actor(s,ids[1])))
    print('B save',peak,'gap',round(gap,1),'angles',[len(turns[i]) for i in ids],s['teamSeats'])
    assert len(roles(s,'save'))==3 and gap>=2.5 and min(peak)>1
    assert watch==set(ids) and sum(len(v)>=2 for v in turns.values())>=2
    run('exit')
    check('B 门 8.5 秒，CT 保枪时分散移动并转向观察')

if __name__=='__main__':
    door()
    dispersed()
    upgrade()
    cover_late()
    countdown()
    kit()
