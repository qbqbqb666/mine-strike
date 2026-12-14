"""A full autonomous attack and a two-team server tick sample in a disposable practice world."""
import time
from check_actions import run,check
from check_teams import team_wait,start,roles
from check_routes import data
from check_dust import add,plant

def spawn_team(side,size):
    run('side '+side)
    for i,slot in enumerate(data['spawnpoints'][side][:size]):
        x,y,z=slot['Position']
        add(side+str(i),x+.5,y,z+.5)

def attack():
    start('t')
    spawn_team('t',3)
    run('host 55 15 43')
    first=run('team dust2')
    team_wait('3 individual choices',lambda st:sum('autonomous' in v for v in st['teamSeats'].values())==3)
    s=team_wait('automatic commitment',lambda s:len(roles(s,'carrier'))==len(roles(s,'escort'))==1,15)
    print('Auto',s['teamSeats'],flush=True)
    s=team_wait('autonomous plant from spawn',lambda s:plant(s) and len(roles(s,'postplant'))==3,95)
    print('Auto',plant(s),'elapsed ticks',s['tick']-first['tick'],flush=True)
    run('exit')
    check('三人从出生区展开、自动选点、真实安装并自主守包')

def mixed():
    start('t')
    spawn_team('t',5)
    spawn_team('ct',5)
    run('host 55 15 43')
    now=time.monotonic()
    s=run('team dust2')
    initial=s['tick']
    s=team_wait('all autonomous',lambda st:sum('autonomous' in v for v in st['teamSeats'].values())==10)
    assert len(roles(s,'defend'))+len(roles(s,'push'))==5 and len(roles(s,'carrier'))==1
    for _ in range(18):
        time.sleep(1)
        s=run('state')
        assert len(roles(s,'carrier'))<=1 and len(roles(s,'recover'))<=1 and len(roles(s,'defuser'))<=1
    elapsed=time.monotonic()-now
    print('10 bots',s['tick']-initial,'ticks /',round(elapsed,2),'seconds, avg',round((s['tick']-initial)/elapsed,2),'TPS',s['teamSeats'],flush=True)
    assert s['tick']>initial+160
    run('exit')
    check('5+5 bot 同场短测、独占任务、房间清理')

if __name__=='__main__':
    attack()
    mixed()
