package dev.minestrike.skins.mixin.fpsmatch.shop.editor;

import com.phasetranscrystal.fpsmatch.common.client.screen.EditShopSlotMenu;
import dev.minestrike.skins.*;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EditShopSlotMenu.class, remap = false)
public abstract class ShopSlotMenuMixin implements ShopBundles.EditorState {
    @Unique private List<ItemStack> mineStrikeItems;
    @Override public List<ItemStack> mineStrikeItems() { return mineStrikeItems; }
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraftforge/items/ItemStackHandler;Lnet/minecraft/world/inventory/ContainerData;Lcom/phasetranscrystal/fpsmatch/core/shop/slot/ShopSlot;Lnet/minecraft/world/item/ItemStack;I)V", at = @At("TAIL"), remap = false)
    private void rememberSlot(int id, net.minecraft.world.entity.player.Inventory inv, net.minecraftforge.items.ItemStackHandler handler,
                              net.minecraft.world.inventory.ContainerData data, com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot slot,
                              net.minecraft.world.item.ItemStack tool, int index, CallbackInfo ci) {
        EditShopSlotMenu menu = (EditShopSlotMenu) (Object) this;
        mineStrikeItems = ShopBundles.unpack(slot.process());
        ShopBundles.updateEditor(menu);
        if (!inv.f_35978_.m_9236_().f_46443_) ShopExpansion.remember(menu, tool);
    }
    @ModifyConstant(method = "saveData", constant = @Constant(intValue = 5), remap = false)
    private int sixColumns(int original) { return ShopRows.COLUMNS; }
    @Inject(method = "saveData", at = @At("HEAD"), cancellable = true, remap = false)
    private void guardSave(ServerPlayer player, CallbackInfo ci) {
        EditShopSlotMenu menu = (EditShopSlotMenu) (Object) this;
        if (!ShopExpansion.editable(player, menu, menu.getGuiItemStack())) ci.cancel();
    }
}
