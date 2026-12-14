"""Observe movement, sound and attention in the real practice room."""
import math,time
from check_actions import run,check
from check_watch import facing,points
from check_decisions import ai,new
from check_teams import start,team_wait
from check_round import spawn_team
from check_dust import add
from check_endgame import actor
from check_routes import xyz
from check_modules import fields
from check_rally import read,pos

def listen(kind,level='NORMAL',moving=False,fighting=False):
    new()
    run('face -90 0')
    ai('on')
    run('test-skill '+level)
    listener=ai('order 1 guard S')['id']
    run('side ct')
    if fighting:
        run('wall on 103 66 1')
        other=add('front',109.5,18,66.5)['id']
        run('test-durable')
    source=add('sound',100.5,18,66.5)['id']
    run('host 101.5 18 69.5')
    run('face 90 0')
    run('side t')
    if kind=='RUN':run('test-sprint')
    if kind=='FIRE':time.sleep(.7)
    if moving:
        run('select solo')
        run('host 104.5 18 69.5')
        ai('order 2 move E')
        run('select sound')
        run('host 101.5 18 69.5')
    if not fighting:run('wall on 103 66 1')
    s0=run('state')
    before=actor(s0,listener)
    if fighting:assert before['contact']==other,before
    else:assert facing(before,-90,26),before
    s=run({'FIRE':'fire once','LAND':'jump','STEP':'walk 0 -1 7','RUN':'walk 0 1 9'}[kind])
    trace=[]
    while s['roomTick']-s0['roomTick']<100:
        a=actor(s,listener)
        trace.append((s['roomTick'],a))
        if fighting:
            target=actor(s,other)
            yaw=math.degrees(math.atan2(target['z']-a['z'],target['x']-a['x']))-90
            assert a['contact']==other and a['tracking'] and facing(a,yaw,15),a
            if s['roomTick']-s0['roomTick']>=22:break
        s=run('state')
    heard=[(t,a) for t,a in trace if a['sound']==kind and a['heard']>=s0['roomTick']]
    turns=[(t,a) for t,a in trace if not facing(a,-90,15)]
    print('sound',level,kind,'moving',moving,'fight',fighting,'source',pos(xyz(actor(s,source))),
          'start',s0['roomTick'],pos(xyz(before)),'heard',heard and heard[0][1]['heard']-s0['roomTick'],
          'first turn',turns and turns[0][0]-s0['roomTick'],
          'samples',[(t-s0['roomTick'],round(b['yaw']),round(b['x'],2),b['contact'],b['sound']) for t,b in trace[::6]])
    run('wall off 103 66 1')
    run('exit')
    assert heard and min(a['hp'] for t,a in trace)==before['hp']
    if not fighting:
        assert any(facing(a,90,35) for t,a in trace)
        assert all(a['contact']==-1 and not a['tracking'] and not a['shooting'] for t,a in trace)
        assert trace[-1][1]['until']<trace[-1][0]
        if moving:assert trace[-1][1]['x']>before['x']+1.4
        else:assert facing(trace[-1][1],-90,24)
    check(level+' '+kind+(' 交战期间保持原目标' if fighting else ' 隔墙转向、无伤害、无目击和到期恢复'))

def interaction_sound(kind):
    new('ct')
    run('position 109.5 18 66.5')
    run('face -90 0')
    ai('on')
    listener=ai('order 1 guard E')['id']
    run('side t')
    add('source',105.5,18,66.5)
    run('host 103.5 18 68.5')
    run('side ct')
    run('wall on 107 66 1')
    try:
        if kind=='RELOAD':
            time.sleep(.8)
            run('fire once')
            team_wait('real first sound',lambda s:actor(s,listener)['sound']=='FIRE',4)
            team_wait('back to guard',lambda s:facing(actor(s,listener),-90) and s['roomTick']>actor(s,listener)['until']+14,6)
            cmd='reload'
        elif kind=='THROW':
            run('budget 6000')
            run('buy THROWABLE 0')
            run('slot grenade')
            run('prime 105.5 18 77.5')
            cmd='throw weak'
        else:
            run('c4 take')
            run('slot c4')
            cmd='c4 plant'
        before=run('state')
        assert facing(actor(before,listener),-90)
        run(cmd)
        after=team_wait(kind,lambda s:actor(s,listener)['sound']==kind and facing(actor(s,listener),90,30),3)
        b=actor(after,listener)
        print(kind,listener,pos(xyz(b)),round(b['yaw']),after['roomTick']-before['roomTick'])
        assert b['contact']==-1 and b['hp']==actor(before,listener)['hp'] and not b['tracking']
        check(kind+' 测试房真实交互触发隔墙转向')
    finally:
        run('wall off 107 66 1')
        run('exit')

def defense():
    start('ct')
    spawn_team('ct',5)
    run('host 55 32 45')
    s=run('trace on')
    ids=[a['id'] for a in s['actors']]
    begin=run('team dust2')['roomTick']
    while s['roomTick']-begin<860:
        if s['roomTick']-begin>380:run('test-intel bOutside')
        time.sleep(.85)
        s=run('state')
    run('trace off')
    rows=read(ids)
    run('exit')
    crosses=pauses=moves=0
    for i,history in rows.items():
        stops=[]
        for tick,p,y,info,job in history:
            if not job.startswith('defend '):continue
            key=job.split()[1]
            if math.dist(p,xyz(points[key]))>1.35:continue
            if not stops or stops[-1][1]!=key:
                stops.append([info['ring'],key,tick-begin,tick-begin,pos(p),y,y])
            st=stops[-1]
            st[3]=tick-begin
            st[5]=min(st[5],y)
            st[6]=max(st[6],y)
        for a,b in zip(stops,stops[1:]):
            if a[0]!=b[0] and math.dist(a[4],b[4])>2:crosses+=1
            if a[3]>380 and math.dist(a[4],b[4])>1.3:moves+=1
        pauses+=sum(s[3]-s[2]>35 and s[6]-s[5]>12 for s in stops)
        print('defense',i,[(s[:5],round(s[6]-s[5])) for s in stops])
    assert crosses and pauses and moves,(crosses,pauses,moves)
    check('实走跨圈、停留观察、远端报点时继续换位')

if __name__=='__main__':
    for level in ('EASY','NORMAL','HARD'):listen('STEP',level)
    listen('FIRE')
    listen('RUN')
    listen('LAND')
    listen('FIRE',moving=True)
    listen('FIRE',fighting=True)
    for kind in ('RELOAD','THROW','INTERACT'):interaction_sound(kind)
    defense()
