package io.github.codeonigiri.urv.index;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

public final class IndexEntry {
    private final EntryKey key;
    private final String displayName;
    private final String modId;
    private final String modName;
    private final List<String> tags;
    private final List<String> tooltipLines;
    private final List<String> aliases;

    public IndexEntry(EntryKey key, String displayName, String modId, String modName,
                      Collection<String> tags, Collection<String> tooltipLines) {
        this(key, displayName, modId, modName, tags, tooltipLines, Collections.emptyList());
    }

    public IndexEntry(EntryKey key, String displayName, String modId, String modName,
                      Collection<String> tags, Collection<String> tooltipLines, Collection<String> aliases) {
        this.key = key;
        this.displayName = displayName;
        this.modId = modId;
        this.modName = modName;
        this.tags = copy(tags);
        this.tooltipLines = copy(tooltipLines);
        this.aliases = copy(aliases);
    }

    private static List<String> copy(Collection<String> values) {
        return Collections.unmodifiableList(new ArrayList<>(values));
    }

    public EntryKey getKey() { return key; }
    public String getDisplayName() { return displayName; }
    public String getModId() { return modId; }
    public String getModName() { return modName; }
    public List<String> getTags() { return tags; }
    public List<String> getTooltipLines() { return tooltipLines; }
    public List<String> getAliases() { return aliases; }

    public IndexEntry withPreferredMetadata(IndexEntry preferred) {
        List<String> mergedAliases = new ArrayList<>(aliases);
        mergedAliases.addAll(preferred.aliases);
        LinkedHashSet<String> mergedTags = new LinkedHashSet<>(tags);
        mergedTags.addAll(preferred.tags);
        return new IndexEntry(preferred.key, preferred.displayName, preferred.modId, preferred.modName,
                mergedTags, preferred.tooltipLines.isEmpty() ? tooltipLines : preferred.tooltipLines, mergedAliases);
    }
}
