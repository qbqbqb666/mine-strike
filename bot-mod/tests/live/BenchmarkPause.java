package bench.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=IntegratedServer.class,remap=false)
abstract class BenchmarkPause {
    @Redirect(method="m_5705_",at=@At(value="INVOKE",target="Lnet/minecraft/client/Minecraft;m_91104_()Z"))
    private boolean keepBenchmarkRunning(Minecraft client) { return false; }
}
