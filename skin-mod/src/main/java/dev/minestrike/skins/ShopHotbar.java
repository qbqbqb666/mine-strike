package dev.minestrike.skins;

import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.common.entity.drop.DropType;
import com.tacz.guns.api.item.IGun;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

@Mod.EventBusSubscriber(modid=MineStrikeSkins.ID)
public final class ShopHotbar {
    static final String KEY = "MineStrikeShopLabel";
    public enum Label {
        DEFAULT("默认"), PRIMARY("主武器"), SECONDARY("副武器"), MELEE("近战武器"), THROW("投掷物"),
        C4("C4"), OTHER("其他"), STORED("不占快捷栏");
        final String title;
        Label(String title) { this.title = title; }
    }
    private static final Set<String> PISTOLS = Set.of("mcs2:cs_usp","mcs2:cs_glock","tacz:p320","ronmc:57usg",
            "suffuse:tec9","mcs2:cs_deagle","suffuse:python");
    static Label override(ItemStack item) {
        var tag = item.m_41783_();
        if (tag != null && tag.m_128441_(KEY)) {
            String value = tag.m_128461_(KEY);
            for (Label label : Label.values()) if (label.name().equals(value)) return label;
        }
        return Label.DEFAULT;
    }
    static void configure(ItemStack item, Label label) {
        if (label == Label.DEFAULT) {
            if (item.m_41783_() != null) item.m_41783_().m_128473_(KEY);
        } else item.m_41784_().m_128359_(KEY, label.name());
    }
    static boolean fixed(ItemStack item) {
        return item.m_150930_(BOItemRegister.C4.get()) || item.m_150930_(BOItemRegister.BOMB_DISPOSAL_KIT.get())
                || item.m_41720_() instanceof ArmorItem;
    }
    static Label defaultLabel(ItemStack item) {
        if (item.m_41619_()) return Label.DEFAULT;
        if (item.m_150930_(BOItemRegister.C4.get())) return Label.C4;
        if (item.m_150930_(BOItemRegister.BOMB_DISPOSAL_KIT.get()) || item.m_41720_() instanceof ArmorItem) return Label.STORED;
        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(item.m_41720_()));
        if (id.equals("lrtactical:melee")) return Label.MELEE;
        if (id.startsWith("csgrenades:") || DropType.THROW.itemMatch().test(item)) return Label.THROW;
        if (id.equals("superbwarfare:taser")) return Label.OTHER;
        if (id.equals("superbwarfare:rpg") || id.equals("superbwarfare:bocek") || id.equals("superbwarfare:container")) return Label.PRIMARY;
        if (item.m_41720_() instanceof IGun gun)
            return PISTOLS.contains(gun.getGunId(item).toString()) || DropType.SECONDARY_WEAPON.itemMatch().test(item)
                    ? Label.SECONDARY : Label.PRIMARY;
        if (DropType.MAIN_WEAPON.itemMatch().test(item)) return Label.PRIMARY;
        if (DropType.SECONDARY_WEAPON.itemMatch().test(item)) return Label.SECONDARY;
        if (DropType.THIRD_WEAPON.itemMatch().test(item)) return Label.MELEE;
        return Label.OTHER;
    }
    static Label classify(ItemStack item) {
        if (item.m_41619_() || fixed(item)) return defaultLabel(item);
        if (ShopBundles.extra(item)) return Label.OTHER;
        Label label = override(item);
        return label == Label.DEFAULT ? defaultLabel(item) : label;
    }

    public static int[] plan(Label[] labels) {
        return plan(labels,new int[36]);
    }
    private static int[] plan(Label[] labels,int[] order) {
        int[] slots = new int[36];
        Arrays.fill(slots, -1);
        List<Integer> grenades = new ArrayList<>(), others = new ArrayList<>(), stored = new ArrayList<>();
        for (int i=0; i<labels.length; i++) {
            Label label=labels[i];
            if (label == Label.DEFAULT) continue;
            int target = switch (label) {
                case PRIMARY -> 0;
                case SECONDARY -> 1;
                case MELEE -> 2;
                case C4 -> 4;
                default -> -1;
            };
            if (target >= 0 && slots[target] < 0) slots[target] = i;
            else if (label == Label.THROW) grenades.add(i);
            else if (label == Label.STORED) stored.add(i);
            else others.add(i);
        }
        grenades.sort(Comparator.comparingInt(i->order[i]));
        others.sort(Comparator.comparingInt(i->order[i]));
        grenades.addAll(others);
        int next=3;
        for (int i : grenades) {
            while (next<36 && slots[next]>=0) next++;
            if (next==36) next=0;
            while (slots[next]>=0) next++;
            slots[next++]=i;
        }
        next=35;
        Collections.reverse(stored);
        for (int i : stored) {
            while (slots[next]>=0) next--;
            slots[next--]=i;
        }
        return slots;
    }
    private static final Map<ServerPlayer,ItemStack[]> last = new WeakHashMap<>();
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.m_5833_() || p instanceof net.minecraftforge.common.util.FakePlayer) return;
        if (MineStrikeSkins.locked(p)) refresh(p);
    }
    public static void refresh(ServerPlayer player) {
        if (player.f_36096_ != player.f_36095_ || player.m_5833_()) return;
        var inv=player.m_150109_();
        var previous=last.computeIfAbsent(player,k->new ItemStack[36]);
        boolean changed=false;
        for (int i=0;i<36;i++) if (previous[i]!=inv.m_8020_(i) || previous[i]!=ItemStack.f_41583_ && previous[i].m_41619_()) {changed=true;break;}
        if (!changed) return;
        var labels=new Label[36];
        var current=new ItemStack[36];
        int[] order=new int[36];
        boolean[] matched=new boolean[36];
        for (int i=0;i<36;i++) {
            var item=current[i]=inv.m_8020_(i);
            labels[i]=classify(item);
            if (item.m_41619_()) continue;
            order[i]=36+i;
            for (int j=0;j<36;j++) {
                if (matched[j] || previous[j]==null || !ItemStack.m_150942_(item,previous[j])) continue;
                matched[j]=true;
                order[i]=j;
                break;
            }
        }
        int[] layout=plan(labels,order);
        int held=inv.f_35977_, selected=held;
        boolean moved=false;
        for (int i=0;i<36;i++) {
            int from=layout[i];
            ItemStack stack=from<0?ItemStack.f_41583_:current[from];
            if (from==held && i<9) selected=i;
            if (stack==inv.m_8020_(i)) continue;
            inv.m_6836_(i,stack);
            moved=true;
        }
        for (int i=0;i<36;i++) previous[i]=inv.m_8020_(i);
        if (!moved) return;
        if (selected!=held) {
            inv.f_35977_=selected;
            player.f_8906_.m_9829_(new ClientboundSetCarriedItemPacket(selected));
        }
        inv.m_6596_();
        player.f_36095_.m_38946_();
    }
    private ShopHotbar() {}
}
