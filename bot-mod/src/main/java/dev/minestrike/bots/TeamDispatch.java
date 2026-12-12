package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static dev.minestrike.bots.PersonalOrders.*;

/** Server-thread coordinator for explicitly enrolled practice seats. */
public final class TeamDispatch {
    private static final Map<String,Room> rooms=new HashMap<>();
    private record Job(String role,Goal goal,String node){}
    private record Contact(String node,long tick,UUID observer){}
    private static final class Seat {
        final TestBot bot;
        Job job;
        long orderVersion;
        final Map<Job,Long> failed=new HashMap<>();
        String reason="joined",objective="";
        long lastUtility=-1;
        Seat(TestBot bot){this.bot=bot;}
    }
    private static String nearest(Vec3 position){
        return RouteGraph.POINTS.stream().min(Comparator.comparingDouble(n->position.m_82557_(PersonalAI.point(n.name())))).orElseThrow().name();
    }
    private static String site(Vec3 position){
        return position.m_82557_(PersonalAI.point("W"))<position.m_82557_(PersonalAI.point("S"))?"W":"S";
    }
    private static String other(String site){return site.equals("W")?"S":"W";}
    private static String cover(String site){return site.equals("W")?"S":"E";}
    private static String siteArg(String value){
        return switch(value.toUpperCase(Locale.ROOT)){case "A","S"->"S";case "B","W"->"W";default->throw new IllegalArgumentException("测试 A=S，B=W");};
    }
    private static int index(String node){
        for(int i=0;i<RouteGraph.POINTS.size();i++)if(RouteGraph.POINTS.get(i).name().equals(node))return i;
        throw new IllegalArgumentException(node);
    }
    private static double walkCost(TestBot bot,String destination){
        Vec3 start=bot.m_20182_();String near=nearest(start);
        Vec3 previous=PersonalAI.point(near);
        double cost=start.m_82554_(previous);
        for(int i:RouteGraph.route(index(near),index(destination),Set.of())){
            Vec3 next=PersonalAI.point(RouteGraph.POINTS.get(i).name());
            cost+=next.m_82554_(previous);previous=next;
        }
        return cost;
    }
    private static boolean roomBomb(ItemStack stack,String epoch){
        return PracticeBomb.isBomb(stack)&&stack.m_41783_()!=null&&epoch.equals(stack.m_41783_().m_128461_("MineStrikePracticeBomb"));
    }
    private static boolean carries(ServerPlayer player,String epoch){
        var inv=player.m_150109_();
        if(inv.m_18947_(BOItemRegister.C4.get())==0)return false;
        for(int i=0;i<inv.m_6643_();i++)if(roomBomb(inv.m_8020_(i),epoch))return true;
        return false;
    }
    public static String role(TestBot bot){
        if(bot.player==null)return "off";
        Room r=rooms.get(bot.player.room.epoch());
        Seat s=r==null?null:r.seats.get(bot.m_20148_());
        return s==null||s.bot!=bot||!bot.brain.enabled||s.job==null?"off":s.job.role()+" "+s.job.node()+" v"+s.orderVersion+" "+s.reason;
    }
    static int command(ServerPlayer player,String input){
        var state=TestSessions.get(player);
        if(state==null){TestSessions.message(player,"请先进入 Dust2 测试房间");return 0;}
        String[] v=input.trim().split("\\s+");
        try{
            Room r=rooms.get(state.epoch());
            if(v[0].equals("on")&&v.length<=2){
                String target=v.length==2?siteArg(v[1]):null;
                if(target!=null&&!state.team().equals("t"))throw new IllegalArgumentException("指定进攻点需要 T 阵营；CT 可使用 team on");
                if(r==null){r=new Room(state.epoch(),player.m_284548_());rooms.put(state.epoch(),r);}
                r.owners.add(player.m_20148_());
                if(target!=null)r.choose(target);
                for(var s:r.seats.values())if(player.m_20148_().equals(s.bot.owner)&&!s.bot.brain.enabled)s.bot.brain.command("ai on");
                r.update();
            }else if(r==null){
                if(v[0].equals("status")){TestSessions.message(player,"队伍调度关闭");return 1;}
                throw new IllegalArgumentException("先执行 /csbot team on");
            }else if(v[0].equals("off")&&v.length==1){
                r.leave(player.m_20148_());if(r.owners.isEmpty())rooms.remove(state.epoch());
            }else if(v[0].equals("status")&&v.length==1){
                // Read-only; available to every player in this practice session.
            }else if(!r.owners.contains(player.m_20148_()))throw new IllegalArgumentException("请先加入调度");
            else if(v[0].equals("site")&&v.length==2){
                if(!state.team().equals("t"))throw new IllegalArgumentException("指定进攻点需要 T 阵营");
                r.choose(siteArg(v[1]));
            }
            else if(v[0].equals("intel")&&v.length==2){r.side(state.team()).contact=new Contact(siteArg(v[1]),r.now(),player.m_20148_());}
            else if(v[0].equals("buy")&&v.length==1){r.side(state.team()).openBuy(r.now());}
            else throw new IllegalArgumentException("/csbot team on [A/B]、off、status、site A/B、intel A/B、buy");
            TestSessions.message(player,r.status(state.team()));return 1;
        }catch(IllegalArgumentException|IllegalStateException e){TestSessions.message(player,e.getMessage());return 0;}
    }
    static void tick(MinecraftServer server){
        if(rooms.isEmpty())return;
        rooms.values().removeIf(r->{
            for(UUID owner:List.copyOf(r.owners)){
                var p=server.m_6846_().m_11259_(owner);
                var state=p==null?null:TestSessions.get(p);
                if(state==null||!state.epoch().equals(r.epoch))r.leave(owner);
            }
            if(r.owners.isEmpty())return true;
            r.update();return false;
        });
    }
    static void clear(){rooms.clear();}
    static void onReport(PersonalAI.ReportEvent event){
        var msg=event.report;Room r=rooms.get(msg.room());if(r==null)return;
        Seat s=r.seats.get(msg.sender());if(s==null)return;
        if(msg.kind().equals("sighted")&&event.position!=null)
            r.side(msg.side()).contact=new Contact(nearest(event.position),msg.tick(),msg.sender());
        if(msg.kind().equals("thrown")){
            Side team=r.side(msg.side());team.utility=msg.detail();team.utilityAt=msg.tick();
        }
        if(msg.kind().equals("failed")&&s.job!=null&&s.orderVersion==msg.version()){
            s.failed.put(s.job,msg.tick()+120);
            if(s.job.goal()==Goal.PLANT&&r.target.equals(s.job.node())&&msg.detail().contains("blocked"))
                r.target=other(r.target);
            r.log(s,msg.detail());
        }
        if(msg.kind().equals("dropped")&&msg.side().equals("t"))r.dropNode=nearest(event.position);
    }
    private static final class Side {
        final String name;
        Contact contact;
        String utility="";long utilityAt=-1000;
        long buyUntil;
        String economy="";
        final Set<UUID> budgetSent=new HashSet<>();
        Side(String name,long now){this.name=name;openBuy(now);}
        void openBuy(long now){budgetSent.clear();economy="";buyUntil=now+200;}
    }
    private static final class Room {
        final String epoch;final ServerLevel level;
        final UUID dispatchId=UUID.randomUUID();
        final Set<UUID> owners=new HashSet<>();
        final Map<UUID,Seat> seats=new LinkedHashMap<>();
        final Side t,ct;
        final Map<UUID,String> home=new HashMap<>();
        final Map<UUID,Contact> informed=new HashMap<>();
        String target="S",dropNode,installed,phase="opening";
        UUID lastCarrier;
        String carrierNode;
        boolean sawDevice,finished,defused,targetChosen;
        long sequence;
        Room(String epoch,ServerLevel level){
            this.epoch=epoch;this.level=level;t=new Side("t",now());ct=new Side("ct",now());
        }
        void choose(String node){target=node;targetChosen=true;}
        long now(){return level.m_46467_();}
        Side side(String name){return name.equals("t")?t:ct;}
        void leave(UUID owner){
            owners.remove(owner);
            for(var s:List.copyOf(seats.values()))if(owner.equals(s.bot.owner)){
                seats.remove(s.bot.m_20148_());s.bot.brain.close("team off");home.remove(s.bot.m_20148_());
            }
        }
        void log(Seat seat,String reason){
            seat.reason=reason;
            BotMod.LOG.info("[bot-team] {} {} {} {} v{} {} {}",epoch,now(),seat.bot.team(),seat.bot.m_19879_(),seat.orderVersion,seat.job,reason);
        }
        String status(String viewer){
            if(owners.isEmpty())return "队伍调度关闭";
            String message;
            if(finished)message=defused?"已拆除":"装置已结束";
            else if(installed!=null)message="已安装 "+installed;
            else if(viewer.equals("ct"))message="分守测试 A/B";
            else message="集中进点 "+target+"，"+phase;
            var out=new StringJoiner(" | ");
            out.add(viewer.toUpperCase(Locale.ROOT)+" "+message+"，购买="+side(viewer).economy);
            for(var s:seats.values())if(s.bot.team().equals(viewer))out.add("#"+s.bot.m_19879_()+" "+role(s.bot));
            return out.toString();
        }
        boolean send(Seat seat,Kind kind,long version,Order order,String value,int amount,long observed,long expires){
            var bot=seat.bot;
            return bot.brain.receive(new Message(epoch,bot.team(),bot.m_20148_(),"team-"+dispatchId+"-"+(++sequence),observed,expires,kind,version,order,value,amount));
        }
        List<Seat> members(Side side){
            return seats.values().stream().filter(s->s.bot.brain.enabled&&s.bot.team().equals(side.name)).toList();
        }
        void update(){
            Set<UUID> alive=new HashSet<>();
            LivingEntity holder=null;
            Entity loose=null;
            for(Entity e:level.m_8583_()){
                if(!e.m_6084_())continue;
                if(e instanceof TestBot b&&b.player!=null&&epoch.equals(b.player.room.epoch())){
                    if(b.team().equals("t")&&carries(b.player,epoch))holder=b;
                    if(!owners.contains(b.owner))continue;
                    UUID id=b.m_20148_();alive.add(id);
                    Seat s=seats.get(id);
                    if(s==null||s.bot!=b){b.brain.command("ai on");seats.put(id,new Seat(b));home.remove(id);informed.remove(id);side(b.team()).budgetSent.remove(id);}
                }else if(e instanceof ServerPlayer p){
                    var state=TestSessions.get(p);
                    if(state!=null&&state.epoch().equals(epoch)&&state.team().equals("t")&&carries(p,epoch))holder=p;
                }else{
                    var stack=e instanceof MatchDropEntity d?d.getItem():e instanceof ItemEntity d?d.m_32055_():ItemStack.f_41583_;
                    if(roomBomb(stack,epoch))loose=e;
                }
            }
            seats.keySet().retainAll(alive);home.keySet().retainAll(alive);informed.keySet().retainAll(alive);
            List<Seat> attackers=members(t),defenders=members(ct);
            if(!targetChosen&&!attackers.isEmpty()){
                double a=0,b=0;
                for(Seat s:attackers){a+=walkCost(s.bot,"S");b+=walkCost(s.bot,"W");}
                choose(b<a?"W":"S");
            }
            var bomb=PracticeBomb.current(epoch);
            var device=bomb==null?null:bomb.device;
            if(device!=null){sawDevice=true;installed=bomb.plantedNode();if(device.isDeleting()){finished=true;defused=device.getState().name().equals("DEFUSED");}}
            else if(sawDevice)finished=true;
            if(!finished&&holder==null&&loose==null&&device==null&&(bomb==null||!bomb.issued())&&!attackers.isEmpty()){
                var initial=closest(attackers,target);PracticeBomb.room(initial.bot.player).issue(initial.bot.player);holder=initial.bot;
            }
            UUID previousCarrier=lastCarrier;
            if(holder!=null){lastCarrier=holder.m_20148_();carrierNode=nearest(holder.m_20182_());dropNode=null;}
            else if(lastCarrier!=null){dropNode=carrierNode;lastCarrier=null;}
            if(loose!=null){
                for(Seat s:attackers)if(s.bot.m_20280_(loose)<=400&&s.bot.m_142582_(loose)){dropNode=nearest(loose.m_20182_());break;}
            }
            String before=phase;
            phase=finished?"resolved":device!=null?"planted":holder!=null?"advance":dropNode!=null?"recover":"opening";
            Map<Seat,Job> plan=new LinkedHashMap<>();
            Map<Seat,String> reasons=new HashMap<>();
            if(finished){
                for(Seat s:seats.values())if(s.bot.brain.enabled)plan.put(s,guard("hold",nearest(s.bot.m_20182_())));
            }else{
                attack(attackers,holder,device!=null,plan);
                defense(defenders,device==null?null:device.getDemolisher(),device!=null,plan);
            }
            // Cancel affected leases first so two seats cannot own the same exclusive job during reassignment.
            for(var entry:plan.entrySet()){
                Seat s=entry.getKey();Job next=entry.getValue();
                if(next.equals(s.job)&&s.bot.brain.mail.order!=null&&s.bot.brain.mail.order.version()==s.orderVersion)continue;
                String why;
                if(!before.equals(phase))why=before+" -> "+phase;
                else if(holder!=null&&!holder.m_20148_().equals(previousCarrier))why="new carrier";
                else if(s.job==null)why="joined";
                else if(s.failed.containsKey(s.job))why="task failed";
                else if(next.role().equals("defuser")||next.role().equals("recover"))why="exclusive role vacant";
                else if(next.role().equals("support"))why="fresh team sighting";
                else why="role changed";
                reasons.put(s,why);
                if(s.job!=null&&s.bot.brain.mail.order!=null){
                    long v=s.bot.brain.mail.version+1;
                    send(s,Kind.CANCEL,v,null,"",0,now(),now()+20);log(s,"cancel: "+why);
                }
            }
            for(var entry:reasons.entrySet()){
                Seat s=entry.getKey();Job next=plan.get(s);long v=s.bot.brain.mail.version+1;
                if(send(s,Kind.ASSIGN,v,new Order(v,next.goal(),next.node(),Pace.NORMAL,Long.MAX_VALUE),"",0,now(),now()+20)){
                    s.job=next;s.orderVersion=v;log(s,entry.getValue());
                }
            }
            relay(t,attackers);relay(ct,defenders);
        }
        static Job guard(String role,String node){return new Job(role,Goal.GUARD,node);}
        Seat closest(List<Seat> list,String node){
            return list.stream().min(Comparator.comparingDouble((Seat s)->walkCost(s.bot,node)).thenComparingInt(s->s.bot.m_19879_())).orElseThrow();
        }
        boolean eligible(Seat s,Job job){return s.failed.getOrDefault(job,-1L)<=now();}
        Seat owner(List<Seat> seats,Job job){
            var options=seats.stream().filter(s->eligible(s,job)).toList();
            for(Seat s:options)if(job.equals(s.job))return s;
            return options.isEmpty()?null:closest(options,job.node());
        }
        Job fallback(Seat s,Job job){
            if(eligible(s,job))return job;
            return guard("await",nearest(s.bot.m_20182_()));
        }
        void attack(List<Seat> list,LivingEntity holder,boolean planted,Map<Seat,Job> plan){
            Job recover=new Job("recover",Goal.RECOVER,dropNode==null?target:dropNode);
            Seat retriever=!planted&&holder==null&&dropNode!=null?owner(list,recover):null;
            Job escort=new Job("escort",Goal.ESCORT,target);
            Seat companion=holder==null?null:owner(list.stream().filter(s->s.bot!=holder).toList(),escort);
            for(Seat s:list){
                Job job;
                if(planted)job=guard("postplant",cover(installed));
                else if(s.bot==holder)job=new Job("carrier",Goal.PLANT,target);
                else if(s==companion)job=escort;
                else if(s==retriever)job=recover;
                else job=guard("cover",cover(target));
                plan.put(s,fallback(s,job));
            }
        }
        void defense(List<Seat> list,LivingEntity nativeDefuser,boolean planted,Map<Seat,Job> plan){
            if(planted){
                Job defuse=new Job("defuser",Goal.DEFUSE,installed);
                Seat selected=nativeDefuser==null?owner(list,defuse):seats.get(nativeDefuser.m_20148_());
                for(Seat s:list)plan.put(s,fallback(s,s==selected?defuse:guard("retake-cover",cover(installed))));
                return;
            }
            home.keySet().retainAll(list.stream().map(s->s.bot.m_20148_()).toList());
            for(Seat s:list){
                String post=home.get(s.bot.m_20148_());
                if(post!=null&&!eligible(s,guard("anchor",post)))home.remove(s.bot.m_20148_());
            }
            for(String site:List.of("S","W")){
                if(home.containsValue(site))continue;
                var free=list.stream().filter(s->!home.containsKey(s.bot.m_20148_())&&eligible(s,guard("anchor",site))).toList();
                if(!free.isEmpty())home.put(closest(free,site).bot.m_20148_(),site);
            }
            boolean alert=ct.contact!=null&&now()-ct.contact.tick()<60;
            String threatened=alert?site(PersonalAI.point(ct.contact.node())):null;
            var reserves=list.stream().filter(s->!home.containsKey(s.bot.m_20148_())).toList();
            Job support=alert?guard("support",threatened):null;
            Seat helper=alert?owner(reserves,support):null;
            for(Seat s:list){
                String post=home.get(s.bot.m_20148_());
                Job job=post!=null?guard("anchor",post):s==helper?support:guard("reserve","L1");
                plan.put(s,fallback(s,job));
            }
        }
        void relay(Side side,List<Seat> list){
            if(list.isEmpty())return;
            if(side.economy.isEmpty()){
                int full=0,limited=0;
                for(Seat s:list){
                    var prices=s.bot.brain.buyCosts();
                    int money=s.bot.player.shop.getPlayerShopData(s.bot.player).getMoney();
                    if(prices.full()<=money)full++;
                    if(prices.limitedMinimum()<=money)limited++;
                }
                side.economy=full*2>=list.size()?"auto":limited*2>=list.size()?"limited":"save";
            }
            for(Seat s:list){
                var id=s.bot.m_20148_();
                if(now()<=side.buyUntil&&side.budgetSent.add(id)){
                    int money=s.bot.player.shop.getPlayerShopData(s.bot.player).getMoney();
                    int reserve=side.economy.equals("limited")?Math.max(0,money-s.bot.brain.buyCosts().limitedCap()):0;
                    send(s,Kind.BUDGET,s.orderVersion,null,side.economy,reserve,now(),side.buyUntil);
                }
                String known="";
                if(installed!=null)known=(finished?"defused":"planted")+"@"+installed;
                if(finished&&!defused)known="";
                if(installed==null&&side==t){
                    if(lastCarrier!=null)known="held@"+carrierNode;
                    else if(dropNode!=null)known="dropped@"+dropNode;
                }
                if(!known.isEmpty()&&!known.equals(s.objective)){
                    if(send(s,Kind.OBJECTIVE,s.orderVersion,null,known,0,now(),now()+59))s.objective=known;
                }
                if(now()-side.utilityAt<80&&s.lastUtility!=side.utilityAt){
                    send(s,Kind.UTILITY,s.orderVersion,null,side.utility,0,side.utilityAt,side.utilityAt+79);
                    s.lastUtility=side.utilityAt;
                }
                Contact intel=side.contact;
                if(intel!=null&&now()-intel.tick()<60&&!intel.observer().equals(id)&&!intel.equals(informed.get(id))){
                    send(s,Kind.INTEL,s.orderVersion,null,intel.node(),0,intel.tick(),intel.tick()+59);informed.put(id,intel);
                }
            }
        }
    }
    private TeamDispatch(){}
}
