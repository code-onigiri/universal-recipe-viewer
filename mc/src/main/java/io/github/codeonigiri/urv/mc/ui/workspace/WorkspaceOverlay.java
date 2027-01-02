package io.github.codeonigiri.urv.mc.ui.workspace;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Hit;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Rect;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;
import io.github.codeonigiri.urv.mc.ui.common.ViewerOverlay;
import io.github.codeonigiri.urv.state.ViewerMode;
import io.github.codeonigiri.urv.state.ViewerState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.BACKDROP;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.SLOT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;

public final class WorkspaceOverlay implements ViewerOverlay {
    private final UrvClientRuntime runtime;
    private final ViewerState state;
    private final FlowchartView flowchart;
    private final RecipeComparisonView comparison;
    private AbstractContainerScreen<?> screen;
    private List<Hit> hits = List.of();
    private boolean picking;
    private EditBox search;
    private Rect searchBounds;
    private List<IndexEntry> results = List.of();
    private CompletableFuture<Void> indexedRebuild;
    private String indexedQuery;
    private String query = "";
    private int page;

    public WorkspaceOverlay(UrvClientRuntime runtime) {
        this.runtime = runtime;
        state = runtime.getState();
        flowchart = new FlowchartView(runtime);
        comparison = new RecipeComparisonView(runtime);
    }

    @Override
    public boolean isVisible(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        return state.getMode() == ViewerMode.WORKSPACE && minecraft.level != null && minecraft.player != null
                && !ViewerBridgeRegistry.isNativeUi();
    }

