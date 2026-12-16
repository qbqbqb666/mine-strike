import re,time
from check_actions import run,check
from check_decisions import wait_for
from check_dust import add
from check_teams import start
from check_round import spawn_team

def shopping():
    for side in ('ct','t'):
        start(side)
        spawn_team(side,5)
        run('host 55 32 45')
        run('test-wallet 8000')
        s=run('team dust2')
        s=wait_for('settled',lambda st:st['roomTick']-s['roomTick']>=25,4)
        def inventory(st):
            return [(a['money'],a['bag'].count('csgrenades:smokegrenade'),a['bag'].count('csgrenades:flashbang'),
                     a['bag'].count('blockoffensive:bomb_disposal_kit')) for a in st['actors']]
        items=inventory(s)
        print('shop',side,items)
        utilities=[re.findall(r'csgrenades:([a-z_]+)',a['bag']) for a in s['actors']]
        print('utilities',side,utilities)
        for bag in utilities:
            assert 1<=len(bag)<=4 and all(bag.count(k)<=(2 if k=='flashbang' else 1) for k in bag)
            assert ('molotov' if side=='ct' else 'incendiary') not in bag
        assert len(items)==5 and all(0<=m<8000 and max(smoke,flash,kit)<=1 and smoke+flash>0 for m,smoke,flash,kit in items)
        assert sum(row[-1] for row in items)==(2 if side=='ct' else 0)
        time.sleep(.4)
        assert inventory(run('state'))==items
        run('exit')
    check('双边商店实购烟闪、CT 分散买钳、没有重复扣款')

def exact_budget():
    start('ct')
    add('ct',95.5,18,66.5)
    run('host 93 18 66.5')
    run('budget 1600')
    run('team dust2')
    s=wait_for('kit + flash',lambda st:st['money']==0,2)
    assert {'bomb_disposal_kit','flashbang','atf_vest_chestplate'}<={v['item'] for v in s['bag'].values()}
    assert remaining(s,'smokegrenade')==0 and s['actors'][0]['vest']
    run('exit')
    check('CT 补甲后剩 600，实际买钳和闪，余额归零')

def setup(index,count=1):
    start('ct')
    for i in range(count):
        add('near'+str(i),95.5,18,65.5+i*2 if count>1 else 66.5)
        run('host 93 18 66.5')
        run('budget 800')
        run('buy THROWABLE '+str(index))
        run('budget 0')
    run('select near0')
    run('team dust2')
    run('test-node N325')

def remaining(s,key):
    return sum(a['bag'].count('csgrenades:'+key) for a in s['actors'])

def release(index,key,kind,count):
    setup(index,count)
    def prepared(s):
        return [a for a in s['actors'] if a['decision'].startswith('on prepare-'+key)]
    s=wait_for('prepare '+key,prepared,3)
    assert len(prepared(s))==1 and remaining(s,key)==count
    first=prepared(s)[0]
    s=wait_for('native '+kind,lambda s:any(e['type']==kind for e in s['entities']),2)
    dropped=s['roomTick']
    assert remaining(s,key)==count-1
    def recovered(st):
        a=next(b for b in st['actors'] if b['id']==first['id'])
        return st['roomTick']-dropped>=20 and a['role']==first['role'] and not a['decision'].startswith(('on prepare','on resume'))
    s=wait_for('resume',recovered,2)
    assert remaining(s,key)==count-1 and len([e for e in s['entities'] if e['type']==kind])==1
    print('release',key,first['role'],s['roomTick']-dropped)
    return dropped

def smoke():
    dropped=release(1,'smokegrenade','SmokeGrenadeEntity',2)
    s=run('state')
    while s['roomTick']-dropped<135:
        run('position 95.5 18 66.5 -90')
        s=run('test-smoke 115.5 19.5 65.5')
        if s['reachable']=='SMOKE':break
        time.sleep(.08)
    print('cloud',s['reachable'],s['roomTick']-dropped,s['entities'])
    assert s['reachable']=='SMOKE' and remaining(s,'smokegrenade')==1
    run('exit')
    check('同区两名 CT 只用一烟、原任务恢复、烟雾扩散后遮挡视野')

