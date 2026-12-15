package dev.minestrike.skins;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.api.TimelessAPI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import java.util.Map;
import java.util.stream.Collectors;

public final class TeamEquipmentHud {
    private static final int WIDTH = 48, NAME = 12, FULL = 40;
    private static final Map<String,ResourceLocation> PORTRAITS = AgentSkins.ALL.stream().map(AgentSkins::id)
            .collect(Collectors.toUnmodifiableMap(id -> id, AgentSkins::portrait));
    private static final Map<String,ResourceLocation> ICONS = Map.of(
            "flashbang", icon("flashbang"), "smokegrenade", icon("smokegrenade"),
            "hegrenade", icon("hegrenade"), "decoy", icon("decoy"),
            "incendiary", icon("incendiary"), "molotov", icon("molotov"));

    private static ResourceLocation icon(String item) {
        return new ResourceLocation("csgrenades", "textures/item/" + item + ".png");
    }

    public static int height(int size, String team, String side) {
        return (int)Math.ceil(size * (side.equals(team) ? FULL : NAME) / (float)WIDTH);
    }

    public static void draw(GuiGraphics graphics, PlayerInfo info, int x, int y, int size,
                            String team, String side, boolean alive) {
        var profile = info.m_105312_();
        var gear = alive ? MatchFeedback.Client.equipment().visible(profile.getId(), team, side) : null;
        var font = Minecraft.m_91087_().f_91062_;
        var seat = SkinClient.seat(profile.getId());
        String name = seat == null ? profile.getName() : seat.name();
        if (font.m_92895_(name) > WIDTH - 4) name = font.m_92834_(name, WIDTH - 10) + "..";
        int tint = !alive ? 0xffafb6bf : side.equals("ct") ? 0xff95d3ff : 0xffffcf66;
        var pose = graphics.m_280168_();
        pose.m_85836_();
        pose.m_252880_(x, y, 0);
        pose.m_85841_(size / (float)WIDTH, size / (float)WIDTH, 1);
        var portrait = seat == null || seat.portrait() == null ? null : PORTRAITS.get(seat.portrait());
        if (portrait != null) {
            graphics.m_280163_(portrait, 0, -WIDTH, 10, 10, WIDTH, WIDTH, 68, 140);
            if (!alive) graphics.m_280509_(0, -WIDTH, WIDTH, 0, 0x99091119);
        }
        int stripe = RadarHud.color(profile.getId());
        if (stripe != 0 || portrait != null)
            graphics.m_280509_(0, -WIDTH, WIDTH, -WIDTH + 2, stripe != 0 ? stripe : tint);
        graphics.m_280509_(0, 0, WIDTH, NAME, 0xe2111924);
        graphics.m_280056_(font, name, (WIDTH - font.m_92895_(name)) / 2, 2, tint, false);
        if (gear != null && (gear.gun() != null || !gear.items().isEmpty())) {
            graphics.m_280509_(0, NAME, WIDTH, FULL, 0xbc0e151e);
            graphics.m_280509_(0, FULL - 1, WIDTH, FULL, tint);
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.45f, 1.45f, 1.45f, 1);
            if (gear.gun() != null) TimelessAPI.getClientGunIndex(gear.gun())
                    .map(index -> index.getDefaultDisplay()).map(display -> display.getHUDTexture())
                    .ifPresent(texture -> graphics.m_280163_(texture, 3, NAME, 0, 0, 42, 14, 42, 14));
            int left = (WIDTH - gear.items().size() * 12) / 2;
            for (var item : gear.items()) {
                var texture = ICONS.get(item.m_135815_());
                if (texture != null) graphics.m_280163_(texture, left, 26, 0, 0, 12, 12, 12, 12);
                left += 12;
            }
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
        pose.m_85849_();
    }
    private TeamEquipmentHud() {}
}
