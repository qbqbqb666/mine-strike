"""Walk every shortcut using the live map and the Bot's own collision movement."""
import math,time
from check_actions import run,check
from check_routes import nodes,xyz

def traverse(source,target,top):
    run('enter')
    run('side ct')
    run('host 105.5 18 66.5')
    run('spawn walker')
    x,y,z=xyz(nodes[source])
    run(f'host {x} {y+6} {z+4}')
    run(f'position {x} {y} {z}')
    time.sleep(.4)
    start=run('order-node 1 '+target)
    window='N105' in (source,target)
    samples=[]
    crossed=False
    while True:
        s=run('state')
        pt=xyz(s)
        elapsed=s['tick']-start['tick']
        samples.append((elapsed,*[round(a,2) for a in pt]))
        if math.dist(pt,top)<(.75 if window else 1.05):crossed=True
        if 'complete arrived' in s['decision'] or 'failed' in s['decision'] or elapsed>=(85 if window else 165):break
    ok=crossed and math.dist(pt,xyz(nodes[target]))<1.25 and 'complete arrived' in s['decision']
    print(source,target,'arrived via top',ok,s['decision'],samples[::4],samples[-1])
    run('exit')
    return ok

if __name__=='__main__':
    result=[traverse(*case) for case in [
       ('N331','N257',(72.6,14,45.9)),('N114','N143',(99.5,17,72.35)),('N230','N183',(101.5,17.5,94.5))]]
    assert all(result),result
    check('三处下层起步，实际踩箱登上平台，全程无坐标修正')
    for end,x in [('N315',113.5),('N124',114.5)]:
        for source,target in [('N105',end),(end,'N105')]:
            assert traverse(source,target,(x,17,11.5))
    check('B 狗洞左右两侧均可双向通过')
