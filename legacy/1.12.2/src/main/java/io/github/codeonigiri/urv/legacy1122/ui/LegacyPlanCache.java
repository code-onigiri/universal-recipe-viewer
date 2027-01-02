package io.github.codeonigiri.urv.legacy1122.ui;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyClientRuntime;
import io.github.codeonigiri.urv.tree.CraftingTreeNode;
import io.github.codeonigiri.urv.tree.CraftingTreePlan;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

final class LegacyPlanCache {
    private static final Logger LOGGER = LogManager.getLogger("Universal Recipe Viewer");
    private final LegacyClientRuntime runtime;
    private CraftingTreePlanner planner;
    private EntryKey target;
    private long batch;
    private long revision;
    private CraftingTreePlan plan;
    private final List<Row> rows = new ArrayList<>();

    LegacyPlanCache(LegacyClientRuntime runtime) { this.runtime = runtime; }

    CraftingTreePlan get(EntryKey key, long amount) {
        CraftingTreePlanner current = runtime.getPlanner();
        long defaults = runtime.getState().getDefaultRecipeRevision();
        if (current == planner && Objects.equals(key, target) && amount == batch && defaults == revision) return plan;
        planner = current;
        target = key;
        batch = amount;
        revision = defaults;
        plan = null;
        rows.clear();
        if (key != null) {
            try {
                plan = planner.plan(key, amount);
                Deque<Row> pending = new ArrayDeque<>();
                pending.push(new Row(plan.getRoot(), 0));
                while (!pending.isEmpty()) {
                    Row row = pending.pop();
                    rows.add(row);
                    List<CraftingTreeNode> children = row.node.getChildren();
                    for (int i = children.size() - 1; i >= 0; i--) pending.push(new Row(children.get(i), row.depth + 1));
                }
            } catch (RuntimeException failure) {
                LOGGER.warn("Could not plan crafting for {}", key, failure);
                plan = null;
                rows.clear();
            }
        }
        return plan;
    }

    List<Row> rows() { return rows; }

    static final class Row {
        final CraftingTreeNode node;
        final int depth;

        Row(CraftingTreeNode node, int depth) {
            this.node = node;
            this.depth = depth;
        }
    }
}
