package dev.minestrike.bots;

import com.sonicether.soundphysics.SoundPhysicsMod;
import dev.minestrike.skins.AudioConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class BotHearing {
    static double steps(){
        if(!AudioConfig.SPEC.isLoaded())return 32;
        return AudioConfig.ENABLED.get()&&AudioConfig.ATTENUATION.get()?AudioConfig.STEP_RANGE.get():16;
    }
    static double stepVolume(net.minecraft.world.entity.LivingEntity source,Vec3 origin){
        var pos=BlockPos.m_274446_(origin.m_82520_(0,-.2,0));
        var world=source.m_9236_();
        float volume=world.m_8055_(pos).getSoundType(world,pos,source).m_56773_();
        boolean practice=source instanceof TestBot bot ? bot.player!=null&&!bot.player.official()
                : source instanceof net.minecraft.server.level.ServerPlayer p&&TestSessions.active(p);
        return volume*(practice?.15:com.phasetranscrystal.blockoffensive.BOConfig.common.enemyStepVolume.get());
    }
    static double gain(BotEvents.Sound kind,double distance,double range,double volume,double occlusion){
        if(range<=0||distance>=range||volume<=0)return 0;
        double fraction=1-distance/range;
        if(kind==BotEvents.Sound.RELOAD)return Math.pow(volume*fraction,2)*Math.exp(-occlusion);
        if((kind==BotEvents.Sound.FIRE||kind==BotEvents.Sound.DECOY)&&AudioConfig.SPEC.isLoaded()){
            if(AudioConfig.ENABLED.get()){
                volume*=AudioConfig.GUN_VOLUME.get();
                if(AudioConfig.ATTENUATION.get())fraction=Math.pow(fraction,AudioConfig.GUN_EXPONENT.get());
                else fraction*=fraction;
            }else fraction*=fraction;
        }
        if((kind==BotEvents.Sound.STEP||kind==BotEvents.Sound.RUN)&&AudioConfig.SPEC.isLoaded()&&AudioConfig.ENABLED.get())
            volume*=AudioConfig.STEP_VOLUME.get();
        if(kind==BotEvents.Sound.IMPACT)fraction*=Math.max(0,1-distance/30);
        return Math.min(1,volume)*fraction*Math.exp(-occlusion);
    }
    static double obstruction(TestBot bot,Vec3 source) {
        Vec3 eye=bot.m_146892_();
        if(DustWatch.clear(bot,eye,source)||!net.minecraftforge.fml.ModList.get().isLoaded("sound_physics_remastered"))return 0;
        var config=SoundPhysicsMod.CONFIG;
        if(config==null||!config.enabled.get())return 0;
        var world=bot.m_9236_();
        var ray=source.m_82546_(eye);
        int samples=(int)Math.ceil(ray.m_82553_()*2);
        double amount=0;
        BlockPos last=null;
        int blocks=0;
        for(int i=1;i<samples;i++){
            BlockPos pos=BlockPos.m_274446_(eye.m_82549_(ray.m_82490_((double)i/samples)));
            if(pos.equals(last))continue;
            last=pos;
            var state=world.m_8055_(pos);
            var shape=state.m_60812_(world,pos);
            if(shape.m_83281_() || shape.m_83220_(eye,source,pos)==null)continue;
            double weight=SoundPhysicsMod.OCCLUSION_CONFIG.getBlockDefinitionValue(state);
            if(!state.m_60838_(world,pos))weight*=config.nonFullBlockOcclusionFactor.get();
            amount+=weight;
            if(++blocks>=config.maxOcclusionRays.get()||amount>=config.maxOcclusion.get())break;
        }
        return Math.min(amount,config.maxOcclusion.get())*config.blockAbsorption.get()*3;
    }
    private BotHearing(){}
}
