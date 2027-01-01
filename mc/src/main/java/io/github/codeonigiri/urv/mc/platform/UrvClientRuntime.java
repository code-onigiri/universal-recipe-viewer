package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.index.SearchIndex;
import io.github.codeonigiri.urv.mc.ui.emi_like.EmiLikeOverlay;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.locale.Language;
import net.minecraft.world.item.crafting.Recipe;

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
        if (!newWorld && !itemMetadataChanged && time - nextRefresh < 0) return;
        nextRefresh = time + 1_000_000_000L;
        VanillaRecipeCollector collector = new VanillaRecipeCollector(minecraft);
        Map<String, Recipe<?>> latest = collector.snapshot(level);
        boolean recipesChanged = newWorld || !latest.equals(recipeSnapshot);
        if (recipesChanged) {
            recipes = new RecipeIndex(collector.collectRecipes(level, latest));
            planner = new CraftingTreePlanner(recipes, state);
            recipeSnapshot = latest;
        }
        if (recipesChanged || itemMetadataChanged) {
            itemRebuild = searchIndex.rebuildAsync(collector.collectItems());
            language = currentLanguage;
            advancedItemTooltips = currentAdvancedTooltips;
        }
        world = level;
    }
}
