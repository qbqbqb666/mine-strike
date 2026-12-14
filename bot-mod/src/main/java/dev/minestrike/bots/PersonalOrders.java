package dev.minestrike.bots;

import java.util.*;
import java.util.function.Consumer;

/** Room-local messages for one seat. All timestamps use server game ticks. */
final class PersonalOrders {
    enum Goal { MOVE, WITHDRAW, GUARD, ESCORT, RECOVER, HANDOFF, PLANT, DEFUSE, ENTRY, CROSS, CLEAR, DENY, FEINT }
    enum Pace { NORMAL, RUSH, QUIET }
    enum Kind { ASSIGN, CANCEL, INTEL, ASSIST, READY, BUDGET, UTILITY, OBJECTIVE }
    record Order(long version, Goal goal, String node, Pace pace, long deadline) {}
    record Message(String room,String side,UUID recipient,String id,long observed,long expires,Kind kind,
                   long version,Order order,String value,int amount) {}
    record Report(String room,String side,UUID sender,long sequence,long tick,long version,String kind,String detail) {}
    final String room,side;
    final UUID seat;
    Order order;
    long version=-1, intelAt=-1000,readyVersion=-1,readyAt=-1000,utilityAt=-1000,budgetAt=-1;
    String intelNode="",utilityNode="",budget="";
    String objective="",objectiveNode="";
    long objectiveAt=-1000,assistUntil=-1,assistAt=-1000;
    String assistNode="";
    int reserve;
    long budgetUntil;
    private long sequence;
    private final Map<String,Long> received=new HashMap<>();
    private final ArrayDeque<Report> reports=new ArrayDeque<>();
    private final Consumer<Report> onReport;
    PersonalOrders(String room,String side,UUID seat,Consumer<Report> onReport){
        this.room=room;this.side=side;this.seat=seat;this.onReport=onReport;
    }
    boolean receive(Message m,long now){
        if(!room.equals(m.room)||!side.equals(m.side)||!seat.equals(m.recipient)||m.observed>now||m.expires<now)return false;
        received.values().removeIf(expiry->expiry<now);
        if(received.containsKey(m.id))return false;
        switch(m.kind){
            case ASSIGN,CANCEL -> {
                if(m.version<=version)return false;
                if(m.kind==Kind.ASSIGN&&(m.order==null||m.order.version!=m.version))return false;
                finish(now,"cancelled","superseded");
                version=m.version;order=m.order;readyVersion=-1;assistUntil=-1;
                if(order!=null)report(now,"accepted",order.goal.name());
            }
            case INTEL -> {if(m.observed<intelAt||now-m.observed>=60)return false;intelAt=m.observed;intelNode=m.value;}
            case ASSIST -> {
                if(m.observed<assistAt||version!=m.version||order==null||order.goal!=Goal.GUARD)return false;
                assistAt=m.observed;assistNode=m.value;assistUntil=m.expires;
            }
            case OBJECTIVE -> {
                if(m.observed<objectiveAt||now-m.observed>=60)return false;
                String[] update=m.value.split("@",2);
                if(update.length!=2||!Set.of("dropped","held","planted","defused").contains(update[0]))return false;
                objective=update[0];objectiveNode=update[1];objectiveAt=m.observed;
            }
            case READY -> {if(order==null||m.version!=version||m.observed<readyAt)return false;readyVersion=version;readyAt=m.observed;}
            case UTILITY -> {if(m.observed<utilityAt)return false;utilityNode=m.value;utilityAt=m.observed;}
            case BUDGET -> {if(m.observed<budgetAt)return false;budget=m.value;reserve=m.amount;budgetUntil=m.expires;budgetAt=m.observed;}
        }
        received.put(m.id,m.expires);return true;
    }
    void finish(long tick,String kind,String detail){if(order!=null){report(tick,kind,detail);order=null;}}
    void report(long tick,String kind,String detail){
        if(reports.size()==64)reports.removeFirst();
        Report report=new Report(room,side,seat,++sequence,tick,version,kind,detail);
        reports.add(report);onReport.accept(report);
    }
    List<Report> since(long after){return reports.stream().filter(r->r.sequence>after).toList();}
    static boolean commit(long available,int remaining,int restart){
        return available>=remaining&&available<restart;
    }
}
