package io.github.codeonigiri.urv.mc.ui.workspace;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Rect;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreeNode;
import io.github.codeonigiri.urv.tree.CraftingTreePlan;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.PANEL;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.WHITE;
import static io.github.codeonigiri.urv.mc.ui.workspace.RecipeDetails.LINE;

final class FlowchartView {
    private static final int NODE_WIDTH = 116;
    private static final int NODE_HEIGHT = 34;
    private static final int COLUMN_STEP = 148;
    private static final int ROW_STEP = 46;
    private static final int RAW = 0xFF3B8E5C;
    private static final int CYCLE = 0xFFB83B3B;
    private static final int STONE = 0xFF2B2B2B;
    private static final int CONNECTOR = 0xFFAEAEAE;

    private final UrvClientRuntime runtime;
    private final ViewerState state;
    private CraftingTreePlanner planner;
    private EntryKey target;
    private long batch;
    private long revision;
    private long scopeRevision = -1;
    private CraftingTreePlan plan;
    private final List<Position> nodes = new ArrayList<>();
    private int selected;
    private List<RecipeRecord> alternatives = List.of();

    private Rect canvas;
    private Rect inspector;
    private Rect raw;
    private Rect surplus;
    private boolean pressed;
    private boolean moved;
    private double pressX;
    private double pressY;
    private int inspectorScroll;
    private int rawScroll;
    private int surplusScroll;

    FlowchartView(UrvClientRuntime runtime) {
        this.runtime = runtime;
        state = runtime.getState();
    }

    void render(OverlayGraphics ui, Rect bounds, EntryKey target) {
        updatePlan(target);
        int x = bounds.x();
        int y = bounds.y();
        int width = bounds.width();
        int bottom = y + bounds.height();
        controls(ui, x, y, width);

        int detailsWidth = Math.max(100, Math.min(216, width * 2 / 5));
        int summaryY = bottom - 49;
        canvas = new Rect(x, y + 21, width - detailsWidth - 5, summaryY - y - 26);
        inspector = new Rect(x + width - detailsWidth, canvas.y(), detailsWidth, canvas.height());
        raw = new Rect(x, summaryY, (width - 5) / 2, 49);
        surplus = new Rect(x + raw.width() + 5, summaryY, width - raw.width() - 5, 49);
        renderCanvas(ui);
        renderInspector(ui);
        rawScroll = summary(ui, raw, "Raw ingredients", plan == null ? List.of()
                : RecipeDetails.amounts(ui, plan.getRawIngredients()), rawScroll);
        surplusScroll = summary(ui, surplus, "Surplus outputs", plan == null ? List.of()
                : RecipeDetails.amounts(ui, plan.getSurplusByproducts()), surplusScroll);
    }

    private void controls(OverlayGraphics ui, int x, int y, int width) {
        ui.button(new Rect(x, y, 14, 16), "−", false, batch > 1, () -> state.setBatchSize(batch - 1));
        ui.center("×" + batch, new Rect(x + 14, y, 35, 16), TEXT);
        ui.button(new Rect(x + 49, y, 14, 16), "+", false, batch < Long.MAX_VALUE,
                () -> state.setBatchSize(batch + 1));
        int presetX = x + 66;
        for (long preset : new long[]{1, 16, 64}) {
            ui.button(new Rect(presetX, y, 24, 16), "×" + preset, batch == preset, () -> state.setBatchSize(preset));
            presetX += 25;
        }
        int tools = x + width - 100;
        ui.button(new Rect(tools, y, 14, 16), "−", false, () -> zoomCenter(0.8));
        ui.center(Math.round(state.getFlowchartZoom() * 100) + "%", new Rect(tools + 14, y, 32, 16), MUTED);
        ui.button(new Rect(tools + 46, y, 14, 16), "+", false, () -> zoomCenter(1.25));
        ui.button(new Rect(tools + 62, y, 38, 16), "Reset", false, this::resetCamera);
    }

