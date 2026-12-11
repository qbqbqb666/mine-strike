package dev.minestrike.bots;

import java.util.*;

/** Small reviewed Dust2 graph; edges are hints, actual collision paths are computed in-world. */
public final class RouteGraph {
    public record Point(String name,double x,double y,double z) {}
    public static final List<Point> POINTS=List.of(new Point("W",95.5,18,66.5),new Point("S",105.5,18,66.5),
        new Point("E",109.5,18,66.5),new Point("L1",103.5,18,70.5),new Point("L2",103.5,18,74.5),
        new Point("P1",109.5,18,70.5),new Point("P2",109.5,18,74.5),new Point("G",107.5,18,80.5));
    private static final int[][] EDGES={{0,1},{1,2},{1,3},{3,4},{4,7},{2,5},{5,6},{6,7}};
    public static boolean inside(double x,double y,double z) { return x>=94&&x<112&&z>=64&&z<85&&y>=17&&y<21; }
    public static List<Integer> route(int start,int end,Set<Long> excluded) {
        int[] prev=new int[POINTS.size()];Arrays.fill(prev,-1);prev[start]=start;
        ArrayDeque<Integer> q=new ArrayDeque<>();q.add(start);
        while(!q.isEmpty()) {
            int at=q.remove();if(at==end)break;
            for(int[] edge:EDGES) {
                int next=edge[0]==at?edge[1]:edge[1]==at?edge[0]:-1;
                if(next<0||prev[next]>=0||excluded.contains(key(at,next)))continue;
                prev[next]=at;q.add(next);
            }
        }
        if(prev[end]<0)return List.of();
        LinkedList<Integer> result=new LinkedList<>();
        for(int at=end;at!=start;at=prev[at])result.addFirst(at);
        return result;
    }
    public static long key(int a,int b) { return ((long)Math.min(a,b)<<32)|Math.max(a,b); }
    private RouteGraph() {}
}
