package com.limelight.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Three columns and five rows, sized to the available height with equal pixel sides. */
final class ThorHotkeyGrid extends LinearLayout {
    ThorHotkeyGrid(Context context) { super(context);setOrientation(VERTICAL); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        int cap = MeasureSpec.getMode(widthSpec) == MeasureSpec.EXACTLY ? width : Math.max(0, (width - dp(56)) / 2);
        int gap = dp(1), heading = dp(28);
        int side = Math.max(0, Math.min(cap / 3 - 2 * gap, (height - heading) / 5 - 2 * gap));
        for (int rowIndex = 1; rowIndex < getChildCount(); rowIndex++) {
            LinearLayout row = (LinearLayout) getChildAt(rowIndex);
            LayoutParams rowSize = (LayoutParams) row.getLayoutParams();
            rowSize.height = side + 2 * gap; rowSize.weight = 0;
            for (int column = 0; column < row.getChildCount(); column++) {
                View button = row.getChildAt(column);
                LayoutParams size = (LayoutParams) button.getLayoutParams();
                size.width = size.height = side; size.weight = 0;
            }
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(3 * (side + 2 * gap), MeasureSpec.EXACTLY), heightSpec);
    }
}
