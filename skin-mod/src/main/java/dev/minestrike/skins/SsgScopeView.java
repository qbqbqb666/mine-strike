package dev.minestrike.skins;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class SsgScopeView {
    private static final ResourceLocation SSG = new ResourceLocation("daffas_arsenal", "ssg69");
    private static final ResourceLocation SCOPE = new ResourceLocation("daffas_arsenal", "scope_ssg69");
    private static final ResourceLocation AWP_SCOPE = new ResourceLocation("mcs2", "awp_scope");

    private static final float SCOPE_COVERAGE = 0.93f;
    private static boolean inScope;

    private SsgScopeView() {}

    public static void beginFrame(float aiming, float refit) {
        inScope = aiming * (1.0f - refit) >= SCOPE_COVERAGE;
    }

    public static boolean isSsg(ItemStack stack) {
        return stack.m_41720_() instanceof IGun gun && SSG.equals(gun.getGunId(stack));
    }

    public static ClientAttachmentIndex reference(ClientAttachmentIndex source) {
        var player = Minecraft.m_91087_().f_91074_;
        if (player == null || !isSsg(player.m_21205_())) return null;
        if (TimelessAPI.getClientAttachmentIndex(SCOPE).orElse(null) != source) return null;
        return TimelessAPI.getClientAttachmentIndex(AWP_SCOPE).filter(index -> index != source).orElse(null);
    }

    public static ResourceLocation model(ResourceLocation id) {
        if (!inScope || !SCOPE.equals(id)) return id;
        var mc = Minecraft.m_91087_();
        var player = mc.f_91074_;
        if (player == null || !isSsg(player.m_21205_()) || !mc.f_91066_.m_92176_().m_90612_()) return id;
        return TimelessAPI.getClientAttachmentIndex(AWP_SCOPE).isPresent() ? AWP_SCOPE : id;
    }
}
