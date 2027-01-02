package io.github.codeonigiri.urv.legacy1710.input;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

import java.util.Map;

@IFMLLoadingPlugin.Name("URV GUI Input")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.SortingIndex(1100)
@IFMLLoadingPlugin.TransformerExclusions("io.github.codeonigiri.urv.legacy1710.input")
public final class LegacyGuiInputPlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() { return new String[] {LegacyGuiInputTransformer.class.getName()}; }

    @Override
    public String getModContainerClass() { return null; }

    @Override
    public String getSetupClass() { return null; }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() { return null; }
}
