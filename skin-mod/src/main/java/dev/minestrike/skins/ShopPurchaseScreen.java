package dev.minestrike.skins;

import com.phasetranscrystal.blockoffensive.client.data.CSClientData;
import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import com.phasetranscrystal.fpsmatch.common.client.FPSMClient;
import com.phasetranscrystal.fpsmatch.common.packet.register.NetworkPacketRegister;
import com.phasetranscrystal.fpsmatch.common.packet.shop.ShopActionC2SPacket;
import com.phasetranscrystal.fpsmatch.core.shop.ShopAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public final class ShopPurchaseScreen extends ShopPanelScreen {
    private static final int CELL=172,ROW=98;
    private static final int REFUND_SIZE=23,REFUND_Y=6,REFUND_X=CELL-10-REFUND_SIZE-REFUND_Y;
    private static final String[] REFUND_ARROW={
        ".....##........",
        "....##.........",
        "...##..........",
        "..#########....",
        ".############..",
        "..##.......###.",
        "...##.......##.",
        "....##......###",
        ".....##.....###",
        "............###",
        "............##.",
        "...........###.",
        "....#########..",
        "....#######...."
    };

    private static boolean overRefund(double dx,double dy) {
        return dx>=REFUND_X-2&&dx<REFUND_X+REFUND_SIZE+2&&dy>=REFUND_Y-2&&dy<REFUND_Y+REFUND_SIZE+2;
    }
    private static void refundArrow(GuiGraphics g,int x,int y,boolean hover) {
        int right=x+REFUND_SIZE,bottom=y+REFUND_SIZE;
        g.m_280509_(x+1,y+2,right+1,bottom+2,0x65000000);
        g.m_280509_(x,y,right,bottom,hover?0xFF34765B:0xFF214B3E);
        g.m_280509_(x,y,right,y+1,hover?0xFFA8EDC9:0xFF5D9F81);
        g.m_280509_(x,y+1,x+1,bottom,0xFF437962);
        int color=hover?0xFFFFFFFF:0xFFC6F9DD;
        for(int i=0;i<REFUND_ARROW.length;i++) {
            String line=REFUND_ARROW[i];
            for(int start=line.indexOf('#');start>=0;) {
                int end=line.indexOf('.',start);
                if(end<0) end=line.length();
                g.m_280509_(x+4+start,y+4+i,x+4+end,y+5+i,color);
                start=line.indexOf('#',end);
            }
        }
    }

    public ShopPurchaseScreen() { super("购买装备",1080,190+ROW*Math.max(1,ExpandedShopClient.rows())); }
    @Override protected void m_7856_() {
        super.m_7856_();ct=FPSMClient.getGlobalData().equalsTeam("ct");
        m_142416_(ShopVisuals.button(left+panelWidth-136,top+24,110,30,"返回游戏",ct,b->m_7379_()));
    }
    @Override public void m_86600_() {
        if(ExpandedShopClient.practiceTeam.isEmpty()&&CSClientData.isStart&&!CSClientData.canOpenShop) m_7379_();
    }
    @Override protected void drawPanel(GuiGraphics g,int mx,int my,float tick) {
        ShopVisuals.panel(g,left,top,panelWidth,panelHeight,ct);
        ShopVisuals.heading(g,(ct?"CT / 反恐精英":"T / 恐怖分子")+"  ·  装备补给",left+24,top+24,ShopVisuals.accent(ct));
        int money=CSClientData.getMoney();
        boolean match=ExpandedShopClient.practiceTeam.isEmpty();
        ShopVisuals.text(g,match?"可用资金 $ "+money:"免费购买",left+24,top+46,ShopVisuals.TEXT);
        ShopVisuals.text(g,match?"购买时间 "+CSClientData.shopCloseTime+" 秒":"购买时间不限",left+260,top+46,ShopVisuals.MUTED);
        for(int col=0;col<6;col++) {
            int x=left+24+col*CELL;
            ShopVisuals.heading(g,ShopVisuals.NAMES[col],x+8,top+84,ShopVisuals.accent(ct));
            if(ExpandedShopClient.count(col)==0) ShopVisuals.text(g,"暂无商品",x+8,top+146,ShopVisuals.MUTED);
            for(int row=0;row<ExpandedShopClient.count(col);row++) {
                int y=top+106+row*ROW;
                var slot=FPSMClient.getGlobalData().getSlotData(ItemType.values()[col].name(),row);
                var item=slot.itemStack();boolean hover=mx>=x&&mx<x+CELL-10&&my>=y&&my<y+ROW-8;
                boolean shortFunds=match&&!item.m_41619_()&&money<slot.cost();
                boolean buy=!item.m_41619_()&&!slot.isLocked()&&money>=slot.cost();
                boolean refundable=ExpandedShopClient.canRefund(col,row,slot.canReturn());
                boolean refundHover=refundable&&overRefund(mx-x,my-y);
                ShopVisuals.card(g,x,y,CELL-10,ROW-8,ct,hover&&buy&&!refundHover);
                ShopVisuals.icon(g,item,x+8,y+17,CELL-26,45);
                int bundleCount = ExpandedShopClient.bundleCount(col,row);
                if(bundleCount > 1) ShopVisuals.text(g,"×"+bundleCount,x+CELL-35,y+56,ShopVisuals.accent(ct));
                if(shortFunds||refundable) {
                    g.m_280168_().m_85836_();
                    g.m_280168_().m_252880_(0,0,380);
                }
                if(shortFunds) g.m_280509_(x,y,x+CELL-10,y+ROW-8,0x9C06080B);
                if(slot.boughtCount()>0) g.m_280509_(x+3,y+3,x+CELL-13,y+4,ShopVisuals.accent(ct));
                int muted=shortFunds?0xFF808285:ShopVisuals.MUTED;
                ShopVisuals.fitText(g,item.m_41619_()?"未配置商品":item.m_41611_().getString(),x+8,y+7,refundable?REFUND_X-12:CELL-26,buy?ShopVisuals.TEXT:muted);
                ShopVisuals.text(g,"$ "+slot.cost(),x+8,y+73,buy?ShopVisuals.accent(ct):muted);
                if(refundable) refundArrow(g,x+REFUND_X,y+REFUND_Y,refundHover);
                else if(slot.isLocked()) ShopVisuals.text(g,"已购买",x+CELL-62,y+73,ShopVisuals.MUTED);
                if(shortFunds||refundable) g.m_280168_().m_85849_();
            }
        }

    }
    @Override protected boolean panelClick(double x,double y,int button) {
        if(button!=0||x<left+24||y<top+106)return false;
        int col=(int)(x-left-24)/CELL,row=(int)(y-top-106)/ROW;
        if(col<0||col>=6||row<0||row>=ExpandedShopClient.count(col)||x>=left+24+(col+1)*CELL-10||y>=top+106+(row+1)*ROW-8)return false;
        var slot=FPSMClient.getGlobalData().getSlotData(ItemType.values()[col].name(),row);
        boolean refund=ExpandedShopClient.canRefund(col,row,slot.canReturn())&&overRefund(x-left-24-col*CELL,y-top-106-row*ROW);
        if(!refund&&(slot.itemStack().m_41619_()||slot.isLocked()||CSClientData.getMoney()<slot.cost()))return true;
        NetworkPacketRegister.getChannelFromCache(ShopActionC2SPacket.class).sendToServer(new ShopActionC2SPacket(
                FPSMClient.getGlobalData().getCurrentMap(),ItemType.values()[col],row,refund?ShopAction.RETURN:ShopAction.BUY));
        Minecraft.m_91087_().m_91106_().m_120367_(SimpleSoundInstance.m_263171_(SoundEvents.f_12490_,1));return true;
    }
}