def flash():
    dropped=release(0,'flashbang','FlashBangEntity',1)
    s=run('state')
    while s['roomTick']-dropped<45 and not s['actors'][0]['blinded']:
        s=run('position 102.5 18 66.5 -90')
    print('flash',s['actors'][0]['blinded'],s['roomTick']-dropped,s.get('flashY'))
    assert s['actors'][0]['blinded'] and s['flashY']>19
    assert s['actors'][0]['contact']==-1 and not s['actors'][0]['shooting']
    end=s['actors'][0]['clearAt']
    assert end>s['roomTick']
    wait_for('flash synced',lambda st:st['actors'][0]['clientFlash']==end,2)
    s=wait_for('recover vision',lambda st:not st['actors'][0]['blinded'],5)
    assert s['roomTick']<end and s['actors'][0]['clientFlash']==end
    wait_for('flash ended',lambda st:st['roomTick']>=end and st['actors'][0]['clientFlash']==0,6)
    run('exit')
    check('闪光限制视野，客户端白光贯穿恢复阶段并在视野恢复时结束')

def interrupt():
    setup(0)
    wait_for('before release',lambda s:s['decision'].startswith('on prepare-flashbang '),3)
    run('host 106.5 18 65.5')
    wait_for('cancel',lambda s:not s['decision'].startswith('on prepare-flashbang '),2)
    time.sleep(.4)
    s=run('state')
    assert remaining(s,'flashbang')==1 and not any(e['type']=='FlashBangEntity' for e in s['entities'])
    run('exit')
    check('友方进入影响区域，取消动作并保留库存')
    setup(1)
    wait_for('before hit',lambda s:s['decision'].startswith('on prepare-smokegrenade '),3)
    run('injure')
    s=wait_for('interrupted',lambda s:not s['decision'].startswith('on prepare-smokegrenade '),2)
    assert remaining(s,'smokegrenade')==1 and not any(e['type']=='SmokeGrenadeEntity' for e in s['entities'])
    run('exit')
    check('准备中受伤，停止使用并保留烟雾')

def marked_cells():
    import json
    from pathlib import Path
    from check_watch import points
    marks=json.loads((Path(__file__).resolve().parents[2]/'src/main/resources/minestrike-dust2-utility.json').read_text())['rules']
    def xyz(p):
        return f"{p['x']} {p['y']} {p['z']}"
    start('ct')
    add('check',95.5,18,66.5)
    run('host 55 32 45')
    usable=[]
    for i,rule in enumerate(marks,1):
        cells=rule['trigger']['cells']
        flags=run(f"test-utility-cells {xyz(rule['target'])} {rule['item']} "+' '.join(xyz(points[c]) for c in cells))['reachable']
        assert len(flags)==len(cells)
        center=rule['trigger']['center']
        ok=[points[c] for c,v in zip(cells,flags) if v=='1']
        ok.sort(key=lambda p:(center['x']-p['x'])**2+(center['z']-p['z'])**2)
        print('mark',i,len(ok),'/',len(cells),ok[:1])
        assert ok,i
        usable.append(ok[0])
    run('exit')
    return marks,usable

def fixed(marks,usable):
    from math import hypot
    marked_retake(usable[6])
    for number,(rule,at) in enumerate(zip(marks,usable),1):
        if rule['ctRetakeOnly']:continue
        team='t' if rule['side']=='t' else 'ct'
        target=rule['target']
        flash=rule['item']=='flash'
        entity='FlashBangEntity' if flash else 'SmokeGrenadeEntity'
        index=0 if flash else 2 if team=='t' else 1
        start(team)
        if team=='t':
            add('carrier',65.5,15,.5)
            run('host 63 15 .5')
            run('c4 take')
        who=add('player',95.5,18,66.5)['id']
        run('host 93 18 66.5')
        run('budget 800')
        run('buy THROWABLE '+str(index))
        run('budget 0')
        run(f"position {at['x']} {at['y']} {at['z']}")
        run('host 55 32 45')
        run('test-utility-seed 1')
        run('team dust2')
        def subject(st):
            return next(a for a in st['actors'] if a['id']==who)
        s=wait_for('marked '+str(number),lambda st:'utilityKey' in subject(st),3)
        bot=subject(s)
        assert bot['utilitySource']=='marked' and bot['utilityKey']==target['cell']
        s=wait_for(entity,lambda st:any(e['type']==entity for e in st['entities']),2)
        if flash:
            f=wait_for('air',lambda st:'flashY' in st,4)
            print('flash',number,f['flashX'],f['flashY'],f['flashZ'])
            assert bot['utilityY']>target['y'] and f['flashY']>target['y']+1
        else:
            dropped=s['roomTick']
            s=wait_for('settled',lambda st:st['roomTick']>=dropped+50,5)
            smoke=next(e for e in s['entities'] if e['type']==entity)
            error=hypot(smoke['x']-target['x'],smoke['z']-target['z'])
            print('smoke',number,error)
            assert error<5
        run('exit')
    check('八条标注进圈后均可触发，核对烟雾位置与闪光生效高度')

