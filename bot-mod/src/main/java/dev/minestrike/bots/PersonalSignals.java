package dev.minestrike.bots;

import java.util.Comparator;
import static dev.minestrike.bots.TeamDispatch.Contact;
import static dev.minestrike.bots.PersonalOrders.Kind;

final class PersonalSignals {
    private final PersonalPlan p;
    private Contact informed,responding;
    private long utilityAt=-1;
    private String objective="";
    PersonalSignals(PersonalPlan p){this.p=p;}

    void updates(long now){
        String known="";
        if(p.room.installed!=null&&(!p.room.finished||p.room.defused))known=(p.room.defused?"defused":"planted")+"@"+p.room.installed;
        else if(!p.ct&&p.room.installed==null){
            if(p.room.lastCarrier!=null)known="held@"+p.room.carrierNode;
            else if(p.room.dropNode!=null)known="dropped@"+p.room.dropNode;
        }
        if(!known.isEmpty()&&!known.equals(objective)&&p.ai.personalMessage(Kind.OBJECTIVE,null,known,0,now,now+59))objective=known;
        if(now-p.side.utilityAt<80&&utilityAt!=p.side.utilityAt){
            p.ai.personalMessage(Kind.UTILITY,null,p.side.utility,0,p.side.utilityAt,p.side.utilityAt+79);utilityAt=p.side.utilityAt;
        }
        Contact report=p.side.contact;
        if(p.round!=null){
            var i=p.reports.stream().filter(r->!r.observer().equals(p.bot.m_20148_()))
                .max(Comparator.comparingDouble(r->r.tick()-.55*p.bot.m_20182_().m_82554_(p.map.points.get(r.key()))
                    +(p.ai.watch!=null&&p.ai.watch.entrance().equals(r.zone())?24:0))).orElse(null);
            if(i!=null)report=new Contact(i.key(),i.tick(),i.observer());
        }
        if(report!=null&&now-report.tick()<60&&!report.observer().equals(p.bot.m_20148_())&&!report.equals(informed)){
            p.ai.personalMessage(Kind.INTEL,null,report.node(),0,report.tick(),report.tick()+59);informed=report;
        }
    }
    void help(long now){
        var request=p.side.help;
        var sender=request==null?null:p.room.seats.get(request.observer());
        if(sender==null||!sender.m_6084_()||!sender.brain.enabled||now-request.tick()>=32){
            p.ai.mail.assistUntil=-1;return;
        }
        if(sender==p.bot||p.bot.m_20280_(sender)>256||request.equals(responding)||!p.ai.canHelp()
                ||p.job.role().equals("support")||p.others.stream().anyMatch(b->b.brain.helping(now)))return;
        if(p.ai.personalMessage(Kind.ASSIST,null,request.node(),0,request.tick(),request.tick()+32))responding=request;
    }
}
