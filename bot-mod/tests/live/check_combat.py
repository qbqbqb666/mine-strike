"""Verify actual movement, view and tracking across occlusion in the copied world."""
import math
from check_actions import run,check
from check_decisions import new,ai,wait_for
from check_watch import facing

def cover():
    new('ct')
    run('face 90 0')
    ai('on')
    ai('order 1 guard S')
    run('side t')
    wait_for('first contact',lambda s:s['shooting'] and facing(s,90,25))
    run('wall on 104 66')
    start=wait_for('lost view',lambda s:not s['shooting'])
    run('test-reassign')
    samples=[]
    while True:
        s=run('state')
        b=s['actors'][0]
        samples.append((s['tick']-start['tick'],round(b['yaw']),round(b['x'],2),b['decision'].split()[1],b['tracking'],b['shooting']))
        if s['tick']-start['tick']>=20:break
    print('cover + competing orders',samples[::3])
    assert all(abs((y-90+180)%360-180)<23 and abs(x-start['x'])<.6 and not track and not fire for _,y,x,_,track,fire in samples)
    run('wall off 104 66')
    wait_for('visible again',lambda s:s['shooting'] and facing(s,90,25),2)
    run('side ct')
    s=wait_for('latest order',lambda s:s['x']>107 and not s['shooting'],6)
    assert ' v2 ' in s['decision']
    run('exit')
    check('短暂断视停火、解除跟踪、忽略侧后报点和改派，重新目击后再响应，脱离后执行新任务')

def demo():
    run('demo easy')
    roster=wait_for('awake roster',lambda s:len(s['actors'])==10 and min(b['age'] for b in s['actors'])>=20,5)['actors']
    ct=next(b for b in roster if b['side']=='ct')
    other=next(b for b in roster if b['side']=='t' and not b['bombs'])
    def actor(s):return next(b for b in s['actors'] if b['id']==ct['id'])
    def sees(s):return actor(s)['contact']==other['id'] and actor(s)['tracking']
    run(f"demo-pair {ct['id']} {other['id']} cover")
    wait_for('demo first contact',sees,2)
    for duration in (3,28,18):
        start=run('wall on 108 66 1')
        samples=[]
        while True:
            s=run('state')
            b=actor(s)
            t=s['roomTick']-start['roomTick']
            samples.append((t,round(b['yaw']),b['decision'].split()[1],b['contact']))
            assert samples[-1][2]=='contact-watch',samples
            assert not b['shooting'] and not b['tracking'] and b['contact']==-1
            direction=math.degrees(math.atan2(66.5-b['z'],109.5-b['x']))-90
            assert facing(b,direction,18) and not b['shifting'] and not b['glance'],samples
            if t>=duration:break
            if t==1:run('test-intel bSite')
        print('EASY repeated cover',samples[::5])
        run('wall off 108 66 1')
        wait_for('demo reacquire',sees,2)
    start=run('wall on 108 66 1')
    while True:
        s=run('state')
        b=actor(s)
        elapsed=s['roomTick']-start['roomTick']
        assert not b['shooting'] and not b['tracking'] and b['contact']==-1
        if b['decision'].split()[1]!='contact-watch':break
        assert elapsed<=41,(elapsed,b['decision'])
    print('EASY resumed',elapsed,b['decision'])
    assert 40<=elapsed<=44,(elapsed,b['decision'])
    run('wall off 108 66 1')
    run('demo stop')
    check('EASY 连续三轮遮挡、转区报点、重新确认和持续断视后解除战斗优先')

if __name__=='__main__':
    cover()
    demo()
