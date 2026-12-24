package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Since Android 15 the window is always drawn behind the system bars. This keeps the action bar,
 * the tabs and the content inside the area that is free of system bars and display cutout.
 */
class EdgeToEdgeHelper {

    // Call after setContentView()
    static void apply(Activity activity) {
        // Root of the AppCompat screen: action bar, tabs and content
        View screen = activity.findViewById(androidx.appcompat.R.id.decor_content_parent);
        View frame = (View) screen.getParent();

        // The bars get a black background, as before Android 15. The window background
        // moves to the screen, because some layouts have no background of their own.
        TypedValue background = new TypedValue();
        activity.getTheme().resolveAttribute(android.R.attr.windowBackground, background, true);
        if (background.resourceId != 0) screen.setBackgroundResource(background.resourceId);
        else screen.setBackgroundColor(background.data);
        frame.setBackgroundColor(Color.BLACK);

        // Before Android 15 the system already applies the insets and they arrive here as 0
        ViewCompat.setOnApplyWindowInsetsListener(frame, new OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View v, WindowInsetsCompat windowInsets) {
                Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
                return WindowInsetsCompat.CONSUMED;
            }
        });
    }
}
