package io.github.codeonigiri.urv.spi;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.Objects;
import java.util.function.Consumer;

public final class GhostSlotTarget {
    private final GuiRect area;
    private final Consumer<EntryKey> acceptor;

    public GhostSlotTarget(GuiRect area, Consumer<EntryKey> acceptor) {
        this.area = Objects.requireNonNull(area, "area");
        this.acceptor = Objects.requireNonNull(acceptor, "acceptor");
    }

    public GuiRect getArea() { return area; }
    public Consumer<EntryKey> getAcceptor() { return acceptor; }
}
