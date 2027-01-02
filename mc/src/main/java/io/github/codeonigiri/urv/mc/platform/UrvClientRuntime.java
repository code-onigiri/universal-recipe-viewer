package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.dedup.CategoryNormalizer;
import io.github.codeonigiri.urv.dedup.RecipeDeduplicator;
import io.github.codeonigiri.urv.dedup.SandboxedRecipeSource;
import io.github.codeonigiri.urv.dedup.SourcePriority;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.index.SearchIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.exporter.UrvPluginManager;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;
import io.github.codeonigiri.urv.mc.ui.common.ViewerOverlay;
import io.github.codeonigiri.urv.mc.ui.emi_like.EmiLikeOverlay;
import io.github.codeonigiri.urv.mc.ui.workspace.WorkspaceOverlay;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import io.github.codeonigiri.urv.state.ViewerMode;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.locale.Language;
import net.minecraft.world.item.crafting.Recipe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class UrvClientRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger(UrvClientRuntime.class);
    private static final SourcePriority PRIORITY = SourcePriority.DEFAULT;
    private static final UrvClientRuntime INSTANCE = new UrvClientRuntime();

    private final SearchIndex searchIndex = new SearchIndex();
    private final RecipeDeduplicator deduplicator = new RecipeDeduplicator(PRIORITY);
    private final ViewerState state = new ViewerState();
    private final ViewerOverlay emiLikeOverlay = new EmiLikeOverlay(this);
    private final ViewerOverlay workspaceOverlay = new WorkspaceOverlay(this);
    private ViewerOverlay activeOverlay = emiLikeOverlay;
    private RecipeIndex recipes = new RecipeIndex(List.of());
    private CraftingTreePlanner planner = new CraftingTreePlanner(recipes, state, PRIORITY);
    private CompletableFuture<Void> itemRebuild = CompletableFuture.completedFuture(null);
    private ClientLevel world;
    private Language language;
    private boolean advancedItemTooltips;
    private Map<String, Recipe<?>> recipeSnapshot = Map.of();
    private Map<RecipeRecord.Source, ViewerBridge> bridges = Map.of();
    private Map<RecipeRecord.Source, Object> bridgeVersions = Map.of();
    private PluginData pluginData;
    private WorldPersistence persistence;
    private long nextRefresh;

    private UrvClientRuntime() {
    }

    public static UrvClientRuntime get() { return INSTANCE; }

    public SearchIndex getSearchIndex() { return searchIndex; }
    public RecipeIndex getRecipeIndex() { return recipes; }
    public CraftingTreePlanner getPlanner() { return planner; }
    public ViewerState getState() { return state; }
    public ViewerOverlay getOverlay() {
        ViewerOverlay selected = state.getMode() == ViewerMode.WORKSPACE ? workspaceOverlay : emiLikeOverlay;
        if (selected != activeOverlay) {
            activeOverlay.cancelDrag();
            activeOverlay = selected;
        }
        return activeOverlay;
    }
    public CompletableFuture<Void> getItemRebuild() { return itemRebuild; }
    public PluginData getPluginData() { return UrvPluginManager.getPluginData(); }

    public long getWorldScopeRevision() { return persistence == null ? 0 : persistence.scopeRevision(); }

    public void updatePersistence(Minecraft minecraft) {
        if (persistence == null) persistence = new WorldPersistence(minecraft.gameDirectory.toPath(), state);
        persistence.update(WorldPersistence.scopeKey(minecraft));
    }

    public void flushPersistence() {
        if (persistence != null) persistence.flush();
    }

    public CategoryDefinition getCategory(String id) {
        String canonical = CategoryNormalizer.normalize(id);
        for (CategoryDefinition category : getPluginData().getCategories()) {
            if (canonical.equals(CategoryNormalizer.normalize(category.getId()))) return category;
        }
        return null;
    }

    public void refresh(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) return;
        long time = System.nanoTime();
        boolean newWorld = level != world;
        Language currentLanguage = Language.getInstance();
        boolean currentAdvancedTooltips = minecraft.options.advancedItemTooltips;
        boolean itemMetadataChanged = language != currentLanguage || advancedItemTooltips != currentAdvancedTooltips;
        var currentBridges = ViewerBridgeRegistry.active();
        boolean bridgeChanged = bridges != currentBridges;
        if (!newWorld && !itemMetadataChanged && !bridgeChanged && time - nextRefresh < 0) return;
        nextRefresh = time + 1_000_000_000L;
        var versions = new LinkedHashMap<RecipeRecord.Source, Object>();
        currentBridges.forEach((source, bridge) -> versions.put(source, bridge.contentVersion()));
        bridgeChanged |= !versions.equals(bridgeVersions);
        VanillaRecipeCollector collector = new VanillaRecipeCollector(minecraft);
        Map<String, Recipe<?>> latest = collector.snapshot(level);
        PluginData currentPlugins = getPluginData();
        boolean pluginsChanged = pluginData != currentPlugins;
        pluginData = currentPlugins;
        boolean recipesChanged = newWorld || !latest.equals(recipeSnapshot) || pluginsChanged;
        if (recipesChanged || bridgeChanged || itemMetadataChanged && !currentBridges.isEmpty()) {
            List<RecipeRecord> records = new ArrayList<>(currentPlugins.getRecipes());
            records.addAll(collectRecipes("Vanilla", () -> collector.collectRecipes(level, latest)));
            currentBridges.forEach((source, bridge) -> records.addAll(collectRecipes(source.name(), bridge)));
            recipes = new RecipeIndex(deduplicator.deduplicate(records),
                    new VanillaLazyRecipeResolver(level, level.registryAccess(), latest.values()));
            planner = new CraftingTreePlanner(recipes, state, PRIORITY);
            recipeSnapshot = latest;
        }
        if (recipesChanged || itemMetadataChanged || bridgeChanged) {
            Map<EntryKey, IndexEntry> items = new LinkedHashMap<>();
            for (IndexEntry item : collector.collectItems()) items.put(item.getKey().identityKey(), item);
            var bridgeItems = new LinkedHashMap<EntryKey, IndexEntry>();
            currentBridges.forEach((source, bridge) -> {
                try {
                    for (IndexEntry item : bridge.getItems()) {
                        bridgeItems.merge(item.getKey().identityKey(), item, (first, other) -> mergeIndexEntries(other, first));
                    }
                } catch (Throwable error) {
                    LOGGER.warn("Could not collect {} ingredients", source, error);
                }
            });
            bridgeItems.forEach((key, item) -> items.merge(key, item, UrvClientRuntime::mergeIndexEntries));
            indexPluginEntries(items, currentPlugins.getRecipes());
            itemRebuild = searchIndex.rebuildAsync(items.values());
            language = currentLanguage;
            advancedItemTooltips = currentAdvancedTooltips;
        }
        world = level;
        bridges = currentBridges;
        bridgeVersions = versions;
    }

    private static List<RecipeRecord> collectRecipes(String sourceName, RecipeSourceSpi source) {
        var sandbox = new SandboxedRecipeSource(sourceName, "recipes", source);
        var records = sandbox.getRecipes();
        for (var failure : sandbox.getFailures()) {
            LOGGER.warn("Could not collect {} {}", failure.getSourceName(), failure.getContext(), failure.getException());
        }
        return records;
    }

    private static IndexEntry mergeIndexEntries(IndexEntry base, IndexEntry preferred) {
        return base.withPreferredMetadata(preferred);
    }

    static void indexPluginEntries(Map<EntryKey, IndexEntry> index, List<RecipeRecord> recipes) {
        for (var recipe : recipes) {
            recipe.getInputs().forEach(input -> input.getAlternatives().forEach(key -> indexPluginEntry(index, key)));
            recipe.getOutputs().forEach(key -> indexPluginEntry(index, key));
            recipe.getCatalysts().forEach(key -> indexPluginEntry(index, key));
        }
    }

    private static void indexPluginEntry(Map<EntryKey, IndexEntry> index, EntryKey key) {
        if (key.getType() == EntryKey.Type.ITEM) return;
        index.computeIfAbsent(key.identityKey(), ignored -> {
            String id = key.getId();
            int separator = id.indexOf(':');
            String mod = separator < 0 ? "" : id.substring(0, separator);
            return new IndexEntry(key, id, mod, mod, List.of(key.getDomain()), List.of(key.formatAmount()));
        });
    }
}