    void updatePlan(EntryKey nextTarget) {
        boolean targetChanged = !Objects.equals(target, nextTarget);
        var next = runtime.getPlanner();
        long nextBatch = state.getBatchSize();
        long nextRevision = state.getDefaultRecipeRevision();
        long nextScopeRevision = runtime.getWorldScopeRevision();
        boolean scopeChanged = scopeRevision != nextScopeRevision;
        if (!scopeChanged && !targetChanged && planner == next && batch == nextBatch && revision == nextRevision) return;
        var previous = scopeChanged || nodes.isEmpty() ? null : nodes.get(selected).node();
        if (scopeChanged) {
            scopeRevision = nextScopeRevision;
            rawScroll = 0;
            surplusScroll = 0;
        } else if (targetChanged && target != null && nextTarget != null) resetCamera();
        target = nextTarget;
        planner = next;
        batch = nextBatch;
        revision = nextRevision;
        plan = null;
        nodes.clear();
        select(0);
        if (target == null) return;
        try {
            plan = planner.plan(target, batch);
        } catch (ArithmeticException ignored) {
            return;
        }

        var stack = new ArrayList<Position>();
        stack.add(new Position(plan.getRoot(), -1, 0));
        while (!stack.isEmpty()) {
            var position = stack.remove(stack.size() - 1);
            int index = nodes.size();
            nodes.add(position);
            var children = position.node().getChildren();
            for (int i = children.size() - 1; i >= 0; i--) {
                stack.add(new Position(children.get(i), index, position.depth + 1));
            }
        }
        int leaf = 0;
        for (int i = nodes.size() - 1; i >= 0; i--) {
            var point = nodes.get(i);
            if (point.first > point.last) point.first = point.last = leaf++;
            if (point.parent >= 0) {
                var parent = nodes.get(point.parent);
                parent.first = Math.min(parent.first, point.first);
                parent.last = Math.max(parent.last, point.last);
            }
        }
        int keep = 0;
        if (!targetChanged && previous != null) {
            for (int i = 0; i < nodes.size(); i++) {
                if (previous.getTarget().equals(nodes.get(i).node().getTarget())) {
                    keep = i;
                    break;
                }
            }
        }
        select(keep);
    }

    private void select(int index) {
        selected = index;
        inspectorScroll = 0;
        if (nodes.isEmpty()) {
            alternatives = List.of();
            return;
        }
        EntryKey key = nodes.get(index).node().getTarget();
        alternatives = runtime.getRecipeIndex().getRecipesForOutput(key).stream()
                .filter(recipe -> recipe.getRecipeId() != null && recipe.supportsCraftingTree()
                        && !recipe.getInputs().isEmpty()
                        && recipe.getOutputs().stream().anyMatch(output -> output.getAmount() > 0
                                && output.getChance() > 0 && (key.equals(output.identityKey())
                                || key.getCanonicalTagHash() != null && key.baseIdentityKey().equals(output.baseIdentityKey()))))
                .toList();
    }

    private void renderCanvas(OverlayGraphics ui) {
        ui.panel(canvas);
        Rect graph = graphBounds();
        ui.recessed(new Rect(graph.x() - 1, graph.y() - 1, graph.width() + 2, graph.height() + 2), STONE);
        if (plan == null) {
            ui.center(target == null ? "Choose an entry to start." : "Batch is too large to calculate.", graph, WHITE);
            return;
        }
        ui.graphics.enableScissor(graph.x(), graph.y(), graph.x() + graph.width(), graph.y() + graph.height());
        try {
            for (var position : nodes) {
                if (position.parent < 0) continue;
                Rect parent = box(nodes.get(position.parent));
                Rect child = box(position);
                int start = parent.x() + parent.width();
                int end = child.x();
                int middle = (start + end) / 2;
                int py = parent.y() + parent.height() / 2;
                int cy = child.y() + child.height() / 2;
                ui.fill(new Rect(start, py, middle - start + 1, 1), CONNECTOR);
                ui.fill(new Rect(middle, Math.min(py, cy), 1, Math.abs(py - cy) + 1), CONNECTOR);
                ui.fill(new Rect(middle, cy, end - middle, 1), CONNECTOR);
                for (int i = 0; i < 4; i++) {
                    ui.fill(new Rect(start + i, py - i, 1, i * 2 + 1), CONNECTOR);
                }
            }
            for (int i = 0; i < nodes.size(); i++) {
                Position position = nodes.get(i);
                Rect box = box(position);
                if (box.x() + box.width() <= graph.x() || box.y() + box.height() <= graph.y()
                        || box.x() >= graph.x() + graph.width() || box.y() >= graph.y() + graph.height()) continue;
                var node = position.node();
                int surface = node.isCycleDetected() ? CYCLE : node.getRecipe() == null ? RAW : PANEL;
                int text = surface == PANEL ? TEXT : WHITE;
                ui.node(box, surface, i == selected);
                String name = ui.entryLabel(node.getTarget(), node.getNeededAmount());
                double zoom = state.getFlowchartZoom();
                if (zoom >= 0.75) {
                    if (zoom >= 0.85) ui.item(box.x() + 4, box.y() + (box.height() - 16) / 2, node.getTarget());
                    int indent = zoom >= 0.85 ? 24 : 4;
                    int labelWidth = box.width() - indent - 3;
                    ui.text(RecipeDetails.ellipsize(ui, name, labelWidth), box.x() + indent, box.y() + 3, labelWidth, text);
                    ui.text(node.isCycleDetected() ? "Cycle" : node.getRecipe() == null ? "Raw"
                                    : node.getCraftCount() + (node.isProbabilistic() ? " expected" : " crafts"),
                            box.x() + indent, box.y() + 14, box.width() - indent - 3, surface == PANEL ? MUTED : WHITE);
                } else {
                    ui.center(RecipeDetails.ellipsize(ui, name, box.width() - 2), box, text);
                }
                if (graph.contains(ui.mouseX, ui.mouseY) && box.contains(ui.mouseX, ui.mouseY)) {
                    ui.tooltip(List.of(Component.literal(name)));
                }
            }
        } finally {
            ui.graphics.disableScissor();
        }
        ui.text(plan.getTotalCrafts() + " crafts" + (plan.hasCycles() ? "  ·  Cycles detected" : "")
                        + "  ·  Drag to pan / scroll to zoom", canvas.x() + 4,
                canvas.y() + canvas.height() - 12, canvas.width() - 8, MUTED);
    }

