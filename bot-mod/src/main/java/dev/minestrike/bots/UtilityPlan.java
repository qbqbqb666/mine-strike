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
    record Option(Choice choice,int weight){}
    private final Set<Trigger> used=new HashSet<>();
    private Map<String,Option> previous=Map.of();
    private long readyAt;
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
    static String cooldown(DustMap map,String key,String item){return area(map,key)+"/"+item;}
    boolean covered(Choice choice,long now){
        if(choice.mark!=null)return false;
        String zone=cooldown(p.map,choice.key,choice.item);
        if(p.round.squad(p.bot.team()).coveredUntil.getOrDefault(zone,0L)>now)return true;
        for(var mate:p.others){
            Choice pending=mate.brain.pendingUtility();
            if(pending!=null&&mate.m_6084_()&&zone.equals(cooldown(p.map,pending.key,pending.item)))return true;
        }
        return false;
    }
    boolean allowed(long now){
        return p.round!=null&&p.active()&&!p.room.finished&&p.round.end>now&&!p.ai.carry()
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
    void updateVisit(){if(!used.isEmpty())updateVisit(p.map.cell(p.bot.m_20182_()));}
    void updateVisit(String cell){used.removeIf(rule->!rule.cells.contains(cell));}
    boolean available(Trigger rule){return !used.contains(rule);}
    boolean ready(long now){return now>=readyAt;}
    void released(Choice choice,long now){
        if(choice.mark!=null)used.add(choice.mark);
        readyAt=now+60;
    }
    Choice choose(Map<String,Option> options,Random random){
        if(previous.equals(options))return null;
        previous=Map.copyOf(options);
        if(options.isEmpty())return null;
        int total=2;
        for(var option:options.values())total+=option.weight;
        double roll=random.nextDouble()*total-2;
        if(roll<0)return null;
        for(var option:options.values())if((roll-=option.weight)<0)return option.choice;
        return null;
    }
    boolean current(Choice c,long now){
        if(c.mark!=null)return matches(c.mark,p.map.cell(p.bot.m_20182_()));
        if(c.report==null)return true;
        return p.intel.fresh(now).stream().anyMatch(i->i.entity()==c.report.entity()&&i.key().equals(c.key));
    }
    Choice marked(Set<String> bag){
        String cell=p.map.cell(p.bot.m_20182_());
        for(var rule:triggers){
            if(available(rule)&&bag.contains(rule.item)&&matches(rule,cell))
                return new Choice(rule.target,rule.item,rule,null);
        }
        return null;
    }
    private boolean reserved(String item){
        String next=p.travel.route==null?p.job.node():p.travel.via();
        Vec3 waypoint=p.map.points.get(next);
        if(p.bot.m_20182_().m_82557_(waypoint)>256)return false;
        String cell=p.map.cell(waypoint);
        for(var rule:triggers)if(item.equals(rule.item)&&available(rule)&&matches(rule,cell))return true;
        return false;
    }
    private void offer(Map<String,Option> options,long now,Choice choice,int weight){
        var old=options.get(choice.item);
        if(old!=null&&old.weight>=weight||covered(choice,now)||p.ai.utilityAim(choice)==null)return;
        options.put(choice.item,new Option(choice,weight));
    }
    Choice decide(long now,Set<String> bag){
        Vec3 here=p.bot.m_20182_();
        String from=p.map.zone(here);
        String role=p.job.role();
        boolean moving=Set.of("advance","push","support","retake","escort").contains(role)&&!p.slowOpening();
        if(!ready(now)||p.round.end-now<=40)return null;
        var sight=p.reports.stream().filter(i->now-i.tick()<48&&p.map.points.containsKey(i.key())
                &&here.m_82557_(p.map.points.get(i.key()))<=256)
            .max(Comparator.comparing((DustStrategy.Intel i)->i.entity()>=0).thenComparingLong(DustStrategy.Intel::tick)).orElse(null);
        if(sight!=null){
            int contacts=sight.entity()<0?0:(int)p.reports.stream().filter(i->i.entity()>=0&&now-i.tick()<48&&i.zone().equals(sight.zone())).count();
            String item=reaction(p.ct,contacts,Set.of("defend","postplant","support").contains(role),bag);
            if(item==null&&bag.contains("smokegrenade")&&(contacts>=2||p.watch.exposed(p.bot,sight.key(),from)
                    ||contacts==0&&role.equals("support")))item="smokegrenade";
            if(item==null&&moving&&bag.contains("flashbang"))item="flashbang";
            if(item!=null&&(sight.entity()>=0||!reserved(item))){
                var reaction=new Choice(sight.key(),item,null,sight);
                if(!covered(reaction,now)&&p.ai.utilityAim(reaction)!=null)return reaction;
            }
        }
        String key=p.travel.route==null?p.job.node():p.travel.via();
        Vec3 next=p.map.points.get(key);
        var options=new LinkedHashMap<String,Option>();
        if(moving&&bag.contains("decoy")&&here.m_82557_(p.map.points.get("N056"))<=9
                &&(p.map.points.get("N058").m_82557_(next)<here.m_82557_(next)||!p.ct&&p.attack.intent==AttackIntent.OTHER))
            offer(options,now,new Choice("N058","decoy",null,null),1);
        boolean smoke=moving&&bag.contains("smokegrenade")&&!reserved("smokegrenade");
        boolean flash=moving&&bag.contains("flashbang")&&!reserved("flashbang");
        String fire=p.ct?"incendiary":"molotov";
        var approaches=DustWatch.approaches(from,p.ct);
        var entries=new LinkedHashMap<String,String>();
        if(moving)entries.put(key,p.map.zones.get(key));
        for(var gate:p.watch.exits(from)){
            entries.put(gate.outside(),gate.entrance());
            entries.putIfAbsent(gate.inside(),gate.entrance());
        }
        if(p.ai.watch!=null)entries.put(p.ai.watch.look(),p.ai.watch.entrance());
        for(var entry:entries.entrySet()){
            String target=entry.getKey(),zone=entry.getValue();
            Vec3 point=p.map.points.get(target);
            double distance=here.m_82557_(point);
            if(distance<36||distance>256)continue;
            boolean forward=moving&&!from.equals("t")&&!zone.equals("t")&&!zone.equals("ct")
                    &&(target.equals(key)||point.m_82557_(next)<here.m_82557_(next));
            boolean heard=p.ai.heardNear(point,now);
            boolean risk=p.intel.risk(zone,now)>.15;
            boolean entryPoint=!zone.equals(from)&&!zone.equals("t")&&!zone.equals("ct");
            boolean support=p.ai.dust.allies.stream().anyMatch(mate->mate.m_82557_(here)<144&&mate.m_82557_(point)<distance);
            if(forward&&(smoke||flash)&&!p.round.obscured(p.bot.m_146892_(),point.m_82520_(0,1.62,0))){
                boolean exposed=p.watch.exposed(p.bot,target,from);
                boolean open=!p.watch.concealed(p.bot,target);
                if(smoke&&(exposed||open))
                    offer(options,now,new Choice(target,"smokegrenade",null,null),(exposed?7:3)+(risk?2:0));
                if(flash&&entryPoint){
                    boolean entering=zone.equals(p.map.zones.get(p.job.node()))||zone.equals("aSite")||zone.equals("bSite");
                    if(entering||risk||heard||!open)
                        offer(options,now,new Choice(target,"flashbang",null,null),(entering?7:3)+(support?3:0));
                }
            }
            boolean likely=entryPoint&&(approaches.contains(zone)||role.equals("postplant")||role.equals("retake")
                    ||p.ai.watch!=null&&zone.equals(p.ai.watch.entrance()));
            if(!likely&&!risk&&!heard)continue;
            int interest=(likely?3:0)+(risk?3:0)+(heard?4:0);
            if(bag.contains(fire))
                offer(options,now,new Choice(target,fire,null,null),interest+(moving?0:3));
            if(bag.contains("hegrenade"))
                offer(options,now,new Choice(target,"hegrenade",null,null),interest+(heard||moving?2:0));
        }
        return choose(options,p.ai.perception);
    }
}
