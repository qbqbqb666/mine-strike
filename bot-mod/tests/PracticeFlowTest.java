package dev.minestrike.bots;

import com.phasetranscrystal.fpsmatch.common.client.data.FPSMClientGlobalData;
import dev.minestrike.skins.ExpandedShopClient;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.util.List;
import java.util.UUID;

public class PracticeFlowTest {
    public static void main(String[] args) {
        assert TestSessions.sameItemRoom("room-a","room-a");
        assert !TestSessions.sameItemRoom("room-a","room-b");
        assert !TestSessions.sameItemRoom("room-a","");
        assert !TestSessions.sameItemRoom("","room-a");
        assert TestSessions.sameItemRoom("","");
        System.out.println("PASS: item handoff within room and isolation from lobby and other rooms");

        UUID human = UUID.randomUUID(), bot = UUID.randomUUID();
        var members = List.of(new BotNetwork.Member(human,"测试玩家","ct",1),
                new BotNetwork.Member(bot,"T BOT","t",.45f));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            BotNetwork.Roster.encode(new BotNetwork.Roster(members),buffer);
            assert BotNetwork.Roster.decode(buffer).members().equals(members);
            assert buffer.readableBytes()==0;
        } finally { buffer.release(); }
        System.out.println("PASS: practice roster wire round trip preserves team, entity identity and health");

        BotClient.active=true;
        BotClient.game=new FPSMClientGlobalData();
        BotClient.roster(new BotNetwork.Roster(members));
        assert BotClient.game.getPlayerTeam(bot).orElseThrow().equals("t");
        assert BotClient.game.getPlayerTabData(bot).orElseThrow().isLivingNoOnlineCheck();
        BotClient.roster(new BotNetwork.Roster(List.of(new BotNetwork.Member(human,"测试玩家","t",1))));
        assert BotClient.game.getPlayerTeam(human).orElseThrow().equals("t");
        assert BotClient.game.getPlayerTabData(bot).isEmpty();
        System.out.println("PASS: native HUD roster reflects team change and removes cleared or dead bots");

        int before=ExpandedShopClient.count(0);
        ExpandedShopClient.practice("ct");
        assert ExpandedShopClient.practiceTeam.equals("ct") && ExpandedShopClient.rows()==0;
        ExpandedShopClient.practice("t");
        assert ExpandedShopClient.practiceTeam.equals("t");
        ExpandedShopClient.practice("");
        assert ExpandedShopClient.practiceTeam.isEmpty() && ExpandedShopClient.count(0)==before;
        System.out.println("PASS: team changes preserve original expanded-shop layout for exit");
    }
}
