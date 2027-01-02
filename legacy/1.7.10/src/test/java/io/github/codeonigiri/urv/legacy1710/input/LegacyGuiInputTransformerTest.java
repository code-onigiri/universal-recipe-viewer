package io.github.codeonigiri.urv.legacy1710.input;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyGuiInputTransformerTest {
    @Test
    void redirectsOnlyTheActualGuiScreenInputDispatch() throws Exception {
        String name = "net.minecraft.client.gui.GuiScreen";
        byte[] bytes;
        try (InputStream resource = getClass().getResourceAsStream("/net/minecraft/client/gui/GuiScreen.class")) {
            assertNotNull(resource);
            bytes = new ClassReader(resource).b;
        }
        LegacyGuiInputTransformer transformer = new LegacyGuiInputTransformer();
        assertNull(transformer.transform(name, name, null));
        assertSame(bytes, transformer.transform(name, "other.GuiScreen", bytes));
        List<String> methods = new ArrayList<>();
        new ClassReader(transformer.transform(name, name, bytes)).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature,
                                             String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM5) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String target, String descriptor,
                                                boolean itf) {
                        if (owner.endsWith("/LegacyClientEvents")) {
                            assertEquals("handleInput", name);
                            assertEquals(Opcodes.INVOKESTATIC, opcode);
                            assertEquals("(Lnet/minecraft/client/gui/GuiScreen;)V", descriptor);
                            methods.add(target);
                        }
                    }
                };
            }
        }, 0);
        assertEquals(Arrays.asList("mouseInput", "keyboardInput"), methods);
    }
}
