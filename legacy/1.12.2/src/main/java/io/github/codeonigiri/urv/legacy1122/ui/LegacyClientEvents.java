package io.github.codeonigiri.urv.legacy1122.ui;

import io.github.codeonigiri.urv.legacy1122.platform.LegacyClientRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.HashSet;
import java.util.Set;

public final class LegacyClientEvents {
    private final LegacyClientRuntime runtime = LegacyClientRuntime.get();
    private final LegacyUrvOverlay overlay = new LegacyUrvOverlay(runtime);
    private final Set<Integer> capturedButtons = new HashSet<>();
    private GuiContainer capturedScreen;

    private LegacyClientEvents() {
    }

    public static void initialize() {
        LegacyClientRuntime.initialize();
        MinecraftForge.EVENT_BUS.register(new LegacyClientEvents());
    }

    public static void postInitialize() {
        LegacyClientRuntime.get().invalidateIndex();
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.getGui() instanceof GuiContainer) overlay.reset((GuiContainer) event.getGui());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (active(event.getGui())) overlay.draw((GuiContainer) event.getGui(), event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        GuiScreen gui = event.getGui();
        if (gui != capturedScreen) {
            capturedButtons.clear();
            capturedScreen = gui instanceof GuiContainer ? (GuiContainer) gui : null;
        }
        int button = Mouse.getEventButton();
        int wheel = Mouse.getEventDWheel();
        if (button >= 0 && !Mouse.getEventButtonState() && capturedButtons.remove(button)) {
            event.setCanceled(true);
            return;
        }
        if (!active(gui)) return;
        GuiContainer screen = (GuiContainer) gui;
        Minecraft minecraft = Minecraft.getMinecraft();
        int x = Mouse.getEventX() * screen.width / minecraft.displayWidth;
        int y = screen.height - Mouse.getEventY() * screen.height / minecraft.displayHeight - 1;
        if (button >= 0 && Mouse.getEventButtonState() && overlay.click(screen, x, y, button)) {
            capturedButtons.add(button);
            event.setCanceled(true);
        } else if (wheel != 0 && overlay.scroll(screen, x, y, wheel)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onKeyboard(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!(event.getGui() instanceof GuiContainer)) return;
        GuiContainer screen = (GuiContainer) event.getGui();
        int key = Keyboard.getEventKey();
        char typed = Keyboard.getEventCharacter();
        if (!Keyboard.getEventKeyState() && !(key == 0 && typed >= ' ')) return;
        boolean repeat = Keyboard.isRepeatEvent();
        if (!repeat && runtime.toggleNativeViewer(key)) {
            overlay.reset(screen);
            event.setCanceled(true);
            return;
        }
        if (!active(screen)) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        int x = Mouse.getX() * screen.width / minecraft.displayWidth;
        int y = screen.height - Mouse.getY() * screen.height / minecraft.displayHeight - 1;
        if (overlay.key(screen, x, y, key, typed, repeat)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.getWorld().isRemote) runtime.invalidateIndex();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld().isRemote) {
            runtime.onWorldUnload();
            overlay.reset(null);
        }
    }

    private boolean active(GuiScreen screen) {
        return screen instanceof GuiContainer && Minecraft.getMinecraft().player != null && !runtime.isNativeViewerActive();
    }
}
