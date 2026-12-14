"""Exercise Dust2 individual decisions and reports in the copied world."""
import time,math
from check_actions import run,check
from check_teams import start,team_wait,roles
from check_dust import add,plant
from check_watch import points,zones
from check_routes import data,xyz

def squad(side,count):
    run('side '+side)
    for i,p in enumerate(data['spawnpoints'][side][:count]):
        x,y,z=p['Position']
        add(side[0]+str(i),x+.5,y,z+.5)

def push(wanted=None):
    start('ct')
    squad('ct',5)
    run('host 55 32 45')
    run('team dust2')
    for attempt in range(80 if wanted else 20):
        s=team_wait('individual opening',lambda st:len(roles(st,'push'))+len(roles(st,'defend'))==5)
        assert all('autonomous' in job for job in s['teamSeats'].values())
        movers=[b for b in s['actors'] if b['role'].startswith('push ')]
        assert all(b['role'].split()[3] in ('aGate','aOutside','aShort','bUpper','bLower','mid') for b in movers)
        if wanted:movers=[b for b in movers if b['role'].split()[3]==wanted]
        if movers:break
        run('team next ct')
    assert movers
    zone=movers[0]['role'].split()[3]
    ids={b['id'] for b in movers if b['role'].split()[3]==zone}
    def reached(st):
        for b in st['actors']:
            if b['id'] in ids and b['role'].split()[3]==zone:
                if any(int(b['x']//1)==x and abs(y-b['y'])<1 and lo<=b['z']//1<=hi for x,y,lo,hi in data['regions'][zone]['spans']):return True
    done=team_wait('arrival '+zone,reached,45)
    print('arrived',zone,done['roomTick']-s['roomTick'],'draw',attempt+1)
    if wanted=='aShort':
        run('side t')
        run('test-intel bSite')
        def switched(st):
            return any(b['id'] in ids and b['role'].startswith('support ') and ' bSite ' in b['role'] for b in st['actors'])
        team_wait('rotate from short',switched,2)
        check('A 小前压收到 B 点最后一人报点后转支援')
    run('exit')
    check('个人从出生点自主前压至 '+zone)

def sight(side,other):
    start(side)
    for n in range(4):add(side[0]+str(n),105.5,14.5,3.5+n*2)
    squad(other,5)
    run('side '+side)
    run('host 55 32 45')
    run('team dust2')
    for n in range(5):
        run('select '+other[0]+str(n))
        run('test-disable')
        if n<3:run(f'position {102.5+n} 18 82.5')
    joined=add('observer',103.5,18,77.5)
    observer=joined['id']
    start_tick=joined['roomTick']
    run('host 55 32 45')
    def got(s):
        return sum(b['side']==side and b['id']!=observer and b['intelAt']>=start_tick for b in s['actors'])==4
    seen=team_wait('sight '+side,got,2)
    elapsed=seen['roomTick']-start_tick
    assert elapsed<=12,elapsed
    if side=='ct':
        seen=team_wait('pre-plant',lambda st:len(roles(st,'support'))>=4,1)
        assert not plant(seen) and seen['roomTick']-start_tick<=16
    print('sight',side,elapsed,seen['teamSeats'])
    run('exit')
    check(side+' 实际目击后四名队友收到情报')

def long_loss():
    start('ct')
    ids={}
    for name,key in [('c0','D7032'),('mid','D3672'),('tunnel','D1430'),('b1','D774'),('b2','D618')]:
        ids[name]=add(name,*xyz(points[key]))['id']
    squad('t',5)
    run('side ct')
    run('host 55 32 45')
    run('team dust2')
    for n in range(5):
        run('select t'+str(n))
        run('test-disable')
    crossed=set()
    def sample(s):
        for name,(x,y,z) in coords(s).items():
            for zone in ('ct','aShort','bLower','mid','aRamp','aSite'):
                if any(int(x//1)==cx and abs(y-cy)<1 and lo<=z//1<=hi for cx,cy,lo,hi in data['regions'][zone]['spans']):
                    crossed.add((name,zone))
    def wait(tick):
        def reached(s):
            sample(s)
            return s['roomTick']>=tick
        return team_wait('tick '+str(tick),reached,30)
    def coords(s):
        return {name:xyz(b) for b in s['actors'] for name,i in ids.items() if i==b['id'] and name!='c0'}
    start_tick=run('test-report t0 D7534')['roomTick']
    first=wait(start_tick+15)
    wait(start_tick+46)
    run('test-report t0 D7547')
    wave=run('test-report t1 D7534')
    origin=coords(wave)
    early=wait(wave['roomTick']+10)
    print('single',first['teamSeats'],'pair',early['teamSeats'])
    wait(start_tick+56)
    run('test-report t1 D7534')
    wait(start_tick+96)
    run('test-report t0 D7525')
    run('select t0')
    run('kill')
    wait(start_tick+147)
    run('select c0')
    run('position 67.5 14.5 93.5')
    death=run('kill')['roomTick']
    after=wait(death+20)
    print('after loss',after['teamSeats'])
    assert not plant(after)
    assert len(set(roles(first,'support'))-{'c0'})==1 and 'c0' not in roles(first,'support')
    helpers=set(roles(early,'support'))-{'c0'}
    assert 'mid' in helpers and 'tunnel' in helpers and len(helpers)>=3
    assert len(roles(after,'support'))>=3
    assert len({v.split('via=')[1].split()[0] for v in early['teamSeats'].values() if 'via=' in v})>=2
    s=after
    while s['roomTick']<death+379:
        assert not plant(s) and len(roles(s,'support'))>=3,s['teamSeats']
        sample(s)
        time.sleep(.2)
        s=run('state')
    target=xyz(points['D5368'])
    gains={n:round(math.dist(origin[n],target)-math.dist(p,target),1) for n,p in coords(s).items()}
    print('pre-plant progress',gains,sorted(crossed),s['teamSeats'])
    assert len(roles(s,'support'))>=3 and not plant(s)
    assert gains['mid']>20 and gains['tunnel']>20 and max(gains['b1'],gains['b2'])>20
    assert ('tunnel','bLower') in crossed and any(z=='ct' for _,z in crossed) and any(z=='aShort' for _,z in crossed)
    run('exit')
    check('A 门两人、A 大报点者阵亡，中路和 B 区多路回防直至原下包时间')

def lost_observer():
    start('ct')
    squad('ct',5)
    squad('t',5)
    run('side ct')
    run('host 55 32 45')
    run('team dust2')
    for i in range(5):
        run('select t'+str(i))
        run('test-disable')
    run('select c0')
    run('position 103.5 18 82.5')
    key=next(k for k,v in zones.items() if v=='aSite')
    for n in range(3):run(f'test-report t{n} {key}')
    team_wait('signal',lambda s:len(roles(s,'support'))>=4,2)
    start_tick=run('kill')['roomTick']
    s=team_wait('past normal expiry',lambda s:s['roomTick']>=start_tick+140,12)
    print('lost observer',s['teamSeats'])
    assert len(roles(s,'support'))>=3 and not plant(s)
    run('exit')
    check('守点人阵亡后，远端支援不因普通报点过期而折返')

def pressure():
    start('ct')
    squad('ct',5)
    squad('t',5)
    run('side ct')
    run('host 55 32 45')
    run('team dust2')
    for i in range(5):
        run('select t'+str(i))
        run('test-disable')
    def report(n,zone):
        key=next(k for k,v in zones.items() if v==zone)
        return run('test-report t'+str(n)+' '+key)
    for _ in range(2):report(0,'aSite')
    time.sleep(.35)
    assert len(roles(run('state'),'support'))<=1
    report(1,'aShort')
    begin=report(2,'aLong')
    out=team_wait('early A assist',lambda st:len(roles(st,'support'))>=4,2)
    print('early rotation',out['roomTick']-begin['roomTick'],out['teamSeats'])
    assert not plant(out) and out['roomTick']-begin['roomTick']<=10
    origins={b['id']:xyz(b) for b in out['actors'] if b['role'].startswith('support ')}
    time.sleep(1.4)
    after=run('state')
    assert sum(b['id'] in origins and math.dist(origins[b['id']],xyz(b))>1 for b in after['actors'])>=3
    for n in range(3):last=report(n,'bSite')['roomTick']
    team_wait('rotation B',lambda s:sum(' bSite ' in v and v.startswith('support ') for v in s['teamSeats'].values())>=4,2)
    st=team_wait('reports expire',lambda s:len(roles(s,'push'))+len(roles(s,'defend'))==5 and not roles(s,'support'),15)
    assert st['roomTick']>=last+240
    run('exit')
    check('单目标去重、多人跨区域提前回防、转区与恢复原任务')

if __name__=='__main__':
    long_loss()
    sight('ct','t')
    sight('t','ct')
    pressure()
    lost_observer()
    push()
    push('aShort')
