"""Observe a complete unattended round in the isolated Dust2 client."""
import time
from check_actions import run,check
from check_demo import verify,restored

def observe(level):
    old=run('state')
    start=run('demo '+level)
    assert all(b['difficulty']==level.upper() for b in start['actors'])
    verify(start)
    ids={b['id'] for b in start['actors']}
    deadline=time.monotonic()+210
    last=None
    roles=set()
    while time.monotonic()<deadline:
        s=run('state')
        assert s['active'] and s['mode']=='SPECTATOR' and not s['side']
        bots=s['actors']
        assert sum(b['bombs'] for b in bots)<=1 and not s['hostBombs']
        elapsed=s['roomTick']-start['roomTick']
        if len(bots)==10 and ids.isdisjoint(b['id'] for b in bots):
            verify(s)
            print(level,'natural round ticks',elapsed,'roles',sorted(roles))
            assert elapsed>100 and 'carrier' in roles and 'defend' in roles
            before={b['name']:b['money'] for b in bots}
            time.sleep(3)
            after=run('state')
            assert after['mode']=='SPECTATOR'
            print('second round balances',[(b['name'],before[b['name']],b['money']) for b in after['actors']])
            assert any(b['money']<before[b['name']] or b['money']<1900 for b in after['actors'])
            restored(run('demo stop'),old)
            check('无人干预完成一局，比分结算后重新生成两队，观战保持并可退出')
            return
        roles.update(b['role'].split()[0] for b in bots)
        t=sum(b['side']=='t' for b in bots)
        key=(elapsed//300,t,len(bots)-t)
        if last!=key:
            print('tick',elapsed,'alive',key[1:],'roles',[b['role'].split()[0] for b in bots])
            last=key
        time.sleep(.5)
    raise AssertionError(('automatic next round timed out',elapsed,last))

if __name__=='__main__':
    observe('easy')
    observe('normal')
