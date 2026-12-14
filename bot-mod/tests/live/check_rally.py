"""Measure entry crossings from server-tick positions in the cloned map."""
import math
from check_actions import run,check,room
from check_dust import add,plant
from check_endgame import install,b_start,actor
from check_routes import nodes,xyz,data
from check_teams import team_wait,roles
from check_modules import fields

def inside(site,p):
    return any(x==math.floor(p[0]) and abs(p[1]-y)<1 and lo<=math.floor(p[2])<=hi
               for x,y,lo,hi in data['regions'][site.lower()+'Site']['spans'])

def crossed(gate,p):
    axis,sign={'N019':(2,-1),'N105':(2,-1),'N270':(0,1),
               'N114':(2,-1),'N034':(0,1),'N027':(0,1)}[gate]
    return sign*(math.floor(p[axis])-math.floor(xyz(nodes[gate])[axis]))>0

def read(ids):
    rows={i:[] for i in ids}
    for line in (room/'trace').read_text().splitlines():
        tick,who,x,y,z,yaw,job=line.split(' ',6)
        if int(who) in rows:
            rows[int(who)].append((int(tick),(float(x),float(y),float(z)),float(yaw),fields(job),job))
    return rows

def pos(p):return tuple(round(x,2) for x in p)

def run_case(site,starts,fuse=770,death=False,distinct=3):
    places=[('c'+str(i),*(xyz(nodes[key]) if isinstance(key,str) else key)) for i,key in enumerate(starts)]
    run('trace on')
    if site=='B':
        ids,s=b_start(fuse,places)
    else:
        install()
        run('kill')
        run('side ct')
        run('fuse '+str(fuse+10))
        ids=[add(*p)['id'] for p in places]
        run('host 55 32 45')
        s=run('fuse '+str(fuse))
    begin=s['roomTick']
    print('case',site,starts,ids,begin,s['teamSeats'])
    if death:
        team_wait('first waiting',lambda st:'waiting=entry' in st['teamSeats']['c0'])
        run('select c2')
        run('kill')
        ids=ids[:2]
    s=team_wait('finish',lambda st:not plant(st) or plant(st)['bomb']=='DEFUSED' or roles(st,'hold'),fuse/20+8)
    run('trace off')
    rows=read(ids)
    print('end',s['roomTick']-begin,plant(s),s['teamSeats'])
    run('exit')
    arrivals=[]
    departures=[]
    waits=[]
    gates=set()
    for i,history in rows.items():
        gated=[r for r in history if 'gate' in r[3]]
        if not gated and fuse<500 and i!=ids[0]:
            assert any(r[4].startswith("save ") for r in history)
            print('late',i,'save',pos(history[-1][1]))
            continue
        assert gated,(i,history[:4],history[-2:])
        first=gated[0]
        gate=first[3]['gate']
        center=xyz(nodes[gate])
        gates.add(gate)
        dist=lambda r:math.dist(r[1],center)
        entered=next((r for r in history if inside(site,r[1])),None)
        leave=next((r for r in gated if 'release' in r[3]),None)
        arrived=next((r for r in history if dist(r)<=1.15),None)
        wait=[r for r in gated if 'waiting' in r[3]]
        print('track',i,'start',pos(history[0][1]),first[3].get('route','direct'),gate,'eta',(int(first[3]['eta'])-begin if int(first[3]['eta']) else None),
              'arrive',arrived and arrived[0]-begin,'waiting',wait and wait[0][0]-begin,len(wait),'release',
              leave and (leave[0]-begin,leave[3]['release'],pos(leave[1])),'inside',entered and (entered[0]-begin,pos(entered[1])),
              'last',pos(history[-1][1]),'steps',len(history))
        assert all(a[0]+1==b[0] for a,b in zip(history,history[1:]))
        assert all(math.dist(a[1],b[1])<1.6 for a,b in zip(history,history[1:]))
        if fuse<500:
            assert leave and leave[3]['release'] in ('urgent','late','deadline','interaction','together')
            if i==ids[0]:assert len(wait)<28 and entered and entered[0]-begin<125
            continue
        assert dist(history[0])>1.5 and arrived and wait and leave and entered,(i,history[-1])
        assert arrived[0]<=wait[0][0]+1 and entered[0]>leave[0]
        held=[r for r in history if wait[0][0]<=r[0]<leave[0]]
        assert len(wait)==len(held) and max(map(dist,held))<=1.55
        assert all(not inside(site,r[1]) for r in history if r[0]<leave[0])
        arrivals.append(arrived[0])
        departures.append(leave[0])
        waits.append(len(wait))
        after=next(r for r in history if r[0]==leave[0]+24)
        direction=[(a-b)/math.dist(center,after[1]) for a,b in zip(after[1],center)]
        advance=max(sum((x-y)*w for x,y,w in zip(r[1],center,direction)) for r in held)
        assert not any(crossed(gate,r[1]) for r in held),(i,gate,advance)
        print('max forward',round(advance,3),'held radius',round(max(map(dist,held)),2),'yaw',round(max(r[2] for r in held)-min(r[2] for r in held),1),
              'at +24',pos(after[1]),'moved',round(math.dist(leave[1],after[1]),2))
        assert math.dist(leave[1],after[1])>1.3
    if departures:
        assert max(departures)-min(departures)<=1 and min(departures)>=max(arrivals)
        if not death and len(ids)>1:
            print('arrival gap',max(arrivals)-min(arrivals),'waits',waits,'gates',gates)
            assert len(gates)==distinct
            if site=='B':assert max(arrivals)-min(arrivals)>64 and max(waits)>64
    assert plant(s) and plant(s)['bomb']=='DEFUSED' or not plant(s) and s['roomTick']-begin<fuse
    assert roles(s,'hold') or plant(s) and plant(s)['bomb']=='DEFUSED'
    check(site+' 实走、入口边界与目标结算 '+str(starts))

