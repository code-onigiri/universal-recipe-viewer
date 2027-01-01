package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.index.SearchIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.bridge.jei.JeiBridgeState;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.mc.ui.emi_like.EmiLikeOverlay;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.locale.Language;
import net.minecraft.world.item.crafting.Recipe;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class UrvClientRuntime {
    private static final UrvClientRuntime INSTANCE = new UrvClientRuntime();

    private final SearchIndex searchIndex = new SearchIndex();
    private final ViewerState state = new ViewerState();
    private final EmiLikeOverlay overlay = new EmiLikeOverlay(this);
    private RecipeIndex recipes = new RecipeIndex(List.of());
    private CraftingTreePlanner planner = new CraftingTreePlanner(recipes, state);
    private CompletableFuture<Void> itemRebuild = CompletableFuture.completedFuture(null);
    private ClientLevel world;
    private Language language;
    private boolean advancedItemTooltips;
    private Map<String, Recipe<?>> recipeSnapshot = Map.of();
    private ViewerBridge bridge;
    private long nextRefresh;

    private UrvClientRuntime() {
    }

    public static UrvClientRuntime get() { return INSTANCE; }

    public SearchIndex getSearchIndex() { return searchIndex; }
    public RecipeIndex getRecipeIndex() { return recipes; }
    public CraftingTreePlanner getPlanner() { return planner; }
    public ViewerState getState() { return state; }
    public EmiLikeOverlay getOverlay() { return overlay; }
    public CompletableFuture<Void> getItemRebuild() { return itemRebuild; }

    public void refresh(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) return;
        long time = System.nanoTime();
        boolean newWorld = level != world;
        Language currentLanguage = Language.getInstance();
        boolean currentAdvancedTooltips = minecraft.options.advancedItemTooltips;
        boolean itemMetadataChanged = language != currentLanguage || advancedItemTooltips != currentAdvancedTooltips;
        ViewerBridge currentBridge = JeiBridgeState.getBridge();
        boolean bridgeChanged = bridge != currentBridge;
        if (!newWorld && !itemMetadataChanged && !bridgeChanged && time - nextRefresh < 0) return;
        nextRefresh = time + 1_000_000_000L;
        VanillaRecipeCollector collector = new VanillaRecipeCollector(minecraft);
        Map<String, Recipe<?>> latest = collector.snapshot(level);
        boolean recipesChanged = newWorld || !latest.equals(recipeSnapshot);
        if (recipesChanged || bridgeChanged || itemMetadataChanged && currentBridge != null) {
            List<RecipeRecord> records = new ArrayList<>();
            var vanillaRecords = collector.collectRecipes(level, latest);
            if (currentBridge != null) {
                Map<String, RecipeRecord> vanillaById = new LinkedHashMap<>();
                for (RecipeRecord record : vanillaRecords) vanillaById.put(record.getRecipeId(), record);
                var bridgedIds = new HashSet<String>();
                for (RecipeRecord record : currentBridge.getRecipes()) {
                    String id = record.getRecipeId();
                    RecipeRecord vanilla = id == null ? null : vanillaById.get(id);
                    if (vanilla != null) record = mergeRecipeOutputs(record, vanilla);
                    records.add(record);
                    if (id != null && !record.getOutputs().isEmpty()) bridgedIds.add(id);
                }
                vanillaRecords.removeIf(record -> bridgedIds.contains(record.getRecipeId()));
            }
            records.addAll(vanillaRecords);
            recipes = new RecipeIndex(records);
            planner = new CraftingTreePlanner(recipes, state);
            recipeSnapshot = latest;
        }
        if (recipesChanged || itemMetadataChanged || bridgeChanged) {
            Map<EntryKey, IndexEntry> items = new LinkedHashMap<>();
            for (IndexEntry item : collector.collectItems()) items.put(item.getKey().identityKey(), item);
            if (currentBridge != null) {
                for (IndexEntry item : currentBridge.getItems()) {
                    items.merge(item.getKey().identityKey(), item, UrvClientRuntime::mergeIndexEntries);
                }
            }
            itemRebuild = searchIndex.rebuildAsync(items.values());
            language = currentLanguage;
            advancedItemTooltips = currentAdvancedTooltips;
        }
        world = level;
        bridge = currentBridge;
    }

    private static RecipeRecord mergeRecipeOutputs(RecipeRecord jei, RecipeRecord vanilla) {
        var outputs = new ArrayList<>(jei.getOutputs());
        var existing = new HashSet<EntryKey>();
        for (EntryKey output : outputs) existing.add(output.identityKey());
        for (EntryKey output : vanilla.getOutputs()) {
            if (existing.add(output.identityKey())) outputs.add(output);
        }
        if (outputs.size() == jei.getOutputs().size()) return jei;
        return new RecipeRecord(jei.getRecipeId(), jei.getCategoryId(), jei.getInputs(), outputs,
                jei.getCatalysts(), jei.getSource(), jei.getLayout(), jei.getTransferKey());
    }

    private static IndexEntry mergeIndexEntries(IndexEntry vanilla, IndexEntry jei) {
        var aliases = new ArrayList<>(vanilla.getAliases());
        aliases.addAll(jei.getAliases());
        return new IndexEntry(jei.getKey(), jei.getDisplayName(), jei.getModId(), jei.getModName(),
                jei.getTags(), jei.getTooltipLines(), aliases);
    }
}