def unreported():
    for index,item,entity in [(1,'hegrenade','HEGrenadeEntity'),(3,'molotov','MolotovEntity')]:
        start('t')
        add('carrier',65.5,15,.5)
        run('host 63 15 .5')
        run('c4 take')
        who=add('free',44.5,14,41.5)['id']
        run('host 42 14 41.5')
        run('budget 800')
        run('buy THROWABLE '+str(index))
        run('budget 0')
        run('host 55 32 45')
        run('test-utility-seed 1')
        run('team dust2')
        def actor(s):return next(a for a in s['actors'] if a['id']==who)
        s=wait_for('dynamic '+item,lambda st:'utilityKey' in actor(st),4)
        b=actor(s)
        print('dynamic',item,b['utilitySource'],b['utilityKey'],b['role'])
        assert b['utilitySource']=='dynamic' and b['contact']==-1
        s=wait_for('release '+item,lambda st:remaining(st,item)==0,2)
        assert any(e['type']==entity for e in s['entities']),s['entities']
        run('exit')
    check('没有敌人或报点，Bot 能独立选择附近入口并实际使用高爆和火')

def reported():
    for index,key,kind in [(2,'hegrenade','HEGrenadeEntity'),(3,'incendiary','IncendiaryEntity')]:
        start('t')
        add('other',46.5,14,48.5)
        run('side ct')
        add('c0',95.5,18,66.5)
        run('host 93 18 66.5')
        run('budget 1200')
        run('buy THROWABLE '+str(index))
        run('budget 0')
        run('team dust2')
        run('select other')
        run('test-disable')
        run('select c0')
        run('test-node N325')
        time.sleep(.5)
        s=run('position 95.5 18 66.5')
        assert remaining(s,key)==1 and not any('utilityKey' in a for a in s['actors'])
        run('test-report other N325')
        s=wait_for(key+' intel',lambda st:any(a.get('utilityKey')=='N325' and a.get('utilitySource')=='intel' for a in st['actors']),2)
        s=wait_for(key+' entity',lambda st:remaining(st,key)==0 and any(e['type']==kind for e in st['entities']),2)
        print(key,[e['type'] for e in s['entities']])
        run('exit')
    check('没有合适入口时普通报点不强制使用火雷，有效目击触发响应')

def marked_retake(at):
    from check_endgame import b_start
    ids,s=b_start(600,[('lead',98.5,12,33.5),('cover',95.5,18,66.5)])
    print('retake jobs',s['teamSeats'])
    run('focus')
    run('budget 800')
    run('buy THROWABLE 0')
    run('budget 0')
    run('host 55 32 45')
    run('test-utility-seed 1')
    run(f"position {at['x']} {at['y']} {at['z']}")
    run('focus')
    run('ai on')
    run('host 55 32 45')
    def subject(st):
        return next(a for a in st['actors'] if a['id']==ids[1])
    s=wait_for('CT retake',lambda st:'utilityKey' in subject(st),3)
    a=subject(s)
    assert a['role'].startswith('retake ') and a['utilitySource']=='marked' and a['utilityKey']=='D630',a['role']
    wait_for('retake flash',lambda st:any(e['type']=='FlashBangEntity' for e in st['entities']),2)
    s=wait_for('retake effect',lambda st:'flashY' in st,3)
    print('retake flash',s['flashX'],s['flashY'],s['flashZ'])
    assert s['flashY']>15.5
    run('exit')
    check('第 7 条在 B 回防时触发')

if __name__=='__main__':
    marks,usable=marked_cells()
    fixed(marks,usable)
    unreported()
    reported()
    shopping()
    exact_budget()
    smoke()
    flash()
    interrupt()
