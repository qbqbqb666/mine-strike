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

@Mod.EventBusSubscriber(modid = MineStrikeSkins.ID, value = Dist.CLIENT)
public final class RadarHud {
    private static final ResourceLocation MAP = new ResourceLocation(MineStrikeSkins.ID, "textures/gui/dust2_radar.png");
    private static final int SIZE = 438, EDGE = 0xff0a121d;
    private static final float PLAYER_SCALE = .70f;
    private static final RadarPolicy.Motion motion = new RadarPolicy.Motion();
    private static RadarFrame frame = EMPTY;
    private static final Map<Integer,Integer> areas = new HashMap<>();

    public static void accept(RadarFrame next) {
        motion.accept(next.players(), System.nanoTime());
        frame = next;
        if (next.colors().isEmpty()) areas.clear();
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
        g.m_286007_(() -> draw(g, mc, event.getPartialTick()));
        pose.m_85849_();
    }

    private static void draw(GuiGraphics g, Minecraft mc, float partialTick) {
        areas.forEach((key, tint) -> {
            int u = key % SIZE, v = key / SIZE;
            g.m_280509_(u, v, u+3, v+3, tint);
        });
        for (Mark mark : frame.marks()) {
            int u = x(mark.z()), v = y(mark.x());
            switch (mark.kind()) {
                case DEATH -> cross(g, u, v, mark.tint());
                case SPOTTED -> { dot(g,u,v,6,EDGE); dot(g,u,v,5,0xffff4a48); }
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
        if (local != null && camera != null) {
            var pos = camera.m_20318_(partialTick);
            float yaw = camera.f_19859_ + Mth.m_14177_(camera.m_146908_()-camera.f_19859_)*partialTick;
            local = new Player((float)pos.f_82479_, (float)pos.f_82480_, (float)pos.f_82481_, yaw);
        }
        long now = System.nanoTime();
        Player carrier = null;
        for (UUID id : RadarPolicy.drawOrder(frame.players().keySet(), focus, frame.carrier())) {
            boolean self = id.equals(focus);
            Player p = self ? local : motion.at(id, now);
            drawPlayer(g, p, frame.colors().get(id), self, local == null ? 0 : p.y()-local.y());
            if (id.equals(frame.carrier())) carrier = p;
        }
        if (carrier != null) {
            var pose = g.m_280168_();
            pose.m_85836_();
            moveToPlayer(g, carrier);
            diamond(g,0,0,5,0xffffac2c);
            pose.m_85849_();
        }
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

    private static void moveToPlayer(GuiGraphics g, Player p) {
        var pose = g.m_280168_();
        float u = Math.max(13, Math.min(SIZE-13, (p.z()+28)*3));
        float v = Math.max(13, Math.min(SIZE-13, (135-p.x())*3));
        pose.m_252880_(u, v, 0);
        pose.m_85841_(PLAYER_SCALE, PLAYER_SCALE, 1);
    }

    private static void drawPlayer(GuiGraphics g, Player p, int tint, boolean self, float elevation) {
        var pose = g.m_280168_();
        pose.m_85836_();
        moveToPlayer(g, p);
        pose.m_85836_();
        pose.m_252781_(new Quaternionf().rotationZ((float)Math.toRadians(p.yaw()+90)));
        if (self) {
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
        }
        pose.m_85849_();
        if (!self) {
            dot(g,0,0,12,EDGE);
            dot(g,0,0,10,tint);
            if (Math.abs(elevation) > 3.5f) {
                int sign = elevation > 0 ? -1 : 1;
                for (int j=0; j<4; j++) g.m_280509_(14-j,sign*(4-j),16+j,sign*(4-j)+1,0xffffffff);
            }
        }
        pose.m_85849_();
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
