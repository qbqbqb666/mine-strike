package dev.minestrike.bots;

import java.util.*;

final class RetakeSync {
    record Arrival(String entrance,long reported,long eta,long latest,boolean ready,boolean blocked,boolean defuser){}
    private final Map<UUID,Arrival> signals=new HashMap<>();
    private long first=-1,go=-1;
    private String reason="";

    void reset(){signals.clear();first=go=-1;reason="";}
    void leave(UUID id){signals.remove(id);}
    void clearAbsent(Set<UUID> alive,long now){
        signals.entrySet().removeIf(e->!alive.contains(e.getKey())||now-e.getValue().reported()>30);
        if(!released(now)&&signals.values().stream().noneMatch(Arrival::ready))first=go=-1;
    }
    long release(){return go;}
    String reason(){return reason;}
    boolean released(long now){return go>=0&&now>=go;}
    boolean waiting(UUID id,long now){
        var a=signals.get(id);
        return a!=null&&a.ready()&&!released(now);
    }
    void releaseNow(long now,String cause){
        if(released(now))return;
        go=now;reason=cause;
    }
    void report(UUID id,Arrival arrival){
        long now=arrival.reported();
        if(released(now))return;
        signals.put(id,arrival);
        if(arrival.ready()&&first<0)first=now;
        if(first<0)return;
        long deadline=Long.MAX_VALUE;
        for(var a:signals.values())if(a.defuser())deadline=Math.min(deadline,a.latest());
        if(deadline==Long.MAX_VALUE)
            for(var a:signals.values())if(a.ready())deadline=Math.min(deadline,a.latest());
        if(deadline<=now){releaseNow(now,"deadline");return;}
        boolean together=true;
        String cause="together";
        for(var a:signals.values()){
            if(a.ready())continue;
            if(a.blocked()){cause="blocked";continue;}
            if(a.eta()>Math.min(deadline,a.latest())){cause="late";continue;}
            together=false;
        }
        if(!together){go=-1;reason="";return;}
        if(now-first>=6){
            if(go<0)go=now+4;
            go=Math.min(go,deadline);
            reason=go==deadline?"deadline":cause;
        }
    }
}
