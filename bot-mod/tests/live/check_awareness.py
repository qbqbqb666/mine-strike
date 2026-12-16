"""Controlled encounters and physical observation in the copied Dust2 world."""
import math,time
from check_actions import run,check
from check_dust import add
from check_decisions import new,ai
from check_watch import facing

def steps(quiet=False,wall=False):
    new()
    run('face -90 0')
    ai('on')
    guard=ai('order 1 guard S')
    run('side ct')
    add('visitor',94.5 if wall else 96.5,18,66.5)
    run('host 96 18 69.5' if wall else 'host 98 18 69.5')
    run('face -90 0')
    if quiet:run('crouch')
    if wall:run('wall on 103 66')
    run('side t')
    initial=run('walk 0 1 8' if wall else 'walk 0 1 16')
    samples=[]
    while True:
        s=run('state')
        g=next(a for a in s['actors'] if a['id']==guard['id'])
        samples.append((s['tick']-initial['tick'],round(g['yaw']),g['contact']))
        if samples[-1][0]>=24:break
    print('steps',quiet,wall,round(s['x']-initial['x'],2),samples[::3])
    assert s['x']>initial['x']+.3
    if quiet:
        assert all(abs(y+90)<8 and c==-1 for _,y,c in samples)
    else:
        assert any(abs(y+90)>35 for _,y,c in samples)
    if wall:
        assert all(c==-1 for _,_,c in samples),samples
        run('wall off 103 66')
    run('exit')

def encounter(level,side):
    roster=run('demo '+level)['actors']
    subject=next(b for b in roster if b['side']=='ct')
    target=next(b for b in roster if b['side']=='t' and not b['bombs'])
    start=run(f"demo-pair {subject['id']} {target['id']} {side}")
    trace=[]
    while True:
        s=run('state')
        b=next(a for a in s['actors'] if a['id']==subject['id'])
        assert b['difficulty']==level.upper()
        elapsed=s['roomTick']-start['roomTick']
        dx=math.hypot(b['x']-105.5,b['z']-66.5)
        trace.append((elapsed,round(b['yaw']),round(dx,2),b['contact'],b['waiting']))
        if b['contact']==target['id'] or elapsed>32:break
    print('demo',level,side,'ticks, yaw, displacement, contact, recognition',trace[::3],trace[-1])
    assert b['contact']==target['id'] and elapsed<=(12 if side=='front' else 18)
    assert facing(b,90 if side=='rear' else -90,38)
    if side=='rear':assert max(x[2] for x in trace)>.15
    run('demo stop')

if __name__=='__main__':
    steps()
    steps(True)
    steps(wall=True)
    check('真实脚步与近处薄墙脚步触发转向，隔墙不锁敌，静步不触发')
    for level in ['easy','normal','hard']:
        for side in ['front','rear']:encounter(level,side)
    check('三档 demo 实际近遇、受击转身、位移与确认')
