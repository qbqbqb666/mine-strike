"""Phase 4 checks against the copied map, real inventory and objective entity."""
import time
from check_actions import run,check
from check_teams import roles,team_wait,start,held_by

def add(name,x,y,z):
    run(f'host {x} {y} {z}')
    return run('spawn '+name)

def plant(s):
    return next((d for d in s['entities'] if d.get('bomb')),None)

def sites():
    start('t')
    add('planter',103.5,18,82.5)
    run('host 90 18 66')
    s=run('team dust2')
    team_wait('personal carrier',lambda st:roles(st,'carrier')==['planter'])
    assert held_by('planter')
    def installed(st):
        assert not roles(st,'escort'),st['teamSeats']
        return plant(st) and roles(st,'postplant')
    s=team_wait('real A',installed,25)
    p=plant(s)
    assert 100<=p['x']<108 and 84<=p['z']<92,p
    print('A',p,flush=True)
    run('kill')
    run('side ct')
    add('a',101.5,18,83.5)
    add('b',106.5,18,80.5)
    run('host 90 18 66')
    s=team_wait('retake',lambda s:len(roles(s,'defuser'))==1 and len(roles(s,'retake'))==1 and plant(s)['progress']>0,20)
    run('select '+roles(s,'defuser')[0])
    run('kill')
    team_wait('take over',lambda s:len(roles(s,'defuser'))==1 and plant(s)['progress']>.05,15)
    team_wait('end',lambda s:len(roles(s,'hold'))==1,17)
    run('team next ct')
    s=team_wait('new round',lambda s:len(roles(s,'defend'))==1 and not plant(s))
    run('exit')
    check('真实 A 区安装、唯一回防负责人、阵亡接替、原生拆除与下一局')

def opening():
    start('ct')
    for i in range(5):
        add('ct'+str(i),101.5+(i%2)*2,12,60.5+i//2*2)
    run('host 57 15 39')
    s=run('team dust2')
    def opened(s):return len(roles(s,'defend'))+len(roles(s,'push'))==5
    s=team_wait('opening',opened)
    assert all('autonomous' in v for v in s['teamSeats'].values()) and len({v.split()[1] for v in s['teamSeats'].values()})==5,s['teamSeats']
    run('team intel A')
    run('side t')
    team_wait('last opponent',lambda s:len(roles(s,'support'))==5,3)
    run('side ct')
    team_wait('intel expires',opened,6)
    for i in range(6):
        run('team intel aShort')
        s=run('team next t')
        team_wait('fresh personal goals',opened)
    run('team off')
    assert all(x=='off' for x in run('state')['teamSeats'].values())
    run('exit')
    check('五人随机占位、仅剩一人 A 报点、过期恢复、连续六次换局和退出')

def recovery():
    start('t')
    add('carrier',65.5,15,0.5)
    run('host 63 15 0.5')
    run('c4 take')
    add('second',60.5,15,0.5)
    add('third',58.5,15,0.5)
    run('host 52 15 5')
    run('team dust2')
    team_wait('carrier',lambda s:roles(s,'carrier')==['carrier'])
    run('select carrier')
    run('kill')
    team_wait('one recovery',lambda s:len(roles(s,'recover'))==1)
    s=team_wait('carry again',lambda s:len(roles(s,'carrier'))==1 and len(roles(s,'escort'))==1,25)
    assert held_by(roles(s,'carrier')[0])
    s=team_wait('B plant',lambda s:plant(s) and len(roles(s,'postplant'))==2,58)
    p=plant(s)
    assert 108<=p['x']<120 and -2<=p['z']<11,p
    print('B',p,flush=True)
    run('exit')
    check('B 洞掉包折返、唯一回收、接替后沿全图导航安装 B')

if __name__=='__main__':
    sites()
    opening()
    recovery()
