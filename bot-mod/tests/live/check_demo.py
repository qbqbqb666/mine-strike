"""Exercise the public spectator command on the copied Dust2 save."""
import time, math
from check_actions import run, check
from check_teams import start,team_wait

def roster(s):
    return {b['name']:b for b in s['actors']}

def verify(s):
    assert s['active'] and s['snapshot'] and s['mode']=='SPECTATOR' and s['side']==''
    assert len(roster(s))==len(s['actors'])==10
    assert sum(b['side']=='ct' for b in s['actors'])==5
    assert sum(b['bombs'] for b in s['actors'])==1 and s['hostBombs']==0
    assert all(b['role']!='off' for b in s['actors'])
    assert len({b['id'] for b in s['actors']})==len({b['actor'] for b in s['actors']})==10

def next_round(s,limit=9):
    before={b['id'] for b in s['actors']}
    until=time.monotonic()+limit
    while time.monotonic()<until:
        state=run('state')
        if len(state['actors'])==10 and not before.intersection(b['id'] for b in state['actors']):
            verify(state)
            return state
        time.sleep(.15)
    raise AssertionError(('no fresh roster',state['mode'],[(b['name'],b['role']) for b in state['actors']]))

def restored(s,old):
    assert not s['active'] and not s['actors'] and not s['snapshot']
    assert s['mode']==old['mode'] and s['hostGuns']==old['hostGuns']
    assert math.dist([s[k] for k in ('hostX','hostY','hostZ')],[old[k] for k in ('hostX','hostY','hostZ')])<.5

def smoke():
    old=run('state')
    s=run('demo')
    verify(s)
    team_wait('10 personal decisions',lambda st:sum('autonomous' in b['role'] for b in st['actors'])==10,4)
    assert run('demo status')['actors']
    verify(run('demo'))
    check('一条指令，10 个独立实体，双方各 5 个，观众不占席，重复指令不增员')
    run('add',0);run('clear',0);run('team next ct',0)
    run('side t')
    for option in ['easy','hard','normal']:
        verify(run('demo '+option))
    run('walkclient 8')
    team_wait('free flight',lambda s:s['walked']>0 and abs(s['hostX']-54.5)>.1,5)
    run('host 3 46 15')
    time.sleep(1.2)
    v=run('state')
    assert v['side']=='' and abs(v['hostX']-3)<.2 and abs(v['hostY']-46)<.3
    assert sum(math.hypot(b['x']-roster(s)[n]['x'],b['z']-roster(s)[n]['z'])>.5 for n,b in roster(v).items())>=8
    check('自由移动镜头、实体独立行动、难度修改和观战隔离')
    for side in ['ct','t']:
        prev=run('state')
        run('end-demo-side '+side)
        s=next_round(prev)
        survivors=[b for b in s['actors'] if b['side']!=side]
        assert all(b['money']>0 for b in s['actors'])
        assert len(survivors)==5 and all('BenchStamp' in b['bag'] and b['name'] in b['bag'] for b in survivors)
        assert all('BenchStamp' not in b['bag'] for b in s['actors'] if b['side']==side)
        assert abs(s['hostX']-3)<.2
    check('两个方向全员出局后自动重开，存活者保留原物品、阵亡者重置、余额结转与单个目标物品')
    restored(run('demo stop'),old)
    s=run('enter');verify(run('demo hard'));restored(run('exit'),old)
    check('直接启动和室内启动均可退出，恢复位置、背包和游戏模式')
    run('enter');run('spawn existing');run('demo',0)
    assert len(run('state')['actors'])==1
    run('exit')
    check('已有测试实体时不覆盖原测试')

def mixed():
    start('ct')
    run('host 102 12 61')
    run('spawn alpha')
    run('host 103 12 65')
    run('spawn bravo')
    run('host 90 18 66')
    run('team dust2 auto CT01',0)
    run('team dust2')
    run('team site A',0)
    s=team_wait('both autonomous',lambda s:all('autonomous' in role for role in s['teamSeats'].values()),3)
    alpha=s['teamSeats']['alpha'].split()[:3]
    run('select bravo')
    run('order-node 100 N030')
    time.sleep(.6)
    after=run('state')['teamSeats']
    assert after['bravo']=='manual v100' and after['alpha'].split()[:3]==alpha,after
    run('kill')
    time.sleep(.5)
    assert run('state')['teamSeats']['alpha'].split()[:3]==alpha
    run('team intel A')
    s=team_wait('mixed last bot',lambda s:s['teamSeats']['alpha'].startswith('support '),3)
    assert s['side']=='ct' and ' aSite ' in s['teamSeats']['alpha'] and 'autonomous' in s['teamSeats']['alpha']
    run('host 103 12 65')
    run('spawn charlie')
    s=team_wait('teammate joined',lambda s:'autonomous' in s['teamSeats']['charlie'],3)
    assert 'autonomous' in s['teamSeats']['alpha']
    run('exit')
    check('真人队友存活时 2→1→2 持续个人决策，队友退出不重派，拒绝全队模板和强制选点')
    start('t')
    run('host 2 18 34')
    run('spawn lone')
    run('side ct')
    run('host 105 18 70')
    run('team dust2')
    team_wait('normal job',lambda s:s['teamSeats']['lone'].startswith('carrier '),3)
    run('short-clock 65')
    team_wait('save',lambda s:s['teamSeats']['lone'].startswith('save '),2)
    run('exit')
    check('主武器在身且剩余时间不足时，从正常任务切换为保枪')

if __name__=='__main__':
    smoke()
    mixed()
