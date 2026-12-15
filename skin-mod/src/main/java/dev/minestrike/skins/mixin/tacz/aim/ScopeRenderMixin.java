package dev.minestrike.skins.mixin.tacz.aim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.model.functional.AttachmentRender;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import dev.minestrike.skins.SsgScopeView;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AttachmentRender.class, remap = false)
public abstract class ScopeRenderMixin {
    @Redirect(method = "renderAttachment", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/TimelessAPI;getClientAttachmentIndex(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;"))
    private static Optional<ClientAttachmentIndex> minestrike$ssgModel(ResourceLocation id, ItemStack attachment,
            ItemStack gun, PoseStack pose, ItemDisplayContext context, int light, int overlay) {
        if (context.m_269069_() && SsgScopeView.isSsg(gun)) id = SsgScopeView.model(id);
        return TimelessAPI.getClientAttachmentIndex(id);
    }
}
