"""Check independent opening choices and physically walk the selected routes in the copy."""
from collections import Counter
import math,time
from check_actions import run,check
from check_dust import add
from check_round import spawn_team
from check_teams import start,team_wait,roles
from check_routes import data,xyz,nodes

def field(b,key):
    return b['role'].partition(key+'=')[2].split(' ')[0]

def openings():
    intents=Counter()
    split=0
    for turn in range(5):
        start('t')
        spawn_team('t',5)
        run('host 55 28 44')
        run('team dust2')
        first=team_wait('5 T active',lambda s:len(roles(s,'advance'))==3 and len(roles(s,'escort'))==len(roles(s,'carrier'))==1,3)
        old={b['id']:b['role'].split()[3] for b in first['actors'] if b['role'].startswith('advance ')}
        choices=[field(b,'intent') for b in first['actors'] if b['id'] in old]
        intents.update(choices)
        paths={field(b,'route') for b in first['actors'] if not b['role'].startswith('escort ')}
        s=team_wait('after review',lambda st:st['roomTick']-first['roomTick']>=110,9)
        assert old=={b['id']:b['role'].split()[3] for b in s['actors'] if b['role'].startswith('advance ')}
        s=team_wait('walk',lambda st:st['roomTick']-first['roomTick']>=200,10)
        pts=[xyz(b) for b in s['actors']]
        gap=max(math.dist(a,b) for a in pts for b in pts)
        print('T start',turn,choices,sorted(paths),'max gap',round(gap,1))
        if len(paths)>1 and gap>10:split+=1
        run('exit')
    print('T intents',intents,'split',split,'of 5')
    assert split and len(intents)>=2 and not intents['']
    check('个人开局通过第 100 tick，实际走位出现分路')

stops={
    'A':{'LONG_LOOP':['N046','N058','N061','N027','N028'],'MID_SHORT':['N046','N038','N257'],
         'MID_BOX':['N046','N331','N257'],'CT_BOX':['N024','N114','N143'],
         'RAMP_BOX':['N024','N230','N282'],'RAMP':['N024','N027','N028','N029']},
    'B':{'DOOR':['N019','N139'],'WINDOW':['N105','N315'],'LOWER':['N154','N050','N270']}
}

def walk(site,need):
    starts=('N020','N138','N275','N074','N019')
    start('ct')
    for idx,key in enumerate(starts):
        add('c'+str(idx),*xyz(nodes[key]))
    run('side t')
    add('t0',-.5,18,32.5)
    add('t1',3.5,18,32.5)
    run('side ct')
    run('host 55 32 45')
    run('team dust2')
    def report():
        for name in ('t0','t1'):
            s=run('test-report '+name+(' D5368' if site=='A' else ' D693'))
        return s['roomTick']
    for attempt in range(60):
        if attempt:
            run('team next ct')
            for idx,key in enumerate(starts):
                run('select c'+str(idx))
                run('position '+' '.join(map(str,xyz(nodes[key]))))
        for name in ('t0','t1'):
            run('select '+name)
            run('test-disable')
        last=report()
        s=team_wait('5 support '+site,lambda st:len(roles(st,'support'))==5,2)
        chosen={b['id']:field(b,'route') for b in s['actors'] if b['side']=='ct'}
        if set(need)<=set(chosen.values()):break
    else:raise AssertionError((need,chosen))
    print('CT draw',site,attempt+1,chosen)
    begin=s['roomTick']
    seen={i:[] for i in chosen}
    done=set()
    spans=data['regions'][site.lower()+'Site']['spans']
    limit=1100 if 'LONG_LOOP' in chosen.values() else 820
    while s['roomTick']-begin<limit:
        if s['roomTick']-last>=39:last=report()
        for b in s['actors']:
            i=b['id']
            route=chosen.get(i)
            if not route or route in done:continue
            path=stops[site][route]
            pos=xyz(b)
            n=len(seen[i])
            if n<len(path) and math.dist(pos,xyz(nodes[path[n]]))<1.65:seen[i].append(path[n])
            if seen[i]==path and any(int(pos[0]//1)==x and abs(y-pos[1])<1 and lo<=pos[2]//1<=hi for x,y,lo,hi in spans):
                done.add(route)
                print('CT reached',site,i,route,seen[i],s['roomTick']-begin,'ticks')
        if set(need)<=done:break
        time.sleep(.07)
        s=run('state')
    print('CT tracks',site,seen)
    run('exit')
    return done

def rotations(site):
    left=list(stops[site])
    for _ in range(4):
        done=walk(site,left[:3])
        left=[route for route in left if route not in done]
        if not left:break
    assert not left,left
    check('沙地出发，按顺序实际经过各入口到达 '+site+' 区')

if __name__=='__main__':
    rotations('A')
    rotations('B')
    openings()
