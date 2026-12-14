package dev.minestrike.bots;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import static dev.minestrike.bots.PersonalOrders.Goal;

final class UtilityPlan {
    record Trigger(Set<String> cells,String target,String item,String side,boolean ctRetakeOnly,String enter){
        boolean matches(String cell,boolean ct,boolean retake,String destination){
            return cells.contains(cell)&&(side.equals("both")||side.equals(ct?"ct":"t"))
                &&(!ct||!ctRetakeOnly||retake)&&(enter.isEmpty()||enter.equals(destination));
        }
    }
    record Choice(String key,String item,Trigger mark,DustStrategy.Intel report){}
    static List<Integer> heights(boolean flash,double distanceSquared){
        if(flash)return List.of(18,16,15);
        return distanceSquared>784?List.of(9,7,5,4):List.of(1,2,3,4);
    }
    static final List<Trigger> triggers=load();
    private static List<Trigger> load(){
        var data=TacticData.load("utility");
        if(!data.get("map").getAsString().equals("dust2")||!data.get("schema").getAsString().equals("dust2-items-1"))
            throw new IllegalArgumentException("道具点位与 Dust2 不匹配");
        List<Trigger> rules=new ArrayList<>();
        for(var value:data.getAsJsonArray("rules")){
            var a=value.getAsJsonObject();
            var cells=new HashSet<String>();
            for(var c:a.getAsJsonObject("trigger").getAsJsonArray("cells"))cells.add(c.getAsString());
            String item=switch(a.get("item").getAsString()){
                case "smoke"->"smokegrenade";
                case "flash"->"flashbang";
                default->throw new IllegalArgumentException("固定点位只接受烟和闪");
            };
            rules.add(new Trigger(Set.copyOf(cells),a.getAsJsonObject("target").get("cell").getAsString(),item,
                a.get("side").getAsString(),a.has("ctRetakeOnly")&&a.get("ctRetakeOnly").getAsBoolean(),a.get("enter").getAsString()));
        }
        return List.copyOf(rules);
    }
    private Trigger attempted;
    private final PersonalPlan p;
    UtilityPlan(PersonalPlan p){this.p=p;}

    static String area(DustMap map,String key){
        String zone=map.zones.get(key);
        if(!"bDoor".equals(zone)&&!"bSite".equals(zone))return zone;
        var pos=map.points.get(key);
        if(pos.m_82557_(map.points.get("N105"))<36)return "window";
        if(pos.m_82557_(map.points.get("N019"))<36)return "door";
        return zone;
    }
    boolean covered(String key,long now){
        String zone=area(p.map,key);
        if(p.round.squad(p.bot.team()).coveredUntil.getOrDefault(zone,0L)>now)return true;
        for(var mate:p.others){
            String pending=mate.brain.pendingUtility();
            if(pending!=null&&mate.m_6084_()&&zone.equals(area(p.map,pending)))return true;
        }
        return false;
    }
    boolean allowed(long now){
        return p.round!=null&&p.active()&&!p.room.finished&&p.round.end-now>180&&!p.ai.carry()
            &&!p.ai.dust.climbing()&&!p.travel.waiting(now)
            &&(p.job.goal()==Goal.ESCORT||p.job.goal()==Goal.GUARD&&!Set.of("hold","await","save").contains(p.job.role()));
    }
    static String reaction(boolean ct,int contacts,boolean guarding,Set<String> bag){
        String fire=ct?"incendiary":"molotov";
        if(contacts>0){
            if(guarding&&contacts==1&&bag.contains(fire))return fire;
            if(bag.contains("hegrenade"))return "hegrenade";
            if(bag.contains(fire))return fire;
        }
        return null;
    }
    private boolean matches(Trigger rule,String cell){
        return rule.matches(cell,p.ct,p.job.role().equals("retake"),p.map.zones.get(p.job.node()));
    }
    void updateVisit(){
        if(attempted!=null&&!attempted.cells.contains(p.map.cell(p.bot.m_20182_())))attempted=null;
    }
    boolean draw(Choice c,Random random){
        if(c.report!=null)return true;
        if(c.mark!=null){
            if(attempted==c.mark)return false;
            attempted=c.mark;
        }
        return random.nextInt(100)<40;
    }
    boolean current(Choice c,long now){
        if(c.mark!=null)return matches(c.mark,p.map.cell(p.bot.m_20182_()));
        if(c.report==null)return true;
        return p.intel.fresh(now).stream().anyMatch(i->i.entity()==c.report.entity()&&i.key().equals(c.key));
    }
    Choice marked(long now,Set<String> bag){
        String cell=p.map.cell(p.bot.m_20182_());
        for(var rule:triggers){
            if(rule!=attempted&&bag.contains(rule.item)&&matches(rule,cell)&&!covered(rule.target,now))
                return new Choice(rule.target,rule.item,rule,null);
        }
        return null;
    }
    Choice decide(long now,Set<String> bag){
        Vec3 here=p.bot.m_20182_();
        String from=p.map.zone(here);
        String role=p.job.role();
        boolean moving=Set.of("advance","push","support","retake","escort").contains(role)&&!p.slowOpening();
        var sight=p.reports.stream().filter(i->now-i.tick()<48&&p.map.points.containsKey(i.key())
                &&here.m_82557_(p.map.points.get(i.key()))<=256&&!covered(i.key(),now))
            .max(Comparator.comparing((DustStrategy.Intel i)->i.entity()>=0).thenComparingLong(DustStrategy.Intel::tick)).orElse(null);
        if(sight!=null){
            int contacts=sight.entity()<0?0:(int)p.reports.stream().filter(i->i.entity()>=0&&now-i.tick()<48&&i.zone().equals(sight.zone())).count();
            String item=reaction(p.ct,contacts,Set.of("defend","postplant","support").contains(role),bag);
            if(item==null&&bag.contains("smokegrenade")&&(contacts>=2||p.watch.exposed(p.bot,sight.key(),from)
                    ||contacts==0&&role.equals("support")))item="smokegrenade";
            if(item==null&&moving&&bag.contains("flashbang"))item="flashbang";
            if(item!=null)return new Choice(sight.key(),item,null,sight);
        }
        if(!moving)return null;
        String key=p.travel.route==null?p.job.node():p.travel.via();
        Vec3 next=p.map.points.get(key);
        if(bag.contains("decoy")&&here.m_82557_(p.map.points.get("N056"))<=9
                &&(p.map.points.get("N058").m_82557_(next)<here.m_82557_(next)||!p.ct&&p.attack.intent==AttackIntent.OTHER))
            return new Choice("N058","decoy",null,null);
        String zone=p.map.zones.get(key);
        if(zone.equals(from)||here.m_82557_(next)>256)return null;
        if(bag.contains("smokegrenade")&&p.watch.exposed(p.bot,key,from))
            return new Choice(key,"smokegrenade",null,null);
        if(bag.contains("flashbang")&&(p.intel.risk(zone,now)>0||p.watch.concealed(p.bot,key)))
            return new Choice(key,"flashbang",null,null);
        return null;
    }
}
