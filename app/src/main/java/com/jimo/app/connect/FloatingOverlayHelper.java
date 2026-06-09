package com.jimo.app.connect;

import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.Nullable;

public final class FloatingOverlayHelper {

    public interface PanelSizeChangeListener {
        void onPanelSizeChanged(float widthScale, float heightScale);
    }

    public enum ResizeMode {
        /** 右下角：宽高等比缩放 */
        UNIFORM,
        /** 右边缘：仅宽度 */
        WIDTH_ONLY,
        /** 底边缘：仅高度 */
        HEIGHT_ONLY
    }

    private static final int OVERLAY_TOUCH_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

    private FloatingOverlayHelper() {
    }

    public static int overlayWindowType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    public static boolean canDrawOverlays(Context context) {
        return Settings.canDrawOverlays(context);
    }

    public static WindowManager.LayoutParams createBallParams(int sizePx) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayWindowType(),
                OVERLAY_TOUCH_FLAGS,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 0;
        params.y = 200;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return params;
    }

    public static WindowManager.LayoutParams createPanelParams(int width, int height) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width,
                height,
                overlayWindowType(),
                OVERLAY_TOUCH_FLAGS,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return params;
    }

    public static void attachDrag(View dragHandle,
                                  View windowView,
                                  WindowManager windowManager,
                                  WindowManager.LayoutParams params) {
        attachDrag(dragHandle, windowView, windowManager, params, null);
    }

    public static void attachDrag(View dragHandle,
                                  View windowView,
                                  WindowManager windowManager,
                                  WindowManager.LayoutParams params,
                                  @Nullable Runnable onClick) {
        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            private int lastX;
            private int lastY;
            private int touchX;
            private int touchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        moved = false;
                        lastX = params.x;
                        lastY = params.y;
                        touchX = (int) event.getRawX();
                        touchY = (int) event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (windowView.getParent() == null) {
                            return true;
                        }
                        int dx = (int) event.getRawX() - touchX;
                        int dy = (int) event.getRawY() - touchY;
                        if (Math.abs(dx) > 5 || Math.abs(dy) > 5) {
                            moved = true;
                        }
                        params.x = lastX + dx;
                        params.y = lastY + dy;
                        try {
                            windowManager.updateViewLayout(windowView, params);
                        } catch (IllegalArgumentException ignored) {
                            // 面板已关闭时忽略
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved && onClick != null) {
                            onClick.run();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    public static void attachPanelResize(View dragHandle,
                                         View windowView,
                                         WindowManager windowManager,
                                         WindowManager.LayoutParams params,
                                         int baseWidthPx,
                                         int baseHeightPx,
                                         float minScale,
                                         float maxScale,
                                         ResizeMode mode,
                                         PanelSizeChangeListener listener) {
        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            private int startWidth;
            private int startHeight;
            private float startWidthScale;
            private float startHeightScale;
            private float startTouchX;
            private float startTouchY;
            private int lastAppliedWidth = -1;
            private int lastAppliedHeight = -1;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startWidth = params.width;
                        startHeight = params.height;
                        startWidthScale = startWidth / (float) baseWidthPx;
                        startHeightScale = startHeight / (float) baseHeightPx;
                        startTouchX = event.getRawX();
                        startTouchY = event.getRawY();
                        lastAppliedWidth = startWidth;
                        lastAppliedHeight = startHeight;
                        windowView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (windowView.getParent() == null) {
                            return true;
                        }
                        float dx = event.getRawX() - startTouchX;
                        float dy = event.getRawY() - startTouchY;
                        float widthScale = startWidthScale;
                        float heightScale = startHeightScale;
                        switch (mode) {
                            case WIDTH_ONLY:
                                widthScale = (startWidth + dx) / (float) baseWidthPx;
                                widthScale = Math.max(minScale, Math.min(maxScale, widthScale));
                                break;
                            case HEIGHT_ONLY:
                                heightScale = (startHeight + dy) / (float) baseHeightPx;
                                heightScale = Math.max(minScale, Math.min(maxScale, heightScale));
                                break;
                            case UNIFORM:
                            default: {
                                float deltaScaleW = dx / (float) baseWidthPx;
                                float deltaScaleH = dy / (float) baseHeightPx;
                                float deltaScale = (deltaScaleW + deltaScaleH) / 2f;
                                float maxDeltaUp = Math.min(
                                        maxScale - startWidthScale,
                                        maxScale - startHeightScale);
                                float maxDeltaDown = Math.max(
                                        minScale - startWidthScale,
                                        minScale - startHeightScale);
                                deltaScale = Math.max(maxDeltaDown, Math.min(maxDeltaUp, deltaScale));
                                widthScale = startWidthScale + deltaScale;
                                heightScale = startHeightScale + deltaScale;
                                break;
                            }
                        }
                        int newWidth = Math.round(baseWidthPx * widthScale);
                        int newHeight = Math.round(baseHeightPx * heightScale);
                        if (newWidth == lastAppliedWidth && newHeight == lastAppliedHeight) {
                            return true;
                        }
                        lastAppliedWidth = newWidth;
                        lastAppliedHeight = newHeight;
                        params.width = newWidth;
                        params.height = newHeight;
                        try {
                            windowManager.updateViewLayout(windowView, params);
                        } catch (IllegalArgumentException ignored) {
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        windowView.setLayerType(View.LAYER_TYPE_NONE, null);
                        if (listener != null && windowView.getParent() != null) {
                            float finalWidthScale = params.width / (float) baseWidthPx;
                            float finalHeightScale = params.height / (float) baseHeightPx;
                            listener.onPanelSizeChanged(finalWidthScale, finalHeightScale);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }
}
