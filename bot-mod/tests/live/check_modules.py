import json,math
from pathlib import Path
from check_actions import run,check
from check_teams import start,team_wait,roles
from check_round import spawn_team
from check_routes import xyz,nodes
from check_watch import points,zones
from check_endgame import b_start,actor

def fields(role):
    return dict(p.split('=',1) for p in role.split() if '=' in p)

def opening():
    config=json.loads((Path(__file__).resolve().parents[2]/'src/main/resources/minestrike-dust2-defense.json').read_text())
    posts={p['name']:p for p in config['posts']}
    start('ct')
    spawn_team('ct',5)
    run('host 55 32 45')
    run('team dust2')
    for i in range(120):
        s=team_wait('five homes',lambda st:sum(' home=' in job for job in st['teamSeats'].values())==5)
        groups=[[],[]]
        for name,job in s['teamSeats'].items():
            info=fields(job)
            home=info['home']
            groups[int(home in ('B','MID'))].append(name)
            if job.startswith('defend '):
                ring=posts[home]['circles'][int(info['ring'])-1]
                x,y,z=xyz(points[job.split()[1]])
                assert any((x-.5,y)==(px,py) and lo<=z-.5<=hi for px,py,lo,hi in ring),job
        counts=[len(set(group)&set(roles(s,'push'))) for group in groups]
        assert all(group and (len(group)>1 or count==0) for group,count in zip(groups,counts))
        if max(counts)>=2:break
        run('team next ct')
    print('open',i+1,counts,s['teamSeats'])
    assert max(counts)>=2
    run('exit')
    check('同组多人同时前压、单人留守、站位落在标注子区')

def turn():
    start('t')
    spawn_team('t',5)
    spawn_team('ct',3)
    run('host 55 32 45')
    begin=run('team dust2')['roomTick']
    for i in range(3):
        run('select ct'+str(i))
        run('test-disable')
    s=team_wait('opening',lambda st:len(roles(st,'carrier'))==1 and len(roles(st,'advance'))==3)
    name=roles(s,'carrier')[0]
    before={k:fields(v) for k,v in s['teamSeats'].items()}
    target=before[name]['site']
    print('initial',name,s['teamSeats'])
    key=next(k for k,z in zones.items() if z==target.lower()+'Site')
    team_wait('turn window',lambda st:st['roomTick']>=begin+70,8)
    for i in range(3):run(f'test-sight ct{i} {key}')
    def switched(st):
        if roles(st,'carrier')!=[name]:return False
        leader=fields(st['teamSeats'][name])
        if leader['site']==target:return False
        if not all(fields(st['teamSeats'][k]).get('site')==leader['site'] for k in roles(st,'escort')):return False
        for k in roles(st,'advance'):
            info=fields(st['teamSeats'][k])
            if info.get('intent')!=before[k].get('intent'):return False
            if info.get('intent') in ('GROUP','SPLIT'):
                if leader['site']!=info['site']:return False
                if (info.get('route')==leader.get('route'))!=(info['intent']=='GROUP'):return False
        return True
    s=team_wait('turn and follow',switched,5)
    print('turned',s['roomTick']-begin,s['teamSeats'])
    run('exit')
    check('三名不同目标的报点触发包匪转点，队友保留开局意图')

def rally():
    gates=['N019','N105','N270']
    positions=[(name,*xyz(nodes[key])) for name,key in zip(['door','window','tunnel'],gates)]
    ids,s=b_start(770,positions)
    initial=s['roomTick']
    print('rally start',initial,s['teamSeats'])
    arrived=set()
    departure={}
    while s['roomTick']-initial<100:
        for name in ['door','window','tunnel']:
            if 'waiting=entry' in s['teamSeats'].get(name,''):arrived.add(name)
            elif name in arrived:departure.setdefault(name,s['roomTick'])
        if len(departure)==3:break
        s=run('state')
    print('rally release',arrived,departure,s['teamSeats'])
    assert len(departure)==3 and len(set(departure.values()))==1
    s=team_wait('three entries leave',lambda st:all(math.dist(xyz(actor(st,i)),xyz(nodes[key]))>1.3 for i,key in zip(ids,gates)),6)
    print('movement',[round(math.dist(xyz(actor(s,i)),xyz(nodes[key])),1) for i,key in zip(ids,gates)])
    run('exit')
    check('B 门、狗洞、B 通三人到位后同一 tick 解除等待，均有实走位移')

if __name__=='__main__':
    opening()
    turn()
    rally()
