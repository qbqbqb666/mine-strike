"""Replay only observed game events. Read assignments, actual rays and paths in the clone."""
import math,time
from check_actions import run,check
from check_teams import start,team_wait
from check_dust import add
from check_watch import assigned,points,zones,aligned
from check_routes import data

def actors(s):
    return [b for b in s['actors'] if b['side']=='ct']

def views():
    start('ct')
    add('c0',103.5,12,60.5)
    add('c1',101.5,12,62.5)
    run('host 125 40 106')
    run('team dust2')
    run('side t')
    for zone in data['regions']:
        run('test-intel '+zone)
        s=team_wait(zone,lambda s:all(b['role'].startswith('support ') and b['role'].split()[3]==zone
            and 'watch=' in b['role'] for b in actors(s)),3)
        for b in actors(s):
            entry,key,_=assigned(b)
            if zone=='aLong':assert entry=='aGate'
            a=points[b['role'].split()[1]]
            target=points[key]
            args=[a['x'],a['y']+1.62,a['z'],target['x'],target['y']+1.62,target['z']]
            assert run('ray '+' '.join(map(str,args)))['reachable']=='MISS',(zone,b['role'])
        print(zone,[b['role'].split('watch=')[1].split()[0] for b in actors(s)])
    run('exit')
    check('17 个区域，支援站位到所选观察点的实际方块射线')

def opening():
    start('ct')
    for i,p in enumerate(data['spawnpoints']['ct'][:5]):
        x,y,z=p['Position']
        add('c'+str(i),x+.5,y,z+.5)
    run('host 55 32 45')
    run('team dust2')
    refresh=run('test-intel aLong')['roomTick']+30
    previous={}
    glimpses=set()
    def clear(s):
        nonlocal refresh
        if s['roomTick']>=refresh:
            refresh=run('test-intel aLong')['roomTick']+30
        for b in actors(s):
            if not b['glance'] or b['decision'].split()[1] not in ('move','quiet','rush'):continue
            prev=previous.get(b['id'],b)
            dx,dz=b['x']-prev['x'],b['z']-prev['z']
            heading=math.degrees(math.atan2(dz,dx))-90
            offset=abs((b['yaw']-heading+180)%360-180)
            if math.hypot(dx,dz)>.18 and 18<offset<95:glimpses.add(b['id'])
        previous.update({b['id']:b for b in actors(s)})
        return any('aLong watch=aGate@' in b['role'] and aligned(b) and
            math.dist((b['x'],b['z']),(points[b['role'].split()[1]]['x'],points[b['role'].split()[1]]['z']))<1.1 for b in actors(s))
    s=team_wait('opening A long',clear,40)
    print('glance while travelling',glimpses)
    assert glimpses
    time.sleep(.6)
    s=team_wait('settled A long',clear,15)
    b=next(b for b in actors(s) if 'aLong watch=aGate@' in b['role'] and aligned(b))
    point=points[assigned(b)[1]]
    assert run(f"check-view {b['id']} {point['x']} {point['y']+1.62} {point['z']}")['reachable']=='MISS'
    print('A long actual',b['role'],b['x'],b['z'],b['yaw'])
    run('exit')
    check('从出生地实走到 A 大，到位观察 A 门')

def replay():
    start('ct')
    for i,p in enumerate(data['spawnpoints']['ct'][:4]):
        x,y,z=p['Position']
        add('c'+str(i),x+.5,y,z+.5)
    run('side t')
    add('t0',3.5,18,34.5)
    add('t1',5.5,18,34.5)
    run('side ct')
    run('host 55 32 45')
    run('team dust2')
    for name in ['t0','t1']:
        run('select '+name)
        run('test-disable')
    run('test-report t1 D5991')
    run('test-report t0 D7027')
    initial=team_wait('two contacts',lambda s:sum(b['role'].startswith('support ') for b in actors(s))==4,3)
    def jobs(s):return {b['id']:b['role'].split()[:4] for b in actors(s)}
    for tick,report in [(15,'t1 D5991'),(20,'t0 D7027'),(35,'t1 D5991'),(40,'t0 D7027'),(55,'t1 D5991')]:
        while run('state')['roomTick']-initial['roomTick']<tick:time.sleep(.04)
        run('test-report '+report)
    end=run('state')
    print('55 ticks',jobs(initial),jobs(end))
    assert jobs(initial)==jobs(end)
    first={b['id']:(b['x'],b['z']) for b in actors(initial)}
    assert sum(math.dist((b['x'],b['z']),first[b['id']])>1 for b in actors(end))>=2
    run('test-report t0 D590')
    run('test-report t1 D590')
    team_wait('real rotation',lambda s:all(' bSite ' in b['role'] for b in actors(s)),3)
    run('exit')
    check('四人双报点交替，保持路线和版本，真实转区后独立更新')

def assist():
    start('ct')
    add('c0',104.5,18,66.5)
    add('c1',102.5,18,66.5)
    add('c2',100.5,18,66.5)
    run('host 55 32 45')
    run('team dust2')
    run('select c0')
    point=min(zones,key=lambda k:math.dist(tuple(points[k][v] for v in 'xyz'),(103.5,18,74.5)))
    before=run('test-help '+point)
    s=team_wait('one helper',lambda s:sum('on assist ' in b['decision'] for b in actors(s))==1,1)
    helper=next(b for b in actors(s) if 'on assist ' in b['decision'])
    def get(s):return next(b for b in actors(s) if b['id']==helper['id'])
    anchor=get(before)
    def distance(b):return math.hypot(b['x']-anchor['x'],b['z']-anchor['z'])
    moving=get(team_wait('nearby motion',lambda s:distance(get(s))>1 and 'on assist ' in get(s)['decision'],1.5))
    restored=get(team_wait('back to task',lambda s:'on assist ' not in get(s)['decision'],3))
    assert anchor['role'].split()[:3]==restored['role'].split()[:3]
    print('local help',helper['id'],distance(moving),restored['role'])
    run('exit')
    check('单名队友实际补位并恢复原任务')

if __name__=='__main__':
    assist()
    replay()
    views()
    opening()
