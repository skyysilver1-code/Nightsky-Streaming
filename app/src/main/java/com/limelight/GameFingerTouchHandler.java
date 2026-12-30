package com.limelight;

import android.graphics.PointF;
import android.os.Build;
import android.util.SparseArray;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;

import com.limelight.binding.input.touch.AbsoluteTouchContext;
import com.limelight.binding.input.touch.FingerShortcuts;
import com.limelight.binding.input.touch.FingerTapGesture;
import com.limelight.binding.input.touch.PointerAcceleration;
import com.limelight.binding.input.touch.RelativeTouchContext;
import com.limelight.binding.input.touch.TouchContext;
import com.limelight.binding.input.touch.TouchMode;
import com.limelight.binding.input.touch.TouchMomentum;
import com.limelight.binding.input.touch.TrackpadArea;
import com.limelight.binding.input.touch.TrackpadContext;
import com.limelight.binding.input.touch.TrackpadPointer;
import com.limelight.binding.input.touch.TwoFingerTapGesture;
import com.limelight.computers.HostNotices;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.input.MouseButtonPacket;
import com.limelight.nvstream.jni.MoonBridge;

/**
 * Touchscreen finger input for a running stream: touch contexts, trackpad area filtering, native
 * multi-touch fallback, and two-/three-/four-finger tap gestures.
 */
final class GameFingerTouchHandler {
    // Travel allowed for a three- or four-finger tap, in dp.
    private static final int FINGER_TAP_SLOP_DP = 40;

    private final Game game;
    private final FingerTapGesture fingerTap;
    // Mouse emulation uses two touches; native touch forwards all pointers.
    private final TouchContext[] touchContextMap = new TouchContext[2];
    private final TwoFingerTapGesture twoFingerTap = new TwoFingerTapGesture();
    // Nightsky: the floating keyboard's three- or four-finger tap.
    private static final int FLOATING_TAP_SLOP_DP = 36;
    // Nightsky: with swipes set, a tap may move less, so a short swipe is never taken for a tap.
    private static final int SWIPE_TAP_SLOP_DP = 20;
    private final FingerTapGesture floatingTap = new FingerTapGesture();
    private final SparseArray<PointF> floatingTapOrigins = new SparseArray<>();
    private boolean floatingTapMoved, floatingTapFingerLifted;

    private TrackpadArea trackpadArea;

