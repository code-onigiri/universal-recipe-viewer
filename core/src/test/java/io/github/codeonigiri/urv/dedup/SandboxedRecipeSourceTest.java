package io.github.codeonigiri.urv.dedup;

import io.github.codeonigiri.urv.ir.RecipeRecord;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Iterator;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SandboxedRecipeSourceTest {
    private static final RecipeRecord RECORD = new RecipeRecord(null, "crafting", Collections.emptyList(),
            Collections.emptyList(), Collections.emptyList(), RecipeRecord.Source.EMI, null, null);

    @Test
    void reportsPluginFailureWithoutBlockingOtherSourcesAndClearsOnNextCollection() {
        AtomicBoolean shouldFail = new AtomicBoolean(true);
        LinkageError exception = new LinkageError("broken plugin");
        SandboxedRecipeSource source = new SandboxedRecipeSource("broken-plugin", "smelting", () -> {
            if (shouldFail.get()) throw exception;
            return Collections.emptyList();
        });
        SandboxedRecipeSource other = new SandboxedRecipeSource("other-plugin", "crafting",
                () -> Collections.singletonList(RECORD));

        assertTrue(source.getRecipes().isEmpty());
        assertEquals(1, source.getFailures().size());
        SandboxFailure failure = source.getFailures().get(0);
        assertEquals("broken-plugin", failure.getSourceName());
        assertEquals("smelting", failure.getContext());
        assertSame(exception, failure.getException());
        assertEquals(Collections.singletonList(RECORD), other.getRecipes());
        assertTrue(other.getFailures().isEmpty());

        shouldFail.set(false);
        assertTrue(source.getRecipes().isEmpty());
        assertTrue(source.getFailures().isEmpty());
    }

    @Test
    void keepsCollectedRecordsIfLazyIterationFails() {
        IllegalStateException exception = new IllegalStateException("bad display");
        SandboxedRecipeSource source = new SandboxedRecipeSource("plugin", "crafting", () -> () -> new Iterator<RecipeRecord>() {
            private boolean collected;

            @Override
            public boolean hasNext() {
                return true;
            }

            @Override
            public RecipeRecord next() {
                if (collected) throw exception;
                collected = true;
                return RECORD;
            }
        });

        assertEquals(Collections.singletonList(RECORD), source.getRecipes());
        assertSame(exception, source.getFailures().get(0).getException());
    }
}
