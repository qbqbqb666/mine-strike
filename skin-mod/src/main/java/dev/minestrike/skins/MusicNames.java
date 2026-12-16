package dev.minestrike.skins;

import com.google.gson.JsonObject;

public final class MusicNames {
    private MusicNames() {}

    public static String displayName(JsonObject sound, String fallback) {
        if (sound != null && sound.has("music_name") && sound.get("music_name").isJsonPrimitive()) {
            String name = sound.get("music_name").getAsString();
            if (name != null && !name.isEmpty()) return name;
        }
        return fallback;
    }
}
