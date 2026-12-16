package dev.minestrike.skins;

import com.phasetranscrystal.blockoffensive.map.CSGameMap;
import com.phasetranscrystal.fpsmatch.common.entity.drop.DropType;
import com.phasetranscrystal.fpsmatch.core.FPSMCore;
import com.tacz.guns.api.item.IGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

@Mod.EventBusSubscriber(modid = MineStrikeSkins.ID)
public record TeamEquipment(String side, Map<UUID,Loadout> players, int ctBonus, int tBonus) {
    public TeamEquipment(String side, Map<UUID,Loadout> players) { this(side,players,0,0); }
    public static final TeamEquipment EMPTY = new TeamEquipment("", Map.of());
    private static final Map<ServerPlayer,TeamEquipment> sent = new WeakHashMap<>();

    public record Loadout(ResourceLocation gun, List<ResourceLocation> items) {
        public Loadout {
            if (items.size() > 4) throw new IllegalArgumentException("Too many utility icons");
            items = List.copyOf(items);
        }
    }

    public TeamEquipment {
        if (players.size() > 255 || !(side.equals("ct") || side.equals("t") || side.isEmpty() && players.isEmpty()))
            throw new IllegalArgumentException("Invalid team equipment");
        players = Map.copyOf(players);
    }

    public Loadout visible(UUID id, String viewer, String row) {
        return side.equals(viewer) && side.equals(row) ? players.get(id) : null;
    }

    static Loadout read(ServerPlayer player) {
        var inventory = player.m_150109_();
        ResourceLocation primary = null, secondary = null;
        var items = new ArrayList<ResourceLocation>(4);
        for (int i = 0; i < inventory.m_6643_(); i++) {
            var stack = inventory.m_8020_(i);
            if (stack.m_41619_()) continue;
            if (stack.m_41720_() instanceof IGun gun) {
                if (primary == null && DropType.MAIN_WEAPON.itemMatch().test(stack)) primary = gun.getGunId(stack);
                else if (secondary == null && DropType.SECONDARY_WEAPON.itemMatch().test(stack)) secondary = gun.getGunId(stack);
            } else if (items.size() < 4 && DropType.THROW.itemMatch().test(stack)) {
                var item = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
                if (item != null) for (int n = 0; n < stack.m_41613_() && items.size() < 4; n++) items.add(item);
            }
        }
        return new Loadout(primary != null ? primary : secondary, items);
    }

    private static TeamEquipment capture(CSGameMap map, String side) {
        var team = side.equals("ct") ? map.getCTTeam() : map.getTTeam();
        var result = new HashMap<UUID,Loadout>();
        for (var data : team.getPlayersData()) {
            if (!data.isLivingNoOnlineCheck()) continue;
            UUID id = data.getOwner();
            FPSMCore.getInstance().getPlayerByUUID(id).ifPresent(player -> result.put(id, read(player)));
        }
        return new TeamEquipment(side, result, map.getNextRoundMinMoney(map.getCTTeam()), map.getNextRoundMinMoney(map.getTTeam()));
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !FPSMCore.initialized() || event.getServer().m_129921_() % 4 != 0) return;
        var frames = new IdentityHashMap<CSGameMap,Map<String,TeamEquipment>>();
        for (var player : event.getServer().m_6846_().m_11314_()) {
            var map = MineStrikeSkins.map(player);
            String side = map != null && map.isStart ? MatchDamage.team(map, player.m_20148_()) : "";
            var state = side.isEmpty() ? EMPTY : frames.computeIfAbsent(map, k -> new HashMap<>())
                    .computeIfAbsent(side, key -> capture(map, key));
            var previous = state == EMPTY ? sent.remove(player) : sent.put(player, state);
            if (state.equals(previous) || state == EMPTY && previous == null) continue;
            MatchFeedback.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
        }
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) { sent.clear(); }

    public static void encode(TeamEquipment state, FriendlyByteBuf buf) {
        buf.m_130072_(state.side, 2);
        buf.writeByte(state.players.size());
        state.players.forEach((id, equipment) -> {
            buf.m_130077_(id);
            buf.writeBoolean(equipment.gun != null);
            if (equipment.gun != null) buf.m_130085_(equipment.gun);
            buf.writeByte(equipment.items.size());
            equipment.items.forEach(buf::m_130085_);
        });
        buf.writeInt(state.ctBonus); buf.writeInt(state.tBonus);
    }

    public static TeamEquipment decode(FriendlyByteBuf buf) {
        String side = buf.m_130136_(2);
        var rows = new HashMap<UUID,Loadout>();
        for (int count = buf.readUnsignedByte(); count > 0; count--) {
            UUID id = buf.m_130259_();
            var gun = buf.readBoolean() ? buf.m_130281_() : null;
            int size = buf.readUnsignedByte();
            if (size > 4) throw new IllegalArgumentException("Too many utility icons");
            var items = new ArrayList<ResourceLocation>(size);
            for (int n = 0; n < size; n++) items.add(buf.m_130281_());
            if (rows.put(id, new Loadout(gun, items)) != null) throw new IllegalArgumentException("Duplicate player");
        }
        return new TeamEquipment(side, rows, buf.readInt(), buf.readInt());
    }
}
