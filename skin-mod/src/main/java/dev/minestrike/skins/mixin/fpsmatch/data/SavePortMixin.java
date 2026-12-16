package dev.minestrike.skins.mixin.fpsmatch.data;

import com.phasetranscrystal.fpsmatch.core.data.save.ISavePort;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ISavePort.class, remap = false)
public interface SavePortMixin {
    @Unique
    default String mineStrike$asciiJson(String json) {
        StringBuilder out = null;
        int start = 0;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c < 128) continue;
            if (out == null) out = new StringBuilder(json.length());
            out.append(json, start, i).append("\\u");
            for (int shift = 12; shift >= 0; shift -= 4)
                out.append(Character.forDigit((c >> shift) & 15, 16));
            start = i + 1;
        }
        return out == null ? json : out.append(json, start, json.length()).toString();
    }
}
