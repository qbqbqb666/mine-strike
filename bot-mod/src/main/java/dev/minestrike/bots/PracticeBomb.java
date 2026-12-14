package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.entity.CompositionC4Entity;
import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import com.phasetranscrystal.fpsmatch.core.data.AreaData;
import com.phasetranscrystal.fpsmatch.core.entity.BlastBombEntity;
import com.phasetranscrystal.fpsmatch.core.map.*;
import com.phasetranscrystal.fpsmatch.util.FPSMUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Only the room objective uses this unregistered map. The native device owns its fuse and defuse progress. */
final class PracticeBomb extends BaseMap implements BlastModeMap<PracticeBomb> {
    private static final Map<String,PracticeBomb> rooms=new HashMap<>();
    private static final AreaData SITE=new AreaData(new BlockPos(104,17,65),new BlockPos(107,20,68));
    private static final AreaData WEST=new AreaData(new BlockPos(94,17,65),new BlockPos(97,20,68));
    private final String epoch;
    private boolean issued;
    boolean defused;
    private List<AreaData> fullAreas;
    boolean onMap(){return fullAreas!=null;}
    void useMap(BotPlayer p){
        if(p.official())issued=true;
        if(fullAreas==null)fullAreas=List.copyOf(p.room.map().getBombAreaData());
    }
    CompositionC4Entity device;
    private PracticeBomb(ServerPlayer p,String epoch) {
        super(p.m_284548_(),"dust2-practice",SITE);this.epoch=epoch;
    }
    static PracticeBomb current(String epoch){return rooms.get(epoch);}
    private String plantedSite="S";
    boolean issued(){return issued;}
    String plantedNode(){return plantedSite;}
    static PracticeBomb current(BotPlayer p){return rooms.get(p.room.epoch());}
    static PracticeBomb room(BotPlayer p) {
        return rooms.computeIfAbsent(p.room.epoch(),e->new PracticeBomb(p,e));
    }
    static boolean isBomb(ItemStack s) { return s.m_150930_(BOItemRegister.C4.get()); }
    void issue(BotPlayer p) {
        if(!"t".equals(p.body.team())||issued)throw new IllegalStateException("仅 T 可领包，每个测试回合一个包");
        ItemStack item=BOItemRegister.C4.get().m_7968_();
        item.m_41784_().m_128359_("MineStrikePracticeBomb",epoch);
        if(!p.m_150109_().m_36054_(item))throw new IllegalStateException("背包已满");
        issued=true;FPSMUtil.sortPlayerInventory(p);
    }
    boolean canPlant(BotPlayer p) {
        ItemStack held=p.m_21205_();
        if(p.official()){
            var map=p.room.map();
            var team=map.getTTeam();
            return device==null&&team.hasPlayer(p.m_20148_())&&isBomb(held)&&p.body.m_20096_()
                &&map.checkPlayerIsInBombArea(p)&&map.checkCanPlacingBombs(team.getFixedName());
        }
        return issued && device==null && p.body.team().equals("t") && isBomb(held)
            && held.m_41783_()!=null && epoch.equals(held.m_41783_().m_128461_("MineStrikePracticeBomb"))
            && p.body.m_20096_() && checkPlayerIsInBombArea(p);
    }
    float damage(Vec3 pos,float exposure){
        double diameter=device.getExplosionRadius()*2.0;
        double distance=pos.m_82554_(device.m_20182_());
        if(distance>=diameter)return 0;
        double impact=(1-distance/diameter)*exposure;
        return (int)((impact*impact+impact)*3.5*diameter+1);
    }
    float damage(TestBot bot){
        return damage(bot.m_20182_(),Explosion.m_46064_(device.m_20182_(),bot));
    }
    private void settleBlast(){
        Vec3 at=device.m_20182_();
        double size=device.getExplosionRadius()*2.0;
        var level=device.m_9236_();
        for(var b:level.m_6443_(TestBot.class,device.m_20191_().m_82400_(size),
                bot->bot.m_6084_()&&bot.player!=null&&epoch.equals(bot.player.room.epoch()))){
            float loss=damage(b);
            if(loss<=0)continue;
            float before=b.m_21223_();
            b.m_6469_(b.m_269291_().m_269093_(null),loss);
            BotMod.LOG.info("[bot-blast] {} distance={} hp={} -> {}",b.m_19879_(),at.m_82554_(b.m_20182_()),before,b.m_21223_());
        }
    }
    void plant(BotPlayer p) {
        if(!canPlant(p))throw new IllegalStateException("安装条件失效");
        plantedSite=fullAreas==null?(WEST.isPlayerInArea(p)?"W":"S"):DustMap.get().cell(p.m_20182_());
        if(p.official()){
            ItemStack item=p.m_21205_();
            p.m_21008_(net.minecraft.world.InteractionHand.MAIN_HAND,item.m_41720_().m_5922_(item,p.m_9236_(),p));
            return;
        }
        var planted=new CompositionC4Entity(p.m_9236_(),p.m_20185_(),p.m_20186_()+.25,p.m_20189_(),p,this) {
            @Override public void m_8119_() {
                if(!isDeleting() && getFuse()<=1) {
                    if(onMap()&&!defused)settleBlast();
                    m_146870_();return;
                }
                super.m_8119_();
                if(getState().name().equals("DEFUSED"))PracticeBomb.this.defused=true;
            }
        };
        try {
            TestSessions.markOwned(planted,p);
            if(!p.m_9236_().m_7967_(planted))throw new IllegalStateException("测试包生成失败");
        } catch(RuntimeException ex) { device=null;throw ex; }
        p.m_21205_().m_41774_(1);
    }
    void defuse(BotPlayer p) {
        if(!p.body.team().equals("ct")||device==null||device.isDeleting()||device.getDemolisher()!=null
            ||!device.checkDemolisher(p))throw new IllegalStateException("需要 CT 靠近空闲的已安装测试包");
        device.setDemolisher(p);
        if(device.getDemolisher()!=p)throw new IllegalStateException("拆除未开始");
    }
    static void dropCarried(ServerPlayer p) {
        var state=TestSessions.get(p);
        if(state==null||!rooms.containsKey(state.epoch()))return;
        for(int i=0;i<p.m_150109_().m_6643_();i++) {
            ItemStack s=p.m_150109_().m_8020_(i);
            if(isBomb(s)) { FPSMUtil.playerDropMatchItem(p,s);p.m_150109_().m_6836_(i,ItemStack.f_41583_); }
        }
    }
    static void observe(TeamDispatch.Room room,CompositionC4Entity device){
        var r=current(room.epoch);
        if(r==null)return;
        r.device=device;
        if(device!=null)r.plantedSite=room.location(device.m_20182_());
    }
    static void close(String epoch) {
        var r=rooms.remove(epoch);
        if(r!=null&&r.device!=null&&!epoch.startsWith("official:"))r.device.m_146870_();
    }
    @Override public void setBombEntity(BlastBombEntity value) {
        if(value==null&&device!=null&&device.getState().name().equals("DEFUSED"))defused=true;
        device=(CompositionC4Entity)value;
        if(value==null)issued=false;
    }
    @Override public PracticeBomb getMap(){return this;}
    @Override public BlastBombState blastState(){return device==null?BlastBombState.NONE:device.getState();}
    @Override public boolean checkPlayerIsInBombArea(Player p){return fullAreas==null?SITE.isPlayerInArea(p)||WEST.isPlayerInArea(p):fullAreas.stream().anyMatch(a->a.isPlayerInArea(p));}
    @Override public List<AreaData> getBombAreaData(){return fullAreas==null?List.of(SITE,WEST):fullAreas;}
    @Override public boolean checkCanPlacingBombs(String team){return "t".equals(team);}
    @Override public String getGameType(){return "practice";}
    @Override public boolean victoryGoal(){return false;}
    @Override public void syncToClient(){}
    @Override public void startGame(){}
    @Override public void resetGame(){}
    @Override public void victory(){}
    @Override public void addBombArea(AreaData area){throw new UnsupportedOperationException();}
    @Override public void setBlastTeam(BaseTeam team){throw new UnsupportedOperationException();}
}
