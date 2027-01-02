package io.github.codeonigiri.urv.legacy1710.ui;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import io.github.codeonigiri.urv.legacy1710.bridge.nei.LegacyNeiBridgeState;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyClientRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.HashSet;
import java.util.Set;

public final class LegacyClientEvents {
    private static final LegacyClientEvents INSTANCE = new LegacyClientEvents();
    private final LegacyClientRuntime runtime = LegacyClientRuntime.get();
    private final LegacyUrvOverlay overlay = new LegacyUrvOverlay(runtime);
    private final Set<Integer> capturedButtons = new HashSet<>();
    private GuiContainer capturedScreen;

    private LegacyClientEvents() {
    }

    public static void initialize() {
        LegacyClientRuntime.initialize();
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    public static void postInitialize() {
        LegacyClientRuntime.get().invalidateIndex();
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiContainer) overlay.reset((GuiContainer) event.gui);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (active(event.gui)) overlay.draw((GuiContainer) event.gui, event.mouseX, event.mouseY);
    }

    public static void mouseInput(GuiScreen gui) {
        if (!INSTANCE.onMouse(gui)) gui.handleMouseInput();
    }

    private boolean onMouse(GuiScreen gui) {
        if (gui != capturedScreen) {
            capturedButtons.clear();
            capturedScreen = gui instanceof GuiContainer ? (GuiContainer) gui : null;
        }
        int button = Mouse.getEventButton();
        int wheel = Mouse.getEventDWheel();
        if (button >= 0 && !Mouse.getEventButtonState() && capturedButtons.remove(button)) {
            return true;
        }
        if (!active(gui)) return false;
        GuiContainer screen = (GuiContainer) gui;
        Minecraft minecraft = Minecraft.getMinecraft();
        int x = Mouse.getEventX() * screen.width / minecraft.displayWidth;
        int y = screen.height - Mouse.getEventY() * screen.height / minecraft.displayHeight - 1;
        if (button >= 0 && Mouse.getEventButtonState() && overlay.click(screen, x, y, button)) {
            capturedButtons.add(button);
            return true;
        }
        return wheel != 0 && overlay.scroll(screen, x, y, wheel);
    }

    public static void keyboardInput(GuiScreen gui) {
        if (!INSTANCE.onKeyboard(gui)) gui.handleKeyboardInput();
    }

    private boolean onKeyboard(GuiScreen gui) {
        if (!(gui instanceof GuiContainer)) return false;
        GuiContainer screen = (GuiContainer) gui;
        int key = Keyboard.getEventKey();
        char typed = Keyboard.getEventCharacter();
        if (!Keyboard.getEventKeyState() && !(key == 0 && typed >= ' ')) return false;
        boolean repeat = Keyboard.isRepeatEvent();
        if (!repeat && runtime.toggleNativeViewer(key)) {
            overlay.reset(screen);
            return true;
        }
        if (!active(screen)) return false;
        Minecraft minecraft = Minecraft.getMinecraft();
        int x = Mouse.getX() * screen.width / minecraft.displayWidth;
        int y = screen.height - Mouse.getY() * screen.height / minecraft.displayHeight - 1;
        return overlay.key(screen, x, y, key, typed, repeat);
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.world.isRemote) runtime.invalidateIndex();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) {
            runtime.onWorldUnload();
            overlay.reset(null);
        }
    }

    private boolean active(GuiScreen screen) {
        return screen instanceof GuiContainer && Minecraft.getMinecraft().thePlayer != null
                && !runtime.isNativeViewerActive() && !LegacyNeiBridgeState.getScreenBridge().isNativeScreen(screen);
    }
}
