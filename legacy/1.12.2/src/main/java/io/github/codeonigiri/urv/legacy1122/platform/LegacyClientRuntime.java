package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.dedup.RecipeDeduplicator;
import io.github.codeonigiri.urv.dedup.SandboxFailure;
import io.github.codeonigiri.urv.dedup.SandboxedRecipeSource;
import io.github.codeonigiri.urv.dedup.SourcePriority;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.index.SearchIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.legacy1122.bridge.jei.LegacyJeiBridgeState;
import io.github.codeonigiri.urv.legacy1122.plugin.LegacyPluginManager;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerStateStorage;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class LegacyClientRuntime {
    private static final Logger LOGGER = LogManager.getLogger(LegacyClientRuntime.class);
    private static final LegacyClientRuntime INSTANCE = new LegacyClientRuntime();

    private final SearchIndex searchIndex = new SearchIndex();
    private final ViewerState state = new ViewerState();
    private final RecipeDeduplicator deduplicator = new RecipeDeduplicator();
    private final LegacyPlatformServices services = new LegacyPlatformServices();
    private final KeyBinding nativeToggle = new KeyBinding("key.universal_recipe_viewer.native_viewer",
            Keyboard.KEY_F8, "key.categories.universal_recipe_viewer");
    private RecipeIndex recipes = new RecipeIndex(Collections.emptyList());
    private CraftingTreePlanner planner = new CraftingTreePlanner(recipes, state, SourcePriority.DEFAULT);
    private LegacyWorldPersistence persistence;
    private WorldClient world;
    private PluginData plugins;
    private RecipeSourceSpi jeiSource;
    private String language;
    private boolean advancedTooltips;

    private LegacyClientRuntime() {
    }

    public static LegacyClientRuntime get() { return INSTANCE; }

    public static void initialize() {
        ClientRegistry.registerKeyBinding(INSTANCE.nativeToggle);
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    public RecipeIndex getRecipeIndex() { return recipes; }
    public SearchIndex getSearchIndex() { return searchIndex; }
    public ViewerState getState() { return state; }
    public CraftingTreePlanner getPlanner() { return planner; }
    public LegacyPlatformServices getPlatformServices() { return services; }
    public PluginData getPluginData() { return LegacyPluginManager.getPluginData(); }
    public boolean isNativeViewerActive() { return LegacyJeiBridgeState.isNativeViewerActive(); }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (persistence == null) {
            persistence = new LegacyWorldPersistence(state, new ViewerStateStorage(minecraft.gameDir.toPath()
                    .resolve("config").resolve("universal_recipe_viewer").resolve("worlds")));
        }
        persistence.update(LegacyWorldPersistence.scopeKey(minecraft));
        LegacyJeiBridgeState.updateOverlay(minecraft.world != null);
        refresh(minecraft);
    }

    public boolean toggleNativeViewer(int key) {
        return nativeToggle.isActiveAndMatches(key) && LegacyJeiBridgeState.toggleNativeViewer();
    }

    public void invalidateIndex() {
        world = null;
    }

    public void onWorldUnload() {
        if (persistence != null) persistence.flush();
        invalidateIndex();
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            onWorldUnload();
            LegacyJeiBridgeState.disconnect();
            jeiSource = null;
        });
    }

    private void refresh(Minecraft minecraft) {
        if (minecraft.world == null || minecraft.player == null) {
            world = null;
            return;
        }
        PluginData latestPlugins = getPluginData();
        RecipeSourceSpi latestJei = LegacyJeiBridgeState.getRecipeSource();
        String latestLanguage = minecraft.gameSettings.language;
        boolean latestTooltips = minecraft.gameSettings.advancedItemTooltips;
        if (world == minecraft.world && plugins == latestPlugins && jeiSource == latestJei
                && Objects.equals(language, latestLanguage) && advancedTooltips == latestTooltips) return;

        List<RecipeRecord> records = collectRecipes("Vanilla", new LegacyVanillaRecipeCollector());
        records.addAll(collectRecipes("URV plugins", LegacyPluginManager.recipeSource()));
        records.addAll(collectRecipes("JEI/HEI", latestJei));
        List<RecipeRecord> deduplicated = deduplicator.deduplicate(records);
        recipes = new RecipeIndex(deduplicated);
        planner = new CraftingTreePlanner(recipes, state, SourcePriority.DEFAULT);
        rebuildSearch(minecraft, deduplicated);
        world = minecraft.world;
        plugins = latestPlugins;
        jeiSource = latestJei;
        language = latestLanguage;
        advancedTooltips = latestTooltips;
    }

    private static List<RecipeRecord> collectRecipes(String sourceName, RecipeSourceSpi source) {
        SandboxedRecipeSource sandbox = new SandboxedRecipeSource(sourceName, "legacy recipe collection", source);
        List<RecipeRecord> result = sandbox.getRecipes();
        for (SandboxFailure failure : sandbox.getFailures()) {
            LOGGER.warn("Could not collect legacy recipes from {}", sourceName, failure.getException());
        }
        return result;
    }

    private void rebuildSearch(Minecraft minecraft, List<RecipeRecord> records) {
        Map<EntryKey, IndexEntry> entries = new LinkedHashMap<>();
        for (Item item : ForgeRegistries.ITEMS) {
            try {
                NonNullList<ItemStack> stacks = NonNullList.create();
                item.getSubItems(CreativeTabs.SEARCH, stacks);
                for (ItemStack stack : stacks) index(entries, new LegacyStackHandle(stack), minecraft);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not index legacy item {}", item.getRegistryName(), error);
            }
        }
        for (Fluid fluid : FluidRegistry.getRegisteredFluids().values()) {
            index(entries, new LegacyStackHandle(new FluidStack(fluid, 1000)), minecraft);
        }
        for (RecipeRecord record : records) {
            for (IngredientNode input : record.getInputs()) indexKeys(entries, input.getAlternatives(), minecraft);
            indexKeys(entries, record.getOutputs(), minecraft);
            indexKeys(entries, record.getCatalysts(), minecraft);
        }
        searchIndex.rebuildAsync(entries.values());
    }

    private static void indexKeys(Map<EntryKey, IndexEntry> entries, List<EntryKey> keys, Minecraft minecraft) {
        for (EntryKey key : keys) {
            EntryKey identity = key.identityKey();
            if (entries.containsKey(identity)) continue;
            try {
                index(entries, LegacyStackHandle.fromEntryKey(identity), minecraft);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not resolve legacy entry {}", identity, error);
            }
            entries.putIfAbsent(identity, new IndexEntry(identity, identity.getId(), "", "",
                    Collections.emptyList(), Collections.emptyList()));
        }
    }

    private static void index(Map<EntryKey, IndexEntry> entries, LegacyStackHandle stack, Minecraft minecraft) {
        try {
            IndexEntry item = stack.indexEntry(minecraft);
            if (item != null) entries.putIfAbsent(item.getKey(), item);
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Could not read legacy search metadata", error);
        }
    }
}
