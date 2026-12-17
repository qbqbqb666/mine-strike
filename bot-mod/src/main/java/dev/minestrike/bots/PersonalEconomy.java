package dev.minestrike.bots;

import com.phasetranscrystal.blockoffensive.item.BOItemRegister;
import static dev.minestrike.bots.PersonalOrders.Kind;

final class PersonalEconomy {
    private final PersonalPlan p;
    long window=-1;
    private boolean sniper;
    PersonalEconomy(PersonalPlan p){this.p=p;}

    boolean automatic(){
        return p.round!=null&&p.active()&&window==p.side.buyUntil;
    }
    boolean needsKit(){
        return p.others.stream().filter(b->b.player.m_150109_().m_18947_(BOItemRegister.BOMB_DISPOSAL_KIT.get())>0).count()
            <(p.others.size()+3)/3;
    }
    int smokePreference(){
        int chance=p.job.role().equals("push")||p.travel.route==DustLane.SHORT||p.travel.route==DustLane.UPPER?35:60;
        for(var mate:p.others){
            var items=mate.player.m_150109_();
            for(int i=0;i<9;i++){
                String id=PersonalAI.itemId(items.m_8020_(i));
                if(id.equals("smokegrenade"))chance-=10;
                if(id.equals("flashbang"))chance+=10;
            }
        }
        return Math.max(15,Math.min(85,chance));
    }
    void budget(long now){
        window=p.side.buyUntil;
        var prices=p.ai.buyCosts();
        int money=p.bot.player.shop.getPlayerShopData(p.bot.player).getMoney();
        boolean full=money>=prices.full();
        String plan=full?"auto":money>=prices.minimum()?"limited":"save";
        boolean awpHero=StarHero.prefersAwp(p.ai.hero());
        boolean avoidsAwp=StarHero.avoidsAwp(p.ai.hero());
        boolean teammateSniper=p.others.stream()
            .anyMatch(b->b.brain.personal!=null&&b.brain.personal.economy.sniper||b.brain.hasSniper());
        boolean normalSniper=full&&!prices.main()&&p.others.size()>=2&&!teammateSniper;
        sniper=prices.sniper()||((awpHero?!prices.main():normalSniper)&&(!avoidsAwp||p.random.nextInt(100)<10));
        if(p.round!=null)p.ai.dust.sniper=sniper;
        int reserve=0;
        if(!full&&p.room.demo!=null&&p.round.number>1)
            reserve=Math.max(0,prices.nextFull()-p.room.demo.nextIncome(p.bot));
        if(sniper&&!prices.main()){
            if(money>=prices.big()||money>=prices.light()&&(awpHero||p.random.nextInt(3)==0))plan="sniper";
            else if(p.room.demo!=null&&prices.big()<=16000){
                reserve=Math.max(money-prices.minimum(),prices.big()-p.room.demo.nextIncome(p.bot));
                plan=reserve<money?"limited":"save";
            }
        }
        if(plan.equals("limited")&&money-reserve<prices.minimum())plan="save";
        if(plan.equals("save"))reserve=money;
        p.ai.personalMessage(Kind.BUDGET,null,plan,reserve,now,window);
    }
}