    @Override
    public void render(AbstractContainerScreen<?> screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.screen != screen) {
            cancelDrag();
            this.screen = screen;
            search = null;
        }
        Minecraft minecraft = Minecraft.getInstance();
        runtime.refresh(minecraft);
        var ui = new OverlayGraphics(graphics, mouseX, mouseY);
        int right = screen.width - 6;
        int bottom = screen.height - 6;
        var body = new Rect(12, 50, right - 18, bottom - 56);
        EntryKey target = target();

        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 450);
            ui.fill(new Rect(0, 0, screen.width, screen.height), BACKDROP);
            ui.panel(new Rect(6, 6, right - 6, bottom - 6));
            ui.tab(new Rect(12, 12, 69, 16), "Flowchart", !state.isWorkspaceComparing(), () -> openTab(false));
            ui.tab(new Rect(84, 12, 90, 16), "Compare (" + state.getComparisonRecipes().size() + ")",
                    state.isWorkspaceComparing(), () -> openTab(true));
            ui.button(new Rect(right - 66, 12, 60, 16), "EMI Mode", false, this::returnToEmi);
            if (target != null) ui.item(12, 30, target);
            ui.text(target == null ? "No target selected" : "Target: " + ui.name(target),
                    target == null ? 12 : 32, 34, right - 129, TEXT);
            ui.button(new Rect(right - 92, 30, 86, 16), picking ? "Back to view" : "Choose entry", picking,
                    () -> { if (picking) closePicker(); else picking = true; });
            if (picking) renderPicker(ui, body);
            else if (state.isWorkspaceComparing()) comparison.render(ui, body, target);
            else flowchart.render(ui, body, target);
            hits = ui.hits;
            ui.tooltip();
        } finally {
            graphics.pose().popPose();
        }
    }

    private EntryKey target() {
        if (state.getPinnedTarget() != null) return state.getPinnedTarget();
        var visit = state.getCurrentVisit();
        return visit == null ? null : visit.getTarget();
    }

    private void renderPicker(OverlayGraphics ui, Rect body) {
        var bounds = new Rect(body.x(), body.y(), body.width(), 16);
        if (search == null || !bounds.equals(searchBounds)) {
            boolean focused = search == null || search.isFocused();
            search = new EditBox(ui.minecraft.font, bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                    Component.literal("Find a production target"));
            search.setHint(Component.literal("Search entries…"));
            search.setMaxLength(256);
            search.setValue(query);
            search.setFocused(focused);
            search.setResponder(value -> {
                query = value;
                page = 0;
            });
            searchBounds = bounds;
        }
        search.render(ui.graphics, ui.mouseX, ui.mouseY, 0);
        var rebuild = runtime.getItemRebuild();
        if (!query.equals(indexedQuery) || rebuild.isDone() && indexedRebuild != rebuild) {
            results = runtime.getSearchIndex().search(query);
            indexedQuery = query;
            if (rebuild.isDone()) indexedRebuild = rebuild;
        }
        int columns = Math.max(1, body.width() / SLOT);
        int rows = Math.max(1, (body.height() - 42) / SLOT);
        int capacity = columns * rows;
        int pages = Math.max(1, (results.size() + capacity - 1) / capacity);
        page = Math.min(page, pages - 1);
        int offset = page * capacity;
        for (int i = 0; i < capacity && offset + i < results.size(); i++) {
            var item = results.get(offset + i);
            int x = body.x() + i % columns * SLOT;
            int y = body.y() + 21 + i / columns * SLOT;
            ui.slot(x, y, item.getKey());
            if (item.getKey().identityKey().equals(target())) ui.fill(new Rect(x + 1, y + SLOT - 2, SLOT - 2, 1), TEXT);
            ui.hits.add(new Hit(new Rect(x, y, SLOT, SLOT), null,
                    () -> selectTarget(item.getKey())));
        }
        if (results.isEmpty()) {
            ui.text(rebuild.isDone() ? "No matching entries." : "Indexing entries…",
                    body.x(), body.y() + 25, body.width(), MUTED);
        }
        int footer = body.y() + body.height() - 16;
        ui.button(new Rect(body.x(), footer, 22, 16), "<", false, page > 0, () -> page--);
        ui.center((page + 1) + " / " + pages, new Rect(body.x() + 24, footer, body.width() - 48, 16), MUTED);
        ui.button(new Rect(body.x() + body.width() - 22, footer, 22, 16), ">", false, page + 1 < pages, () -> page++);
    }

    private void selectTarget(EntryKey key) {
        state.pinTree(key, state.getBatchSize());
        state.pushHistory(key, false);
        closePicker();
    }

    private void openTab(boolean comparing) {
        state.setWorkspaceComparing(comparing);
        closePicker();
    }

    private void closePicker() {
        picking = false;
        search = null;
        hits = List.of();
        flowchart.cancelDrag();
    }

    private void returnToEmi() {
        closePicker();
        state.setMode(ViewerMode.EMI_LIKE);
    }

    @Override
    public boolean mouseClicked(AbstractContainerScreen<?> screen, double x, double y, int button) {
        if (this.screen != screen) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
        if (picking && search != null) {
            search.setFocused(searchBounds.contains(x, y));
            if (search.isFocused()) {
                search.mouseClicked(x, y, button);
                return true;
            }
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.action() != null && hit.box().contains(x, y)) {
                hit.action().run();
                return true;
            }
        }
        if (!picking && !state.isWorkspaceComparing()) flowchart.press(x, y);
        return true;
    }

    @Override
    public boolean mouseDragged(AbstractContainerScreen<?> screen, double x, double y, int button, double dx, double dy) {
        if (this.screen != screen) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !state.isWorkspaceComparing() && !picking) flowchart.drag(dx, dy);
        return true;
    }

    @Override
    public void mouseReleased(AbstractContainerScreen<?> screen, double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (this.screen == screen && !picking && !state.isWorkspaceComparing()) flowchart.release(x, y);
        else flowchart.cancelDrag();
    }

    @Override
    public void cancelDrag() {
        flowchart.cancelDrag();
        if (search != null) search.setFocused(false);
    }

    @Override
    public boolean mouseScrolled(AbstractContainerScreen<?> screen, double x, double y, double delta) {
        if (this.screen != screen) return false;
        if (picking) {
            if (delta > 0) page = Math.max(0, page - 1);
            else if (delta < 0) page++;
        } else if (state.isWorkspaceComparing()) comparison.scroll(x, y, delta);
        else flowchart.scroll(x, y, delta);
        return true;
    }

    @Override
    public boolean keyPressed(AbstractContainerScreen<?> screen, int key, int scanCode, int modifiers) {
        if (this.screen != screen) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (picking) closePicker();
            else returnToEmi();
        } else if (picking && search != null && search.isFocused()) {
            search.keyPressed(key, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public boolean charTyped(AbstractContainerScreen<?> screen, int codePoint, int modifiers) {
        if (this.screen != screen) return false;
        if (picking && search != null && search.isFocused()) {
            if (Character.isBmpCodePoint(codePoint)) search.charTyped((char) codePoint, modifiers);
            else if (Character.isValidCodePoint(codePoint)) search.insertText(new String(Character.toChars(codePoint)));
        }
        return true;
    }
}
