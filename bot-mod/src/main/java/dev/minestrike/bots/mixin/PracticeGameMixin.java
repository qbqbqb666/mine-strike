package dev.minestrike.bots.mixin;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity;
import com.phasetranscrystal.fpsmatch.common.packet.shop.ShopActionC2SPacket;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.phasetranscrystal.fpsmatch.core.map.BaseMap;
import com.phasetranscrystal.fpsmatch.core.shop.FPSMShop;
import com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot;
import com.phasetranscrystal.fpsmatch.util.FPSMUtil;
import dev.minestrike.bots.*;
import dev.minestrike.skins.MineStrikeSkins;
import dev.minestrike.skins.RoundItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.Optional;
import java.util.function.Supplier;

public final class PracticeGameMixin {
    @Mixin(value=MineStrikeSkins.class,remap=false)
    public static abstract class SkinMap {
        @Inject(method="begin",at=@At("HEAD"))
        private static void registerSeats(CSGameMap map,CallbackInfo ci){OfficialMatch.prepare(map);}
        @Inject(method="map",at=@At("HEAD"),cancellable=true)
        private static void practiceMap(ServerPlayer player, CallbackInfoReturnable<CSGameMap> ci) {
            var state = TestSessions.get(player);
            if (state != null) ci.setReturnValue(state.map());
        }
    }

    @Mixin(value=CSGameMap.class,remap=false)
    public static abstract class PlayerShop {
        @Redirect(method={"onPlayerDropItem","onPlayerPickupItem"},at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/FPSMCore;getMapByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
        private static Optional<BaseMap> itemMap(FPSMCore core, Player player) {
            return TestSessions.itemMap(core,player);
        }
        @Inject(method="getShop(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;",at=@At("HEAD"),cancellable=true)
        private void practiceShop(Player player, CallbackInfoReturnable<Optional<FPSMShop<?>>> ci) {
            if (player instanceof ServerPlayer server) {
                var state = TestSessions.get(server);
                if (state != null && state.map() == (Object)this) ci.setReturnValue(Optional.of(state.shop()));
            }
        }
    }

    // FPSMatch slot packets contain no shop ID. While testing, only the current personal
    // shop may populate this client's catalog, even when an administrator reloads a real shop.
    @Mixin(value=FPSMShop.class,remap=false)
    public static abstract class ShopSync {
        @org.spongepowered.asm.mixin.Unique
        private void bots$filter(ServerPlayer player, CallbackInfo ci) {
            var state = TestSessions.get(player);
            if (OfficialMatch.bot(player) || state != null && state.shop() != (Object)this) ci.cancel();
        }
        @Inject(method="lambda$syncShopData$2",at=@At("HEAD"),cancellable=true)
        private void all(java.util.UUID id, ServerPlayer player, CallbackInfo ci) { bots$filter(player,ci); }
        @Inject(method="syncShopData(Lnet/minecraft/server/level/ServerPlayer;)V",at=@At("HEAD"),cancellable=true)
        private void player(ServerPlayer player, CallbackInfo ci) { bots$filter(player,ci); }
        @Inject(method="syncShopData(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Lcom/phasetranscrystal/fpsmatch/core/shop/slot/ShopSlot;)V",at=@At("HEAD"),cancellable=true)
        private void slot(ServerPlayer player, String type, ShopSlot slot, CallbackInfo ci) { bots$filter(player,ci); }
        @Inject(method="syncShopData(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/Enum;I)V",at=@At("HEAD"),cancellable=true)
        private void index(ServerPlayer player, Enum<?> type, int index, CallbackInfo ci) { bots$filter(player,ci); }
    }

