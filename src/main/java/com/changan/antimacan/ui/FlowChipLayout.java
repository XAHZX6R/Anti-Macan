package com.changan.antimacan.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * Компактный контейнер переноса чипов исполнителей слева направо.
 * Корректно работает внутри ScrollView и на узких экранах смартфонов.
 */
public final class FlowChipLayout extends ViewGroup {
    private final int horizontalGapPx;
    private final int verticalGapPx;

    public FlowChipLayout(Context context, int horizontalGapPx, int verticalGapPx) {
        super(context);
        this.horizontalGapPx = Math.max(0, horizontalGapPx);
        this.verticalGapPx = Math.max(0, verticalGapPx);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int maxWidth = widthMode == MeasureSpec.UNSPECIFIED
                ? Integer.MAX_VALUE
                : Math.max(0, widthSize - getPaddingLeft() - getPaddingRight());

        int x = 0;
        int y = 0;
        int rowHeight = 0;
        int maxUsedWidth = 0;

        int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            measureChild(child,
                    widthMode == MeasureSpec.UNSPECIFIED
                            ? MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                            : MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));

            int cw = Math.min(child.getMeasuredWidth(), maxWidth == Integer.MAX_VALUE ? child.getMeasuredWidth() : maxWidth);
            int ch = child.getMeasuredHeight();

            if (x > 0 && x + horizontalGapPx + cw > maxWidth) {
                x = 0;
                y += rowHeight + verticalGapPx;
                rowHeight = 0;
            }
            if (x > 0) {
                x += horizontalGapPx;
            }
            x += cw;
            maxUsedWidth = Math.max(maxUsedWidth, x);
            rowHeight = Math.max(rowHeight, ch);
        }

        int desiredWidth = maxUsedWidth + getPaddingLeft() + getPaddingRight();
        int desiredHeight = y + rowHeight + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(
                resolveSize(desiredWidth, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int padLeft = getPaddingLeft();
        int padTop = getPaddingTop();
        int maxWidth = Math.max(0, (r - l) - padLeft - getPaddingRight());

        int x = 0;
        int y = 0;
        int rowHeight = 0;

        int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            int cw = Math.min(child.getMeasuredWidth(), maxWidth);
            int ch = child.getMeasuredHeight();

            if (x > 0 && x + horizontalGapPx + cw > maxWidth) {
                x = 0;
                y += rowHeight + verticalGapPx;
                rowHeight = 0;
            }
            if (x > 0) {
                x += horizontalGapPx;
            }
            child.layout(padLeft + x, padTop + y, padLeft + x + cw, padTop + y + ch);
            x += cw;
            rowHeight = Math.max(rowHeight, ch);
        }
    }
}