    private void renderInspector(OverlayGraphics ui) {
        ui.panel(inspector);
        int x = inspector.x() + 4;
        int width = inspector.width() - 8;
        int y = inspector.y() + 4;
        ui.text("Node inspector", x, y, width, TEXT);
        if (nodes.isEmpty()) {
            ui.text("No plan to inspect.", x, y + LINE, width, MUTED);
            return;
        }
        var node = nodes.get(selected).node();
        RecipeRecord recipe = node.getRecipe();
        var rows = new ArrayList<RecipeDetails.Row>();
        rows.add(new RecipeDetails.Row(ui.entryLabel(node.getTarget(), node.getNeededAmount()), TEXT));
        rows.add(new RecipeDetails.Row("Crafts: " + node.getCraftCount(), TEXT));
        if (node.isProbabilistic()) {
            rows.add(new RecipeDetails.Row("Expected per craft: "
                    + ui.expectedLabel(node.getTarget(), node.getExpectedOutputPerCraft()), MUTED));
        }
        if (node == plan.getRoot()) {
            rows.add(new RecipeDetails.Row("Plan net balance (guaranteed)", TEXT));
            rows.addAll(RecipeDetails.amounts(ui, plan.getNetBalance()));
            if (!plan.getReusedSurplus().isEmpty()) {
                rows.add(new RecipeDetails.Row("Reused surplus", TEXT));
                rows.addAll(RecipeDetails.amounts(ui, plan.getReusedSurplus()));
            }
            if (!plan.getExpectedByproducts().isEmpty()) {
                rows.add(new RecipeDetails.Row("Expected byproducts", TEXT));
                rows.addAll(RecipeDetails.expected(ui, plan.getExpectedByproducts()));
            }
            for (var cycle : plan.getDetectedCycles()) {
                rows.add(new RecipeDetails.Row("Cycle: " + String.join(" → ", cycle.stream().map(ui::name).toList()), MUTED));
            }
        }
        if (recipe != null) {
            RecipeDetails.sections(ui, recipe).forEach(rows::addAll);
            rows.add(new RecipeDetails.Row("Node surplus", TEXT));
            rows.addAll(RecipeDetails.amounts(ui, node.getSurplusOutputs()));
            if (!node.getExpectedByproducts().isEmpty() && node != plan.getRoot()) {
                rows.add(new RecipeDetails.Row("Node expected byproducts", TEXT));
                rows.addAll(RecipeDetails.expected(ui, node.getExpectedByproducts()));
            }
        } else {
            rows.add(new RecipeDetails.Row(node.isCycleDetected() ? "Cyclic dependency" : "Raw ingredient", MUTED));
        }
        String id = recipe == null ? null : recipe.getRecipeId();
        String override = state.getDefaultRecipe(node.getTarget());
        int footer = inspector.y() + inspector.height() - 4;
        if (id != null || !alternatives.isEmpty() || override != null) {
            footer -= 15;
            int part = width / 3;
            ui.button(new Rect(x, footer, part - 2, 15), "Auto", override == null, override != null,
                    () -> state.setDefaultRecipe(node.getTarget(), null));
            ui.button(new Rect(x + part, footer, part - 2, 15), alternatives.size() > 1 ? "Next" : "Set",
                    false, !alternatives.isEmpty(), () -> cycle(node));
            if (id != null) {
                boolean pinned = state.isComparisonRecipePinned(id);
                ui.button(new Rect(x + part * 2, footer, width - part * 2, 15),
                        pinned ? "Unpin" : "Pin", pinned, () -> state.toggleComparisonRecipe(id));
            }
        }
        int visible = Math.max(0, (footer - y - LINE) / LINE);
        inspectorScroll = renderRows(ui, rows, x, y + LINE, width, visible, inspectorScroll);
    }

