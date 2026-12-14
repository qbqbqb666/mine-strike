import org.spongepowered.asm.service.*;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.launch.platform.container.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.transformer.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.net.URL;
import java.util.*;

// Same lightweight Mixin test service used by skin-mod; no world is started.
public class BotMixinTest {
    public static final class Service extends MixinServiceAbstract implements IClassProvider,IClassBytecodeProvider,ITransformerProvider,IClassTracker {
        public String getName(){return "Shop verification";}
        public boolean isValid(){return true;}
        public MixinEnvironment.Phase getInitialPhase(){return MixinEnvironment.Phase.DEFAULT;}
        public IClassProvider getClassProvider(){return this;}
        public IClassBytecodeProvider getBytecodeProvider(){return this;}
        public ITransformerProvider getTransformerProvider(){return this;}
        public IClassTracker getClassTracker(){return this;}
        public IMixinAuditTrail getAuditTrail(){return null;}
        public Collection<String> getPlatformAgents(){return List.of();}
        public IContainerHandle getPrimaryContainer(){return new ContainerHandleVirtual("shop-test");}
        public InputStream getResourceAsStream(String name){return getClass().getClassLoader().getResourceAsStream(name);}
        public URL[] getClassPath(){return new URL[0];}
        public Class<?> findClass(String name)throws ClassNotFoundException{return findClass(name,false);}
        public Class<?> findClass(String name,boolean init)throws ClassNotFoundException{return Class.forName(name,init,getClass().getClassLoader());}
        public Class<?> findAgentClass(String name,boolean init)throws ClassNotFoundException{return findClass(name,init);}
        public ClassNode getClassNode(String name)throws ClassNotFoundException,IOException{return getClassNode(name,false);}
        public ClassNode getClassNode(String name,boolean transform,int flags)throws ClassNotFoundException,IOException{return getClassNode(name,transform);}
        public ClassNode getClassNode(String name,boolean transform)throws ClassNotFoundException,IOException{
            try(InputStream in=getResourceAsStream(name.replace('.','/')+".class")){
                if(in==null)throw new ClassNotFoundException(name);
                ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;
            }
        }
        public Collection<ITransformer> getTransformers(){return List.of();}
        public Collection<ITransformer> getDelegatedTransformers(){return List.of();}
        public void addTransformerExclusion(String name){}
        public void registerInvalidClass(String name){}
        public boolean isClassLoaded(String name){return false;}
        public String getClassRestrictions(String name){return "";}
    }
    public static final class Properties implements IGlobalPropertyService {
        private final Map<IPropertyKey,Object> data=new HashMap<>();
        private record Key(String value) implements IPropertyKey {}
        public IPropertyKey resolveKey(String name){return new Key(name);}
        @SuppressWarnings("unchecked") public <T>T getProperty(IPropertyKey key){return (T)data.get(key);}
        public void setProperty(IPropertyKey key,Object value){data.put(key,value);}
        public <T>T getProperty(IPropertyKey key,T fallback){T value=getProperty(key);return value==null?fallback:value;}
        public String getPropertyString(IPropertyKey key,String fallback){Object value=data.get(key);return value==null?fallback:value.toString();}
    }
    private static byte[] resource(String name)throws IOException{
        try(var in=BotMixinTest.class.getClassLoader().getResourceAsStream(name.replace('.','/')+".class")){return in.readAllBytes();}
    }
    private static void uses(String owner, String method, String... required) throws IOException {
        var node = new ClassNode();
        new ClassReader(resource(owner)).accept(node,0);
        var missing = new LinkedHashSet<>(List.of(required));
        for (var m : node.methods) if (m.name.equals(method)) for (var insn : m.instructions)
            if (insn instanceof MethodInsnNode call) missing.remove(call.name);
        if (!missing.isEmpty()) throw new AssertionError(owner+"."+method+" missing "+missing);
    }
    public static void main(String[] args)throws Exception {
        uses("dev.minestrike.bots.PracticeShop","transact","handleButton");
        uses("com.phasetranscrystal.fpsmatch.core.shop.FPSMShop","handleButton","handleButton","syncShopData");
        uses("com.phasetranscrystal.fpsmatch.core.shop.ShopData","handleButton","handleBuy","handleReturn");
        uses("com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot","buy","checkAndHandleExistingItems","addItemToPlayerInventory");
        uses("com.phasetranscrystal.fpsmatch.util.FPSMUtil","addItemToPlayerInventory","sortPlayerInventory");
        uses("dev.minestrike.skins.ShopPurchaseScreen","panelClick","getSlotData","sendToServer");
        uses("com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameHud","onPlayerRender","renderInfoLine","renderItemBar");
        uses("com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameHud","renderInfoLine","renderGunInfo","renderHealthBar");
        System.out.println("PASS: installed CS HUD, purchase/refund, weapon replacement and hotbar sorting call paths");
        ClassNode bot=new ClassNode();new ClassReader(resource("dev.minestrike.bots.TestBot")).accept(bot,0);
        boolean shoot=false,reload=false;
        for(MethodNode method:bot.methods)if(method.name.equals("shootTick"))for(AbstractInsnNode n:method.instructions) {
            if(n instanceof MethodInsnNode call) {
                if(call.owner.contains("PathNavigation"))throw new AssertionError("Shooting must not command navigation");
                if(call.name.equals("setCurrentAmmoCount")||call.name.equals("setDummyAmmoAmount"))throw new AssertionError("Shooting refills ammunition");
                shoot|=call.owner.equals("com/tacz/guns/api/entity/IGunOperator")&&call.name.equals("shoot");
                reload|=call.owner.equals("com/tacz/guns/api/entity/IGunOperator")&&call.name.equals("reload");
            }
        }
        if(!shoot||!reload)throw new AssertionError("Native TaCZ shoot/reload missing");
        System.out.println("PASS: shooting uses native TaCZ reload, has no ammo refill or navigation commands");
        uses("dev.minestrike.bots.PracticeBomb","canPlant","checkCanPlacingBombs","getFixedName");
        MixinBootstrap.init();
        MixinEnvironment.getDefaultEnvironment().setSide(args.length>0?MixinEnvironment.Side.SERVER:MixinEnvironment.Side.CLIENT);
        MixinEnvironment.getDefaultEnvironment().setOption(MixinEnvironment.Option.DEBUG_VERIFY,true);
        Mixins.addConfiguration("minestrike-skins.mixins.json");
        Mixins.addConfiguration("minestrike-bots.mixins.json");
        var constructor=Class.forName("org.spongepowered.asm.mixin.transformer.MixinTransformer").getDeclaredConstructor();constructor.setAccessible(true);
        IMixinTransformer transformer=(IMixinTransformer)constructor.newInstance();
        List<String> targets=new ArrayList<>(List.of("dev.minestrike.skins.AgentPlayers","dev.minestrike.skins.CombatStats",
            "dev.minestrike.skins.MatchLobby","net.minecraft.world.entity.LivingEntity","net.minecraft.server.players.PlayerList",
            "com.tacz.guns.util.EntityUtil","com.tacz.guns.entity.EntityKineticBullet","com.tacz.guns.entity.EntityKineticBullet$EntityResult",
            "com.tacz.guns.util.TacHitResult","com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity"));
        targets.addAll(List.of("dev.minestrike.skins.MineStrikeSkins","dev.minestrike.skins.RoundItems","com.phasetranscrystal.blockoffensive.map.CSGameMap",
            "com.phasetranscrystal.fpsmatch.common.packet.shop.ShopActionC2SPacket","com.phasetranscrystal.fpsmatch.core.shop.slot.ShopSlot","com.phasetranscrystal.fpsmatch.core.shop.FPSMShop",
            "net.minecraft.world.entity.player.Player","com.phasetranscrystal.fpsmatch.core.FPSMCore","com.phasetranscrystal.fpsmatch.core.map.MapTeams","com.phasetranscrystal.fpsmatch.core.map.BaseMap",
            "com.phasetranscrystal.fpsmatch.util.FPSMUtil","com.phasetranscrystal.fpsmatch.common.entity.drop.MatchDropEntity"));
        if(args.length==0)targets.addAll(List.of("com.phasetranscrystal.fpsmatch.common.client.FPSMClient","dev.minestrike.skins.TeamRadarClient",
            "com.phasetranscrystal.fpsmatch.common.packet.FPSMatchGameTypeS2CPacket",
            "com.phasetranscrystal.fpsmatch.common.packet.GameTabStatsS2CPacket",
            "com.phasetranscrystal.fpsmatch.common.packet.shop.ShopMoneyS2CPacket",
            "com.phasetranscrystal.blockoffensive.client.key.OpenShopKey","com.phasetranscrystal.blockoffensive.client.BOClientEvent",
            "com.phasetranscrystal.blockoffensive.client.screen.hud.CSGameOverlay"));
        if(args.length==0)targets.addAll(List.of("dev.minestrike.skins.SkinSelectionFragment","dev.minestrike.skins.PlayerShape",
            "net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer","software.bernie.geckolib.renderer.GeoArmorRenderer"));
        for(String name:targets) {
            byte[] before=resource(name),after=transformer.transformClassBytes(name,name,before);
            if(Arrays.equals(before,after))throw new AssertionError("No Mixin applied: "+name);
            ClassNode node=new ClassNode();new ClassReader(after).accept(node,0);
            int hooks=0;
            for(MethodNode m:node.methods) {
                if(m.name.startsWith("bots$"))hooks++;
                for(AbstractInsnNode n:m.instructions) {
                    if(n instanceof MethodInsnNode call&&(call.owner.startsWith("dev/minestrike/bots/")||call.name.contains("bots$")))hooks++;
                    if(n instanceof FieldInsnNode field&&field.owner.startsWith("dev/minestrike/bots/"))hooks++;
                    if(n instanceof TypeInsnNode type&&type.desc.startsWith("dev/minestrike/bots/"))hooks++;
                }
            }
            if(hooks==0&&!name.endsWith("EntityResult")&&!name.endsWith("TacHitResult"))throw new AssertionError("Bot hook missing: "+name);
            System.out.println("PASS: combined real Mixin transformation "+name);
        }
    }
}
