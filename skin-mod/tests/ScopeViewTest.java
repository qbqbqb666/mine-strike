import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

public class ScopeViewTest {
    public static void mixins(IMixinTransformer transformer) throws Exception {
        var targets = Map.of(
                "com.tacz.guns.client.resource.index.ClientAttachmentIndex", List.of("getZoom", "getViewsFov"),
                "com.tacz.guns.client.model.functional.AttachmentRender", List.of("renderAttachment"));
        for (var entry : targets.entrySet()) {
            String name = entry.getKey();
            try (var in = ScopeViewTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
                var node = new ClassNode();
                new ClassReader(transformer.transformClassBytes(name, name, in.readAllBytes())).accept(node, 0);
                for (String method : entry.getValue()) {
                    long calls = node.methods.stream().filter(m -> m.name.equals(method))
                            .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                            .filter(i -> i instanceof MethodInsnNode c && c.name.contains("minestrike$ssg")).count();
                    if (calls != 1) throw new AssertionError(name + "." + method + " hooks = " + calls);
                }
            }
        }
        System.out.println("PASS: SSG scope zoom, view FOV and first-person rendering hooks applied exactly once");
    }
}
