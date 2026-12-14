"""Check both directions with Minecraft's native pathfinder, distinct from physical traversal."""
import time
from collections import defaultdict
from check_actions import run, check
from check_routes import data, nodes, xyz

def flood(edges):
    reached=set()
    queue=[next(iter(nodes))]
    while queue:
        key=queue.pop()
        if key not in reached:
            reached.add(key)
            queue.extend(edges[key])
    return set(nodes)-reached

def check_all():
    run('enter')
    run('side ct')
    run('host 55 15 43')
    run('spawn probe')
    time.sleep(1.5)
    outgoing=defaultdict(list)
    for edge in data['navigation']['edges']:
        a,b=edge['from'],edge['to']
        outgoing[a].append(b)
        outgoing[b].append(a)
    good=defaultdict(list)
    reverse=defaultdict(list)
    failures=[]
    for source,ends in outgoing.items():
        args=' '.join(str(v) for k in [source,*ends] for v in xyz(nodes[k]))
        result=run('check-links '+args)['reachable']
        assert len(result)==len(ends)
        for key,ok in zip(ends,result):
            if ok=='1':
                good[source].append(key)
                reverse[key].append(source)
            else:
                failures.append((source,key))
    run('exit')
    count=sum(map(len,outgoing.values()))
    print('Native paths',count-len(failures),'/',count,'failed',failures,flush=True)
    missing=flood(good)|flood(reverse)
    print('Disconnected',sorted(missing),flush=True)
    assert not missing, sorted(missing)
    assert not failures, failures
    check('全图导航点双向可达，使用原生路径计算检查')

if __name__=='__main__':
    check_all()
