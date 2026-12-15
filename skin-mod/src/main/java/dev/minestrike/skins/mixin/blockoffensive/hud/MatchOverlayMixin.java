package dev.minestrike.skins.mixin.blockoffensive.hud;

import com.phasetranscrystal.blockoffensive.client.data.CSClientData;
import com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameOverlay;
import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import dev.minestrike.skins.BombHud;
import dev.minestrike.skins.TeamEquipmentHud;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CSGameOverlay.class, remap = false)
public abstract class MatchOverlayMixin {
    @Shadow private void renderAvatarRow(GuiGraphics graphics, List<PlayerInfo> players, int x, int y, int width,
            int size, int gap, boolean left, boolean waiting, String team, String side, float scale) { throw new AssertionError(); }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lcom/phasetranscrystal/blockoffensive/client/screen/hud/CSGameOverlay;renderAvatarRow(Lnet/minecraft/client/gui/GuiGraphics;Ljava/util/List;IIIIIZZLjava/lang/String;Ljava/lang/String;F)V"), require = 2)
    private void minestrike$markDeaths(CSGameOverlay overlay, GuiGraphics graphics, List<PlayerInfo> players,
            int x, int y, int width, int size, int gap, boolean left, boolean waiting, String team, String side, float scale) {
        renderAvatarRow(graphics, players, x, y, width, size, gap, left, waiting && !CSClientData.isStart, team, side, scale);
        if (!CSClientData.isStart) return;
        var game = FPSMClient.getGlobalData();
        int first = left ? x + width - size - 2 : x + 2;
        int step = left ? -(size + gap) : size + gap;
        for (int i = 0; i < players.size(); i++) {
            var data = game.getPlayerTabData(players.get(i).m_105312_().getId());
            boolean alive = data.isPresent() && data.get().isLivingNoOnlineCheck();
            TeamEquipmentHud.draw(graphics, players.get(i), first + i * step, y + size, size, team, side, alive);
            if (waiting || data.isEmpty() || alive) continue;
            var pose = graphics.m_280168_();
            pose.m_85836_();
            pose.m_252880_(first + i * step + size / 2f, y + size / 2f, 0);
            pose.m_85841_(size / 24f, size / 24f, 1);
            pose.m_252781_(new Quaternionf().rotationZ((float) Math.PI / 4));
            graphics.m_280509_(-13, -3, 13, 3, 0xff480c12);
            graphics.m_280509_(-3, -13, 3, 13, 0xff480c12);
            graphics.m_280509_(-12, -2, 12, 2, 0xffff3338);
            graphics.m_280509_(-2, -12, 2, 12, 0xffff3338);
            pose.m_85849_();
        }
    }

    @ModifyVariable(method = "renderAvatarRow", at = @At(value = "STORE", ordinal = 0), index = 32, require = 1)
    private int minestrike$belowEquipment(int top, GuiGraphics graphics, List<PlayerInfo> players, int x, int y,
            int width, int size, int gap, boolean left, boolean waiting, String team, String side, float scale) {
        return CSClientData.isStart ? top + TeamEquipmentHud.height(size, team, side) : top;
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;m_280056_(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"))
    private int minestrike$bombIcon(GuiGraphics graphics, Font font, String text, int x, int y, int color, boolean shadow) {
        if (BombHud.visible(text, CSClientData.isStart, CSClientData.isWaitingWinner,
                CSClientData.time, CSClientData.bombFuse, CSClientData.bombTotalFuse)) {
            BombHud.draw(graphics, CSClientData.bombFuse, CSClientData.bombTotalFuse, Minecraft.m_91087_().m_91296_());
            return 0;
        }
        return graphics.m_280056_(font, text, x, y, color, shadow);
    }
}
