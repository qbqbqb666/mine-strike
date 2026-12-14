"""Real path navigation with no position correction during a route."""
import json, math, time
from pathlib import Path
from check_actions import run, check
from check_decisions import wait_for

data=json.loads((Path(__file__).resolve().parents[2]/'maps/dust2/Dust2-区域与功能点.json').read_text())
nodes=data['navigation']['nodes']

def xyz(p):
    return tuple(p[k] for k in 'xyz')

def nearest(p):
    return min(nodes,key=lambda k:math.dist(xyz(nodes[k]),p))

def test(side,places):
    run('enter')
    run('side '+side)
    run('host 105.5 18 66.5')
    run('spawn walker')
    x,y,z=data['spawnpoints'][side][0]['Position']
    run('host 55 15 44')
    run(f'position {x+.5} {y} {z+.5}')
    time.sleep(.6)
    for v,place in enumerate(places,1):
        node=nearest(xyz(data['points'][place]))
        target=xyz(nodes[node])
        s=run(f'order-node {v} {node}')
        print(side,tuple(round(x,2) for x in xyz(s)),'->',node,target,flush=True)
        start=s['tick']
        s=wait_for('route '+node,lambda s:'complete arrived' in s['decision'] or 'failed' in s['decision'],85)
        print(s['decision'],xyz(s),s['tick']-start,'ticks',flush=True)
        assert math.dist(xyz(s),target)<1.2
        check(side+' 实图到达 '+place)
    run('exit')

if __name__=='__main__':
    test('t',['A1','B1'])
    test('ct',['B1','A1'])
    test('t',['B1'])
    test('ct',['A1'])
