"""Inspect real shop transactions, purchases and carried slots inside the clone."""
import time
from collections import Counter
from check_actions import run,check
from check_demo import next_round,verify
from check_teams import start
from check_dust import add
from check_routes import data

snipers={'daffas_arsenal:ssg69','mcs2:cs_awp'}
rifles={'mcs2:cs_ak','mcs2:cs_m4a1s','mcs2:cs_m4a4','suffuse:qbu191','rainforest:famas','maxstuff:aug_a2','ronmc:g36c'}
mid={'tacz:m870','ronmc:m1014','ronmc:p90','maxstuff:hk_mp5sd','daffas_arsenal:harpa9','daffas_arsenal:makten_single','suffuse:pp19'}
starter={'t':'mcs2:cs_glock','ct':'mcs2:cs_usp'}

def loadouts(s,side):
    return [(b['name'],b['budget'],b['reserve'],b['money'],b['main'],b['pistol'],b['vest']) for b in s['actors'] if b['side']==side]

def settled(s):
    while run('state')['roomTick']-s['roomTick']<22:time.sleep(.08)
    s=run('state')
    for side in ('t','ct'):
        row=loadouts(s,side)
        if not row:continue
        print(side,row)
        assert len(row)==5 and all(money>=reserve>=0 for _,_,reserve,money,*_ in row)
        assert sum(gun in snipers for *_,gun,secondary,vest in row)<=1
    return s

def team(side,money):
    start(side)
    for i,p in enumerate(data['spawnpoints'][side][:5]):
        x,y,z=p['Position']
        add('member'+str(i),x+.5,y,z+.5)
    run('host 55 32 45')
    raw=run('test-wallet '+str(money))
    assert all(not b['main'] and b['pistol']==starter[side] for b in raw['actors']),loadouts(raw,side)
    s=settled(run('team dust2'))
    bots=s['actors']
    assert all(b['money']<=money for b in bots)
    if money>=7000:
        assert sum(b['main']=='mcs2:cs_awp' for b in bots)==1
        assert all(b['vest'] and b['main'] in rifles|snipers|mid for b in bots)
    elif money<650:
        assert all(b['money']==money and not b['main'] and b['pistol']==starter[side] for b in bots)
    else:
        assert all((not b['main'] or b['main'] in mid) and (b['money']==money or b['vest']) for b in bots)
    before=loadouts(s,side)
    time.sleep(.65)
    assert before==loadouts(run('state'),side)
    run('exit')
    return Counter(b['main'] or b['pistol'] for b in bots)

def rounds():
    s=run('demo easy')
    verify(s)
    first=settled(s)
    assert all(not b['main'] and b['money'] in (150,800) for b in first['actors'])
    for n,loser in enumerate(['ct','ct','t','t'],2):
        old={b['name']:b for b in s['actors']}
        run('end-demo-side '+loser)
        s=settled(next_round(s))
        for b in s['actors']:
            prev=old[b['name']]
            if b['side']!=loser and prev['main']:assert b['main']==prev['main']
        if n==2:
            saves=[b['name'] for b in s['actors'] if b['side']=='t' and not b['main'] and b['reserve']>0]
            assert saves or any(b['main'] in snipers for b in s['actors'] if b['side']=='t')
        if n==3:
            assert sum(b['main'] in snipers for b in s['actors'] if b['side']=='t')==1
            if saves:assert any(b['name'] in saves and b['main']=='mcs2:cs_awp' for b in s['actors'])
    run('demo stop')
    check('EASY 五轮经济、存活装备、结转资金、攒钱或过渡、每队最多一个狙位')

if __name__=='__main__':
    for side in ['t','ct']:
        team(side,200)
        team(side,8000)
    check('低余额不消费，充足预算两队各一狙、补甲及分类选购')
    choices=Counter()
    for i in range(4):
        for side in ['t','ct']:choices.update(team(side,2350))
    print('ECO choices',choices)
    assert mid.intersection(choices) and set(choices)-mid-set(starter.values())
    check('有限购买可以替换出生手枪或选用中档商品，窗口内不重复交易')
    rounds()
