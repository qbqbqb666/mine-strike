package dev.minestrike.bots;

import com.google.gson.*;
import net.minecraft.world.phys.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.ToDoubleFunction;

final class DustMap {
    private static DustMap cache;
    static DustMap get(){
        if(cache==null){
            try(var stream=DustMap.class.getResourceAsStream("/minestrike-bots-dust2.json")){
                if(stream==null)throw new IllegalStateException("缺少 Dust2 导航资源");
                cache=new DustMap(JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject());
            }catch(IOException|RuntimeException e){throw new IllegalStateException("Dust2 地图加载失败 "+e.getMessage(),e);}
        }
        return cache;
    }
    record Edge(int to,double length){}
    record Step(int id,double cost) implements Comparable<Step>{
        public int compareTo(Step other){return Double.compare(cost,other.cost);}
    }
    record Box(Vec3 a,Vec3 b){
        boolean contains(Vec3 p){
            return in(p.f_82479_,a.f_82479_,b.f_82479_)&&in(p.f_82480_,a.f_82480_,b.f_82480_)&&in(p.f_82481_,a.f_82481_,b.f_82481_);
        }
        static boolean in(double x,double a,double b){return x>=Math.min(a,b)&&x<Math.max(a,b)+1;}
    }
    final Box bounds;
    final Set<Vec3> excluded=new HashSet<>();
    final Map<String,Vec3> points=new LinkedHashMap<>();
    final Map<String,List<String>> areas=new LinkedHashMap<>(),plants=new HashMap<>();
    final Map<String,String> zones=new HashMap<>();
    final Map<String,List<Vec3>> spawns=new HashMap<>();
    final Map<String,Vec3> reference=new HashMap<>();
    final List<Vec3> nodes=new ArrayList<>();
    final List<List<Edge>> edges=new ArrayList<>();
    final Map<Long,List<Vec3>> climbs=new HashMap<>();
    final Map<Long,List<Vec3>> passages=new HashMap<>();
    final Map<Long,List<String>> crossings=new HashMap<>();
    final List<String> labels=new ArrayList<>();
    private final Map<Long,List<String>> columns=new HashMap<>();
    private final Map<Vec3,String> keys=new HashMap<>();
    private final Map<Integer,double[]> distances=new HashMap<>();
    private static Vec3 xyz(JsonArray a){return new Vec3(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());}
    private static Vec3 xyz(JsonObject o){return new Vec3(o.get("x").getAsDouble(),o.get("y").getAsDouble(),o.get("z").getAsDouble());}
    private static Box box(JsonObject o){return new Box(xyz(o.getAsJsonArray("Position1")),xyz(o.getAsJsonArray("Position2")));}
    private static long column(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private void area(String name,JsonObject o,boolean region){
        List<String> cells=new ArrayList<>();
        for(var item:o.getAsJsonArray("spans")){
            JsonArray span=item.getAsJsonArray();
            int x=span.get(0).getAsInt();
            for(int z=span.get(2).getAsInt();z<=span.get(3).getAsInt();z++){
                Vec3 p=new Vec3(x+.5,span.get(1).getAsDouble(),z+.5);
                String key=keys.get(p);
                if(region){
                    if(!bounds.contains(p))throw new IllegalArgumentException("地面越界 "+p);
                    key="D"+keys.size();keys.put(p,key);points.put(key,p);zones.put(key,name);
                    columns.computeIfAbsent(column(x,z),k->new ArrayList<>()).add(key);
                }
                if(key==null)throw new IllegalArgumentException("默认区缺少地面 "+p);
                if(!excluded.contains(p))cells.add(key);
            }
        }
        if(cells.isEmpty())throw new IllegalArgumentException("空区域 "+name);
        areas.put(name,List.copyOf(cells));
    }
    private DustMap(JsonObject root){
        bounds=box(root.getAsJsonObject("mapArea"));
        for(var item:root.getAsJsonObject("navigation").getAsJsonArray("excluded"))excluded.add(xyz(item.getAsJsonArray()));
        root.getAsJsonObject("regions").entrySet().forEach(e->area(e.getKey(),e.getValue().getAsJsonObject(),true));
        for(var group:root.getAsJsonObject("defaultAreas").entrySet())
            group.getValue().getAsJsonObject().entrySet().forEach(e->area(e.getKey(),e.getValue().getAsJsonObject(),false));
        for(var group:root.getAsJsonObject("spawnpoints").entrySet()){
            List<Vec3> positions=new ArrayList<>();
            for(var item:group.getValue().getAsJsonArray())positions.add(xyz(item.getAsJsonObject().getAsJsonArray("Position")).m_82520_(.5,0,.5));
            spawns.put(group.getKey(),positions);
        }
        List<Box> boxes=new ArrayList<>();
        for(var a:root.getAsJsonArray("bombAreas"))boxes.add(box(a.getAsJsonObject()));
        for(var entry:root.getAsJsonObject("sites").entrySet()){
            var site=entry.getValue().getAsJsonObject();
            String fallback=site.getAsJsonArray("plant").get(0).getAsString();
            reference.put(entry.getKey(),xyz(root.getAsJsonObject("points").getAsJsonObject(fallback)));
            List<Box> allowed=new ArrayList<>();
            for(var i:site.getAsJsonArray("areaRefs"))allowed.add(boxes.get(i.getAsInt()));
            var cells=areas.get(site.get("region").getAsString()).stream()
                .filter(k->allowed.stream().anyMatch(b->b.contains(points.get(k)))).toList();
            if(cells.isEmpty())throw new IllegalArgumentException("缺少合法包区 "+entry.getKey());
            plants.put(entry.getKey(),cells);
        }
        var nav=root.getAsJsonObject("navigation");
        Map<String,Integer> ids=new HashMap<>();
        for(var entry:nav.getAsJsonObject("nodes").entrySet()){
            var p=xyz(entry.getValue().getAsJsonObject());
            if(!bounds.contains(p))throw new IllegalArgumentException("节点越界 "+entry.getKey());
            ids.put(entry.getKey(),nodes.size());nodes.add(p);labels.add(entry.getKey());points.put(entry.getKey(),p);
            zones.put(entry.getKey(),zone(p));edges.add(new ArrayList<>());
        }
        for(var item:nav.getAsJsonArray("edges")){
            var e=item.getAsJsonObject();
            int a=ids.get(e.get("from").getAsString()),b=ids.get(e.get("to").getAsString());
            Vec3 prev=nodes.get(a);double cost=0;
            List<String> via=new ArrayList<>();
            for(var cell:e.getAsJsonArray("via")){
                Vec3 p=xyz(cell.getAsJsonArray());cost+=prev.m_82554_(p);prev=p;
                if(keys.containsKey(p))via.add(keys.get(p));
            }
            if(e.has("traverse")&&e.get("traverse").getAsBoolean()){
                List<Vec3> steps=new ArrayList<>();
                for(var cell:e.getAsJsonArray("via"))steps.add(xyz(cell.getAsJsonArray()));
                if(a>b)Collections.reverse(steps);
                passages.put(RouteGraph.key(a,b),List.copyOf(steps));
            }
            if(a>b)Collections.reverse(via);
            crossings.put(RouteGraph.key(a,b),List.copyOf(via));
            cost+=prev.m_82554_(nodes.get(b));
            edges.get(a).add(new Edge(b,cost));edges.get(b).add(new Edge(a,cost));
        }
        for(var item:nav.getAsJsonArray("climbs")){
            var e=item.getAsJsonObject();
            int a=ids.get(e.get("from").getAsString()),b=ids.get(e.get("to").getAsString());
            List<Vec3> steps=new ArrayList<>();
            Vec3 prev=nodes.get(a);
            double cost=0;
            for(var cell:e.getAsJsonArray("via")){
                Vec3 p=xyz(cell.getAsJsonArray());
                cost+=p.m_82554_(prev)+Math.max(0,p.f_82480_-prev.f_82480_);
                steps.add(p);prev=p;
            }
            climbs.put(RouteGraph.key(a,b),List.copyOf(steps));
            edges.get(a).add(new Edge(b,cost+prev.m_82554_(nodes.get(b))));
        }
        if(nodes.isEmpty()||Arrays.stream(lengths(0)).anyMatch(Double::isInfinite))throw new IllegalArgumentException("导航图不连通");
    }
    private static double metric(Vec3 a,Vec3 b){
        double y=a.f_82480_-b.f_82480_;return a.m_82557_(b)+3*y*y;
    }
    int nearest(Vec3 p){
        int best=0;
        double d=Double.POSITIVE_INFINITY;
        for(int i=0;i<nodes.size();i++){
            double v=metric(p,nodes.get(i));
            if(v<d){d=v;best=i;}
        }
        return best;
    }
    String cell(Vec3 p){
        var cells=columns.get(column((int)Math.floor(p.f_82479_),(int)Math.floor(p.f_82481_)));
        if(cells!=null)return cells.stream().min(Comparator.comparingDouble(k->metric(p,points.get(k)))).orElseThrow();
        return labels.get(nearest(p));
    }
    String zone(Vec3 p){
        String k=cell(p);
        return zones.getOrDefault(k,"");
    }
    String pick(String area,Random random,Set<String> used){
        var cells=areas.get(area);
        int first=random.nextInt(cells.size());
        for(int i=0;i<cells.size();i++){
            String k=cells.get((first+i)%cells.size());
            if(used.add(k))return k;
        }
        return cells.get(first);
    }
    private double[] lengths(int from){
        return distances.computeIfAbsent(from,k->search(k,-1,null,Set.of(),p->0,1));
    }
    double distance(Vec3 from,Vec3 to){
        int a=nearest(from),b=nearest(to);
        if(a==b)return from.m_82554_(to);
        return from.m_82554_(nodes.get(a))+lengths(a)[b]+nodes.get(b).m_82554_(to);
    }
    private double[] search(int start,int end,int[] prev,Set<Long> excluded,ToDoubleFunction<Vec3> penalty,double climbCost){
        var q=new PriorityQueue<Step>();
        double[] d=new double[nodes.size()];Arrays.fill(d,Double.POSITIVE_INFINITY);d[start]=0;
        q.add(new Step(start,0));
        while(!q.isEmpty()){
            Step at=q.remove();int a=at.id();
            if(at.cost()>d[a])continue;
            if(a==end)break;
            for(var e:edges.get(a)){
                int b=e.to();
                long key=RouteGraph.key(a,b);
                if(!excluded.isEmpty()&&excluded.contains(key))continue;
                double length=e.length();
                if(climbCost!=1&&climbs.containsKey(key))length*=climbCost;
                double cost=d[a]+length+penalty.applyAsDouble(nodes.get(b));
                if(cost>=d[b])continue;
                d[b]=cost;if(prev!=null)prev[b]=a;
                q.add(new Step(b,cost));
            }
        }
        return d;
    }
    List<Integer> route(int start,int end,Set<Long> excluded,ToDoubleFunction<Vec3> penalty){
        return route(start,end,excluded,penalty,1);
    }
    List<Integer> route(int start,int end,Set<Long> excluded,ToDoubleFunction<Vec3> penalty,double climbCost){
        int[] prev=new int[nodes.size()];
        if(!Double.isFinite(search(start,end,prev,excluded,penalty,climbCost)[end]))return List.of();
        LinkedList<Integer> path=new LinkedList<>();
        for(int i=end;i!=start;i=prev[i])path.addFirst(i);
        return path;
    }
}
