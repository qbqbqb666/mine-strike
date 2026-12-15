package dev.minestrike.skins;

import club.pisquad.minecraft.csgrenades.entity.AbstractFireGrenade;
import club.pisquad.minecraft.csgrenades.entity.SmokeGrenadeEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import java.util.*;
import static dev.minestrike.skins.RadarFrame.*;
import dev.minestrike.skins.RadarPolicy.Point;

@Mod.EventBusSubscriber(modid = MineStrikeSkins.ID, value = Dist.CLIENT)
public final class RadarHud {
    private static final ResourceLocation MAP = new ResourceLocation(MineStrikeSkins.ID, "textures/gui/dust2_radar.png");
    private static final int SIZE = 438, EDGE = 0xff0a121d;
    private static RadarFrame frame = EMPTY, previous = EMPTY;
    private static long updated;
    private static final Map<Integer,Integer> areas = new HashMap<>();

    public static void accept(RadarFrame next) {
        previous = frame;
        frame = next;
        updated = System.nanoTime();
        if (next.colors().isEmpty()) { previous = EMPTY; areas.clear(); }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { accept(EMPTY); }
    public static boolean active() {
        var self = Minecraft.m_91087_().f_91074_;
        return self != null && frame.colors().containsKey(self.m_20148_());
    }
    public static int color(UUID id) { return active() ? frame.colors().getOrDefault(id, 0) : 0; }

    private static int x(float z) { return Math.round((z + 28) * 3); }
    private static int y(float x) { return Math.round((135 - x) * 3); }

    @SubscribeEvent public static void effects(TickEvent.ClientTickEvent event) {
        var level = Minecraft.m_91087_().f_91073_;
        if (event.phase != TickEvent.Phase.END || level == null || !active() || level.m_46467_() % 4 != 0) return;
        areas.clear();
        for (var e : level.m_104735_()) {
            boolean fire = e instanceof AbstractFireGrenade;
            if (!fire && !(e instanceof SmokeGrenadeEntity)) continue;
            List<BlockPos> cells = fire ? ((AbstractFireGrenade)e).getSpreadBlocks() : ((SmokeGrenadeEntity)e).getSpreadBlocks();
            for (var cell : cells) {
                int u = x(cell.m_123343_()), v = y(cell.m_123341_() + 1);
                if (u >= 0 && v >= 0 && u+3 <= SIZE && v+3 <= SIZE)
                    areas.put(v * SIZE + u, fire ? 0xbaff842d : 0x99e3e8ef);
            }
        }
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Pre event) {
        var mc = Minecraft.m_91087_();
        if (!active() || mc.f_91066_.f_92062_ || mc.f_91073_ == null) return;
        GuiGraphics g = event.getGuiGraphics();
        var pose = g.m_280168_();
        float scale = Math.min(g.m_280182_() * .209f, g.m_280206_() * .285f) / SIZE;
        pose.m_85836_();
        pose.m_252880_(3, 3, 0);
        pose.m_85841_(scale, scale, 1);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.m_280509_(-2, -2, SIZE+2, SIZE+2, 0xff596979);
        g.m_280163_(MAP, 0, 0, 0, 0, SIZE, SIZE, SIZE, SIZE);
        g.m_286007_(() -> draw(g, mc));
        pose.m_85849_();
    }

    private static void draw(GuiGraphics g, Minecraft mc) {
        areas.forEach((key, tint) -> {
            int u = key % SIZE, v = key / SIZE;
            g.m_280509_(u, v, u+3, v+3, tint);
        });
        for (Mark mark : frame.marks()) {
            int u = x(mark.z()), v = y(mark.x());
            switch (mark.kind()) {
                case DEATH -> {
                    if (frame.marks().stream().anyMatch(m -> m.kind() == Kind.DROPPED &&
                            Math.abs(x(m.z()) - u) < 16 && Math.abs(y(m.x()) - v) < 16)) {
                        cross(g, u-13, v-13, mark.tint());
                    } else cross(g, u, v, mark.tint());
                }
                case SPOTTED -> { dot(g,u,v,9,EDGE); dot(g,u,v,7,0xffff4a48); }
                case LAST_SEEN -> {
                    var pose = g.m_280168_();
                    pose.m_85836_();
                    pose.m_252880_(u, v, 0);
                    pose.m_85841_(2.4f, 2.4f, 1);
                    g.m_280056_(mc.f_91062_, "?", -3, -4, 0xffff827c, true);
                    pose.m_85849_();
                }
                default -> {}
            }
        }
        var camera = mc.m_91288_();
        UUID focus = camera == null ? mc.f_91074_.m_20148_() : camera.m_20148_();
        Player local = frame.players().get(focus);
        float blend = Math.min(1f, (System.nanoTime()-updated)/100000000f);
        if (local != null && camera != null) local = new Player((float)camera.m_20185_(), (float)camera.m_20186_(),
                (float)camera.m_20189_(), camera.m_146908_());
        var occupied = new ArrayList<Point>(6);
        for (Mark m : frame.marks()) if (m.kind() == Kind.DROPPED || m.kind() == Kind.PLANTED)
            occupied.add(new Point(x(m.z()), y(m.x()), 13));
        var ids = new ArrayList<>(frame.players().keySet());
        ids.sort(Comparator.comparingInt(id -> id.equals(focus) ? 0 : id.equals(frame.carrier()) ? 1 : 2));
        var symbols = new ArrayList<Symbol>(5);
        for (UUID id : ids) {
            boolean self = id.equals(focus);
            Player p = self ? local : frame.players().get(id);
            Player prev = self ? p : previous.players().getOrDefault(id, p);
            if (Math.abs(prev.x()-p.x()) + Math.abs(prev.z()-p.z()) > 6) prev = p;
            int u = Math.max(18, Math.min(SIZE-18, x(prev.z()+(p.z()-prev.z())*blend)));
            int v = Math.max(18, Math.min(SIZE-18, y(prev.x()+(p.x()-prev.x())*blend)));
            var anchor = new Point(u,v,self ? 17 : 13);
            var point = self ? anchor : anchor.separate(occupied);
            occupied.add(point);
            if (!point.equals(anchor)) {
                int dx=point.x()-u, dy=point.y()-v;
                int length=Math.max(Math.abs(dx), Math.abs(dy));
                for (int i=0;i<length;i++) {
                    int a=u+i*dx/length, b=v+i*dy/length;
                    g.m_280509_(a-1,b-1,a+1,b+1,0xb3e6f0fa);
                }
            }
            float yaw = prev.yaw() + Mth.m_14177_(p.yaw()-prev.yaw())*blend;
            symbols.add(new Symbol(id, point, yaw, self, local == null ? 0 : p.y()-local.y()));
        }
        for (var symbol : symbols) drawPlayer(g, symbol);
        for (Mark mark : frame.marks()) {
            int u = x(mark.z()), v = y(mark.x());
            if (mark.kind() == Kind.DROPPED) diamond(g,u,v,7,0xffffa329);
            if (mark.kind() == Kind.PLANTED) {
                int radius = 15 + (int)(3*Math.sin(System.nanoTime()/120000000.0));
                dot(g,u,v,radius,0x88ff5244);
                diamond(g,u,v,8,0xffff4839);
            }
        }
    }

    private record Symbol(UUID id, Point point, float yaw, boolean self, float elevation) {}
    private static void drawPlayer(GuiGraphics g, Symbol symbol) {
        int u = symbol.point.x(), v = symbol.point.y();
        int tint = frame.colors().get(symbol.id);
        var pose = g.m_280168_();
        pose.m_85836_();
        pose.m_252880_(u, v, 0);
        pose.m_252781_(new Quaternionf().rotationZ((float)Math.toRadians(symbol.yaw+90)));
        if (symbol.self) {
            for (int d=14; d<=46; d+=2) {
                int half = d*2/3;
                g.m_280509_(-half,-d-2,half,-d,((48-d)*4<<24)|0x00def4ff);
            }
            for (int layer=2; layer>=0; layer--) {
                int c = layer==2 ? EDGE : layer==1 ? 0xffffffff : tint;
                for (int j=-15; j<=11; j++) {
                    int half = 1 + (j+15)*11/26 + 2*layer;
                    g.m_280509_(-half,j-2*layer,half,j+1+2*layer,c);
                }
            }
        } else {
            for (int j=0; j<10; j++) g.m_280509_(-j-2,j-19,j+2,j-16,EDGE);
            for (int j=0; j<9; j++) g.m_280509_(-j-1,j-16,j+1,j-14,tint);
            dot(g,0,0,12,EDGE);
            dot(g,0,0,10,tint);
        }
        pose.m_85849_();
        if (symbol.id.equals(frame.carrier())) diamond(g,u,v,5,0xffffac2c);
        if (!symbol.self && Math.abs(symbol.elevation) > 3.5f) {
            int sign = symbol.elevation > 0 ? -1 : 1;
            for (int j=0; j<4; j++) g.m_280509_(u+14-j,v+sign*(4-j),u+16+j,v+sign*(4-j)+1,0xffffffff);
        }
    }
    public static void dot(GuiGraphics g, int u, int v, int r, int c) {
        for (int k=-r; k<r; k++) {
            int w = (int)Math.round(Math.sqrt(r*r-(k+.5)*(k+.5)));
            g.m_280509_(u-w,v+k,u+w,v+k+1,c);
        }
    }
    private static void cross(GuiGraphics g,int u,int v,int color) {
        var pose = g.m_280168_();
        pose.m_85836_();
        pose.m_252880_(u,v,0);
        pose.m_252781_(new Quaternionf().rotationZ((float)Math.PI/4));
        g.m_280509_(-9,-3,9,3,EDGE); g.m_280509_(-3,-9,3,9,EDGE);
        g.m_280509_(-8,-1,8,1,color); g.m_280509_(-1,-8,1,8,color);
        pose.m_85849_();
    }
    private static void diamond(GuiGraphics g,int u,int v,int r,int tint) {
        var pose = g.m_280168_();
        pose.m_85836_();
        pose.m_252880_(u,v,0);
        pose.m_252781_(new Quaternionf().rotationZ((float)Math.PI/4));
        g.m_280509_(-r-2,-r-2,r+2,r+2,EDGE);
        g.m_280509_(-r,-r,r,r,tint);
        g.m_280509_(-2,-2,2,2,0xfffff8de);
        pose.m_85849_();
    }
    private RadarHud() {}
}
