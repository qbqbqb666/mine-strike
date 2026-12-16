package dev.minestrike.skins;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

public final class MusicCovers {
    public static final String NAMESPACE = MineStrikeSkins.ID;
    public static final String DEFAULT_PATH = "textures/gui/mvp-music-box.png";
    public static final String FOLDER = "textures/gui/mvp_music/";
    public static final ResourceLocation DEFAULT = new ResourceLocation(NAMESPACE, DEFAULT_PATH);
    private static final String MUSIC_NAMESPACE = "blockoffensive";

    private MusicCovers() {}

    public static ResourceLocation cover(String id) {
        if (id == null || id.equals(MusicBoxes.NONE)) return DEFAULT;
        int colon = id.indexOf(':');
        if (colon <= 0 || !MUSIC_NAMESPACE.equals(id.substring(0, colon))) return DEFAULT;
        String key = id.substring(colon + 1);
        if (key.isEmpty()) return DEFAULT;
        ResourceLocation path;
        try {
            path = new ResourceLocation(NAMESPACE, FOLDER + key + ".png");
        } catch (RuntimeException invalid) {
            return DEFAULT;
        }
        try {
            Minecraft mc = Minecraft.m_91087_();
            if (mc != null && mc.m_91098_().m_213713_(path).isPresent()) return path;
        } catch (RuntimeException unavailable) {
            return DEFAULT;
        }
        return DEFAULT;
    }

    public static boolean isMusicCover(ResourceLocation path) {
        if (path == null || !NAMESPACE.equals(path.m_135827_())) return false;
        String name = path.m_135815_();
        return name.equals(DEFAULT_PATH) || name.startsWith(FOLDER);
    }
}
