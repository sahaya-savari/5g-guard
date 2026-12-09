package com.guard5g;

import com.guard5g.ui.UiComponents;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class UiComponentsTest {
    @Test public void selectsResponsiveToolGridColumns() {
        assertEquals(1, UiComponents.toolColumns(319f, 1.0f));
        assertEquals(2, UiComponents.toolColumns(320f, 1.0f));
        assertEquals(2, UiComponents.toolColumns(380f, 1.3f));
        assertEquals(1, UiComponents.toolColumns(380f, 1.31f));
        assertEquals(2, UiComponents.toolColumns(599f, 1.0f));
        assertEquals(3, UiComponents.toolColumns(600f, 1.0f));
        assertEquals(1, UiComponents.toolColumns(620f, 2.0f));
    }
}
