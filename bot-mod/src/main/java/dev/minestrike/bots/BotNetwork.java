package dev.minestrike.bots;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

public final class BotNetwork {
    public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(BotMod.ID,"test"),()->"2","2"::equals,"2"::equals);
    public record Action(String action) {
        static void encode(Action a,FriendlyByteBuf b) { b.m_130072_(a.action,16); }
        static Action decode(FriendlyByteBuf b) { return new Action(b.m_130136_(16)); }
        static void handle(Action a,Supplier<NetworkEvent.Context> c) {
            var ctx=c.get();ctx.enqueueWork(()->{
                ServerPlayer p=ctx.getSender();if(p==null)return;
                if(a.action.equals("enter")) { TestSessions.enter(p);if(!TestSessions.active(p))state(p,false,"");return; }
                if(a.action.equals("exit")) { TestSessions.exit(p);return; }
            });ctx.setPacketHandled(true);
        }
    }
    public record State(boolean active,String team) {
        static void encode(State a,FriendlyByteBuf b) { b.writeBoolean(a.active);b.m_130072_(a.team,2); }
        static State decode(FriendlyByteBuf b) { return new State(b.readBoolean(),b.m_130136_(2)); }
        static void handle(State a,Supplier<NetworkEvent.Context> c) {
            var ctx=c.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->BotClient.state(a)));ctx.setPacketHandled(true);
        }
    }
    public record Member(UUID id,String name,String team,float health) {}
    public record Roster(List<Member> members) {
        static void encode(Roster roster,FriendlyByteBuf b) {
            b.m_130130_(roster.members.size());
            for (var m : roster.members) {
                b.m_130077_(m.id); b.m_130070_(m.name); b.writeBoolean(m.team.equals("ct")); b.writeFloat(m.health);
            }
        }
        static Roster decode(FriendlyByteBuf b) {
            int count=b.m_130242_();
            if (count<0 || count>b.readableBytes()/22) throw new IllegalArgumentException("Invalid test roster");
            List<Member> members=new ArrayList<>(count);
            for(int i=0;i<count;i++) members.add(new Member(b.m_130259_(),b.m_130277_(),b.readBoolean()?"ct":"t",b.readFloat()));
            return new Roster(members);
        }
        static void handle(Roster roster,Supplier<NetworkEvent.Context> c) {
            var ctx=c.get();
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->BotClient.roster(roster)));
            ctx.setPacketHandled(true);
        }
    }
    public static void roster(ServerPlayer p,List<Member> members) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Roster(members));
    }
    public static void register() {
        CHANNEL.registerMessage(2,Roster.class,Roster::encode,Roster::decode,Roster::handle,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(0,Action.class,Action::encode,Action::decode,Action::handle,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,State.class,State::encode,State::decode,State::handle,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void action(String name) { CHANNEL.sendToServer(new Action(name)); }
    public static void state(ServerPlayer p,boolean active,String team) { CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new State(active,team)); }
    private BotNetwork() {}
}
