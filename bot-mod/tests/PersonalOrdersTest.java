package dev.minestrike.bots;

import java.util.*;
import com.phasetranscrystal.blockoffensive.map.shop.ItemType;
import dev.minestrike.bots.PersonalShop.Offer;
import static dev.minestrike.bots.PersonalOrders.*;

public final class PersonalOrdersTest {
    public static void main(String[] args){
        UUID seat=UUID.randomUUID();var sent=new java.util.ArrayList<Report>();var box=new PersonalOrders("room","ct",seat,sent::add);
        var order=new Order(3,Goal.DEFUSE,"S",Pace.NORMAL,170);
        var accept=new Message("room","ct",seat,"a",1,100,Kind.ASSIGN,3,order,"",0);
        assert box.receive(accept,10);
        assert !box.receive(accept,11);
        for(var invalid:new Message[]{
            new Message("other","ct",seat,"a2",1,100,Kind.INTEL,0,null,"G",0),
            new Message("room","t",seat,"a2",1,100,Kind.INTEL,0,null,"G",0),
            new Message("room","ct",UUID.randomUUID(),"a2",1,100,Kind.INTEL,0,null,"G",0),
            new Message("room","ct",seat,"a2",90,100,Kind.INTEL,0,null,"G",0),
            new Message("room","ct",seat,"a2",1,9,Kind.INTEL,0,null,"G",0)
        })assert !box.receive(invalid,10);
        assert box.receive(new Message("room","ct",seat,"sight",4,90,Kind.INTEL,0,null,"E",0),10);
        assert !box.receive(new Message("room","ct",seat,"old",1,150,Kind.INTEL,0,null,"S",0),90);
        assert box.intelAt==4&&box.intelNode.equals("E");
        assert box.receive(new Message("room","ct",seat,"cancel",11,200,Kind.CANCEL,4,null,"",0),11);
        assert !box.receive(accept,12)&&box.order==null;
        box.finish(12,"complete","late receipt");
        assert sent.equals(box.since(0));
        assert box.since(0).size()==2&&box.since(1).get(0).kind().equals("cancelled");
        assert commit(55,50,100)&&!commit(49,50,100)&&!commit(100,50,100)&&!commit(Long.MAX_VALUE,50,100);
        var guard=new Order(5,Goal.GUARD,"D6000",Pace.NORMAL,200);
        assert box.receive(new Message("room","ct",seat,"watch",13,35,Kind.ASSIGN,5,guard,"",0),13);
        assert !box.receive(new Message("room","ct",seat,"oldhelp",15,45,Kind.ASSIST,3,null,"D6010",0),15);
        assert box.receive(new Message("room","ct",seat,"help",15,45,Kind.ASSIST,5,null,"D6010",0),15);
        assert box.order==guard&&box.version==5&&box.assistUntil==45;
        assert box.receive(new Message("room","ct",seat,"stop",17,31,Kind.CANCEL,6,null,"",0),17);
        assert box.assistUntil<17;
        for(boolean ct:List.of(false,true)){
            var rng=new Random(20261213);
            var first=new Offer(ItemType.RIFLE,1,3000,ct?"mcs2:cs_m4a1s":"mcs2:cs_ak","rifle");
            var choices=List.of(first,new Offer(ItemType.RIFLE,0,1800,"alt1","rifle"),
                new Offer(ItemType.RIFLE,2,3000,"alt2","rifle"));
            int[] counts=new int[3];
            for(int i=0;i<10000;i++)counts[PersonalShop.choose(choices,ct,rng).index()]++;
            assert counts[1]>6700&&counts[1]<7300&&counts[0]>1200&&counts[2]>1200;
            assert PersonalShop.choose(List.of(choices.get(0)),ct,rng)==first;
            System.out.println("PASS rifle preference "+first.id()+" samples "+Arrays.toString(counts));
        }
        System.out.println("PASS: local help keeps the guard order and expires on reassignment");
        System.out.println("PASS: phase2 message isolation, stale/duplicate/cancel, single terminal report and C4 deadlines");
    }
}
