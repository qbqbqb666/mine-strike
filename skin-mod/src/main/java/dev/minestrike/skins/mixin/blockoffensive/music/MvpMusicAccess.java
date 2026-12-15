package dev.minestrike.skins.mixin.blockoffensive.music;

import com.phasetranscrystal.blockoffensive.sound.MVPMusicManager;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = MVPMusicManager.class, remap = false)
public interface MvpMusicAccess {
    @Accessor("mvpMusicMap") Map<String,ResourceLocation> minestrike$music();
}
