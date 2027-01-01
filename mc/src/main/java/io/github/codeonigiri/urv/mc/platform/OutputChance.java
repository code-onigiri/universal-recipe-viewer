package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.math.BigDecimal;
import java.util.List;

public final class OutputChance {
    private OutputChance() {}

    public static String label(EntryKey displayed, List<EntryKey> outputs) {
        if (displayed == null) return null;
        double chance = displayed.getChance();
        if (chance == 1) {
            var identity = displayed.identityKey();
            Double declared = null;
            for (var output : outputs) {
                if (output.getAmount() != displayed.getAmount() || !identity.equals(output.identityKey())) continue;
                double candidate = output.getChance();
                if (candidate == 1 || (declared != null && declared != candidate)) return null;
                declared = candidate;
            }
            if (declared != null) chance = declared;
        }
        if (!(chance >= 0 && chance < 1)) return null;
        return "Chance: " + BigDecimal.valueOf(chance).movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }
}
