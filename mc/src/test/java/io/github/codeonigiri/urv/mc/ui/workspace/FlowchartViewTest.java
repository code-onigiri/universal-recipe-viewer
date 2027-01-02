package io.github.codeonigiri.urv.mc.ui.workspace;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import io.github.codeonigiri.urv.state.ViewerState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FlowchartViewTest {
    @Test
    void preservesRestoredViewportUntilSwitchingBetweenTargets() {
        var runtime = UrvClientRuntime.get();
        var state = runtime.getState();
        var original = state.snapshot();
        var saved = new ViewerState();
        saved.setFlowchartPan(-12, 24);
        saved.setFlowchartZoom(1.5);
        try {
            state.restore(saved.snapshot());
            assertNull(state.getPinnedTarget());
            var view = new FlowchartView(runtime);
            view.updatePlan(null);
            view.updatePlan(EntryKey.item("test:first", 1));
            assertEquals(-12, state.getFlowchartPanX());
            assertEquals(24, state.getFlowchartPanY());
            assertEquals(1.5, state.getFlowchartZoom());

            view.updatePlan(EntryKey.item("test:second", 1));
            assertEquals(0, state.getFlowchartPanX());
            assertEquals(0, state.getFlowchartPanY());
            assertEquals(1, state.getFlowchartZoom());
        } finally {
            state.restore(original);
        }
    }
}