    // The current finger gesture started outside the trackpad area or while touch is off.
    private boolean touchGestureIgnored;
    private boolean middleButtonUpPending;
    private final Runnable middleButtonUp = () -> {
        middleButtonUpPending = false;
        GameFingerTouchHandler.this.game.conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_MIDDLE);
    };
    private boolean rightButtonUpPending;
    private final Runnable rightButtonUp = () -> {
        rightButtonUpPending = false;
        GameFingerTouchHandler.this.game.conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_RIGHT);
    };

    private boolean nativeTouchUnsupported;
    private final java.util.Set<Integer> nativeTouchPointers = new java.util.HashSet<>();

    // Single reusable motion-scale buffer refreshed when view/stream dimensions or speed change.
    private final float[] motionScaleCache = new float[2];
    private boolean motionScaleValid;
    private int cachedRefWidth, cachedRefHeight, cachedViewWidth, cachedViewHeight;
    private float cachedTrackpadSpeed;
    private boolean cachedIsotropic;

    private float[] cachedMotionScale(boolean isotropic) {
        int rw = game.prefConfig.width;
        int rh = game.prefConfig.height;
        int vw = game.streamView.getWidth();
        int vh = game.streamView.getHeight();
        float speed = game.prefConfig.trackpadSpeed / 100f;
        if (!motionScaleValid || rw != cachedRefWidth || rh != cachedRefHeight
                || vw != cachedViewWidth || vh != cachedViewHeight
                || speed != cachedTrackpadSpeed || isotropic != cachedIsotropic) {
            RelativeTouchContext.motionScale(rw, rh, vw, vh, speed, isotropic, motionScaleCache);
            cachedRefWidth = rw;
            cachedRefHeight = rh;
            cachedViewWidth = vw;
            cachedViewHeight = vh;
            cachedTrackpadSpeed = speed;
            cachedIsotropic = isotropic;
            motionScaleValid = true;
        }
        return motionScaleCache;
    }

    GameFingerTouchHandler(Game game, FingerTapGesture fingerTap) {
        this.game = game;
        this.fingerTap = fingerTap;
    }

    private boolean isInputOnly() {
        return game.app != null && game.app.getRole() == NvApp.Role.INPUT_ONLY;
    }

    void ensureTrackpadPointer(int mode) {
        if (game.trackpadPointer == null) {
            // Nightsky: the local cursor at the PC cursor's size unless Larger local cursor is on.
            com.limelight.ui.LocalCursorView localCursor = game.findViewById(R.id.localCursor);
            if (localCursor != null) localCursor.setPcSize(!game.prefConfig.largeLocalCursor);
            game.trackpadPointer = new TrackpadPointer(game.conn, game.streamView, game.findViewById(R.id.localCursor),
                    game.prefConfig.absoluteMouseMode && !isInputOnly(),
                    game.prefConfig.trackpadAcceleration ? PointerAcceleration.forCurve(game.prefConfig.trackpadAccelerationCurve) : null,
                    game.prefConfig.trackpadMomentum ? new TouchMomentum(game.prefConfig.trackpadMomentumGlide) : null);
            trackpadArea = TrackpadArea.forPreset(game.prefConfig.trackpadArea);
            if (game.desktopGestures != null) game.trackpadPointer.setViewport(game.desktopGestures.viewport());
        }
        game.trackpadPointer.stopMomentum();
        game.trackpadPointer.setReferenceSize(game.prefConfig.width, game.prefConfig.height);
        game.trackpadPointer.setLocalCursor(mode == TouchMode.LOCAL_CURSOR);
        syncMouseLocalCursor();
    }

    /**
     * Enables physical-mouse Local cursor rendering only after a physical mouse/touchpad has
     * actually sent input this stream, so OEM {@code uinput} virtual mouse devices or a saved
     * {@code localMouseCursor} preference never strip the host OS cursor in touch-only Trackpad
     * mode (nightjar#262).
     */
    void syncMouseLocalCursor() {
        if (game.trackpadPointer == null) return;
        boolean physicalMouse = game.touchInput != null && game.touchInput.physicalMouseActive();
        game.trackpadPointer.setMouseLocalCursor(
                game.prefConfig.localMouseCursor && physicalMouse && !isInputOnly() && game.externalPresentation == null);
    }

    void initializeTouchContexts(boolean usesTrackpadGestures) {
        boolean inputOnly = isInputOnly();
        TrackpadContext.GestureState sharedTrackpadGesture = usesTrackpadGestures ? new TrackpadContext.GestureState() : null;
        for (int i = 0; i < touchContextMap.length; i++) {
            if (usesTrackpadGestures) {
                // Same gestures as a physical touchpad: tap to click, two-finger scroll and right-click,
                // tap and touch again to drag, flick momentum.
                TrackpadContext gestures = new TrackpadContext(game.conn, i, game.prefConfig.absoluteMouseMode && !inputOnly,
                        game.prefConfig.width, game.prefConfig.height, new TrackpadContext.MoveScale() {
                            @Override public float x() {
                                return cachedMotionScale(inputOnly)[0];
                            }
                            @Override public float y() {
                                return cachedMotionScale(inputOnly)[1];
                            }
                        });
                gestures.setScrollSpeed(game.prefConfig.trackpadScrollSpeed);
                // A click on the phone's trackpad is felt, like the Thor panel's trackpad.
                gestures.setClickFeedback(() -> com.limelight.ui.Haptics.perform(game.streamView, com.limelight.ui.Haptics.Kind.CLICK));
                DisplayMetrics metrics = game.streamView.getResources().getDisplayMetrics();
                gestures.setUnitsPerMm((metrics.xdpi + metrics.ydpi) / 2f / 25.4f);
                gestures.setDensity(metrics.density);
                gestures.setGestureState(sharedTrackpadGesture);
                touchContextMap[i] = gestures;
                continue;
            }
            if (game.prefConfig.touchscreenTrackpad) {
                RelativeTouchContext relative = new RelativeTouchContext(game.conn, i, game.prefConfig.width,
                        game.prefConfig.height, game.streamView, game.prefConfig, game.trackpadPointer);
                relative.setIsotropic(inputOnly);
                touchContextMap[i] = relative;
            } else {
                touchContextMap[i] = new AbsoluteTouchContext(game.conn, i, game.streamView,
                        () -> game.desktopGestures != null ? game.desktopGestures.viewport().scale() : 1);
            }
        }
    }

    boolean isInTrackpadArea(View view, MotionEvent event) {
        float x = event.getX(0) + (view != null ? view.getX() : 0);
        float y = event.getY(0) + (view != null ? view.getY() : 0);
        return isInTrackpadArea(x, y);
    }

    private boolean isInTrackpadArea(float x, float y) {
        if (trackpadArea == null || trackpadArea.isFull()) return true;
        View parent = (View) game.streamView.getParent();
        if (parent == null) return true;
        return trackpadArea.contains(x, y, parent.getWidth(), parent.getHeight());
    }

    void resetNativeTouchUnsupported() {
        nativeTouchUnsupported = false;
    }

    void clickRightMouseButton() {
        if (rightButtonUpPending) {
            game.bitrateHandler.removeCallbacks(rightButtonUp);
            rightButtonUp.run();
        }
        game.conn.sendMouseButtonDown(MouseButtonPacket.BUTTON_RIGHT);
        rightButtonUpPending = true;
        game.bitrateHandler.postDelayed(rightButtonUp, 100);
    }

    // Desktop pan/zoom takes over the host gesture while retaining its own tap candidate.
    void cancelHostTouchInput() {
        for (TouchContext context : touchContextMap) {
            if (context != null) {
                context.cancelTouch();
                context.setPointerCount(0);
            }
        }
        if (!nativeTouchPointers.isEmpty()) {
            game.conn.sendTouchEvent(MoonBridge.LI_TOUCH_EVENT_CANCEL_ALL, 0, 0, 0, 0, 0, 0, MoonBridge.LI_ROT_UNKNOWN);
            nativeTouchPointers.clear();
        }
        fingerTap.reset();
        twoFingerTap.reset();
        touchGestureIgnored = false;
        if (game.trackpadPointer != null) game.trackpadPointer.stopMomentum();
        if (middleButtonUpPending) {
            game.bitrateHandler.removeCallbacks(middleButtonUp);
            middleButtonUp.run();
        }
        if (rightButtonUpPending) {
            game.bitrateHandler.removeCallbacks(rightButtonUp);
            rightButtonUp.run();
        }
    }

    private void onFingerTap(String action, int fingers) {
        if (FingerTapGesture.NONE.equals(action)) return;
        if (FingerTapGesture.SHORTCUT.equals(action)) {
            int[] keys = game.prefConfig.fingerShortcuts.tap(fingers);
            if (keys != null) game.keyboardInput.sendKeyboardShortcut(keys);
            return;
        }
        if (FingerTapGesture.DESKTOP_CONTROLS.equals(action)) {
            game.keyboardInput.toggleKeyboardOverlay();
        } else if (FingerTapGesture.PC_KEYBOARD.equals(action)) {
            game.keyboardInput.togglePcKeyboard();
        } else if (FingerTapGesture.FLOATING_KEYBOARD.equals(action)) {
            game.keyboardInput.toggleFloatingKeyboard();
        } else if (FingerTapGesture.MIDDLE_CLICK.equals(action)) {
            if (middleButtonUpPending) {
                game.bitrateHandler.removeCallbacks(middleButtonUp);
                middleButtonUp.run();
            }
            game.conn.sendMouseButtonDown(MouseButtonPacket.BUTTON_MIDDLE);
            // Held briefly, like a trackpad tap, so games that poll the buttons see it.
            middleButtonUpPending = true;
            game.bitrateHandler.postDelayed(middleButtonUp, 100);
        } else {
            game.toggleKeyboard();
        }
    }

    // Nightsky: a swipe with three or four fingers presses the key combination set for its direction. It starts like
    // a tap, when the third finger lands soon after the first, and fires as soon as the fingers have moved far
    // enough along one axis, so it feels like the phone's own gestures. Until then it leaves the touches to the taps.
    private static final int SWIPE_MIN_DP = 40;
    private static final int SWIPE_CANCEL_MIN_DP = 8;
    private final SparseArray<PointF> swipeOrigins = new SparseArray<>();
    private boolean swipeWatching, swipeGaveUp, swipeFired;
    private int swipeMostFingers;

    boolean handleFingerSwipe(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            swipeOrigins.clear();
            swipeWatching = swipeGaveUp = swipeFired = false;
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int index = event.getActionIndex();
            swipeOrigins.put(event.getPointerId(index), new PointF(event.getX(index), event.getY(index)));
        }
        boolean ending = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (swipeFired) {
            // Keep the rest of the sequence away from the trackpad and the PC until every finger is up.
            if (ending) swipeFired = swipeWatching = false;
            return true;
        }
        if (!swipeWatching) {
            if (action != MotionEvent.ACTION_POINTER_DOWN || event.getPointerCount() != 3 || swipeGaveUp ||
                    event.getEventTime() - event.getDownTime() >= FingerTapGesture.FLOATING_LIMIT_MS ||
                    !game.prefConfig.fingerShortcuts.hasSwipes()) return false;
            swipeWatching = true;
            swipeMostFingers = 3;
        }
        if (ending) {
            swipeWatching = false;
            // Nightsky: the phone may cancel close-together fingers soon after they land. A cancel is the last thing
            // this swipe gets, so whatever direction the fingers had already taken counts, from a smaller move.
            if (action == MotionEvent.ACTION_CANCEL && !swipeGaveUp && swipeMostFingers <= 4) {
                float[] moved = swipeMovement(event);
                if (moved != null) {
                    float density = game.getResources().getDisplayMetrics().density;
                    int direction = FingerShortcuts.direction(moved[0], moved[1], SWIPE_CANCEL_MIN_DP * density);
                    int[] keys = direction >= 0
                            ? game.prefConfig.fingerShortcuts.swipe(Math.max(3, swipeMostFingers), direction) : null;
                    if (keys != null) {
                        if (fingerTap.isStarted()) fingerTap.invalidate();
                        game.touchInput.cancelTouchInput();
                        game.keyboardInput.sendKeyboardShortcut(keys);
                    }
                }
            }
            return false;
        }
        // Fingers the phone takes for a palm drop out of the touch one by one, so the swipe is read from those left.
        int present = event.getPointerCount();
        swipeMostFingers = Math.max(swipeMostFingers, present);
        int fingers = swipeMostFingers;
        if (swipeGaveUp || fingers > 4 || present < 2) return false;
        float[] moved = swipeMovement(event);
        if (moved == null) return false;
        float density = game.getResources().getDisplayMetrics().density;
        int direction = FingerShortcuts.direction(moved[0], moved[1], SWIPE_MIN_DP * density);
        if (direction == -1) return false;
        int[] keys = direction >= 0 ? game.prefConfig.fingerShortcuts.swipe(fingers, direction) : null;
        if (keys == null) {
            // A diagonal swipe, or one with nothing set for its direction, stays an ordinary touch.
            swipeGaveUp = true;
            return false;
        }
        // From here the fingers belong to the swipe: let go of everything they started on the PC.
        if (fingerTap.isStarted()) fingerTap.invalidate();
        game.touchInput.cancelTouchInput();
        if (game.nativeTouchEnabled) {
            game.conn.sendTouchEvent(MoonBridge.LI_TOUCH_EVENT_CANCEL_ALL, 0, 0, 0, 0, 0, 0, MoonBridge.LI_ROT_UNKNOWN);
            nativeTouchPointers.clear();
        }
        swipeFired = true;
        game.keyboardInput.sendKeyboardShortcut(keys);
        return true;
    }

    /** The average move of the fingers still in the touch since they landed, or null with fewer than two of them. */
    private float[] swipeMovement(MotionEvent event) {
        float dx = 0, dy = 0;
        int counted = 0;
        for (int index = 0; index < event.getPointerCount(); index++) {
            PointF origin = swipeOrigins.get(event.getPointerId(index));
            if (origin == null) continue;
            dx += event.getX(index) - origin.x;
            dy += event.getY(index) - origin.y;
            counted++;
        }
        return counted < 2 ? null : new float[] {dx / counted, dy / counted};
    }

    boolean usesFloatingKeyboardTap() {
        return FingerTapGesture.FLOATING_KEYBOARD.equals(game.prefConfig.threeFingerTap) ||
                FingerTapGesture.FLOATING_KEYBOARD.equals(game.prefConfig.fourFingerTap);
    }

    void invalidateFloatingTap() {
        if (floatingTap.isStarted()) floatingTap.invalidate();
    }

    // Recognise the shortcut before desktop zoom or native touch forwards the third pointer.
    // One- and two-finger input stays live. Once this takes over, cancel it on the host.
    boolean handleFloatingKeyboardTap(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            floatingTap.reset();
            floatingTapOrigins.clear();
            floatingTapMoved = false;
            floatingTapFingerLifted = false;
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int index = event.getActionIndex();
            // Nightsky: fingers close together can be reported as one blob that splits and joins, or as a palm, so a
            // finger lifting before the tap has started and any finger-like tool type no longer spoil the tap.
            if ((floatingTapFingerLifted && floatingTap.isStarted()) || !fingerLikeTool(event.getToolType(index))) {
                floatingTapMoved = true;
            }
            floatingTapOrigins.put(event.getPointerId(index), new PointF(event.getX(index), event.getY(index)));
        }

        float slop = (game.prefConfig.fingerShortcuts.hasSwipes() ? SWIPE_TAP_SLOP_DP : FLOATING_TAP_SLOP_DP)
                * game.getResources().getDisplayMetrics().density;
        if (!floatingTapMoved && action != MotionEvent.ACTION_CANCEL) {
            for (int index = 0; index < event.getPointerCount(); index++) {
                PointF origin = floatingTapOrigins.get(event.getPointerId(index));
                if (origin == null) continue;
                for (int history = 0; history < event.getHistorySize(); history++) {
                    floatingTapMoved |= exceededTapSlop(origin, event.getHistoricalX(index, history),
                            event.getHistoricalY(index, history), slop);
                }
                floatingTapMoved |= exceededTapSlop(origin, event.getX(index), event.getY(index), slop);
            }
        }
        // Some devices (seen on ColorOS) cancel the touches when three fingers land close together, taking them for
        // a system gesture or a palm. Such a cancel inside the tap window, with the fingers still, is the tap.
        // Nightsky: with swipes set for these fingers, a cancel could be the start of a swipe the phone then hides,
        // so it is no tap: the keyboard must not pop up while a swipe is being made.
        boolean cancelIsTap = action == MotionEvent.ACTION_CANCEL && floatingTap.isStarted() && !floatingTapMoved &&
                !game.prefConfig.fingerShortcuts.hasSwipes(Math.max(3, floatingTap.maxPointers()));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0 && !cancelIsTap) floatingTapMoved = true;

        if (action == MotionEvent.ACTION_POINTER_UP) floatingTapFingerLifted = true;
        if (!floatingTap.isStarted()) {
            // Nightsky: three fingers may take up to FLOATING_LIMIT_MS to land, and the tap is timed from the third one,
            // as the other finger taps are; timing it from the first finger made an ordinary tap on a big phone too slow.
            if (action != MotionEvent.ACTION_POINTER_DOWN || event.getPointerCount() != 3 || floatingTapMoved ||
                    event.getEventTime() - event.getDownTime() >= FingerTapGesture.FLOATING_LIMIT_MS) return false;
            game.touchInput.cancelTouchInput();
            floatingTap.start(event.getEventTime(), event.getPointerId(0), event.getX(0), event.getY(0));
        }

        floatingTap.pointers(event.getPointerCount());
        if (floatingTapMoved || (action == MotionEvent.ACTION_CANCEL && !cancelIsTap)) floatingTap.invalidate();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            int fingers = floatingTap.finish(event.getEventTime(), slop, FingerTapGesture.FLOATING_LIMIT_MS);
            if (fingers == 3) onFingerTap(game.prefConfig.threeFingerTap, 3);
            else if (fingers == 4) onFingerTap(game.prefConfig.fourFingerTap, 4);
            floatingTapOrigins.clear();
        }
        return true;
    }

    private static boolean fingerLikeTool(int toolType) {
        return toolType == MotionEvent.TOOL_TYPE_FINGER || toolType == MotionEvent.TOOL_TYPE_UNKNOWN ||
                toolType == 5; // TOOL_TYPE_PALM, which needs a newer SDK constant
    }

    private static boolean exceededTapSlop(PointF origin, float x, float y, float slop) {
        return Math.abs(x - origin.x) > slop || Math.abs(y - origin.y) > slop;
    }

    /** Whether the fingers on the screen can still be a three- or four-finger tap. */
    boolean fingerTapPossible(MotionEvent event) {
        return fingerTap.isPossible(event.getEventTime(),
                FINGER_TAP_SLOP_DP * game.getResources().getDisplayMetrics().density);
    }

    /**
     * Zoom mode takes every gesture of two or more fingers. Taps with three or four fingers still
     * run their shortcut, wherever they would without zoom mode.
     */
    void handleFingerTapInZoomMode(View view, MotionEvent event, int mode) {
        if (!game.grabbedInput || (game.modernController != null && game.modernController.isEditing())
                || (game.nativeTouchEnabled && !nativeTouchUnsupported && !game.prefConfig.multiTouchFingerTaps)) {
            return;
        }
        if (!fingerTap.isStarted() && (mode == TouchMode.OFF
                || (TouchMode.isRelative(mode) && !isInTrackpadArea(view, event)))) {
            return;
        }
        handleFingerTapGesture(event, 1f, 0f, 0f);
    }

    /** Own the whole multi-finger sequence so lifting in any order cannot leak mouse events. */
    private boolean handleFingerTapGesture(MotionEvent event, float coordScale, float coordOffsetX, float coordOffsetY) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) fingerTap.reset();
        if (!fingerTap.isStarted() && action == MotionEvent.ACTION_POINTER_DOWN &&
                event.getPointerCount() == 3 &&
                // Only fingers landing together tap: a third one beside two held thumbs is play.
                event.getEventTime() - event.getDownTime() < FingerTapGesture.TIME_LIMIT_MS &&
                (!FingerTapGesture.NONE.equals(game.prefConfig.threeFingerTap) ||
                        !FingerTapGesture.NONE.equals(game.prefConfig.fourFingerTap) ||
                        game.prefConfig.fingerShortcuts.hasSwipes())) {
            fingerTap.start(event.getEventTime(), event.getPointerId(0),
                    event.getX(0) * coordScale + coordOffsetX,
                    event.getY(0) * coordScale + coordOffsetY);
            for (TouchContext context : touchContextMap) {
                if (context != null) {
                    context.cancelTouch();
                    context.setPointerCount(0);
                }
            }
            if (game.trackpadPointer != null) game.trackpadPointer.stopMomentum();
        }
        if (!fingerTap.isStarted()) return false;

        fingerTap.pointers(event.getPointerCount());
        int tracked = event.findPointerIndex(fingerTap.pointerId());
        if (tracked >= 0) {
            for (int i = 0; i < event.getHistorySize(); i++) {
                fingerTap.move(event.getHistoricalX(tracked, i) * coordScale + coordOffsetX,
                        event.getHistoricalY(tracked, i) * coordScale + coordOffsetY);
            }
            fingerTap.move(event.getX(tracked) * coordScale + coordOffsetX,
                    event.getY(tracked) * coordScale + coordOffsetY);
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            // Some devices (seen on ColorOS) cancel the touches ~40 ms after the third finger lands, even
            // with their own three-finger gestures off, and then never deliver the lifts. A cancel that
            // arrives inside the tap window, with the fingers still, is the tap itself. From Android 13 only
            // a cancel the system flags as its own counts; older versions have no flag to check.
            boolean systemCancel = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                    || (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0;
            if (game.prefConfig.fingerTapOnCancel && systemCancel &&
                    !game.prefConfig.fingerShortcuts.hasSwipes(Math.max(3, fingerTap.maxPointers()))) {
                int fingers = fingerTap.finish(event.getEventTime(),
                        (game.prefConfig.fingerShortcuts.hasSwipes() ? SWIPE_TAP_SLOP_DP : FINGER_TAP_SLOP_DP)
                                * game.getResources().getDisplayMetrics().density);
                if (fingers == 3) onFingerTap(game.prefConfig.threeFingerTap, 3);
                else if (fingers == 4) onFingerTap(game.prefConfig.fourFingerTap, 4);
            } else {
                fingerTap.reset();
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0) {
                fingerTap.invalidate();
            }
            if (action == MotionEvent.ACTION_UP) {
                int fingers = fingerTap.finish(event.getEventTime(),
                        (game.prefConfig.fingerShortcuts.hasSwipes() ? SWIPE_TAP_SLOP_DP : FINGER_TAP_SLOP_DP)
                                * game.getResources().getDisplayMetrics().density);
                if (fingers == 3) onFingerTap(game.prefConfig.threeFingerTap, 3);
                else if (fingers == 4) onFingerTap(game.prefConfig.fourFingerTap, 4);
            }
        }
        return true;
    }

    private TouchContext getTouchContext(int actionIndex) {
        if (actionIndex < touchContextMap.length) {
            return touchContextMap[actionIndex];
        }
        else {
            return null;
        }
    }

    boolean handleFingerEvent(View view, MotionEvent event, int mode, boolean usesTrackpadGestures) {
        return handleFingerEvent(view, event, mode, usesTrackpadGestures, false, 1f, 0f, 0f);
    }

    boolean handleFingerEvent(View view, MotionEvent event, int mode, boolean usesTrackpadGestures,
                              boolean transformed, float coordScale, float coordOffsetX, float coordOffsetY) {
        if (game.modernController != null && game.modernController.isEditing()) {
            // Ignore presses while the on-screen controller's layout is being edited
            return true;
        }

        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            boolean outsideTrackpad = TouchMode.isRelative(mode) && (transformed
                    ? !isInTrackpadArea(event.getX(0) * coordScale + coordOffsetX + game.streamView.getX(),
                            event.getY(0) * coordScale + coordOffsetY + game.streamView.getY())
                    : !isInTrackpadArea(view, event));
            touchGestureIgnored = mode == TouchMode.OFF || outsideTrackpad;
        }
        if (touchGestureIgnored) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP ||
                    event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                touchGestureIgnored = false;
            }
            return true;
        }

        float nativeOffsetX = transformed ? coordOffsetX : GameNativeTouchSender.getStreamViewOffsetX(game, view);
        float nativeOffsetY = transformed ? coordOffsetY : GameNativeTouchSender.getStreamViewOffsetY(game, view);
        float gestureOffsetX = transformed ? coordOffsetX : 0f;
        float gestureOffsetY = transformed ? coordOffsetY : 0f;

        if (game.nativeTouchEnabled && !nativeTouchUnsupported) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                nativeTouchPointers.add(event.getPointerId(event.getActionIndex()));
            }
            if (nativeTouchPointers.isEmpty() && !fingerTap.isStarted()) {
                return true;
            }
            if (game.prefConfig.multiTouchFingerTaps) {
                boolean tapBefore = fingerTap.isStarted();
                if (handleFingerTapGesture(event, coordScale, gestureOffsetX, gestureOffsetY)) {
                    // The third finger starts a tap: the PC lets go of the two it already has,
                    // and the rest of the sequence stays here.
                    if (!tapBefore) {
                        game.conn.sendTouchEvent(MoonBridge.LI_TOUCH_EVENT_CANCEL_ALL, 0, 0, 0, 0, 0, 0,
                                MoonBridge.LI_ROT_UNKNOWN);
                        nativeTouchPointers.clear();
                    }
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        nativeTouchPointers.clear();
                    }
                    return true;
                }
            }
            if (GameNativeTouchSender.trySendTouchEvent(game, event, coordScale, nativeOffsetX, nativeOffsetY)) {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                    nativeTouchPointers.remove(event.getPointerId(event.getActionIndex()));
                } else if (action == MotionEvent.ACTION_CANCEL) {
                    nativeTouchPointers.clear();
                }
                return true;
            }
            nativeTouchPointers.clear();
            nativeTouchUnsupported = true;
            game.overlays.hostNotice(HostNotices.Notice.NATIVE_TOUCH_UNAVAILABLE, R.string.stream_native_touch_fallback);
        }

        // The touchpad gestures right-click on a two-finger tap themselves.
        boolean rightTap = game.prefConfig.touchscreenTrackpad && !usesTrackpadGestures &&
                twoFingerTap.onTouch(event, game.getResources().getDisplayMetrics().density);
        if (!usesFloatingKeyboardTap() && handleFingerTapGesture(event, coordScale, gestureOffsetX, gestureOffsetY)) return true;
        // Direct touch and the trackpad gestures send their moves themselves, past TrackpadPointer.
        if (usesTrackpadGestures || !game.prefConfig.touchscreenTrackpad) game.touchInput.noteOtherPointer();

        // If this is the parent view, we'll offset our coordinates to appear as if they
        // are relative to the StreamView like our StreamView touch events are.
        float xOffset, yOffset;
        if (transformed) {
            xOffset = coordOffsetX;
            yOffset = coordOffsetY;
        }
        else if (view != game.streamView && !game.prefConfig.touchscreenTrackpad) {
            xOffset = GameNativeTouchSender.getStreamViewOffsetX(game, view);
            yOffset = GameNativeTouchSender.getStreamViewOffsetY(game, view);
        }
        else {
            xOffset = 0.f;
            yOffset = 0.f;
        }

        int actionIndex = event.getActionIndex();

        int eventX = (int)(event.getX(actionIndex) * coordScale + xOffset);
        int eventY = (int)(event.getY(actionIndex) * coordScale + yOffset);

        TouchContext context = getTouchContext(actionIndex);
        if (touchContextMap[0] instanceof TrackpadContext) {
            ((TrackpadContext) touchContextMap[0]).observeThreeFingerTap(event, coordScale);
        }

        switch (event.getActionMasked())
        {
        case MotionEvent.ACTION_POINTER_DOWN:
        case MotionEvent.ACTION_DOWN:
            for (TouchContext touchContext : touchContextMap) {
                touchContext.setPointerCount(event.getPointerCount());
            }
            if (context == null) {
                return false;
            }
            context.touchDownEvent(eventX, eventY, event.getEventTime(), true);
            break;
        case MotionEvent.ACTION_POINTER_UP:
        case MotionEvent.ACTION_UP:
            boolean palm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0;
            if (context != null) {
                if (palm) {
                    context.cancelTouch();
                }
                else {
                    context.touchUpEvent(eventX, eventY, event.getEventTime());
                }
            }

            for (TouchContext touchContext : touchContextMap) {
                touchContext.setPointerCount(event.getPointerCount() - 1);
            }
            if (actionIndex > 0 && event.getPointerCount() == 3 && !palm
                    && touchContextMap[0] instanceof TrackpadContext) {
                ((TrackpadContext) touchContextMap[0]).middleTapAfterLift(event.getEventTime());
            }
            if (context == null) {
                return false;
            }
            if (actionIndex == 0 && event.getPointerCount() > 1 && !context.isCancelled()) {
                // The original secondary touch now becomes primary
                context.touchDownEvent(
                        (int)(event.getX(1) * coordScale + xOffset),
                        (int)(event.getY(1) * coordScale + yOffset),
                        event.getEventTime(), false);
            }
            if (actionIndex < touchContextMap.length && event.getPointerCount() > 2
                    && touchContextMap[1] instanceof TrackpadContext) {
                // The third finger shifts into index 1; its next move must not jump from the old finger's position.
                ((TrackpadContext) touchContextMap[1]).handOffPointer(
                        (int)(event.getX(2) * coordScale + xOffset),
                        (int)(event.getY(2) * coordScale + yOffset),
                        event.getEventTime());
            }
            break;
        case MotionEvent.ACTION_MOVE:
            // ACTION_MOVE is special because it always has actionIndex == 0
            // We'll call the move handlers for all indexes manually
            // First process the historical events
            for (int i = 0; i < event.getHistorySize(); i++) {
                for (TouchContext aTouchContextMap : touchContextMap) {
                    if (aTouchContextMap.getActionIndex() < event.getPointerCount())
                    {
                        aTouchContextMap.touchMoveEvent(
                                (int)(event.getHistoricalX(aTouchContextMap.getActionIndex(), i) * coordScale + xOffset),
                                (int)(event.getHistoricalY(aTouchContextMap.getActionIndex(), i) * coordScale + yOffset),
                                event.getHistoricalEventTime(i));
                    }
                }
            }

            // Now process the current values
            for (TouchContext aTouchContextMap : touchContextMap) {
                if (aTouchContextMap.getActionIndex() < event.getPointerCount())
                {
                    aTouchContextMap.touchMoveEvent(
                            (int)(event.getX(aTouchContextMap.getActionIndex()) * coordScale + xOffset),
                            (int)(event.getY(aTouchContextMap.getActionIndex()) * coordScale + yOffset),
                            event.getEventTime());
                }
            }
            break;
        case MotionEvent.ACTION_CANCEL:
            for (TouchContext aTouchContext : touchContextMap) {
                aTouchContext.cancelTouch();
                aTouchContext.setPointerCount(0);
            }
            break;
        default:
            return false;
        }
        if (rightTap) clickRightMouseButton();
        return true;
    }
}