    private void cycle(CraftingTreeNode node) {
        if (alternatives.isEmpty()) return;
        if (alternatives.size() == 1) {
            state.setDefaultRecipe(node.getTarget(), alternatives.get(0).getRecipeId());
            return;
        }
        int current = alternatives.indexOf(node.getRecipe());
        int next = (current + 1) % alternatives.size();
        state.setDefaultRecipe(node.getTarget(), alternatives.get(next).getRecipeId());
    }

    private static int summary(OverlayGraphics ui, Rect box, String heading, List<RecipeDetails.Row> rows, int scroll) {
        ui.panel(box);
        ui.text(heading + (rows.size() > 2 ? "  ·  Scroll" : ""), box.x() + 4, box.y() + 5, box.width() - 8, TEXT);
        return renderRows(ui, rows, box.x() + 4, box.y() + 19, box.width() - 8, 2, scroll);
    }

    private static int renderRows(OverlayGraphics ui, List<RecipeDetails.Row> rows,
                                  int x, int y, int width, int visible, int scroll) {
        int top = Math.max(0, Math.min(scroll, rows.size() - visible));
        for (int i = 0; i < visible && top + i < rows.size(); i++) {
            rows.get(top + i).render(ui, x, y + i * LINE, width);
        }
        return top;
    }

    private Rect box(Position position) {
        double graphY = (position.first + (position.last - position.first) / 2.0
                - nodes.get(0).last / 2.0) * ROW_STEP - NODE_HEIGHT / 2.0;
        double zoom = state.getFlowchartZoom();
        return new Rect((int) (originX() + state.getFlowchartPanX() + position.depth * COLUMN_STEP * zoom),
                (int) (originY() + state.getFlowchartPanY() + graphY * zoom),
                (int) (NODE_WIDTH * zoom), (int) (NODE_HEIGHT * zoom));
    }

    private double originX() {
        return canvas.x() + 8;
    }

    private Rect graphBounds() {
        return new Rect(canvas.x() + 4, canvas.y() + 4, canvas.width() - 8, canvas.height() - 18);
    }

    private double originY() {
        return canvas.y() + (canvas.height() - 13) / 2.0;
    }

    private void zoomCenter(double factor) {
        zoomAt(factor, canvas.x() + canvas.width() / 2.0, originY());
    }

    private void zoomAt(double factor, double x, double y) {
        double zoom = state.getFlowchartZoom();
        double next = Math.max(0.35, Math.min(2.5, zoom * factor));
        double scale = next / zoom;
        state.setFlowchartPan(x - originX() - (x - originX() - state.getFlowchartPanX()) * scale,
                y - originY() - (y - originY() - state.getFlowchartPanY()) * scale);
        state.setFlowchartZoom(next);
    }

    private void resetCamera() {
        state.setFlowchartZoom(1);
        state.setFlowchartPan(0, 0);
        rawScroll = 0;
        surplusScroll = 0;
    }

    void press(double x, double y) {
        if (canvas == null || !canvas.contains(x, y)) return;
        pressed = true;
        moved = false;
        pressX = x;
        pressY = y;
    }

    void drag(double dx, double dy) {
        if (!pressed || dx == 0 && dy == 0) return;
        moved = true;
        state.setFlowchartPan(state.getFlowchartPanX() + dx, state.getFlowchartPanY() + dy);
    }

    void release(double x, double y) {
        if (pressed && !moved && Math.hypot(x - pressX, y - pressY) < 3
                && graphBounds().contains(x, y)) {
            for (int i = nodes.size() - 1; i >= 0; i--) {
                if (box(nodes.get(i)).contains(x, y)) {
                    select(i);
                    break;
                }
            }
        }
        cancelDrag();
    }

    void cancelDrag() {
        pressed = false;
        moved = false;
    }

    void scroll(double x, double y, double delta) {
        if (canvas == null || delta == 0) return;
        int direction = delta > 0 ? -1 : 1;
        if (canvas.contains(x, y)) zoomAt(delta > 0 ? 1.2 : 1 / 1.2, x, y);
        else if (inspector.contains(x, y)) inspectorScroll = Math.max(0, inspectorScroll + direction);
        else if (raw.contains(x, y)) rawScroll = Math.max(0, rawScroll + direction);
        else if (surplus.contains(x, y)) surplusScroll = Math.max(0, surplusScroll + direction);
    }

    private static final class Position {
        private final CraftingTreeNode node;
        private final int parent;
        private final int depth;
        private int first = Integer.MAX_VALUE;
        private int last = -1;

        private Position(CraftingTreeNode node, int parent, int depth) {
            this.node = node;
            this.parent = parent;
            this.depth = depth;
        }

        CraftingTreeNode node() { return node; }
    }
}
