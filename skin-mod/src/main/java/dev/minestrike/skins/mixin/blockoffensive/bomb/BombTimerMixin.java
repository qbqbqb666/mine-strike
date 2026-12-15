package dev.minestrike.skins.mixin.blockoffensive.bomb;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import com.phasetranscrystal.fpsmatch.core.map.MapTeams;
import java.util.List;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CompositionC4Entity.class, remap = false)
public abstract class BombTimerMixin {
    @Redirect(method = "setFuse", at = @At(value = "INVOKE", target = "Lcom/phasetranscrystal/fpsmatch/core/map/MapTeams;getSpecPlayers()Ljava/util/List;"))
    private List<UUID> minestrike$timerRecipients(MapTeams teams) {
        return teams.getJoinedPlayersWithSpec();
    }
}
