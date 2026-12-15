package dev.minestrike.bots.mixin.minecraft.practice;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=PlayerList.class,remap=false)
public interface PlayerSaveAccess {
    @Invoker("m_6765_") void bots$save(ServerPlayer p);
}
