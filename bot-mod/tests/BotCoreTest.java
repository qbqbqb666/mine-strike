import dev.minestrike.bots.RouteGraph;
import java.util.*;
import java.nio.file.*;
import net.minecraft.nbt.*;

public class BotCoreTest {
    public static void main(String[] args)throws Exception {
        for(int a=0;a<RouteGraph.POINTS.size();a++)for(int b=0;b<RouteGraph.POINTS.size();b++) {
            var path=RouteGraph.route(a,b,Set.of());
            if(a!=b&&(path.isEmpty()||path.get(path.size()-1)!=b))throw new AssertionError("Disconnected graph");
            if(new HashSet<>(path).size()!=path.size())throw new AssertionError("Loop");
        }
        var alternate=RouteGraph.route(1,7,Set.of(RouteGraph.key(3,4)));
        if(alternate.isEmpty()||alternate.contains(3))throw new AssertionError("Blocked left branch did not replan");
        Set<Long> blocked=Set.of(RouteGraph.key(1,0),RouteGraph.key(1,2),RouteGraph.key(1,3));
        if(!RouteGraph.route(1,7,blocked).isEmpty())throw new AssertionError("No-path case");
        for(var p:RouteGraph.POINTS)if(!RouteGraph.inside(p.x(),p.y(),p.z()))throw new AssertionError("Point outside area");
        if(RouteGraph.inside(112,18,70)||RouteGraph.inside(100,18,85))throw new AssertionError("Boundary leaked");
        System.out.println("PASS: all-pairs route connectivity, branch exclusion, disconnected fallback and bounds");
        CompoundTag snapshot=new CompoundTag();ListTag inv=new ListTag();CompoundTag gun=new CompoundTag();
        gun.m_128359_("id","tacz:modern_kinetic_gun");gun.m_128344_("Count",(byte)1);gun.m_128344_("Slot",(byte)0);
        CompoundTag tag=new CompoundTag();tag.m_128359_("GunId","mcs2:cs_ak");tag.m_128405_("DummyAmmo",91);gun.m_128365_("tag",tag);
        inv.add(gun);snapshot.m_128365_("Inventory",inv);snapshot.m_128347_("X",-161.5);snapshot.m_128350_("Health",19);
        Path file=Files.createTempFile("bot-snapshot-test-",".dat");
        try { NbtIo.m_128944_(snapshot,file.toFile());if(!NbtIo.m_128937_(file.toFile()).equals(snapshot))throw new AssertionError("Recovery snapshot lost NBT"); }
        finally { Files.delete(file); }
        System.out.println("PASS: compressed recovery snapshot roundtrip preserves inventory and gun NBT");
    }
}