    @Mixin(value=ShopActionC2SPacket.class,remap=false)
    public static abstract class ShopPacket {
        // FPSMatch already scheduled this callback on the server thread.
        @Inject(method="lambda$handle$0",at=@At("HEAD"),cancellable=true)
        private void practiceAction(Supplier<NetworkEvent.Context> context, CallbackInfo ci) {
            var player = context.get().getSender();
            if (player == null || !TestSessions.active(player)) return;
            TestSessions.get(player).shop().transact(player,(ShopActionC2SPacket)(Object)this);
            ci.cancel();
        }
    }

    @Mixin(value=RoundItems.class,remap=false)
    public static abstract class ItemEpoch {
        @org.spongepowered.asm.mixin.Shadow private static String epoch(CSGameMap map) { throw new AssertionError(); }
        @Redirect(method="issue",at=@At(value="INVOKE",target="Ldev/minestrike/skins/RoundItems;epoch(Lcom/phasetranscrystal/blockoffensive/map/CSGameMap;)Ljava/lang/String;"))
        private static String itemEpoch(CSGameMap map, ItemStack source, ServerPlayer player) {
            var session = TestSessions.get(player);
            return session == null ? epoch(map) : session.epoch();
        }
    }

    @Mixin(value=ShopSlot.class,remap=false)
    public static abstract class ReplaceGun {
        @Redirect(method="handleMatchingItem",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/FPSMCore;getMapByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
        private Optional<BaseMap> currentMap(FPSMCore core, Player player) {
            return TestSessions.itemMap(core,player);
        }
    }

    @Mixin(value=FPSMUtil.class,remap=false)
    public static abstract class Drop {
        @Redirect(method="playerDropMatchItem",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean markDrop(Level level, Entity entity, ServerPlayer player, ItemStack stack) {
            TestSessions.markOwned(entity,player);
            return level.m_7967_(entity);
        }
    }

    @Mixin(value=Player.class,remap=false)
    public static abstract class ObjectiveTouch {
        @Redirect(method="m_36277_",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;m_6123_(Lnet/minecraft/world/entity/player/Player;)V"))
        private void bots$touch(Entity entity,Player player){TestSessions.touch(entity,player);}
    }
    @Mixin(value=FPSMCore.class,remap=false)
    public static abstract class PickupMap {
        @Inject(method="getMapByPlayer",at=@At("HEAD"),cancellable=true)
        private void bots$map(Player p,CallbackInfoReturnable<Optional<BaseMap>> ci){
            var room=TestSessions.pickupRoom(p);if(room!=null)ci.setReturnValue(Optional.of(room.map()));
        }
    }
    @Mixin(value=com.phasetranscrystal.fpsmatch.core.map.MapTeams.class,remap=false)
    public static abstract class PickupTeam {
        @Inject(method="getTeamByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;",at=@At("HEAD"),cancellable=true)
        private void bots$team(Player p,CallbackInfoReturnable<Optional<com.phasetranscrystal.fpsmatch.core.map.BaseTeam>> ci){
            var room=TestSessions.pickupRoom(p);
            if(room!=null&&room.map().getMapTeams()==(Object)this)
                ci.setReturnValue(Optional.of(room.team().equals("t")?room.map().getTTeam():room.map().getCTTeam()));
        }
    }
    @Mixin(value=MatchDropEntity.class,remap=false)
    public static abstract class Pickup {
        @Redirect(method="m_6123_",at=@At(value="INVOKE",target="Lcom/phasetranscrystal/fpsmatch/core/FPSMCore;getMapByPlayer(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
        private Optional<BaseMap> currentMap(FPSMCore core, Player player) {
            return TestSessions.itemMap(core,player);
        }
        @Inject(method="m_6123_",at=@At("HEAD"),cancellable=true)
        private void touch(Player player, CallbackInfo ci) {
            if (!TestSessions.canPickup((Entity)(Object)this,player)) ci.cancel();
        }
        @Inject(method="m_6096_",at=@At("HEAD"),cancellable=true)
        private void interact(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
            if (!TestSessions.canPickup((Entity)(Object)this,player)) ci.setReturnValue(InteractionResult.FAIL);
        }
    }
}
