package dev.minestrike.skins.mixin.fpsmatch.data;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class SavePortPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> targets, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (!target.equals("com.phasetranscrystal.fpsmatch.core.data.save.ISavePort")) return;
        int readers = 0, writers = 0, writes = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call)) continue;
                if (call.name.equals("<init>") && call.desc.equals("(Ljava/io/File;)V")
                        && (call.owner.equals("java/io/FileReader") || call.owner.equals("java/io/FileWriter"))) {
                    method.instructions.insertBefore(call, new FieldInsnNode(Opcodes.GETSTATIC,
                            "java/nio/charset/StandardCharsets", "UTF_8", "Ljava/nio/charset/Charset;"));
                    call.desc = "(Ljava/io/File;Ljava/nio/charset/Charset;)V";
                    method.maxStack++;
                    if (call.owner.endsWith("Reader")) readers++;
                    else writers++;
                } else if (call.owner.equals("java/io/FileWriter") && call.name.equals("write")
                        && call.desc.equals("(Ljava/lang/String;)V")) {
                    method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                    method.instructions.insertBefore(call, new InsnNode(Opcodes.SWAP));
                    method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKEINTERFACE,
                            node.name, "mineStrike$asciiJson", "(Ljava/lang/String;)Ljava/lang/String;", true));
                    method.maxStack++;
                    writes++;
                }
            }
        }
        if (readers != 3 || writers != 2 || writes != 2)
            throw new IllegalStateException("Unexpected FPSMatch JSON I/O sites: " + readers + "/" + writers + "/" + writes);
    }
}
