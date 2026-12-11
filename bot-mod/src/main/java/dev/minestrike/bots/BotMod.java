package dev.minestrike.bots;

import net.minecraft.world.entity.*;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod(BotMod.ID)
public final class BotMod {
    public static final String ID="minestrike_bots";
    public static final Logger LOG=LogUtils.getLogger();
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<EntityType<TestBot>> BOT=ENTITIES.register("test_bot",()->
        EntityType.Builder.<TestBot>m_20704_(TestBot::new,MobCategory.CREATURE)
            .m_20699_(.45f,1.6425f).m_20702_(96).m_20717_(2).m_20712_(ID+":test_bot"));
    public BotMod() {
        IEventBus bus=FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(BOT.get(),TestBot.attributes().m_22265_()));
        BotNetwork.register();
    }
}
