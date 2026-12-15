package dev.minestrike.skins.mixin.fpsmatch.stats;

import com.phasetranscrystal.fpsmatch.common.packet.GameTabStatsS2CPacket;
import com.phasetranscrystal.fpsmatch.core.data.PlayerData;
import dev.minestrike.skins.*;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=GameTabStatsS2CPacket.class,remap=false)
public abstract class TabStatsPacketMixin {
    @Shadow @Final private PlayerData data;
    @Inject(method="encode",at=@At("TAIL"))
    private static void minestrike$writeHeads(GameTabStatsS2CPacket packet,FriendlyByteBuf buf,CallbackInfo ci){
        buf.writeInt(((TabStatsPacketMixin)(Object)packet).data.getHeadshotKills());
    }
    @Inject(method="<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",at=@At("RETURN"))
    private void minestrike$readHeads(FriendlyByteBuf buf,CallbackInfo ci){
        if(buf.readableBytes()>=4)data.setHeadshotKills(buf.readInt());
    }
}
