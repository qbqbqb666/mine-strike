package dev.minestrike.bots;

import dev.minestrike.skins.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import net.minecraft.network.chat.Component;
import com.phasetranscrystal.fpsmatch.common.client.data.FPSMClientGlobalData;
import com.phasetranscrystal.fpsmatch.common.client.key.SwitchPreviousItemKey;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=BotMod.ID,value=Dist.CLIENT)
public final class BotClient {
    public static boolean active;
    public static boolean watching(){return active&&team.equals("sp");}
    public static String team="";
    public static final ThreadLocal<Boolean> BOT_ARMOR=ThreadLocal.withInitial(()->false);
    public static FPSMClientGlobalData game, lobbyGame;
    public static volatile boolean openTeams;
    private static int previousSlot, currentSlot;

    static void flashParticle(TestBot bot) {
        var pos=bot.m_146892_().m_82549_(bot.m_20154_().m_82490_(.6));
        var velocity=bot.m_20184_();
        var particle=Minecraft.m_91087_().f_91061_.m_107370_(ParticleTypes.f_123810_,
            pos.f_82479_,pos.f_82480_,pos.f_82481_,velocity.f_82479_,velocity.f_82480_,velocity.f_82481_);
        if(particle==null)return;
        particle.m_107257_(1);
        particle.m_6569_(3f);
    }

    public static void state(BotNetwork.State state) {
        var mc = Minecraft.m_91087_();
        if (state.active()) {
            if (!active) {
                lobbyGame = FPSMClient.getGlobalData();
                previousSlot = SwitchPreviousItemKey.previous;
                currentSlot = SwitchPreviousItemKey.current;
            }
            game = new FPSMClientGlobalData();
            game.setCurrentGameType("cs");
            game.setCurrentMap("dust2");
            game.setCurrentTeam(state.team());
            ExpandedShopClient.practice(state.team().equals("sp")?"":state.team());
        } else {
            clear();
        }
        active = state.active();
        team = state.team();
        mc.m_91152_(null);
        if (mc.f_91074_ != null) mc.f_91074_.m_6210_();
    }

    public static void roster(BotNetwork.Roster roster) {
        if (!active) return;
        game.tabData.clear();
        for (var member : roster.members()) {
            var data = new PlayerData(member.id(),Component.m_237113_(member.name()));
            data.setLiving(true);
            data.setHp(member.health());
            game.setTabData(member.id(),member.team(),data);
        }
    }
    private static void clear() {
        if (active) {
            SwitchPreviousItemKey.previous = previousSlot;
            SwitchPreviousItemKey.current = currentSlot;
            ExpandedShopClient.practice("");
        }
        active = false;
        team = "";
        game = null;
        lobbyGame = null;
        openTeams = false;
    }
    @SubscribeEvent public static void keys(InputEvent.Key e) {
        var mc = Minecraft.m_91087_();
        if (active && !watching() && mc.f_91074_ != null && mc.f_91080_ == null
                && e.getAction() == GLFW.GLFW_PRESS && e.getKey() == GLFW.GLFW_KEY_M) {
            openTeams = true;
            SkinNetwork.CHANNEL.sendToServer(new SkinNetwork.Request(false, "{}"));
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { clear(); }
    @Mod.EventBusSubscriber(modid=BotMod.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) { e.registerEntityRenderer(BotMod.BOT.get(),Renderer::new); }
    }
    public static final class Renderer extends HumanoidMobRenderer<TestBot,PlayerModel<TestBot>> {
        public Renderer(EntityRendererProvider.Context c) {
            super(c,new BotModel(c.m_174023_(ModelLayers.f_171162_)),.25f);
            m_115326_(new HumanoidArmorLayer<>(this,new HumanoidArmorModel<>(c.m_174023_(ModelLayers.f_171164_)),
                new HumanoidArmorModel<>(c.m_174023_(ModelLayers.f_171165_)),c.m_266367_()));
        }
        @Override public ResourceLocation m_5478_(TestBot b) {
            var skin=dev.minestrike.skins.AgentSkins.texture(b.agent());
            if(skin!=null)return skin;
            return new ResourceLocation("minestrike_skins","textures/entity/agents/"+(b.team().equals("ct")?"ct1_sas":"t1_phoenix")+".png");
        }
        @Override protected void m_7546_(TestBot bot,com.mojang.blaze3d.vertex.PoseStack pose,float partial) {
            pose.m_85841_(.9375f,.9375f,.9375f);
        }
    }
    private static final class BotModel extends PlayerModel<TestBot> {
        BotModel(net.minecraft.client.model.geom.ModelPart root) { super(root,false); }
        @Override public void m_6973_(TestBot bot,float walk,float speed,float age,float yaw,float pitch) {
            f_102817_=bot.m_6047_();
            f_102816_=bot.m_21205_().m_41720_() instanceof com.tacz.guns.api.item.IGun ? HumanoidModel.ArmPose.CROSSBOW_HOLD
                : bot.m_21205_().m_41619_()?HumanoidModel.ArmPose.EMPTY:HumanoidModel.ArmPose.ITEM;
            f_102815_=HumanoidModel.ArmPose.EMPTY;
            super.m_6973_(bot,walk,speed,age,yaw,pitch);
        }
    }
    private BotClient() {}
}
