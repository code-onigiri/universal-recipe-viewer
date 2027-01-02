package io.github.codeonigiri.urv.legacy1710.input;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public final class LegacyGuiInputTransformer implements IClassTransformer {
    private static final String GUI = "net/minecraft/client/gui/GuiScreen";
    private static final String DISPATCH = "io/github/codeonigiri/urv/legacy1710/ui/LegacyClientEvents";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !GUI.replace('/', '.').equals(transformedName)) return bytes;
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        // Forge 1.7.10 has no cancellable keyboard/mouse GUI events.
        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, desc, sig, exceptions);
                if (!"()V".equals(desc) || !("handleInput".equals(name) || "func_146269_k".equals(name))) {
                    return delegate;
                }
                return new MethodVisitor(Opcodes.ASM5, delegate) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean itf) {
                        if (opcode == Opcodes.INVOKEVIRTUAL && GUI.equals(owner) && "()V".equals(descriptor)) {
                            String hook = null;
                            if ("handleMouseInput".equals(method) || "func_146274_d".equals(method)) hook = "mouseInput";
                            if ("handleKeyboardInput".equals(method) || "func_146282_l".equals(method)) hook = "keyboardInput";
                            if (hook != null) {
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, DISPATCH, hook, "(L" + GUI + ";)V", false);
                                return;
                            }
                        }
                        super.visitMethodInsn(opcode, owner, method, descriptor, itf);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }
}
