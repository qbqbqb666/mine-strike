package dev.minestrike.bots;

import dev.minestrike.skins.PlayerVolumes;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

public final class BotHits {
    public record Contact(Entity target,int region) {}
    public static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    public static int region(Entity entity) { var c=CONTACT.get();return c!=null&&c.target()==entity?c.region():-1; }
    public static PlayerVolumes.Hit clip(TestBot bot,Vec3 from,Vec3 to) {
        return PlayerVolumes.clip(PlayerVolumes.model(bot.m_20182_(),Math.toRadians(bot.f_20883_),
            Math.toRadians(bot.m_6080_()),Math.toRadians(bot.m_146909_()),bot.m_6047_(),false,
            bot.f_267362_.m_267756_(),bot.f_267362_.m_267731_(),true),from,to);
    }
    private BotHits() {}
}