def contact():
    ids,s=b_start(640,[('first',99.5,14,18.5),('far',*xyz(nodes['N008']))])
    run('side t')
    run('select first')
    waiting=team_wait('wait before contact',lambda st:'waiting=entry' in st['teamSeats']['first'])
    hit=run('hit-from-host')
    released=team_wait('react to contact',lambda st:all('release=contact' in r for r in st['teamSeats'].values()),2)
    responded=team_wait('actual motion',lambda st:math.dist(xyz(actor(st,ids[0])),xyz(actor(waiting,ids[0])))>2,5)
    assert released['roomTick']-hit['roomTick']<=4
    print('contact',ids,hit['roomTick'],released['roomTick'],pos(xyz(actor(waiting,ids[0]))),pos(xyz(actor(responded,ids[0]))))
    run('exit')
    check('入口受击后解除等待并实际行动')

def interacting():
    ids,s=b_start(640,[('first',110.5,15,.5)])
    active=team_wait('alone inside',lambda st:plant(st) and plant(st)['progress']>0,4)
    extra=add('second',99.5,14,18.5)['id']
    run('host 55 32 45')
    joined=team_wait('cover',lambda st:'second' in roles(st,'retake') and 'waiting' not in st['teamSeats']['second'],3)
    walked=team_wait('support motion',lambda st:math.dist(xyz(actor(st,extra)),xyz(actor(joined,extra)))>2,5)
    assert actor(walked,ids[0])['hp']==actor(active,ids[0])['hp']
    assert plant(walked)['progress']>plant(active)['progress']
    assert 'first' in roles(walked,'defuser') and 'waiting' not in walked['teamSeats']['second']
    print('interaction',ids,extra,joined['teamSeats'],pos(xyz(actor(walked,extra))))
    done=team_wait('completed interaction',lambda st:len(roles(st,'hold'))==2,12)
    assert done['roomTick']-active['roomTick']<=208 and (not plant(done) or plant(done)['bomb']=='DEFUSED')
    run('exit')
    check('单人已在包点、队友到场不打断交互且继续移动')

def obstruction():
    install()
    run('kill')
    run('side ct')
    run('wall on 102 66 1')
    try:
        run('fuse 770')
        first=add('first',*xyz(nodes['N025']))['id']
        late=add('blocked',*xyz(nodes['N033']))['id']
        run('host 55 32 45')
        entered=team_wait('registered',lambda st:'gate=N032' in st['teamSeats']['blocked'],3)
        released=team_wait('failed approach',lambda st:'release=blocked' in st['teamSeats']['first'],10)
        moved=team_wait('action after obstacle',lambda st:inside('A',xyz(actor(st,first))),18)
        assert math.dist(xyz(actor(moved,first)),xyz(actor(released,first)))>2
        assert not inside('A',xyz(actor(released,late)))
        print('blocked',first,late,entered['roomTick'],released['roomTick'],pos(xyz(actor(released,late))),moved['roomTick'])
    finally:
        run('wall off 102 66 1')
    done=team_wait('finished',lambda st:len(roles(st,'hold'))==2,15)
    assert not plant(done) or plant(done)['bomb']=='DEFUSED'
    run('exit')
    check('A 小入口临时受阻，先到队员解除等待并进点完成目标')

if __name__=='__main__':
    run_case('B',[(99.5,14,18.5),(113.5,16,15.5),'N154'])
    run_case('A',['N025','N035','N061'])
    run_case('B',[(99.5,14,18.5),(98.5,14,18.5),'N154'],death=True)
    run_case('B',[(99.5,14,18.5),'N154'],356)

    run_case('B',[(99.5,14,18.5),(98.5,14,18.5),'N008'],640,distinct=2)
    contact()
    interacting()
    obstruction()
