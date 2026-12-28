package pt.alexmol.fluencezespy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DisplayInfoTest {

    @Test
    public void namesZoomAndFontOnlyIfChanged() {
        assertEquals("Display 1080 x 2400 px, 420 dpi, 411 x 914 dp, portrait, phone view",
                DisplayInfo.text(1080, 2400, 420, 420, 411, 914, 1f, false));
        assertEquals("Display 1080 x 2400 px, 480 dpi, 360 x 800 dp, portrait, phone view, display size 114 % of 420 dpi, font size 130 %",
                DisplayInfo.text(1080, 2400, 480, 420, 360, 800, 1.3f, false));
        assertEquals("Display 1080 x 2400 px, 420 dpi, 411 x 914 dp, portrait, phone view, font size 85 %",
                DisplayInfo.text(1080, 2400, 420, 420, 411, 914, 0.85f, false));
    }

    @Test
    public void namesTheOrientationAndTheView() {
        assertEquals("Display 2000 x 1200 px, 320 dpi, 1000 x 552 dp, landscape, tablet view",
                DisplayInfo.text(2000, 1200, 320, 320, 1000, 552, 1f, true));
    }

    @Test
    public void leavesOutWhatIsUnknown() {
        assertEquals("Display 320 dpi, 600 x 952 dp, portrait, tablet view",
                DisplayInfo.text(0, 0, 320, 0, 600, 952, 1f, true));
    }
}
