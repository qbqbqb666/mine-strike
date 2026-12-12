package dev.minestrike.bots;

import java.util.UUID;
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
        System.out.println("PASS: phase2 message isolation, stale/duplicate/cancel, single terminal report and C4 deadlines");
    }
}
