package dev.minestrike.skins;

import net.minecraft.network.FriendlyByteBuf;
import java.util.*;

public record RadarFrame(Map<UUID,Integer> colors, Map<UUID,Player> players, UUID carrier, List<Mark> marks) {
    public static final RadarFrame EMPTY = new RadarFrame(Map.of(), Map.of(), null, List.of());
    public record Player(float x, float y, float z, float yaw) {}
    public enum Kind { DROPPED, PLANTED, DEATH, SPOTTED, LAST_SEEN }
    public record Mark(Kind kind, float x, float z, int tint) {}

    public RadarFrame {
        colors = Map.copyOf(colors);
        players = Map.copyOf(players);
        marks = List.copyOf(marks);
        if (colors.size() > 5 || !colors.keySet().containsAll(players.keySet()) ||
                carrier != null && !players.containsKey(carrier) || marks.size() > 16)
            throw new IllegalArgumentException("Invalid radar roster");
    }

    public static void encode(RadarFrame frame, FriendlyByteBuf b) {
        b.writeByte(frame.colors.size());
        frame.colors.forEach((id, color) -> {
            b.m_130077_(id);
            b.writeInt(color);
            var p = frame.players.get(id);
            b.writeBoolean(p != null);
            if (p != null) b.writeFloat(p.x).writeFloat(p.y).writeFloat(p.z).writeFloat(p.yaw);
        });
        b.writeBoolean(frame.carrier != null);
        if (frame.carrier != null) b.m_130077_(frame.carrier);
        b.writeByte(frame.marks.size());
        for (var m : frame.marks) b.writeByte(m.kind.ordinal()).writeFloat(m.x).writeFloat(m.z).writeInt(m.tint);
    }

    public static RadarFrame decode(FriendlyByteBuf b) {
        var colors = new LinkedHashMap<UUID,Integer>();
        var players = new HashMap<UUID,Player>();
        int count = b.readUnsignedByte();
        if (count > 5) throw new IllegalArgumentException("Invalid radar size");
        for (int i = 0; i < count; i++) {
            UUID id = b.m_130259_();
            colors.put(id, b.readInt());
            if (b.readBoolean()) players.put(id, new Player(b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()));
        }
        UUID carrier = b.readBoolean() ? b.m_130259_() : null;
        var marks = new ArrayList<Mark>();
        for (int i = b.readUnsignedByte(); i > 0; i--) {
            marks.add(new Mark(Kind.values()[b.readUnsignedByte()], b.readFloat(), b.readFloat(), b.readInt()));
        }
        return new RadarFrame(colors, players, carrier, marks);
    }
}
