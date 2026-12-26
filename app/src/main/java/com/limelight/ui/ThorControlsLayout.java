package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.TextView;

import com.limelight.R;
import com.limelight.binding.input.DesktopControlsConfig;
import com.limelight.binding.video.UpscalingPolicy;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;
import java.util.EnumMap;
import java.util.function.Consumer;

/** ThorPad b219's pad-above-keyboard arrangement, adapted to PC streaming.
 * No Android navigation, accessibility, IME, or Shizuku controls are carried over.
 * Settings live inside this view: a Presentation context cannot safely create an Activity dialog.
 */
@SuppressLint("ViewConstructor")
final class ThorControlsLayout extends LinearLayout {
    private int TEXT, DIM, BLUE;
    private void palette(){TEXT=DIM=ThorTheme.text(getContext());BLUE=ThorTheme.accent(getContext());}
    private boolean hotkeysShown(){return !fullscreen && bindings.visible && !keyboardVisible;}
    private String settingsCategory="Appearance";
    private Runnable settingsReturn;
    private Runnable settingsExit = this::buildControls;
    private final Map<String,LinearLayout> settingsSections=new java.util.LinkedHashMap<>();
    private final Map<String,Button> categoryButtons=new java.util.LinkedHashMap<>();
    private ScrollView settingsScroll;
    private final DesktopControlsPanel.Sink sink;
    private final Consumer<DesktopControlsConfig> save;
    private static final int CONTROLS_GUTTER_DP = 12;
    private static final int TOOLBAR_HEIGHT_DP = 48;
    private static final int KEYBOARD_SIDE_GUTTER_DP = 10;
    private static final int KEYBOARD_VERTICAL_GUTTER_DP = 5;
    private final Runnable close;
    private DesktopControlsConfig config;
    private DesktopTrackpad pad;
    private ScrollStrip scrollStrip;
    /** Nightsky: the scroll pad takes this share of the trackpad row next to the trackpad, which takes 1. */
    private static final float SCROLL_PAD_WEIGHT = 0.475f;
    private AxisScrollPad scrollPadView;
    private final boolean[] buttonHeld = new boolean[6], padHeld = new boolean[6];
    private final List<Button> mouseButtons = new ArrayList<>(), modifierButtons = new ArrayList<>(), characterButtons = new ArrayList<>();
    private final Set<Integer> modifiers = new LinkedHashSet<>();
    private final Map<Object,Integer> heldModifierCodes=new HashMap<>();
    private final Set<Object> usedModifiers=new java.util.HashSet<>();
    private boolean capsLocked;
    private long lastShiftTap=-1;
    // Nightsky: holding the keyboard button locks every other button and the pad; tapping it unlocks them again.
    private boolean inputLocked;
    private boolean lockedTouchAllowed;
    private ThorGlyphButton keyboardToggle;
    // Nightsky: the Shift beside Win sends the right Shift; the one on the letter row sends the left one. Both share one armed state.
    private final Set<View> rightShiftButtons=new java.util.HashSet<>();
    private boolean shiftRight;
    private int hostShift(int code){return code==KeyEvent.KEYCODE_SHIFT_LEFT&&shiftRight?KeyEvent.KEYCODE_SHIFT_RIGHT:code;}
    // Nightsky: Ctrl, Alt and Win behave like Shift: hold = real key down, tap = armed for the next key, double tap = stays armed.
    private final Set<Integer> lockedModifiers=new LinkedHashSet<>();
    private final Map<Integer,Long> lastModifierTap=new HashMap<>();
    private final Map<Object, int[]> heldChords = new HashMap<>();
    private final Map<Integer, Integer> keyOwners = new HashMap<>();
    private final List<LinearLayout> keyboardRows = new ArrayList<>();
    private ScrollView keyboard;
    private LinearLayout fullscreenShortcuts;
    private ThorPerformanceView performance;
    private ThorPadStatsView padStats;
    private View hotkeyGrid;
    private final Map<Object,Integer> actionGamepad=new HashMap<>();
    private ThorBindings bindings;
    private final ThorHaptics haptics;
    private final ThorSounds sounds;
    private final ThorLiveIcons liveIcons;
    private final Map<Object,Integer> actionMouse = new HashMap<>();
    private MotionEvent edgeDown;
    private boolean edgeTracking, edgeConsumed, edgeLeft;
    private boolean keyboardVisible, symbols, extended, settingsVisible, active, numpad;
    private boolean fullscreen, fullscreenFn, fullscreenSymbols, fullscreenShortcutsVisible;
    private boolean feedbackInClick;

    private int scrollSpeed;

    /** Nightsky: only the keyboard, for showing on another screen (Remote Input's top screen). */
    private final boolean keyboardOnly;

    ThorControlsLayout(Context context, DesktopControlsConfig config, DesktopControlsPanel.Sink sink,
                       Consumer<DesktopControlsConfig> save, Runnable close) {
        this(context, config, sink, save, close, false);
    }

    /**
     * Nightsky: the bottom screen's keyboard by itself, with its own modifier and Fn state, sending through
     * {@code sink}. Nothing it does is saved.
     */
    public static LinearLayout keyboardOnly(Context context, DesktopControlsPanel.Sink sink) {
        ThorControlsLayout layout = new ThorControlsLayout(context, DesktopControlsConfig.loadDocked(context), sink,
                ignored -> { }, () -> { }, true);
        layout.setConnectionActive(true);
        return layout;
    }

    private ThorControlsLayout(Context context, DesktopControlsConfig config, DesktopControlsPanel.Sink sink,
                       Consumer<DesktopControlsConfig> save, Runnable close, boolean keyboardOnly) {
        super(context);palette();
        this.keyboardOnly = keyboardOnly;
        this.config = config.copy(); this.sink = sink; this.save = save; this.close = close;
        haptics = new ThorHaptics(context);
        sounds = new ThorSounds(context);
        liveIcons = new ThorLiveIcons(sink);
        keyboardVisible = keyboardOnly || !"trackpad".equals(config.mode);
        extended = prefs().getBoolean("thor_controls_extended_keys", false);
        numpad = prefs().getBoolean("thor_controls_numpad", false);
        gamepad = prefs().getBoolean("thor_controls_gamepad", false);
        wheel = prefs().getBoolean("thor_controls_wheel", false);
        scrollSpeed = prefs().getInt("thor_controls_scroll_speed", 100);
        setOrientation(VERTICAL); setBackground(ThorTheme.backdrop(getContext())); setMotionEventSplittingEnabled(true);
        bindings = ThorBindings.load(context);
        buildControls();
    }
    private android.content.SharedPreferences prefs() { return PreferenceManager.getDefaultSharedPreferences(getContext()); }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout row() { LinearLayout v = new LinearLayout(getContext()); v.setGravity(Gravity.CENTER_VERTICAL); v.setMotionEventSplittingEnabled(true); return v; }
    private LayoutParams weighted(float weight, int height) { LayoutParams p = new LayoutParams(0,height,weight); p.setMargins(dp(1),dp(1),dp(1),dp(1)); return p; }
    private GradientDrawable shape(int fill) { return ThorButtonShape.drawable(getContext(),fill==Color.BLACK?ThorTheme.surface(getContext()):fill,ThorTheme.line(getContext())); }
    private Button button(String text, String description, Runnable action) {
        return button(new Button(getContext()),text,description,action);
    }
    private Button button(Button b,String text,String description,Runnable action){
        b.setText(text); b.setTextSize(15); b.setAllCaps(false);
        b.setSoundEffectsEnabled(false);b.setHapticFeedbackEnabled(false);
        b.setTextColor(TEXT); b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(0,0,0,0); b.setIncludeFontPadding(false); b.setSingleLine(true); b.setFocusable(false); b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        Context context = getContext();
        int line = ThorTheme.line(context);
        int pressedLine = ThorTheme.flatGlass(context) ? ThorTheme.accent(context) : line;
        b.setBackground(ThorButtonShape.buttonStates(context, ThorTheme.surface(context), line, pressedLine));
        b.setContentDescription(description);
        if(settingsVisible)ThorStyle.button(b,false);
        b.setOnClickListener(v -> {
            feedback();
            boolean previous=feedbackInClick;feedbackInClick=true;
            try{action.run();}finally{feedbackInClick=previous;}
        }); return b;
    }
    private Button previewButton(String label,Runnable preview){
        Button b=button(label,label,preview);b.setOnClickListener(v->preview.run());return b;
    }
    // A short panel (the split screen at its smallest sizes) trims its fixed bars so the pad keeps its room.
    private boolean compact;
    private int dc(int dp){return dp(compact?Math.round(dp*.8f):dp);}
    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight){
        super.onSizeChanged(width,height,oldWidth,oldHeight);
        boolean now=height>0&&height<dp(300);
        if(now==compact)return;
        compact=now;
        if(!settingsVisible&&getChildCount()>0)post(()->{if(isAttachedToWindow()&&!settingsVisible)buildControls();});
    }
    private LayoutParams topButtonSize(LinearLayout top){LayoutParams size=new LayoutParams(dc(36),dc(36));if(top.getChildCount()>0)size.leftMargin=dp(3);return size;}
    private void persist() { config.mode = keyboardVisible ? "combined" : "trackpad"; save.accept(config.copy()); }
    // Nightsky: the on-screen gamepad copied from Peanuts Native, in place of the trackpad and keyboard while it is on.
    private boolean gamepad;
    private com.limelight.peanuts.TouchControls gamepadView;
    // Nightsky: wheel mode, a page of the gamepad of its own (its own layout and settings): a steering wheel for the left stick, pedals for LT / RT.
    private boolean wheel;
    private com.limelight.peanuts.TouchControls wheelView;
    private void toggleWheel() {
        feedback();
        wheel = !wheel; prefs().edit().putBoolean("thor_controls_wheel", wheel).apply();
        buildControls();
    }
    private boolean gamepadShown() { return gamepad && !fullscreen && !keyboardOnly; }
    private void toggleGamepad() {
        feedback();
        gamepad = !gamepad; prefs().edit().putBoolean("thor_controls_gamepad", gamepad).apply();
        buildControls();
    }
    /** Nightsky: the stream menu's Show / Hide gamepad and Edit gamepad layout (edit: the layout editor opens once it shows) */
    public void setGamepad(boolean on, boolean edit) {
        if (keyboardOnly) return;   // Remote Input's keyboard on the top screen has no gamepad
        boolean rebuild = false;
        if (on && fullscreen) { fullscreen = false; fullscreenFn = false; fullscreenSymbols = false; rebuild = true; }
        if (gamepad != on) { gamepad = on; prefs().edit().putBoolean("thor_controls_gamepad", on).apply(); rebuild = true; }
        if (rebuild) buildControls();
        if (on && edit && shownPad() != null) shownPad().editWhenReady();
    }
    /** Whether the panel's gamepad is on (the stream menu's switch) */
    public static boolean gamepadOn(android.content.Context c) {
        return PreferenceManager.getDefaultSharedPreferences(c).getBoolean("thor_controls_gamepad", false);
    }
    private View gamepadView() {
        com.limelight.peanuts.TouchControls other = wheel ? gamepadView : wheelView;
        if (other != null) other.release();   // the page not shown holds nothing
        com.limelight.peanuts.TouchControls view = wheel ? wheelView : gamepadView;
        if (view != null) {
            view.release();
            if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        } else {
            view = com.limelight.peanuts.TouchControls.forPanel(getContext(), new com.limelight.peanuts.TouchControls.Sink() {
                @Override public void pad(int buttons, byte lt, byte rt, short lx, short ly, short rx, short ry) { sink.gamepadPad(buttons, lt, rt, lx, ly, rx, ry); }
                @Override public void wheelMode(boolean usb) { sink.steeringWheel(usb); }
                @Override public boolean wheel(float steering, float gas, float brake) { return sink.steer(steering, gas, brake); }
                @Override public void cruising(boolean on) { sink.cruising(on); }
                @Override public boolean rumbling() { return sink.rumbling(); }
            }, sink.gamepadGame(), wheel);
            view.setContentDescription(wheel ? "Wheel" : "Gamepad");
            if (wheel) wheelView = view; else gamepadView = view;
        }
        return view;
    }
    /** The page of the gamepad showing now: the wheel's or the gamepad's */
    private com.limelight.peanuts.TouchControls shownPad() { return wheel ? wheelView : gamepadView; }
    private void buildControls() {
        palette();
        setBackground(ThorTheme.backdrop(getContext()));
        liveIcons.clear();
        releaseInputs(); scrollPadView = null; removeAllViews(); keyboardToggle = null; mouseButtons.clear(); modifierButtons.clear(); characterButtons.clear(); keyboardRows.clear();
        settingsVisible = false; settingsReturn=null; settingsExit=this::buildControls; keyboard = null;
        fullscreenShortcuts = null;
        performance = new ThorPerformanceView(getContext(), sink::streamStats);
        performance.fpsOnly = gamepadShown() && getResources().getConfiguration().screenWidthDp < 500;
        performance.setVisibility(bindings.performance ? VISIBLE : GONE);
        padStats = bindings.padStats && !keyboardOnly ? new ThorPadStatsView(getContext(), () -> sink.padStatsText(bindings.padStats, bindings.padStats && bindings.padMode == 0, bindings.padMode, !bindings.padHideFrameTime)) : null;
        if (!fullscreen && !keyboardOnly) addToolbar();

        LinearLayout padRow = row(); padRow.setPadding(dp(CONTROLS_GUTTER_DP),0,dp(CONTROLS_GUTTER_DP),dp(6));
        pad = new DesktopTrackpad(getContext(),config,new DesktopTrackpad.Sink(){
            public void move(float x,float y){sink.move(x,y);}
            public void scroll(float v,float h){sink.scroll(v,h);}
            public void mouseButton(int b,boolean down){mouse(b,down,true);}
        },true);
        pad.setScrollOptions(bindings.twoFingerSpeed,bindings.scrollMomentum);
        hotkeyGrid=null;if(hotkeysShown()){hotkeyGrid=buildHotkeys();padRow.addView(hotkeyGrid,new LayoutParams(-2,-1));}
        scrollStrip = new ScrollStrip(getContext());
        LayoutParams strip = new LayoutParams(dp(44),-1);
        strip.setMargins(bindings.scrollLeft?0:dp(6),0,bindings.scrollLeft?dp(6):0,0);
        if (fullscreen) strip.width = dp(34);
        if(bindings.scrollLeft)padRow.addView(scrollStrip,strip);
        if(!fullscreen&&!keyboardOnly&&bindings.padScroll){
            LayoutParams side=new LayoutParams(0,-1,SCROLL_PAD_WEIGHT*bindings.scrollPadWidth/100f);
            side.setMargins(hotkeysShown()&&!bindings.scrollLeft?dp(6):0,0,dp(6),0);
            padRow.addView(axisScrollPad(),side);
        }
        LayoutParams padSize=new LayoutParams(0,-1,1);if(hotkeysShown()&&scrollPadView==null)padSize.setMargins(dp(6),0,0,0);
        View padHolder = fullscreen ? fullscreenPad() : padWithStats();
        padRow.addView(padHolder, padSize);
        if(!bindings.scrollLeft)padRow.addView(scrollStrip,strip);
        if (gamepadShown()) addView(gamepadView(), new LayoutParams(-1, 0, 1));
        else if (!fullscreen && !keyboardOnly) addView(padRow, new LayoutParams(-1, 0, 1));

        keyboard = new ScrollView(getContext());
        keyboard.setFillViewport(true);
        keyboard.setClipToPadding(false);
        keyboard.setMotionEventSplittingEnabled(true);
        keyboard.setContentDescription("PC keyboard");
        keyboard.setVisibility(fullscreen || keyboardVisible ? VISIBLE : GONE);

        LinearLayout keys = new LinearLayout(getContext());
        keys.setOrientation(VERTICAL);
        keys.setMotionEventSplittingEnabled(true);
        boolean inPadFrame = keyboardVisible && !fullscreen && !keyboardOnly;
        int side = inPadFrame ? 0 : dp(KEYBOARD_SIDE_GUTTER_DP), vertical = inPadFrame ? 0 : dp(KEYBOARD_VERTICAL_GUTTER_DP);
        keys.setPadding(side, vertical, side, vertical);
        keys.setGravity(Gravity.CENTER);
        keyboard.addView(keys, new ScrollView.LayoutParams(-1, (keyboardVisible && !fullscreen && !keyboardOnly) || numpad ? -1 : -2));
        buildKeys(keys);

        boolean glass = ThorTheme.flatGlass(getContext());
        android.graphics.Typeface legend = glass
                ? android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL) : null;
        for (LinearLayout keyboardRow : keyboardRows) {
            for (int i = 0; i < keyboardRow.getChildCount(); i++) {
                ThorKeyButton key = (ThorKeyButton) keyboardRow.getChildAt(i);
                LayoutParams size = (LayoutParams) key.getLayoutParams();
                size.setMargins(0, 0, 0, 0);
                key.setKeycapInsets(dp(1), dp(1));
                if (glass) key.setTypeface(legend);
            }
        }
        if (keyboardOnly) {
            addView(keyboard, new LayoutParams(-1, 0, 1));
        } else if (fullscreen) {
            addView(keyboard, new LayoutParams(-1, 0, 3));
            addView(padRow, new LayoutParams(-1, 0, 2));
        } else if(gamepadShown()){keyboard.setVisibility(GONE);
        } else if(keyboardVisible){padHolder.setVisibility(GONE);scrollStrip.setVisibility(GONE);if(scrollPadView!=null)scrollPadView.setVisibility(GONE);padRow.addView(keyboard,new LayoutParams(0,-1,1));}
        else addView(keyboard,new LayoutParams(-1,0));

        if (!fullscreen && !keyboardOnly) addNormalBottomControls();
        refreshModifiers();
        setConnectionActive(active);
        applyInputLock();
        requestLayout();
    }
    private void setInputLocked(boolean locked){
        if(inputLocked==locked)return;
        inputLocked=locked;
        if(locked)releaseInputs();
        applyInputLock();
    }
    /** Dims everything but the keyboard button while locked and puts a padlock on that button. */
    private void applyInputLock(){
        if(keyboardToggle!=null)keyboardToggle.setLocked(inputLocked);
        dimLocked(this);
    }
    private void dimLocked(View view){
        if(view==keyboardToggle)return;
        if(view instanceof ViewGroup&&containsView((ViewGroup)view,keyboardToggle)){
            view.setAlpha(1f);
            ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)dimLocked(group.getChildAt(i));
            return;
        }
        if(view!=this)view.setAlpha(inputLocked?.35f:1f);
    }
    private static boolean containsView(ViewGroup group,View target){
        if(target==null)return false;
        for(View v=target;v!=null;){ViewParent parent=v.getParent();if(parent==group)return true;v=parent instanceof View?(View)parent:null;}
        return false;
    }

    private void addToolbar() {
        LinearLayout header = row();
        header.setPadding(dp(CONTROLS_GUTTER_DP), dc(6), dp(CONTROLS_GUTTER_DP), dc(6));
        header.setContentDescription("Bottom toolbar");
        header.setBackground(ThorTheme.header(getContext(), ThorTheme.dark(getContext()) ? Color.BLACK : ThorTheme.surface(getContext())));
        header.addView(statusRow(), new LayoutParams(0, -1, 1));
        LinearLayout top = row();
        Button hotkeys = button(new ThorGlyphButton(getContext(),"grid"),"","Show or hide hotkeys",this::toggleHotkeys);hotkeys.setTextSize(20);hotkeys.setTextColor(TEXT);if(!bindings.topHidden(ThorBindings.TOP_HOTKEYS))top.addView(hotkeys,topButtonSize(top));
        Button gamepadToggle = button(new ThorGlyphButton(getContext(),"gamepad"),"","Show or hide the gamepad",this::toggleGamepad);
        gamepadToggle.setTextColor(TEXT);ThorStyle.button(gamepadToggle,false);androidx.core.view.ViewCompat.setStateDescription(gamepadToggle,gamepad?"On":"Off");top.addView(gamepadToggle,topButtonSize(top));
        if(gamepadShown()){   // Nightsky: wheel mode, only while the gamepad shows
            Button wheelToggle = button(new ThorGlyphButton(getContext(),"wheel"),"","Wheel mode",this::toggleWheel);
            wheelToggle.setTextColor(TEXT);ThorStyle.button(wheelToggle,false);androidx.core.view.ViewCompat.setStateDescription(wheelToggle,wheel?"On":"Off");top.addView(wheelToggle,topButtonSize(top));
        }
        Button fn = button("Fn",getContext().getString(R.string.thor_extended_keys),()->{
            feedback();
            extended = !extended; prefs().edit().putBoolean("thor_controls_extended_keys",extended).apply();
            // Nightsky: with Remote Input's keyboard on the top screen, Fn changes that keyboard instead.
            if (sink.keyboardOnOtherScreen()) { sink.otherScreenKeyboardChanged(); return; }
            keyboardVisible = true; persist(); buildControls();
        }); fn.setTextColor(TEXT); fn.setTextSize(12); if(!bindings.topHidden(ThorBindings.TOP_FN))top.addView(fn,topButtonSize(top));
        // Nightsky: swaps the letter keys for a number pad (real numpad keys, Num Lock included).
        Button num = button("123", "Number pad", () -> {
            feedback();
            numpad = !numpad; prefs().edit().putBoolean("thor_controls_numpad", numpad).apply();
            if (sink.keyboardOnOtherScreen()) { sink.otherScreenKeyboardChanged(); return; }
            keyboardVisible = true; persist(); buildControls();
        }); num.setTextColor(TEXT); num.setTextSize(12); // Nightsky: a toggle on the top row is not lit up when on; the keyboard it switches shows its state.
        ThorStyle.button(num, false); androidx.core.view.ViewCompat.setStateDescription(num, numpad ? "On" : "Off"); if(!bindings.topHidden(ThorBindings.TOP_NUMPAD))top.addView(num, topButtonSize(top));
        Button bottom=button(new ThorGlyphButton(getContext(),"rows"),"","Show or hide extra bottom buttons",()->{bindings.bottomVisible=!bindings.bottomVisible;bindings.save(getContext());buildControls();});bottom.setTextSize(18);bottom.setTextColor(TEXT);if(!bindings.topHidden(ThorBindings.TOP_ROWS))top.addView(bottom,topButtonSize(top));
        // Nightsky: shows the two-way scroll pad over the left of the trackpad.
        Button scrollPadToggle=button(new ThorGlyphButton(getContext(),"scrollpad"),"","Show or hide the scroll pad",()->{feedback();bindings.padScroll=!bindings.padScroll;bindings.save(getContext());buildControls();});
        scrollPadToggle.setTextColor(TEXT);ThorStyle.button(scrollPadToggle,false);androidx.core.view.ViewCompat.setStateDescription(scrollPadToggle,bindings.padScroll?"On":"Off");if(!bindings.topHidden(ThorBindings.TOP_SCROLL))top.addView(scrollPadToggle,topButtonSize(top));
        Button gear=button(new ThorGlyphButton(getContext(),"settings"),"",getContext().getString(R.string.desktop_controls_customize),()->{if(gamepadShown()&&shownPad()!=null)shownPad().showSettings();else showSettings();});gear.setTextSize(17);
        top.addView(gear,topButtonSize(top));
        Button expand = button(new ThorGlyphButton(getContext(), "fullscreen"), "",
                "Enter fullscreen", this::toggleFullscreen);
        if(!bindings.topHidden(ThorBindings.TOP_FULLSCREEN))top.addView(expand, topButtonSize(top));
        Button x = button(new ThorGlyphButton(getContext(),"close"),"",getContext().getString(R.string.desktop_controls_hide),()->{releaseInputs();close.run();}); x.setTextColor(TEXT);x.setTextSize(18);
        if (bindings.holdHideToQuit || sink.phoneHaptics()) {
            x.setOnLongClickListener(view -> {
                feedback();
                releaseInputs();
                sink.quitStream();
                return true;
            });
            androidx.core.view.ViewCompat.replaceAccessibilityAction(x,
                    androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK,
                    getContext().getString(R.string.thor_quit_stream_action),
                    (view, arguments) -> view.performLongClick());
        }
        top.addView(x,topButtonSize(top));
        if(ThorTheme.dark(getContext())){for(int i=0;i<top.getChildCount();i++){Button icon=(Button)top.getChildAt(i);StateListDrawable states=new StateListDrawable();states.addState(new int[]{android.R.attr.state_pressed},ThorButtonShape.drawable(getContext(),0xff151515,0xff282828));states.addState(new int[]{},ThorButtonShape.drawable(getContext(),Color.BLACK,0xff282828));icon.setBackground(states);}}
        header.addView(top, new LayoutParams(-2, -1));
        addView(header, new LayoutParams(-1, dp(TOOLBAR_HEIGHT_DP)));
        View toolbarLine = divider("Bottom toolbar divider");
        if (ThorTheme.dark(getContext())) toolbarLine.setBackgroundColor(0xff282828);
        LayoutParams size = new LayoutParams(-1, dp(1));
        size.bottomMargin = dp(6);
        addView(toolbarLine, size);
    }

    private LinearLayout statusRow() {
        LinearLayout statusRow = row();
        statusRow.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        ThorStatusView status = new ThorStatusView(getContext(), bindings.clock24,
                bindings.batteryNumber, bindings.batteryColors);
        statusRow.addView(status, new LayoutParams(-2, -1));
        performance.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        performance.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LayoutParams statsSize = new LayoutParams(-2, -1);
        statsSize.leftMargin = dp(10);
        statusRow.addView(performance, statsSize);
        return statusRow;
    }

    /** Nightsky: the trackpad, with the stream stats over its top left corner when they are turned on. */
    private View padWithStats() {
        if (padStats == null) return pad;
        FrameLayout surface = new FrameLayout(getContext());
        surface.setMotionEventSplittingEnabled(true);
        surface.addView(pad, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams size = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        size.setMargins(dp(10), dp(8), dp(10), dp(8));
        surface.addView(padStats, size);
        return surface;
    }

    /** Nightsky: the two-way scroll pad, its own panel beside the trackpad; it shares the scroll strip's speed, direction and momentum. */
    private AxisScrollPad axisScrollPad() {
        AxisScrollPad axisPad = new AxisScrollPad(getContext(), (v, h) -> sink.scroll(v, h), scrollSpeed,
                config.naturalScroll, bindings.scrollMomentum, this::scrollTick);
        if (ThorTheme.flatGlass(getContext())) axisPad.setBackground(ThorButtonShape.glassScrollPad(getContext()));
        else if (ThorTexturedSurface.enabled(getContext())) axisPad.setBackground(new ThorTexturedSurface(getContext()));
        else axisPad.setBackground(shape(Color.BLACK));
        this.scrollPadView = axisPad;
        return axisPad;
    }

    /** A scroll tick felt on the panel, without the click sound a press makes. */
    private void scrollTick() {
        if (!bindings.scrollHaptics) return;
        if (sink.phoneHaptics()) {
            if (bindings.haptics || !bindings.hapticsChosen) { Haptics.perform(this, Haptics.Kind.STEP); haptics.pulse(true, bindings.hapticIntensity); }
        } else haptics.pulse(bindings.haptics, bindings.hapticIntensity);
    }

    private View fullscreenPad() {
        FrameLayout surface = new FrameLayout(getContext());
        surface.setMotionEventSplittingEnabled(true);
        surface.addView(pad, new FrameLayout.LayoutParams(-1, -1));
        if (padStats != null) {
            // Right of the mouse buttons (and of the shortcuts while they are open), and under the battery and
            // clock row, so none of them is covered.
            FrameLayout.LayoutParams size = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            size.setMargins(dp(fullscreenShortcutsVisible ? 216 : 62), dp(34), dp(8), dp(6));
            surface.addView(padStats, size);
        }

        LinearLayout overlay = row();
        overlay.setGravity(Gravity.TOP | Gravity.LEFT);
        overlay.setPadding(dp(5), dp(5), dp(5), dp(5));
        LinearLayout mouseColumn = verticalControls();
        overlay.addView(mouseColumn, new LayoutParams(dp(44), -1));
        if (config.mouseButtons) {
            fullscreenMouseButton(mouseColumn, 0, "L", "Bottom left button");
            fullscreenMouseButton(mouseColumn, 1, "M", "Bottom middle button");
            fullscreenMouseButton(mouseColumn, 2, "R", "Bottom right button");
        }
        Button shortcuts = button(new ThorGlyphButton(getContext(), "rows"), "",
                "Show or hide fullscreen shortcuts", () -> {
                    fullscreenShortcutsVisible = !fullscreenShortcutsVisible;
                    buildControls();
                });
        ThorStyle.button(shortcuts, fullscreenShortcutsVisible);
        mouseColumn.addView(shortcuts, columnButtonSize());

        if (fullscreenShortcutsVisible) {
            overlay.setPadding(0, 0, 0, 0);
            fullscreenShortcuts = verticalControls();
            fullscreenShortcuts.setContentDescription("Fullscreen shortcuts");
            LayoutParams size = new LayoutParams(dp(152), -1);
            size.leftMargin = dp(4);
            overlay.addView(fullscreenShortcuts, size);
            for (int y = 0; y < 3; y++) {
                LinearLayout shortcutsRow = row();
                fullscreenShortcuts.addView(shortcutsRow, new LayoutParams(-1, 0, 1));
                for (int x = 0; x < 2; x++) {
                    int slot = y * 2 + x;
                    if (slot < bindings.extraBottomButtons.size()) {
                        Button button = addBottomButton(shortcutsRow, bindings.extraBottomButtons.get(slot),
                                "Extra bottom button " + (slot + 1));
                        formatFullscreenShortcut(button);
                    } else {
                        shortcutsRow.addView(new Space(getContext()), weighted(1, -1));
                    }
                }
            }
            LayoutParams surfaceSize = new LayoutParams(0, -1, 1);
            surfaceSize.leftMargin = dp(6);
            overlay.addView(surface, surfaceSize);
            FrameLayout.LayoutParams statusSize = new FrameLayout.LayoutParams(-1, dp(24));
            statusSize.setMargins(dp(8), dp(5), dp(5), 0);
            surface.addView(statusRow(), statusSize);
            return overlay;
        }

        surface.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        LayoutParams statusSize = new LayoutParams(0, dp(24), 1);
        statusSize.leftMargin = dp(8);
        overlay.addView(statusRow(), statusSize);
        return surface;
    }

    private void formatFullscreenShortcut(Button button) {
        String label = button.getText().toString().trim();
        String[] words = label.split("\\s+");
        if (words.length == 2) button.setText(words[0] + "\n" + words[1]);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(2), 0, dp(2), 0);
        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (android.os.Build.VERSION.SDK_INT >= 26 && !label.isEmpty()) {
            button.setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
        }
    }

    private LinearLayout verticalControls() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        column.setMotionEventSplittingEnabled(true);
        return column;
    }

    private LayoutParams columnButtonSize() {
        LayoutParams size = new LayoutParams(-1, 0, 1);
        size.setMargins(dp(1), dp(1), dp(1), dp(1));
        return size;
    }

    private void fullscreenMouseButton(LinearLayout column, int index, String label, String position) {
        column.addView(bottomButton(bindings.bottomButtons[index], position, label), columnButtonSize());
    }

    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        fullscreenFn = false;
        fullscreenSymbols = false;
        buildControls();
    }

    private void addNormalBottomControls() {
        if(bindings.bottomVisible&&!bindings.extraBottomButtons.isEmpty()){
            LinearLayout extra=new LinearLayout(getContext());extra.setOrientation(VERTICAL);extra.setContentDescription("Extra bottom buttons");extra.setPadding(dp(CONTROLS_GUTTER_DP)-dp(1),0,dp(CONTROLS_GUTTER_DP)-dp(1),0);
            int perRow = bindings.extraPerRow;
            for (int start = 0; start < bindings.extraBottomButtons.size(); start += perRow) {
                LinearLayout buttons = row();
                int end = Math.min(start + perRow, bindings.extraBottomButtons.size());
                for (int i = start; i < end; i++) {
                    Button button = addBottomButton(buttons, bindings.extraBottomButtons.get(i),
                            "Extra bottom button " + (i + 1));
                    if (perRow > ThorBindings.DEFAULT_EXTRA_PER_ROW) {
                        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    }
                }
                extra.addView(buttons, new LayoutParams(-1, dc(40)));
            }LayoutParams extraSize=new LayoutParams(-1,-2);extraSize.bottomMargin=dp(6);if(bindings.extraAtTop)addView(extra,2,extraSize);else addView(extra,extraSize);
        }
        // Nightsky: the gamepad hides the mouse buttons and the keyboard button.
        if (gamepadShown()) return;
        LinearLayout footer = row(); footer.setPadding(dp(CONTROLS_GUTTER_DP)-dp(1),0,dp(CONTROLS_GUTTER_DP)-dp(1),dp(8));
        if(config.mouseButtons) {
            addBottomButton(footer,bindings.bottomButtons[0],"Bottom left button");
            if(config.middleButton) addBottomButton(footer,bindings.bottomButtons[1],"Bottom middle button");
            addBottomButton(footer,bindings.bottomButtons[2],"Bottom right button");
        }
        ThorGlyphButton kbGlyph = new ThorGlyphButton(getContext(),"keyboard");
        keyboardToggle = kbGlyph;
        Button kb = button(kbGlyph,"",getContext().getString(R.string.thor_toggle_keyboard),()->{
            if (inputLocked) { setInputLocked(false); return; }
            toggleKeyboard();
        }); kb.setTextSize(23); kb.setTextColor(TEXT);
        kb.setOnLongClickListener(v -> { feedback(); setInputLocked(!inputLocked); return true; });
        if(!config.mouseButtons){View spacer=new View(getContext());footer.addView(spacer,new LayoutParams(0,1,1));footer.addView(kb,new LayoutParams(dp(58),-1));}
        else footer.addView(kb,weighted(.65f,-1));
        addView(footer,new LayoutParams(-1,dc(52)));
    }
    private LinearLayout keyRow(LinearLayout keys) { LinearLayout r = row(); // Nightsky: in the trackpad's place the rows share its height (50 dp at least), as the trackpad fills it.
        boolean fillsPad=keyboardVisible&&!fullscreen&&!keyboardOnly;keys.addView(r,fillsPad?new LayoutParams(-1,dp(50),1):new LayoutParams(-1,dp(50))); keyboardRows.add(r); return r; }
    private void key(LinearLayout row,String label,int code,float weight) {
        Button b=button(code==KeyEvent.KEYCODE_ENTER?new ThorKeyboardIconButton(getContext(),false):new ThorKeyButton(getContext()),label,label,()->send(code));
        heldKey(b, code);
        ThorStyle.keycap(b,code==KeyEvent.KEYCODE_SPACE?2:((code>=KeyEvent.KEYCODE_A&&code<=KeyEvent.KEYCODE_Z)||(code>=KeyEvent.KEYCODE_0&&code<=KeyEvent.KEYCODE_9))?1:0,false);
        if((code>=KeyEvent.KEYCODE_A&&code<=KeyEvent.KEYCODE_Z)||(code>=KeyEvent.KEYCODE_0&&code<=KeyEvent.KEYCODE_9)||code==KeyEvent.KEYCODE_COMMA||code==KeyEvent.KEYCODE_MINUS||code==KeyEvent.KEYCODE_PERIOD){b.setTag(code);characterButtons.add(b);}
        row.addView(b,weighted(weight,-1));
    }
    private void key(LinearLayout row,String label,int code) { key(row,label,code,1); }
    private void mod(LinearLayout row,String label,int code,float weight) { mod(row,label,code,weight,false); }
    private void mod(LinearLayout row,String label,int code,float weight,boolean right) {
        Button b = button(code==KeyEvent.KEYCODE_SHIFT_LEFT?new ThorKeyboardIconButton(getContext(),true):new ThorKeyButton(getContext()),label,label,()->{
            if(code==KeyEvent.KEYCODE_SHIFT_LEFT)shiftTapped(true);
            else modifierTapped(code);
        });
        ThorStyle.keycap(b,0,false);b.setTag(code); b.setTextColor(TEXT); modifierButtons.add(b); row.addView(b,weighted(weight,-1));
        // Nightsky: Shift always works as a real Shift: down while held (run in games, Shift+click); a quick tap arms it, a double tap is Caps Lock.
        if(right)rightShiftButtons.add(b);
        bindModifierHold(b,code);
    }
    /** A tap arms the modifier for the next key; a second tap inside the double-tap time keeps it armed until tapped again. */
    private void modifierTapped(int code){
        long now=android.os.SystemClock.uptimeMillis();Long last=lastModifierTap.get(code);
        if(lockedModifiers.remove(code)){modifiers.remove(code);lastModifierTap.remove(code);}
        else if(code==KeyEvent.KEYCODE_META_LEFT&&last!=null&&now-last<=android.view.ViewConfiguration.getDoubleTapTimeout()){
            // A double tap on Win opens the Start menu instead of keeping Win armed.
            modifiers.remove(code);lastModifierTap.remove(code);sink.sendKeys(new int[]{KeyEvent.KEYCODE_META_LEFT});}
        else if(last!=null&&now-last<=android.view.ViewConfiguration.getDoubleTapTimeout()){lockedModifiers.add(code);modifiers.add(code);lastModifierTap.remove(code);}
        else{lastModifierTap.put(code,now);if(!modifiers.remove(code))modifiers.add(code);}
        refreshModifiers();
    }
    /** Clears armed modifiers after a key, except those kept armed by a double tap. */
    private void clearArmedModifiers(){modifiers.clear();modifiers.addAll(lockedModifiers);refreshModifiers();}
    private void shiftTapped(boolean sticky){
        long now=android.os.SystemClock.uptimeMillis();
        if(capsLocked){capsLocked=false;lastShiftTap=-1;modifiers.remove(KeyEvent.KEYCODE_SHIFT_LEFT);sink.sendKeys(new int[]{KeyEvent.KEYCODE_CAPS_LOCK});refreshModifiers();return;}
        if(lastShiftTap>=0&&now-lastShiftTap<=android.view.ViewConfiguration.getDoubleTapTimeout()){
            capsLocked=!capsLocked;lastShiftTap=-1;modifiers.remove(KeyEvent.KEYCODE_SHIFT_LEFT);
            sink.sendKeys(new int[]{KeyEvent.KEYCODE_CAPS_LOCK});
        }else{lastShiftTap=now;if(sticky&&!modifiers.remove(KeyEvent.KEYCODE_SHIFT_LEFT))modifiers.add(KeyEvent.KEYCODE_SHIFT_LEFT);}
        refreshModifiers();
    }
    private void noteModifierUse(){
        for(Object modifier:new ArrayList<>(heldModifierCodes.keySet()))if(heldModifierCodes.get(modifier)==KeyEvent.KEYCODE_META_LEFT&&!heldChords.containsKey(modifier))pressAction(modifier,ThorInputAction.key("",KeyEvent.KEYCODE_META_LEFT),false);
        usedModifiers.addAll(heldModifierCodes.keySet());lastShiftTap=-1;
    }
    private boolean modifierCode(int code){return code==KeyEvent.KEYCODE_SHIFT_LEFT||code==KeyEvent.KEYCODE_SHIFT_RIGHT||code==KeyEvent.KEYCODE_CTRL_LEFT||code==KeyEvent.KEYCODE_CTRL_RIGHT||code==KeyEvent.KEYCODE_ALT_LEFT||code==KeyEvent.KEYCODE_ALT_RIGHT||code==KeyEvent.KEYCODE_META_LEFT||code==KeyEvent.KEYCODE_META_RIGHT;}
    @SuppressLint("ClickableViewAccessibility")
    private void bindModifierHold(Button button,int code){
        int[] pointer={-1},generation={0};long[] started={0};boolean[] wasArmed={false};
        button.setOnTouchListener((view,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    releaseKey(view);pointer[0]=event.getPointerId(0);started[0]=event.getEventTime();wasArmed[0]=modifiers.remove(code);lastShiftTap=code==KeyEvent.KEYCODE_SHIFT_LEFT?lastShiftTap:-1;int serial=++generation[0];
                    heldModifierCodes.put(view,code);feedback();
                    if(code==KeyEvent.KEYCODE_META_LEFT){button.postDelayed(()->{if(generation[0]==serial&&heldModifierCodes.containsKey(view)&&!heldChords.containsKey(view))pressAction(view,ThorInputAction.key("",code),false);},android.view.ViewConfiguration.getLongPressTimeout());}
                    else{if(code==KeyEvent.KEYCODE_SHIFT_LEFT)shiftRight=rightShiftButtons.contains(view);pressAction(view,ThorInputAction.key("",hostShift(code)),false);}
                    view.setPressed(true);refreshModifiers();view.getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:
                    int index=event.findPointerIndex(pointer[0]);
                    if(code==KeyEvent.KEYCODE_SHIFT_LEFT){if(index<0){pointer[0]=-1;releaseKey(view);lastShiftTap=-1;}return true;}
                    if(index<0||event.getX(index)<-dp(8)||event.getX(index)>view.getWidth()+dp(8)||event.getY(index)<-dp(8)||event.getY(index)>view.getHeight()+dp(8)){pointer[0]=-1;releaseKey(view);}return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if(event.getPointerId(event.getActionIndex())!=pointer[0])return true;
                case MotionEvent.ACTION_UP:
                    boolean tap=pointer[0]>=0&&heldModifierCodes.containsKey(view)&&!usedModifiers.contains(view)&&event.getEventTime()-started[0]<=android.view.ViewConfiguration.getLongPressTimeout();
                    boolean windowsDown=heldChords.containsKey(view);pointer[0]=-1;releaseKey(view);
                    if(code!=KeyEvent.KEYCODE_SHIFT_LEFT){if(tap&&(code!=KeyEvent.KEYCODE_META_LEFT||!windowsDown)){if(wasArmed[0])modifiers.add(code);modifierTapped(code);}else if(wasArmed[0]&&lockedModifiers.contains(code)){modifiers.add(code);refreshModifiers();}}
                    // Nightsky: a quick Shift tap arms it for the next key or click (a tap on an armed Shift clears it), a double tap is Caps Lock.
                    if(code==KeyEvent.KEYCODE_SHIFT_LEFT){if(tap){if(wasArmed[0])modifiers.add(code);shiftTapped(true);}else lastShiftTap=-1;}return true;
                case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_OUTSIDE:
                    pointer[0]=-1;releaseKey(view);if(code==KeyEvent.KEYCODE_SHIFT_LEFT)lastShiftTap=-1;return true;
                default:return true;
            }
        });
    }
    private void refreshModifiers(){
        Context context = getContext();
        for (Button button : modifierButtons) {
            int code = (Integer) button.getTag();
            boolean chosen = modifiers.contains(code) || heldModifierCodes.containsValue(code)
                    || (code == KeyEvent.KEYCODE_SHIFT_LEFT && capsLocked);
            button.setTextColor(TEXT);
            button.setSelected(chosen);
            if (code == KeyEvent.KEYCODE_SHIFT_LEFT) button.setText(capsLocked ? "⇪" : "⇧");
            else if (button.getContentDescription() != null) button.setText(lockedModifiers.contains(code) ? button.getContentDescription() + " •" : button.getContentDescription());
            int fill = chosen ? ThorTheme.pressed(context) : ThorTheme.surface(context);
            int line = chosen ? BLUE : ThorTheme.line(context);
            button.setBackground(ThorTheme.flatGlass(context)
                    ? ThorButtonShape.buttonStates(context, fill, line, BLUE)
                    : ThorButtonShape.drawable(context, fill, line));
            ThorStyle.keycap(button, 0, chosen);
        }
        boolean shift=modifiers.contains(KeyEvent.KEYCODE_SHIFT_LEFT)||heldModifierCodes.containsValue(KeyEvent.KEYCODE_SHIFT_LEFT);
        boolean upper=capsLocked^shift;
        for(Button b:characterButtons){int code=(Integer)b.getTag();
            if(code>=KeyEvent.KEYCODE_A&&code<=KeyEvent.KEYCODE_Z)b.setText(String.valueOf((char)((upper?'A':'a')+code-KeyEvent.KEYCODE_A)));
            else if(code==KeyEvent.KEYCODE_COMMA)b.setText(shift?"\"":",");
            else if(code==KeyEvent.KEYCODE_MINUS)b.setText(shift?"_":"-");
            else if(code==KeyEvent.KEYCODE_PERIOD)b.setText(shift?"?":".");
            else {int digit=code-KeyEvent.KEYCODE_0;b.setText(shift?String.valueOf(")!@#$%^&*(".charAt(digit)):String.valueOf(digit));}
        }
    }
    private void send(int code) {
        if(!modifierCode(code))noteModifierUse();
        feedback();
        int[] chord = new int[modifiers.size()+1]; int i=0; for(int mod:modifiers)chord[i++]=hostShift(mod); boolean shifted=modifiers.contains(KeyEvent.KEYCODE_SHIFT_LEFT)||heldModifierCodes.containsValue(KeyEvent.KEYCODE_SHIFT_LEFT); chord[i]=shifted&&code==KeyEvent.KEYCODE_COMMA?KeyEvent.KEYCODE_APOSTROPHE:shifted&&code==KeyEvent.KEYCODE_PERIOD?KeyEvent.KEYCODE_SLASH:code;
        sink.sendKeys(chord); if(!config.lockModifiers)clearArmedModifiers();
    }
    private void toggleKeyboard(){
        if (fullscreen) {
            toggleFullscreen();
            return;
        }
        // Nightsky: in Remote Input the keyboard can open on the top screen; this screen stays as it is.
        if (!keyboardVisible && sink.keyboardOnOtherScreen()) {
            sink.toggleOtherScreenKeyboard();
            return;
        }
        keyboardVisible=!keyboardVisible;persist();buildControls();sink.screenPadChanged();
    }
    private void toggleHotkeys(){bindings.visible=!bindings.visible;bindings.save(getContext());buildControls();}
    private LinearLayout buildHotkeys(){
        LinearLayout grid=new ThorHotkeyGrid(getContext());grid.setMotionEventSplittingEnabled(true);grid.setContentDescription("Hotkey bar");
        Button profile=button(bindings.profile+" ▾","Hotkey profile: "+bindings.profile,()->showProfiles(this::buildControls));profile.setTextSize(11);profile.setEllipsize(android.text.TextUtils.TruncateAt.END);grid.addView(profile,new LayoutParams(-1,dp(28)));
        for(int y=0;y<5;y++){
            LinearLayout row=row();
            for(int x=0;x<3;x++){
                int slot=y*3+x;ThorInputAction action=bindings.hotkeys[slot];
                ThorIconButton icon=new ThorIconButton(getContext(),bindings.imagesVisible()?action.visual:ThorHotkeyVisual.NONE);icon.labelsVisible=bindings.hotkeyLabels||icon.visual.mode==ThorHotkeyVisual.Mode.NONE;liveIcons.add(icon);
                Button b=button(icon,emptyHotkey(action)?"":action.displayLabel(slot),emptyHotkey(action)?"Hotkey "+(slot+1)+": Empty":"Hotkey "+(slot+1)+": "+action.displayLabel(slot)+" · "+action.description(),()->pulse(action));
                if(icon.visual.mode!=ThorHotkeyVisual.Mode.NONE&&icon.visual.showLabel&&bindings.hotkeyLabels){b.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);b.setShadowLayer(dp(2),0,0,Color.BLACK);}
                b.setTextSize(12);b.setSingleLine(false);b.setMaxLines(2);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setPadding(dp(2),0,dp(2),ThorTheme.raised(getContext())&&icon.visual.mode!=ThorHotkeyVisual.Mode.NONE?dp(6):0);
                if(action.kind==ThorInputAction.Kind.KEY||action.kind==ThorInputAction.Kind.MOUSE||action.kind==ThorInputAction.Kind.GAMEPAD)bindHeldAction(b,action,false);
                row.addView(b,weighted(1,-1));
            }
            grid.addView(row,new LayoutParams(-1,0,1));
        }
        return grid;
    }
    @SuppressLint("ClickableViewAccessibility")
    private void heldKey(Button button,int...codes){bindHeldAction(button,new ThorInputAction(ThorInputAction.Kind.KEY,"",codes,0,true),true);}
    @SuppressLint("ClickableViewAccessibility")
    private void bindHeldAction(Button button,ThorInputAction action,boolean stickyModifiers){
        int[] ownerPointer={-1};
        button.setOnTouchListener((view,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    releaseKey(view);ownerPointer[0]=event.getPointerId(0);
                    if(action.hold){feedback();pressAction(view,action,stickyModifiers);}else pulse(action);
                    view.setPressed(true);view.getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:
                    int pointer=event.findPointerIndex(ownerPointer[0]);
                    if(pointer<0||event.getX(pointer)<-dp(8)||event.getX(pointer)>view.getWidth()+dp(8)||event.getY(pointer)<-dp(8)||event.getY(pointer)>view.getHeight()+dp(8))releaseKey(view);return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if(event.getPointerId(event.getActionIndex())!=ownerPointer[0])return true;
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_OUTSIDE:
                    ownerPointer[0]=-1;releaseKey(view);return true;
                default:return true;
            }
        });
    }
    private void pressAction(Object owner,ThorInputAction action,boolean stickyModifiers){
        boolean input=action.kind==ThorInputAction.Kind.MOUSE;
        if(action.kind==ThorInputAction.Kind.KEY)for(int code:action.keys)if(!modifierCode(code))input=true;
        if(input)noteModifierUse();
        if(action.kind==ThorInputAction.Kind.KEY){
            Set<Integer> chord=new LinkedHashSet<>();if(stickyModifiers)for(int mod:modifiers)chord.add(hostShift(mod));boolean shifted=stickyModifiers&&(modifiers.contains(KeyEvent.KEYCODE_SHIFT_LEFT)||heldModifierCodes.containsValue(KeyEvent.KEYCODE_SHIFT_LEFT));for(int code:action.keys)chord.add(shifted&&code==KeyEvent.KEYCODE_COMMA?KeyEvent.KEYCODE_APOSTROPHE:shifted&&code==KeyEvent.KEYCODE_PERIOD?KeyEvent.KEYCODE_SLASH:code);
            int[] held=new int[chord.size()];int index=0;
            boolean capsSent=false;
            for(int code:chord){held[index++]=code;int owners=keyOwners.getOrDefault(code,0);keyOwners.put(code,owners+1);if(owners==0){sink.key(code,true);if(code==KeyEvent.KEYCODE_CAPS_LOCK)capsSent=true;}}
            // A Caps Lock from a hotkey or bottom button toggles the host too: track it, or the letter legends showed the opposite case.
            if(capsSent){capsLocked=!capsLocked;lastShiftTap=-1;refreshModifiers();}
            heldChords.put(owner,held);if(stickyModifiers&&!config.lockModifiers)clearArmedModifiers();
        }else if(action.kind==ThorInputAction.Kind.GAMEPAD){boolean before=actionGamepad.containsValue(action.value);actionGamepad.put(owner,action.value);if(!before)sink.gamepad(action.value,true);}
        else if(action.kind==ThorInputAction.Kind.MOUSE){
            boolean before=mouseHeld(action.value);actionMouse.put(owner,action.value);if(!before)sink.mouseButton(action.value,true);
        }
    }
    private void pulse(ThorInputAction action){
        if(action.kind!=ThorInputAction.Kind.NONE)feedback();
        if(action.kind==ThorInputAction.Kind.KEY||action.kind==ThorInputAction.Kind.MOUSE||action.kind==ThorInputAction.Kind.GAMEPAD){Object owner=new Object();pressAction(owner,action,false);postDelayed(()->releaseOwner(owner),60);}
        else if(action.kind==ThorInputAction.Kind.WHEEL)sink.scroll(action.value,0);
        else if(action.kind==ThorInputAction.Kind.KEYBOARD)toggleKeyboard();
        else if(action.kind==ThorInputAction.Kind.HOTKEYS)toggleHotkeys();
        else if(action.kind==ThorInputAction.Kind.SCREEN_TAP&&action.point!=null)sink.tapScreen(action.point);
        else if(action.kind==ThorInputAction.Kind.STREAM_MENU&&action.streamItem!=null)sink.streamAction(action.streamItem);
    }
    private void releaseKey(View view){releaseOwner(view);view.setPressed(false);if(heldChords.isEmpty()&&actionMouse.isEmpty()&&actionGamepad.isEmpty()&&view.getParent()!=null)view.getParent().requestDisallowInterceptTouchEvent(false);}
    private void releaseOwner(Object owner){
        boolean modifierOwner=heldModifierCodes.remove(owner)!=null;usedModifiers.remove(owner);
        int[] held=heldChords.remove(owner);
        if(held!=null)for(int i=held.length-1;i>=0;i--){int owners=keyOwners.getOrDefault(held[i],0)-1;if(owners<=0){keyOwners.remove(held[i]);sink.key(held[i],false);}else keyOwners.put(held[i],owners);}
        Integer gamepad=actionGamepad.remove(owner);if(gamepad!=null&&!actionGamepad.containsValue(gamepad))sink.gamepad(gamepad,false);
        Integer mouse=actionMouse.remove(owner);if(mouse!=null&&!mouseHeld(mouse))sink.mouseButton(mouse,false);
        if(owner instanceof View)((View)owner).setPressed(false);if(modifierOwner)refreshModifiers();
    }
    private boolean mouseHeld(int button){return buttonHeld[button]||padHeld[button]||actionMouse.containsValue(button);}
    private void feedback(){feedback(Haptics.Kind.KEY);}
    /** A press felt on every control; on a phone it uses the touch channel and the buzz channel, on unless turned off. */
    private void feedback(Haptics.Kind kind){
        if(feedbackInClick)return;
        if(sink.phoneHaptics()){
            if(bindings.haptics||!bindings.hapticsChosen){Haptics.perform(this,kind);haptics.pulse(true,bindings.hapticIntensity);}
        }else haptics.pulse(bindings.haptics,bindings.hapticIntensity);
        sounds.play(bindings.sounds,bindings.soundVolume);
    }

    private void buildKeys(LinearLayout keys) {
        // Nightsky: the number pad has no function keys and no modifier row, just the pad and the arrows beside it.
        if (numpad) { addNumpadRows(keys); return; }
        if (!fullscreen && extended){
            LinearLayout f=keyRow(keys);for(int i=0;i<10;i++)key(f,"F"+(i+1),KeyEvent.KEYCODE_F1+i);
            f=keyRow(keys);String[] names={"F11","F12","Ins","Del","Home","End","PgUp","PgDn","PrtSc"};
            int[] codes={KeyEvent.KEYCODE_F11,KeyEvent.KEYCODE_F12,KeyEvent.KEYCODE_INSERT,KeyEvent.KEYCODE_FORWARD_DEL,KeyEvent.KEYCODE_MOVE_HOME,KeyEvent.KEYCODE_MOVE_END,KeyEvent.KEYCODE_PAGE_UP,KeyEvent.KEYCODE_PAGE_DOWN,KeyEvent.KEYCODE_SYSRQ};
            for(int i=0;i<codes.length;i++)key(f,names[i],codes[i]);
        }
        if (!hotkeysShown()) addKeyboardTopRow(keys);

        boolean showSymbols = fullscreen ? fullscreenSymbols : symbols;
        if (fullscreen && fullscreenFn) addFullscreenFunctionRows(keys);
        else addLetterRows(keys, showSymbols);

        LinearLayout footer = keyRow(keys);
        boolean symbolPage = showSymbols && !fullscreenFn;
        footer.addView(button(new ThorKeyButton(getContext()), symbolPage ? "abc" : "!#",
                symbolPage ? "Letters" : "Symbols", () -> {
                    if (fullscreen) {
                        fullscreenSymbols = fullscreenFn || !fullscreenSymbols;
                        fullscreenFn = false;
                    } else {
                        symbols = !symbols;
                    }
                    buildControls();
                }), weighted(1.5f, -1));
        if (fullscreen) {
            Button fn = button(new ThorKeyButton(getContext()), "Fn", "Toggle function keys", () -> {
                fullscreenFn = !fullscreenFn;
                buildControls();
            });
            ThorStyle.button(fn, fullscreenFn);
            footer.addView(fn, weighted(1.2f, -1));
        } else {
            // Nightsky: tap copies on the PC (Ctrl+C), double tap pastes the latest copied text, hold opens the clipboard.
            Button clipboardKey = button(new ThorClipboardButton(getContext()), "", "Clipboard", this::clipboardTapped);
            clipboardKey.setOnLongClickListener(v -> { feedback(); showClipboard(); return true; });
            footer.addView(clipboardKey, weighted(1.2f, -1));
        }
        key(footer, ",", KeyEvent.KEYCODE_COMMA);
        key(footer, "-", KeyEvent.KEYCODE_MINUS);
        key(footer, "Space", KeyEvent.KEYCODE_SPACE, 3);
        key(footer, ".", KeyEvent.KEYCODE_PERIOD);
        key(footer, "↵", KeyEvent.KEYCODE_ENTER, 1.5f);
    }

    /** A real number pad: Num / * - on top, 7-8-9, 4-5-6, 1-2-3, a wide 0 and ., with + and Enter two rows tall. */
    private void addNumpadRows(LinearLayout keys) {
        // Nightsky: the pad sits in the middle at the size of a real number pad's keys, never wider than that and
        // never taller than the room the keyboard has, so it fits a phone's panel at any size.
        LinearLayout holder = row();
        holder.setGravity(Gravity.CENTER);
        keys.addView(holder, new LayoutParams(-1, 0, 1));
        LinearLayout whole = new LinearLayout(getContext()) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int cap = dp(420);
                if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(widthSpec) > cap) {
                    widthSpec = MeasureSpec.makeMeasureSpec(cap, MeasureSpec.EXACTLY);
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        whole.setGravity(Gravity.CENTER_VERTICAL);
        whole.setMotionEventSplittingEnabled(true);
        holder.addView(whole, new LayoutParams(-1, -1));
        LinearLayout arrows = new LinearLayout(getContext());
        arrows.setOrientation(VERTICAL);
        whole.addView(arrows, new LayoutParams(0, -1, 3));
        View gap = new View(getContext());
        whole.addView(gap, new LayoutParams(0, 1, .4f));
        LinearLayout pad = row();
        whole.addView(pad, new LayoutParams(0, -1, 4));
        // Arrow keys in an inverted T, left of the pad and level with its bottom two rows, as on a keyboard.
        LinearLayout above = new LinearLayout(getContext());
        above.setOrientation(VERTICAL);
        arrows.addView(above, new LayoutParams(-1, 0, 3));
        if (fullscreen) {
            // The toolbar is hidden in fullscreen, so the way back to letters and out of fullscreen is here.
            above.addView(new View(getContext()), new LayoutParams(-1, 0, 1));
            LinearLayout tools = row();
            above.addView(tools, new LayoutParams(-1, 0, 1));
            tools.addView(button(new ThorKeyButton(getContext()), "abc", "Letters", () -> {
                numpad = false;
                prefs().edit().putBoolean("thor_controls_numpad", false).apply();
                buildControls();
            }), weighted(1, -1));
            tools.addView(button(new ThorGlyphButton.FullscreenKey(getContext()), "", "Exit fullscreen",
                    this::toggleFullscreen), weighted(1, -1));
        }
        LinearLayout upRow = row();
        arrows.addView(upRow, new LayoutParams(-1, 0, 1));
        upRow.addView(new View(getContext()), new LayoutParams(0, -1, 1));
        key(upRow, "↑", KeyEvent.KEYCODE_DPAD_UP, 1);
        upRow.addView(new View(getContext()), new LayoutParams(0, -1, 1));
        LinearLayout downRow = row();
        arrows.addView(downRow, new LayoutParams(-1, 0, 1));
        key(downRow, "←", KeyEvent.KEYCODE_DPAD_LEFT, 1);
        key(downRow, "↓", KeyEvent.KEYCODE_DPAD_DOWN, 1);
        key(downRow, "→", KeyEvent.KEYCODE_DPAD_RIGHT, 1);
        LinearLayout left = new LinearLayout(getContext());
        left.setOrientation(VERTICAL);
        pad.addView(left, new LayoutParams(0, -1, 3));
        Object[][][] rows = {
            {{"Num", KeyEvent.KEYCODE_NUM_LOCK}, {"/", KeyEvent.KEYCODE_NUMPAD_DIVIDE}, {"*", KeyEvent.KEYCODE_NUMPAD_MULTIPLY}},
            {{"7", KeyEvent.KEYCODE_NUMPAD_7}, {"8", KeyEvent.KEYCODE_NUMPAD_8}, {"9", KeyEvent.KEYCODE_NUMPAD_9}},
            {{"4", KeyEvent.KEYCODE_NUMPAD_4}, {"5", KeyEvent.KEYCODE_NUMPAD_5}, {"6", KeyEvent.KEYCODE_NUMPAD_6}},
            {{"1", KeyEvent.KEYCODE_NUMPAD_1}, {"2", KeyEvent.KEYCODE_NUMPAD_2}, {"3", KeyEvent.KEYCODE_NUMPAD_3}},
            {{"0", KeyEvent.KEYCODE_NUMPAD_0, 2}, {".", KeyEvent.KEYCODE_NUMPAD_DOT}}};
        for (Object[][] keyRow : rows) {
            LinearLayout r = row();
            left.addView(r, new LayoutParams(-1, 0, 1));
            for (Object[] entry : keyRow) key(r, (String) entry[0], (Integer) entry[1], entry.length > 2 ? (Integer) entry[2] : 1);
        }
        LinearLayout right = new LinearLayout(getContext());
        right.setOrientation(VERTICAL);
        pad.addView(right, new LayoutParams(0, -1, 1));
        Object[][] tall = {{"-", KeyEvent.KEYCODE_NUMPAD_SUBTRACT, 1}, {"+", KeyEvent.KEYCODE_NUMPAD_ADD, 2}, {"↵", KeyEvent.KEYCODE_NUMPAD_ENTER, 2}};
        for (Object[] entry : tall) {
            LinearLayout temp = row();
            key(temp, (String) entry[0], (Integer) entry[1], 1);
            View keyView = temp.getChildAt(0);
            temp.removeView(keyView);
            LayoutParams size = new LayoutParams(-1, 0, (Integer) entry[2]);
            size.setMargins(dp(1), dp(1), dp(1), dp(1));
            right.addView(keyView, size);
        }
    }

    private void addKeyboardTopRow(LinearLayout keys) {
        LinearLayout r = keyRow(keys);
        key(r,"Esc",KeyEvent.KEYCODE_ESCAPE,.9f);mod(r,"Win",KeyEvent.KEYCODE_META_LEFT,.9f);if(!backspaceTop())mod(r,"⇧",KeyEvent.KEYCODE_SHIFT_LEFT,1,true);
        mod(r,"Ctrl",KeyEvent.KEYCODE_CTRL_LEFT,1);mod(r,"Alt",KeyEvent.KEYCODE_ALT_LEFT,.9f);key(r,"Tab",KeyEvent.KEYCODE_TAB);
        key(r,"←",KeyEvent.KEYCODE_DPAD_LEFT,.75f);key(r,"↑",KeyEvent.KEYCODE_DPAD_UP,.75f);key(r,"↓",KeyEvent.KEYCODE_DPAD_DOWN,.75f);key(r,"→",KeyEvent.KEYCODE_DPAD_RIGHT,.75f);
        if(backspaceTop())key(r,"⌫",KeyEvent.KEYCODE_DEL,1);
        if (fullscreen) {
            r.addView(button(new ThorGlyphButton.FullscreenKey(getContext()), "", "Exit fullscreen",
                    this::toggleFullscreen), weighted(.78f, -1));
        }
    }

    private void addFullscreenFunctionRows(LinearLayout keys) {
        for (int start = 0; start < 12; start += 6) {
            LinearLayout functionRow = keyRow(keys);
            for (int i = start; i < start + 6; i++) {
                key(functionRow, "F" + (i + 1), KeyEvent.KEYCODE_F1 + i);
            }
        }
        LinearLayout navigation = keyRow(keys);
        key(navigation, "Ins", KeyEvent.KEYCODE_INSERT);
        key(navigation, "Del", KeyEvent.KEYCODE_FORWARD_DEL);
        key(navigation, "Home", KeyEvent.KEYCODE_MOVE_HOME);
        key(navigation, "End", KeyEvent.KEYCODE_MOVE_END);
        key(navigation, "PgUp", KeyEvent.KEYCODE_PAGE_UP);
        key(navigation, "PgDn", KeyEvent.KEYCODE_PAGE_DOWN);
        key(navigation, "PrtSc", KeyEvent.KEYCODE_SYSRQ);
    }

    /** Nightsky: Backspace rides the top row and the right Shift the letter row; only where the top row shows. */
    private boolean backspaceTop(){return bindings.backspaceTop&&!hotkeysShown();}
    private void addLetterRows(LinearLayout keys, boolean showSymbols) {
        LinearLayout r;
        r=keyRow(keys);for(char c:"1234567890".toCharArray()){
            if(showSymbols)symbol(r,"!@#$%^&*()".charAt(c=='0'?9:c-'1'));
            else key(r,String.valueOf(c),KeyEvent.KEYCODE_0+c-'0');
        }
        r=keyRow(keys);
        if(showSymbols){for(char c:"~`_+=[]{}|".toCharArray())symbol(r,c);}
        else for(char c:"qwertyuiop".toCharArray())key(r,String.valueOf(c),KeyEvent.KEYCODE_A+c-'a');
        r=keyRow(keys);
        if(showSymbols){for(char c:";:'\"\\<>?/€".toCharArray())symbol(r,c);if(!backspaceTop())key(r,"⌫",KeyEvent.KEYCODE_DEL,1.5f);}
        else for(char c:"asdfghjkl".toCharArray())key(r,String.valueOf(c),KeyEvent.KEYCODE_A+c-'a');
        if(!showSymbols){r=keyRow(keys);mod(r,"⇧",KeyEvent.KEYCODE_SHIFT_LEFT,1.5f);for(char c:"zxcvbnm".toCharArray())key(r,String.valueOf(c),KeyEvent.KEYCODE_A+c-'a');if(backspaceTop())mod(r,"⇧",KeyEvent.KEYCODE_SHIFT_LEFT,1.5f,true);else key(r,"⌫",KeyEvent.KEYCODE_DEL,1.5f);}
    }
    private long lastClipboardTap=-1;
    private void copyOnPc(){lastClipboardTap=-1;sink.sendKeys(new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_C});}
    private final Runnable singleClipboardTap=this::copyOnPc;
    private void clipboardTapped(){
        long now=android.os.SystemClock.uptimeMillis();
        if(lastClipboardTap>=0&&now-lastClipboardTap<=android.view.ViewConfiguration.getDoubleTapTimeout()){
            removeCallbacks(singleClipboardTap);lastClipboardTap=-1;
            String text=ThorClipboard.latest(getContext());
            if(text.isEmpty())sink.sendKeys(new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_V});else sink.sendText(text);
        }else{lastClipboardTap=now;postDelayed(singleClipboardTap,android.view.ViewConfiguration.getDoubleTapTimeout());}
    }
    private void showClipboard(){
        LinearLayout fields=page("Clipboard",this::buildControls);
        java.util.List<String> items=ThorClipboard.items(getContext());
        fields.addView(caption("Tap the clipboard key to copy on the PC (Ctrl+C), double tap it to paste the newest text below, hold it to open this list.",13,DIM));
        if(items.isEmpty())fields.addView(caption("Nothing copied yet. Copy text on this device and it shows up here.",15,TEXT));
        for(String item:items){
            LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(3),0,dp(3));
            TextView label=caption(ThorClipboard.preview(item,140),15,TEXT);label.setMaxLines(3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);label.setContentDescription("Copied text: "+ThorClipboard.preview(item,60));
            line.addView(label,new LayoutParams(0,-2,1));
            Button paste=button("Paste","Paste: "+ThorClipboard.preview(item,40),()->{sink.sendText(item);buildControls();});
            Button remove=button("Remove","Remove: "+ThorClipboard.preview(item,40),()->{ThorClipboard.remove(item);showClipboard();});
            LayoutParams pasteSize=new LayoutParams(dp(72),dp(44));pasteSize.leftMargin=dp(6);line.addView(paste,pasteSize);
            LayoutParams removeSize=new LayoutParams(dp(80),dp(44));removeSize.leftMargin=dp(6);line.addView(remove,removeSize);
            fields.addView(line,new LayoutParams(-1,-2));
        }
        if(!items.isEmpty())fields.addView(button("Clear all","Clear all copied texts",()->{ThorClipboard.clear(getContext());showClipboard();}),new LayoutParams(-1,dp(48)));
        fields.addView(button("Paste PC clipboard","Paste from PC clipboard",()->{sink.sendKeys(new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_V});buildControls();}),new LayoutParams(-1,dp(48)));
        fields.addView(caption("Copied texts are kept only while Nightsky is open and are never saved to storage.",13,DIM));done(this::buildControls);
    }
    private void symbol(LinearLayout r,char c){
        if(c=='€'){r.addView(button(new ThorKeyButton(getContext()),"€","Euro",()->sink.sendText("€")),weighted(1,-1));return;}
        String shifted="!@#$%^&*()~_+{}|:\"<>?",plain="1234567890`-=[]\\;',./";
        int index=shifted.indexOf(c);char base=index<0?c:plain.charAt(index);
        int code;
        switch(base){
            case '`':code=KeyEvent.KEYCODE_GRAVE;break;case '-':code=KeyEvent.KEYCODE_MINUS;break;case '=':code=KeyEvent.KEYCODE_EQUALS;break;
            case '[':code=KeyEvent.KEYCODE_LEFT_BRACKET;break;case ']':code=KeyEvent.KEYCODE_RIGHT_BRACKET;break;case '\\':code=KeyEvent.KEYCODE_BACKSLASH;break;
            case ';':code=KeyEvent.KEYCODE_SEMICOLON;break;case '\'':code=KeyEvent.KEYCODE_APOSTROPHE;break;case ',':code=KeyEvent.KEYCODE_COMMA;break;
            case '.':code=KeyEvent.KEYCODE_PERIOD;break;case '/':code=KeyEvent.KEYCODE_SLASH;break;default:code=KeyEvent.KEYCODE_0+base-'0';
        }
        final int key=code;final boolean shift=index>=0;
        Button b=button(new ThorKeyButton(getContext()),String.valueOf(c),String.valueOf(c),()->{feedback();sink.sendKeys(shift?new int[]{KeyEvent.KEYCODE_SHIFT_LEFT,key}:new int[]{key});});
        heldKey(b, shift ? new int[]{KeyEvent.KEYCODE_SHIFT_LEFT,key} : new int[]{key});
        ThorStyle.keycap(b,1,false);
        r.addView(b,weighted(1,-1));
    }
    private Button addBottomButton(LinearLayout row, ThorInputAction action, String position) {
        Button button = bottomButton(action, position, null);
        row.addView(button, weighted(1, -1));
        return button;
    }

    private Button bottomButton(ThorInputAction action, String position, String overrideLabel) {
        String description = action.description();
        if (action.kind == ThorInputAction.Kind.STREAM_MENU) {
            for (StreamMenu.Entry entry : sink.streamActions()) {
                if (StreamMenu.bottomButtonItem(entry.item) == action.streamItem) {
                    description = getContext().getString(StreamMenu.bottomButtonLabel(entry));
                    break;
                }
            }
        }
        String label = overrideLabel != null ? overrideLabel : action.label.isEmpty() ? description : action.label;
        Button b=label.equals("📋")?button(new ThorClipboardButton(getContext()),"",position+": "+description,()->pulse(action)):button(label,position+": "+description,()->pulse(action));b.setTextSize(!label.isEmpty()&&label.codePoints().noneMatch(Character::isLetterOrDigit)?22:13);b.setMaxLines(2);b.setSingleLine(false);
        if(action.kind==ThorInputAction.Kind.KEY||action.kind==ThorInputAction.Kind.MOUSE||action.kind==ThorInputAction.Kind.GAMEPAD)bindHeldAction(b,action,false);
        mouseButtons.add(b);
        return b;
    }
    private void mouse(int b,boolean down,boolean fromPad){
        if(down)noteModifierUse();
        if(b>=1&&b<6&&down&&!(fromPad?padHeld[b]:buttonHeld[b]))feedback(Haptics.Kind.CLICK);
        if(b<1||b>=6)return;boolean before=mouseHeld(b);(fromPad?padHeld:buttonHeld)[b]=down;
        boolean after=mouseHeld(b);
        // Nightsky: a Shift armed on the keyboard goes down with the click and up after it, as a real Shift+click.
        if(after&&!before&&!shiftForClick&&modifiers.contains(KeyEvent.KEYCODE_SHIFT_LEFT)&&keyOwners.getOrDefault(KeyEvent.KEYCODE_SHIFT_LEFT,0)==0){
            clickShiftCode=hostShift(KeyEvent.KEYCODE_SHIFT_LEFT);sink.key(clickShiftCode,true);shiftForClick=true;
            if(!config.lockModifiers){modifiers.remove(KeyEvent.KEYCODE_SHIFT_LEFT);refreshModifiers();}
        }
        if(before!=after)sink.mouseButton(b,after);
        if(shiftForClick&&!after){boolean any=false;for(int i=1;i<6;i++)any|=mouseHeld(i);if(!any)releaseClickShift();}
    }
    private boolean shiftForClick;
    private int clickShiftCode=KeyEvent.KEYCODE_SHIFT_LEFT;
    private void releaseClickShift(){if(shiftForClick){shiftForClick=false;sink.key(clickShiftCode,false);}}
    void cruiseOff(){if(wheelView!=null)wheelView.cruiseOff();}
    void releaseInputs(){
        releaseClickShift();
        lastShiftTap=-1;
        liveIcons.stop();
        clearEdge();
        for(Object owner:new ArrayList<>(heldChords.keySet()))releaseOwner(owner);
        for(Object owner:new ArrayList<>(actionMouse.keySet()))releaseOwner(owner);
        for(Object owner:new ArrayList<>(actionGamepad.keySet()))releaseOwner(owner);
        if(gamepadView!=null)gamepadView.release();
        if(wheelView!=null)wheelView.release();
        if(pad!=null)pad.releaseInputs(); if(scrollStrip!=null)scrollStrip.cancel();if(scrollPadView!=null)scrollPadView.cancel();
        for(int b=1;b<6;b++){boolean held=buttonHeld[b]||padHeld[b];buttonHeld[b]=padHeld[b]=false;if(held)sink.mouseButton(b,false);}
        for(Button v:mouseButtons)v.setPressed(false);modifiers.clear();lockedModifiers.clear();lastModifierTap.clear();refreshModifiers();
    }
    void setConnectionActive(boolean value){active=value;if(performance!=null)performance.active(value&&bindings.performance);updatePadStats();updateLiveIcons();}
    /** Nightsky: the trackpad stats run only while connected, shown, and not covered by the keyboard. */
    private void updatePadStats(){if(keyboardOnly)return;boolean on=active&&padStats!=null&&!settingsVisible&&!gamepadShown()&&(fullscreen||!keyboardVisible);if(padStats!=null)padStats.active(on);sink.padStatsWanted(on&&bindings.padStats);sink.padGpuWanted(on&&bindings.padStats&&bindings.padMode==0);}
    private void updateLiveIcons(){if(active&&isAttachedToWindow()&&isShown()&&!settingsVisible&&hotkeysShown()&&getWindowVisibility()==VISIBLE)liveIcons.start();else liveIcons.stop();}

    private static final UpscalingPolicy.Mode[] SHARPENING_CHOICES = {UpscalingPolicy.Mode.OFF,
            UpscalingPolicy.Mode.SHARPEN, UpscalingPolicy.Mode.LUMA_SHARPEN};

    private final class SharpeningDraft {
        final UpscalingPolicy.Mode initialMode = sink.savedSharpeningMode();
        final UpscalingPolicy.Mode activeMode = sink.activeSharpeningMode();
        final boolean initialPreview = sink.casEnabled();
        final Map<UpscalingPolicy.Mode, Integer> initialStrengths = new EnumMap<>(UpscalingPolicy.Mode.class);
        final Map<UpscalingPolicy.Mode, Integer> strengths = new EnumMap<>(UpscalingPolicy.Mode.class);
        UpscalingPolicy.Mode mode = initialMode;

        SharpeningDraft() {
            for (UpscalingPolicy.Mode filter : SHARPENING_CHOICES) {
                if (filter.isSharpening()) {
                    int strength = Math.max(0, Math.min(100, sink.sharpeningIntensity(filter)));
                    initialStrengths.put(filter, strength);
                    strengths.put(filter, strength);
                }
            }
        }

        void cancel() {
            if (activeMode.isSharpening()) sink.setCasIntensity(initialStrengths.get(activeMode));
            sink.setCasEnabled(initialPreview);
        }

        void save() {
            for (Map.Entry<UpscalingPolicy.Mode, Integer> entry : strengths.entrySet()) {
                if (!entry.getValue().equals(initialStrengths.get(entry.getKey()))) {
                    sink.saveSharpeningIntensity(entry.getKey(), entry.getValue());
                }
            }
            if (mode != initialMode) sink.saveSharpeningMode(mode);
        }
    }

    void showSettings(){
        if(settingsVisible)return;
        showSettings(config.copy(),new int[]{scrollSpeed,bindings.hapticIntensity,bindings.soundVolume,bindings.twoFingerSpeed,ThorTheme.mode(getContext()),ThorTexturedSurface.style(getContext()),prefs().contains(ThorTexturedSurface.PREF)?1:0,bindings.padMode,bindings.scrollPadWidth},new boolean[]{bindings.scrollLeft,bindings.clock24,bindings.haptics,bindings.sounds,bindings.scrollMomentum,bindings.performance,ThorTheme.dark(getContext()),bindings.batteryNumber,bindings.holdModifiers,bindings.hotkeyLabels,bindings.extraAtTop,bindings.holdHideToQuit,bindings.batteryColors,bindings.padStats,bindings.remoteKeyboardTop,!bindings.padHideFrameTime,bindings.screenPad,!bindings.topHidden(ThorBindings.TOP_HOTKEYS),!bindings.topHidden(ThorBindings.TOP_FN),!bindings.topHidden(ThorBindings.TOP_NUMPAD),!bindings.topHidden(ThorBindings.TOP_ROWS),!bindings.topHidden(ThorBindings.TOP_SCROLL),!bindings.topHidden(ThorBindings.TOP_FULLSCREEN),bindings.backspaceTop,bindings.scrollHaptics},new SharpeningDraft());
    }
    private void showSettings(DesktopControlsConfig draft,int[] speed,boolean[] options,SharpeningDraft sharpening){
        sink.pictureComparison(false);
        Runnable cancel=()->{sink.pictureComparison(false);sharpening.cancel();buildControls();};
        settingsExit=cancel;
        settingsReturn=()->showSettings(draft,speed,options,sharpening);
        LinearLayout all=page("Settings",cancel);
        settingsSections.clear();
        for (String name : CATEGORIES) {
            LinearLayout section = new LinearLayout(getContext());
            section.setOrientation(VERTICAL);
            section.setContentDescription(name + " settings");
            all.addView(section, new LayoutParams(-1, -2));
            settingsSections.put(name, section);
            TextView title = caption(name, 21, TEXT);
            title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            androidx.core.view.ViewCompat.setAccessibilityHeading(title, true);
            section.addView(title);
        }
        // These pages save their bindings independently, while retaining the settings draft.
        Runnable back = () -> showSettings(draft, speed, options, sharpening);

        LinearLayout appearance = settingsSections.get("Appearance");
        themeTiles(settingsCard(appearance, "Theme"), speed);
        LinearLayout picture = settingsCard(appearance, "Sharpening");
        LinearLayout display = settingsCard(appearance, "Status bar");
        checkLabel(display, "Show FPS and delay", options[5], v -> options[5] = v);
        settingsHelp(display, "Shows the frame rate and delay at the top of this screen.");
        checkLabel(display, "Show stats on the trackpad", options[13], v -> options[13] = v);
        settingsHelp(display, "Shows live stats over the trackpad. They hide while the keyboard is open.");
        String[] padModes = {"Statistics", "Compact", "Micro"};
        Button padMode = button("Stats detail: " + padModes[speed[7]], "Stats detail", null);
        padMode.setOnClickListener(v -> { speed[7] = (speed[7] + 1) % 3; padMode.setText("Stats detail: " + padModes[speed[7]]); });
        display.addView(padMode, new LayoutParams(-1, dp(48)));
        settingsHelp(display, "Statistics adds the PC's GPU load, temperature and power (if it reports them). Compact is one line. Micro is the same line, smaller.");
                checkLabel(display, "Show the frame-time graph", options[15], v -> options[15] = v);
        settingsHelp(display, "Adds the last 40 seconds of frame times to Statistics.");
        checkLabel(display, "Show battery percentage", options[7], v -> options[7] = v);
        checkLabel(display, "Color the battery icon", options[12], v -> options[12] = v);
        settingsHelp(display, "Green when charging, orange at 20% or less, red at 10% or less.");
        checkLabel(display, "24-hour clock", options[1], v -> options[1] = v);

        sharpeningOptions(picture, sharpening);
        if (sink.pictureFiltersAvailable()) {
            slider(picture, "Noise reduction", sink.pictureFilter("noise"), 0, 100, v -> sink.setPictureFilter("noise", v));
            slider(picture, "Debanding", sink.pictureFilter("deband"), 0, 100, v -> sink.setPictureFilter("deband", v));
            checkLabel(picture, "Compare with original", false, sink::pictureComparison);
            settingsHelp(picture, "Sliders save as you move them. Compare shows the stream without filters.");
        } else {
            settingsHelp(picture, "Noise reduction and debanding need 8-bit SDR PyroWave with SGSR off.");
        }

        LinearLayout remoteKeyboard = settingsCard(settingsSections.get("Keyboard"), "Remote Input");
        checkLabel(remoteKeyboard, "Show the keyboard on the top screen", options[14], v -> options[14] = v);
        settingsHelp(remoteKeyboard, "In Remote Input, the keyboard opens on the top screen and this screen stays a trackpad.");
        LinearLayout keyboardSettings = settingsCard(settingsSections.get("Keyboard"), "Modifier keys");
        settingsHelp(keyboardSettings, "Hold the key while you press another. Turn off to tap it first instead.");
        checkLabel(keyboardSettings, "Keep modifiers on for several keys", draft.lockModifiers, v -> draft.lockModifiers = v);
        settingsHelp(keyboardSettings, "Double-tap Shift to turn Caps Lock on. Tap Shift once to turn it off.");
        LinearLayout keyPlaces = settingsCard(settingsSections.get("Keyboard"), "Key positions");
        checkLabel(keyPlaces, "Backspace beside the arrow keys", options[23], v -> options[23] = v);
        settingsHelp(keyPlaces, "Backspace moves to the top row after the arrows, and the right Shift takes its old place. It applies while the hotkeys are hidden.");

        LinearLayout trackpadSettings = settingsSections.get("Trackpad");
        LinearLayout pointer = settingsCard(trackpadSettings, "Pointer and touch");
        slider(pointer, getContext().getString(R.string.thor_pointer_speed), draft.pointerSpeedPercent, 25, 400,
                v -> draft.pointerSpeedPercent = v);
        check(pointer, R.string.desktop_controls_tap_to_click, draft.tapToClick, v -> draft.tapToClick = v);
        check(pointer, R.string.thor_double_tap_right_click, draft.doubleTapRightClick,
                v -> draft.doubleTapRightClick = v);
        settingsHelp(pointer, "Tap twice with one finger. Single taps then wait a moment for a second tap.");
        checkLabel(pointer, "Hold to drag", draft.holdToDrag, v -> draft.holdToDrag = v);
        settingsHelp(pointer, "Touch and hold, then move your finger to drag.");

        LinearLayout scrolling = settingsCard(trackpadSettings, "Scrolling");
        slider(scrolling, "Two-finger scroll speed", speed[3], 25, 300, v -> speed[3] = v);
        slider(scrolling, "Scroll strip speed", speed[0], 25, 300, v -> speed[0] = v);
        check(scrolling, R.string.desktop_controls_natural_scroll, draft.naturalScroll, v -> draft.naturalScroll = v);
        checkLabel(scrolling, "Scroll momentum", options[4], v -> options[4] = v);
        checkLabel(scrolling, "Scroll strip on the left", options[0], v -> options[0] = v);
        slider(scrolling, "Scroll pad width", speed[8], ThorBindings.SCROLL_PAD_WIDTH_MIN, ThorBindings.SCROLL_PAD_WIDTH_MAX, v -> speed[8] = v);
        settingsHelp(scrolling, "How wide the left scroll pad is next to the trackpad. 100 is the default width.");
        checkLabel(scrolling, "Scroll vibration", options[24], v -> options[24] = v);
        settingsHelp(scrolling, "A tick as you scroll with the scroll strip or the scroll pad. Turn off to scroll silently.");
        if (sink.phoneHaptics()) {
            LinearLayout screenPadCard = settingsCard(trackpadSettings, "Trackpad over the screen");
            checkLabel(screenPadCard, "Invisible trackpad and scroll pads", options[16], v -> options[16] = v);
            settingsHelp(screenPadCard, "The whole video becomes a trackpad with a scroll pad on each side. Taps and drags there no longer reach the picture.");
        }
        textureOptions(settingsCard(trackpadSettings, "Surface texture"), speed);

        LinearLayout inputShortcuts = settingsCard(trackpadSettings, "Other input");
        settingsLink(inputShortcuts, "Edge gestures", () -> showGestures(back));
        settingsHelp(inputShortcuts, "Choose what swiping in from each edge does.");
        settingsLink(inputShortcuts, getContext().getString(R.string.controller_mouse_settings),
                () -> showControllerMouseSettings(back));

        LinearLayout hotkeys = settingsCard(settingsSections.get("Hotkeys"), "Profiles and labels");
        settingsLink(hotkeys, "Hotkey profiles", () -> showProfiles(back));
        settingsHelp(hotkeys, "Make sets of hotkeys with your own labels and images.");
        checkLabel(hotkeys, "Show labels on image hotkeys", options[9], v -> options[9] = v);
        settingsHelp(hotkeys, "Hotkeys with only text always show their label.");

        LinearLayout buttons = settingsSections.get("Buttons");
        LinearLayout layout = settingsCard(buttons, "Button layout");
        settingsLink(layout, "Bottom-row buttons", () -> showBottomBindings(back));
        checkLabel(layout, "Put extra buttons above the trackpad", options[10], v -> options[10] = v);
        settingsHelp(layout, "Use the toolbar button to show or hide them.");
        check(layout, R.string.desktop_controls_mouse_buttons, draft.mouseButtons, v -> draft.mouseButtons = v);
        check(layout, R.string.desktop_controls_middle_visible, draft.middleButton, v -> draft.middleButton = v);
        LinearLayout toolbarButtons = settingsCard(buttons, "Toolbar buttons");
        checkLabel(toolbarButtons, "Hotkeys", options[17], v -> options[17] = v);
        checkLabel(toolbarButtons, "Fn keys", options[18], v -> options[18] = v);
        checkLabel(toolbarButtons, "Number pad", options[19], v -> options[19] = v);
        checkLabel(toolbarButtons, "Extra bottom buttons", options[20], v -> options[20] = v);
        checkLabel(toolbarButtons, "Scroll pad", options[21], v -> options[21] = v);
        checkLabel(toolbarButtons, "Fullscreen", options[22], v -> options[22] = v);
        settingsHelp(toolbarButtons, "Choose which buttons show at the top. Settings and X always stay.");
        LinearLayout behavior = settingsCard(buttons, "While streaming");
        checkLabel(behavior, "Hide controls when the stream menu opens", draft.hideForStreamMenu, v -> draft.hideForStreamMenu = v);
        check(behavior, R.string.thor_hold_hide_to_quit, options[11], v -> options[11] = v);
        settingsHelp(behavior, "Tap X to hide the controls. Hold X to quit the game on the PC.");

        LinearLayout vibration = settingsCard(settingsSections.get("Feedback"), "Vibration");
        checkLabel(vibration, "Vibrate on input", options[2], v -> {
            options[2] = v;
            haptics.pulse(v, speed[1]);
        }, false);
        settingsHelp(vibration, "A short buzz when you press a control or swipe from an edge.");
        slider(vibration, "Vibration strength", speed[1], 0, 100, v -> speed[1] = v,
                () -> haptics.pulse(options[2], speed[1]));
        vibration.addView(previewButton("Test vibration", () -> haptics.pulse(true, speed[1])), new LayoutParams(-1, dp(44)));

        LinearLayout sound = settingsCard(settingsSections.get("Feedback"), "Sound");
        checkLabel(sound, "Click sounds", options[3], v -> {
            options[3] = v;
            sounds.play(v, speed[2]);
        }, false);
        slider(sound, "Click volume", speed[2], 0, 100, v -> speed[2] = v,
                () -> sounds.play(options[3], speed[2]));
        sound.addView(previewButton("Test sound", () -> sounds.play(true, speed[2])), new LayoutParams(-1, dp(44)));
        selectSettingsCategory(settingsCategory);
        LinearLayout actions=ThorStyle.settingsFooter(getContext());
        actions.addView(button(getContext().getString(android.R.string.cancel),"Cancel",cancel),weighted(1,-1));
        Button apply=button(getContext().getString(R.string.desktop_controls_apply),"Apply",()->{
            sink.pictureComparison(false);
            sharpening.save();
            config=draft;scrollSpeed=speed[0];bindings.scrollLeft=options[0];bindings.clock24=options[1];bindings.batteryNumber=options[7];bindings.batteryColors=options[12];bindings.holdModifiers=options[8];bindings.hotkeyLabels=options[9];bindings.extraAtTop=options[10];bindings.holdHideToQuit=options[11];bindings.haptics=options[2];bindings.hapticsChosen=true;bindings.hapticIntensity=speed[1];bindings.sounds=options[3];bindings.soundVolume=speed[2];bindings.twoFingerSpeed=speed[3];bindings.scrollMomentum=options[4];bindings.performance=options[5];bindings.padStats=options[13];bindings.remoteKeyboardTop=options[14];bindings.padMode=speed[7];bindings.scrollPadWidth=Math.max(ThorBindings.SCROLL_PAD_WIDTH_MIN,Math.min(ThorBindings.SCROLL_PAD_WIDTH_MAX,speed[8]));bindings.padHideFrameTime=!options[15];bindings.screenPad=options[16];bindings.backspaceTop=options[23];bindings.scrollHaptics=options[24];bindings.topHidden=(options[17]?0:ThorBindings.TOP_HOTKEYS)|(options[18]?0:ThorBindings.TOP_FN)|(options[19]?0:ThorBindings.TOP_NUMPAD)|(options[20]?0:ThorBindings.TOP_ROWS)|(options[21]?0:ThorBindings.TOP_SCROLL)|(options[22]?0:ThorBindings.TOP_FULLSCREEN);ThorTheme.saveMode(getContext(),speed[4]);if(speed[6]!=0)ThorTexturedSurface.save(getContext(),speed[5]);bindings.save(getContext());prefs().edit().putInt("thor_controls_scroll_speed",scrollSpeed).apply();persist();buildControls();
        });
        ThorStyle.primaryAction(apply);
        actions.addView(apply,weighted(1,-1));
        addView(actions,new LayoutParams(-1,dp(ThorStyle.SETTINGS_FOOTER_HEIGHT_DP)));
    }
    private void sharpeningOptions(LinearLayout picture, SharpeningDraft draft) {
        Button[] buttons = new Button[SHARPENING_CHOICES.length];
        TextView hint = caption("", 13, DIM);
        LinearLayout strengthPanel = new LinearLayout(getContext());
        strengthPanel.setOrientation(VERTICAL);
        Runnable refresh = () -> {
            for (int i = 0; i < SHARPENING_CHOICES.length; i++) {
                ThorStyle.button(buttons[i], SHARPENING_CHOICES[i] == draft.mode);
            }
            if (draft.mode != draft.activeMode) {
                String selection = getResources().getStringArray(R.array.upscaling_names)[draft.mode.ordinal()];
                hint.setText(getContext().getString(R.string.sharpen_next_stream, selection));
                hint.setVisibility(VISIBLE);
            } else {
                hint.setVisibility(GONE);
            }
            showSharpeningStrength(strengthPanel, draft);
        };
        for (int first = 0; first < SHARPENING_CHOICES.length; first += 2) {
            LinearLayout choiceRow = row();
            for (int i = first; i < Math.min(first + 2, SHARPENING_CHOICES.length); i++) {
                UpscalingPolicy.Mode mode = SHARPENING_CHOICES[i];
                String label = mode == UpscalingPolicy.Mode.OFF ? getContext().getString(R.string.upscaling_off)
                        : getContext().getString(mode.sharpeningName());
                buttons[i] = button(label, "Sharpening: " + label, () -> {
                    draft.mode = mode;
                    refresh.run();
                });
                choiceRow.addView(buttons[i], weighted(1, dp(44)));
            }
            picture.addView(choiceRow, new LayoutParams(-1, dp(48)));
        }
        picture.addView(hint);
        settingsHelp(picture, getContext().getString(R.string.sharpen_gles_required));
        picture.addView(strengthPanel);
        refresh.run();
    }

    private void showSharpeningStrength(LinearLayout panel, SharpeningDraft draft) {
        panel.removeAllViews();
        UpscalingPolicy.Mode filter = draft.mode;
        if (!filter.isSharpening()) return;
        boolean live = filter == draft.activeMode && sink.casAvailable();
        TextView status = caption(sink.casStatus(), 13, DIM);
        Runnable refreshStatus = () -> {
            String value = sink.casStatus();
            status.setText(value);
            status.setVisibility(live && !value.isEmpty() ? VISIBLE : GONE);
        };
        panel.addView(status);
        refreshStatus.run();
        if (live) {
            String label = getContext().getString(R.string.sharpen_preview, getContext().getString(filter.sharpeningName()));
            checkLabel(panel, label, sink.casEnabled(), enabled -> {
                sink.setCasEnabled(enabled);
                refreshStatus.run();
            });
        }
        slider(panel, "Sharpening strength", draft.strengths.get(filter), 0, 100, value -> {
            draft.strengths.put(filter, value);
            if (live) sink.setCasIntensity(value);
            refreshStatus.run();
        });
        settingsHelp(panel, live ? "Adjust the current stream. Apply saves this filter’s strength."
                : "Apply saves this filter’s strength for the next stream.");
    }

    private TextView caption(String text, int size, int color) {
        TextView label = new TextView(getContext());
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setPadding(0, dp(6), 0, dp(6));
        return label;
    }

    private LinearLayout settingsCard(LinearLayout parent, String title) {
        LinearLayout group = card(parent);
        TextView heading = caption(title, 16, TEXT);
        heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        group.addView(heading);
        return group;
    }

    private void settingsHelp(LinearLayout group, String text) {
        int color = androidx.core.graphics.ColorUtils.blendARGB(TEXT, ThorTheme.background(getContext()), .16f);
        TextView help = caption(text, 13, color);
        help.setPadding(0, 0, 0, dp(9));
        group.addView(help);
    }

    private void settingsLink(LinearLayout group, String title, Runnable open) {
        Button link = button(title, title, open);
        link.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        link.setPaddingRelative(dp(12), dp(6), dp(8), dp(6));
        link.setSingleLine(false);
        link.setMinHeight(dp(48));
        android.graphics.drawable.Drawable arrow = getContext().getDrawable(R.drawable.settings_chevron).mutate();
        arrow.setTint(TEXT);
        link.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, arrow, null);
        link.setCompoundDrawablePadding(dp(8));
        LayoutParams size = new LayoutParams(-1, -2);
        size.bottomMargin = dp(6);
        group.addView(link, size);
    }
    private void beginPage(){releaseInputs();settingsVisible=true;if(padStats!=null){padStats.active(false);sink.padStatsWanted(false);sink.padGpuWanted(false);}fullscreenShortcuts=null;keyboard=null;removeAllViews();}
    private static final String[] CATEGORIES={"Appearance","Keyboard","Trackpad","Hotkeys","Buttons","Feedback"};
    private LinearLayout page(String title,Runnable back){
        beginPage();setBackground(ThorTheme.backdrop(getContext()));
        addView(new ThorEditorHeader(getContext(),title,back,settingsExit,new ThorUiFeedback(getContext())),new LayoutParams(-1,-2));
        LinearLayout body=row();body.setGravity(Gravity.TOP);addView(body,new LayoutParams(-1,0,1));
        categoryButtons.clear();
        if(settingsReturn!=null){
            ScrollView menu=new ScrollView(getContext());menu.setFillViewport(false);menu.setVerticalScrollBarEnabled(false);LinearLayout nav=new LinearLayout(getContext());nav.setOrientation(VERTICAL);nav.setPadding(dp(8),dp(4),dp(8),dp(8));menu.addView(nav);body.addView(menu,new LayoutParams(dp(132),-1));
            for(String category:CATEGORIES){Button item=button(new ThorCategoryButton(getContext(),category),category,"Settings category: "+category,()->{settingsCategory=category;if(settingsSections.get(category)!=null&&settingsSections.get(category).getParent()!=null&&settingsSections.get(category).getRootView()==getRootView())selectSettingsCategory(category);else settingsReturn.run();});item.setTextSize(13);item.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);item.setPadding(dp(38),0,dp(4),0);LayoutParams size=new LayoutParams(-1,dp(44));size.bottomMargin=dp(5);nav.addView(item,size);categoryButtons.put(category,item);}
            View divider=new View(getContext());divider.setBackgroundColor(ThorTheme.line(getContext()));body.addView(divider,new LayoutParams(dp(1),-1));
        }
        settingsScroll=new ScrollView(getContext());settingsScroll.setFillViewport(false);settingsScroll.setClipToPadding(false);LinearLayout fields=ThorStyle.settingsFields(getContext());settingsScroll.addView(fields);body.addView(settingsScroll,new LayoutParams(0,-1,1));styleCategoryButtons();return fields;
    }
    private void styleCategoryButtons(){for(Map.Entry<String,Button> entry:categoryButtons.entrySet()){boolean selected=entry.getKey().equals(settingsCategory);ThorStyle.button(entry.getValue(),selected);entry.getValue().setSelected(selected);}}
    private void selectSettingsCategory(String category){settingsCategory=category;for(Map.Entry<String,LinearLayout> entry:settingsSections.entrySet())entry.getValue().setVisibility(entry.getKey().equals(category)?VISIBLE:GONE);styleCategoryButtons();if(settingsScroll!=null)settingsScroll.scrollTo(0,0);}
    private LinearLayout card(LinearLayout parent){LinearLayout c=new LinearLayout(getContext());c.setOrientation(VERTICAL);c.setPadding(dp(12),dp(6),dp(12),dp(8));c.setBackground(ThorButtonShape.drawable(getContext(),ThorTheme.surface(getContext()),ThorTheme.line(getContext()),false));LayoutParams size=new LayoutParams(-1,-2);size.topMargin=dp(6);size.bottomMargin=dp(12);parent.addView(c,size);return c;}
    private View divider(String description){View line=new View(getContext());line.setBackgroundColor(ThorTheme.line(getContext()));line.setContentDescription(description);return line;}
    private void textureOptions(LinearLayout fields,int[] draft){
        settingsHelp(fields, "Choose the trackpad and scroll strip finish. Glass themes use their own.");
        for(int start=0;start<4;start+=2){LinearLayout choices=row();for(int i=start;i<start+2;i++){final int style=i;Button b=button(ThorTexturedSurface.NAMES[i],"Texture: "+ThorTexturedSurface.NAMES[i],()->{draft[5]=style;draft[6]=1;markTextures(style);});b.setTag("texture"+i);choices.addView(b,weighted(1,dp(44)));}fields.addView(choices,new LayoutParams(-1,dp(48)));}markTextures(draft[5]);
    }
    private void markTextures(int style){for(int i=0;i<4;i++){View v=findViewWithTag("texture"+i);if(v instanceof Button){v.setSelected(style==i);ThorStyle.button((Button)v,style==i);}}}
    private void themeTiles(LinearLayout parent, int[] draft) {
        String[] labels = {"Black OLED", "Deep Navy", "All Black OLED", "Stealth Black",
                "Retro Ceramic", "Nightsky Glass", "Stealth Black Darker", "Studio Glass", "Classic"};
        int[] modes = {0, 1, 2, 4, 5, ThorTheme.GLASS, ThorTheme.STEALTH_DARKER, ThorTheme.STUDIO_GLASS, ThorTheme.CLASSIC};
        int selected = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == draft[4]) selected = i;
        }
        TextView selection = caption(getContext().getString(R.string.thor_selected_theme, labels[selected]), 13, TEXT);
        selection.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        parent.addView(selection);
        for (int start = 0; start < labels.length; start += 3) {
            LinearLayout tiles = row();
            for (int i = start; i < Math.min(start + 3, labels.length); i++) {
                int mode = modes[i];
                String label = labels[i];
                Button tile = button(label, "Theme: " + label, () -> {
                    draft[4] = mode;
                    if (draft[6] == 0) {
                        draft[5] = ThorTheme.raisedMode(mode) ? 0 : 3;
                        markTextures(draft[5]);
                    }
                    selection.setText(getContext().getString(R.string.thor_selected_theme, label));
                    markThemeTiles(mode);
                });
                tile.setTextSize(13);
                tile.setSingleLine(false);
                tile.setMaxLines(2);
                tile.setTag("theme" + mode);
                tiles.addView(tile, weighted(1, dp(54)));
            }
            for (int empty = start + 3 - labels.length; empty > 0; empty--) {
                tiles.addView(new android.widget.Space(getContext()), weighted(1, dp(54)));
            }
            parent.addView(tiles, new LayoutParams(-1, dp(60)));
        }
        markThemeTiles(draft[4]);
    }
    private void markThemeTiles(int mode) {
        Context context = getContext();
        int fill = ThorTheme.surface(context);
        for (int i = 0; i <= ThorTheme.CLASSIC; i++) {
            if (findViewWithTag("theme" + i) instanceof Button button) {
                boolean selected = mode == i;
                int line = selected ? BLUE : ThorTheme.line(context);
                button.setSelected(selected);
                button.setBackground(ThorTheme.flatGlass(context)
                        ? ThorButtonShape.buttonStates(context, fill, line, BLUE)
                        : ThorButtonShape.drawable(context, fill, line));
                button.setTextColor(TEXT);
            }
        }
    }
    private void done(Runnable back){
        LinearLayout footer=ThorStyle.settingsFooter(getContext());
        Button done=button("Done","Done",back);
        ThorStyle.primaryAction(done);
        footer.addView(done,weighted(1,-1));
        addView(footer,new LayoutParams(-1,dp(ThorStyle.SETTINGS_FOOTER_HEIGHT_DP)));
    }
    private void showControllerMouseSettings(Runnable back) {
        String title = getContext().getString(R.string.controller_mouse_settings);
        LinearLayout fields = page(title, back);
        ControllerMouseSettingsView settings = new ControllerMouseSettingsView(getContext(),
                com.limelight.preferences.ControllerMouseConfig.load(getContext()), true);
        fields.addView(settings, new LayoutParams(-1, -2));
        done(() -> {
            sink.saveControllerMouseSettings(settings.value());
            back.run();
        });
    }

    private void showBottomBindings(Runnable back){
        LinearLayout fields=page("Bottom-row buttons",back);
        settingsHelp(fields, "Edit the three buttons by the keyboard key, or add up to 10 more. Arrows change their order.");
        settingsHelp(fields, "Changes save as you make them. Extra buttons are shared across hotkey profiles.");
        fields.addView(caption("Extra buttons per row",13,DIM));
        LinearLayout densityChoices = row();
        for (int count = ThorBindings.DEFAULT_EXTRA_PER_ROW; count <= ThorBindings.MAX_EXTRA_PER_ROW; count++) {
            int perRow = count;
            Button option = button(Integer.toString(count), count + " extra buttons per row", () -> {
                bindings.extraPerRow = perRow;
                bindings.save(getContext());
                for (int i = 0; i < densityChoices.getChildCount(); i++) {
                    Button choice = (Button) densityChoices.getChildAt(i);
                    boolean selected = i + ThorBindings.DEFAULT_EXTRA_PER_ROW == perRow;
                    choice.setSelected(selected);
                    ThorStyle.button(choice, selected);
                }
            });
            option.setSelected(count == bindings.extraPerRow);
            ThorStyle.button(option, option.isSelected());
            densityChoices.addView(option, weighted(1, dp(44)));
        }
        fields.addView(densityChoices, new LayoutParams(-1, dp(48)));
        String[] positions={"Left","Middle","Right"};
        for(int i=0;i<3;i++){final int slot=i;LinearLayout line=row();
            Button edit=button(positions[i]+" button: "+bindings.bottomButtons[i].displayLabel(i),"Edit bottom "+positions[i].toLowerCase()+" button",()->editBottom(slot,false,back));edit.setTag("bottomEdit"+i);line.addView(edit,weighted(1,dp(48)));
            addMoveButtons(line,i,3,false,()->{moveBottom(fields,slot,slot-1,false);},()->{moveBottom(fields,slot,slot+1,false);});fields.addView(line,new LayoutParams(-1,dp(52)));
        }
        for(int i=0;i<bindings.extraBottomButtons.size();i++){final int slot=i;LinearLayout line=row();
            Button edit=button("Extra "+(i+1)+": "+bindings.extraBottomButtons.get(i).displayLabel(i),"Edit extra bottom button "+(i+1),()->editBottom(slot,true,back));edit.setTag("extraEdit"+i);line.addView(edit,weighted(1,dp(48)));
            addMoveButtons(line,i,bindings.extraBottomButtons.size(),true,()->{moveBottom(fields,slot,slot-1,true);},()->{moveBottom(fields,slot,slot+1,true);});
            Button remove=button("×","Remove extra bottom button "+(i+1),()->{releaseInputs();bindings.extraBottomButtons.remove(slot);bindings.save(getContext());showBottomBindings(back);});LayoutParams size=new LayoutParams(dp(40),dp(44));size.leftMargin=dp(4);line.addView(remove,size);fields.addView(line,new LayoutParams(-1,dp(52)));
        }
        Button add=button("Add bottom button ("+bindings.extraBottomButtons.size()+"/10)","Add bottom button",()->{
            beginPage();ThorActionEditor editor=new ThorActionEditor(getContext(),"New bottom button",ThorInputAction.simple(ThorInputAction.Kind.NONE),false,value->{if(bindings.extraBottomButtons.size()<10){bindings.extraBottomButtons.add(value);bindings.save(getContext());}showBottomBindings(back);},()->showBottomBindings(back),sink,settingsExit);editor.inputOnly();addView(editor,new LayoutParams(-1,-1));
        });add.setEnabled(bindings.extraBottomButtons.size()<10);fields.addView(add,new LayoutParams(-1,dp(48)));done(back);
    }
    private void addMoveButtons(LinearLayout line,int slot,int count,boolean extra,Runnable left,Runnable right){
        String name=(extra?"extra ":"standard ")+"button "+(slot+1);
        Button a=button("‹","Move "+name+" left",left),b=button("›","Move "+name+" right",right);a.setTextSize(24);b.setTextSize(24);a.setEnabled(slot>0);b.setEnabled(slot<count-1);a.setAlpha(slot>0?1f:.35f);b.setAlpha(slot<count-1?1f:.35f);
        for(Button button:new Button[]{a,b}){LayoutParams size=new LayoutParams(dp(44),dp(44));size.leftMargin=dp(4);line.addView(button,size);}
    }
    private void moveBottom(LinearLayout fields,int from,int to,boolean extra){
        swapBottom(from,to,extra);String[] positions={"Left","Middle","Right"};
        for(int i=0;i<3;i++){Button edit=fields.findViewWithTag("bottomEdit"+i);if(edit!=null)edit.setText(positions[i]+" button: "+bindings.bottomButtons[i].displayLabel(i));}
        for(int i=0;i<bindings.extraBottomButtons.size();i++){Button edit=fields.findViewWithTag("extraEdit"+i);if(edit!=null)edit.setText("Extra "+(i+1)+": "+bindings.extraBottomButtons.get(i).displayLabel(i));}
    }
    private void swapBottom(int from,int to,boolean extra){
        releaseInputs();if(extra)java.util.Collections.swap(bindings.extraBottomButtons,from,to);else{ThorInputAction a=bindings.bottomButtons[from];bindings.bottomButtons[from]=bindings.bottomButtons[to];bindings.bottomButtons[to]=a;}bindings.save(getContext());
    }
    private void editBottom(int slot,boolean extra,Runnable back){
        beginPage();ThorInputAction action=extra?bindings.extraBottomButtons.get(slot):bindings.bottomButtons[slot];
        ThorActionEditor editor=new ThorActionEditor(getContext(),extra?"Extra bottom button "+(slot+1):"Bottom "+new String[]{"left","middle","right"}[slot]+" button",action,false,value->{
            if(extra)bindings.extraBottomButtons.set(slot,value);else bindings.bottomButtons[slot]=value;bindings.save(getContext());showBottomBindings(back);
        },()->showBottomBindings(back),sink,settingsExit);editor.inputOnly();addView(editor,new LayoutParams(-1,-1));
    }
    private void showProfiles(Runnable back){
        LinearLayout fields=page("Hotkey profiles",back);
        LinearLayout active=card(fields);
        active.addView(caption("ACTIVE PROFILE",11,DIM));
        TextView name=caption(bindings.profile,22,TEXT);
        name.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
        active.addView(name);
        Button edit=button("Edit 15 hotkeys","Edit 15 hotkeys",()->showHotkeyList(()->showProfiles(back),0));
        ThorStyle.primaryAction(edit);
        active.addView(edit,new LayoutParams(-1,dp(48)));

        fields.addView(caption("SWITCH PROFILE",12,DIM));
        LinearLayout profiles=card(fields);
        for(String profile:bindings.profiles.keySet()){
            boolean selected=bindings.profile.equals(profile);
            Button option=button((selected?"✓  ":"")+profile,"Select profile: "+profile,()->{
                releaseInputs();
                bindings.select(profile);
                bindings.save(getContext());
                showProfiles(back);
            });
            option.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            option.setPadding(dp(10),0,dp(8),0);
            option.setEllipsize(android.text.TextUtils.TruncateAt.END);
            option.setSelected(selected);
            ThorStyle.button(option,selected);
            LayoutParams size=new LayoutParams(-1,dp(44));
            size.bottomMargin=dp(4);
            profiles.addView(option,size);
        }
        fields.addView(caption("MANAGE PROFILE",12,DIM));
        LinearLayout managementCard=card(fields);
        LinearLayout management=row();
        management.addView(button("New","New profile",()->profileName("New profile","",false,false,back)),weighted(1,-1));
        management.addView(button("Duplicate","Duplicate profile",()->profileName("Duplicate profile",bindings.profile+" copy",true,false,back)),weighted(1,-1));
        managementCard.addView(management,new LayoutParams(-1,dp(48)));
        management=row();
        management.addView(button("Rename","Rename profile",()->profileName("Rename profile",bindings.profile,false,true,back)),weighted(1,-1));
        Button delete=button("Delete","Delete profile",()->{
            LinearLayout confirm=page("Delete profile?",()->showProfiles(back));
            confirm.addView(caption("Delete “"+bindings.profile+"” and its 15 bindings?",16,TEXT));
            confirm.addView(button("Delete profile","Confirm delete profile",()->{
                bindings.delete();
                bindings.save(getContext());
                showProfiles(back);
            }),new LayoutParams(-1,dp(48)));
            done(()->showProfiles(back));
        });
        delete.setEnabled(bindings.profiles.size()>1);
        delete.setAlpha(delete.isEnabled()?1f:.4f);
        management.addView(delete,weighted(1,-1));
        managementCard.addView(management,new LayoutParams(-1,dp(48)));

        fields.addView(caption("PROFILE IMAGES",12,DIM));
        LinearLayout images=card(fields);
        checkLabel(images,"Show images in this profile",bindings.imagesVisible(),on->{
            bindings.imagesVisible(on);
            bindings.save(getContext());
        });
        LinearLayout imageLabels=row();
        imageLabels.addView(button("Show all image labels","Show all image labels",()->{
            bindings.imageLabels(true);
            bindings.save(getContext());
        }),weighted(1,-1));
        imageLabels.addView(button("Hide all image labels","Hide all image labels",()->{
            bindings.imageLabels(false);
            bindings.save(getContext());
        }),weighted(1,-1));
        images.addView(imageLabels,new LayoutParams(-1,dp(48)));
        images.addView(caption("Image sizing for all hotkeys",13,DIM));
        LinearLayout imageSizing=row();
        for(ThorHotkeyVisual.Fit fit:ThorHotkeyVisual.Fit.values()){
            String label=fit==ThorHotkeyVisual.Fit.FIT?"Fit all":fit==ThorHotkeyVisual.Fit.FILL?"Fill all":"Stretch all";
            imageSizing.addView(button(label,label,()->{
                bindings.imageFit(fit);
                bindings.save(getContext());
            }),weighted(1,-1));
        }
        images.addView(imageSizing,new LayoutParams(-1,dp(48)));
        done(back);
    }
    private void profileName(String title,String initial,boolean duplicate,boolean rename,Runnable back){
        beginPage();addView(new ThorNameEditor(getContext(),title,initial,name->{
            boolean saved=rename?bindings.rename(name):bindings.create(name,duplicate);
            if(saved){bindings.save(getContext());showProfiles(back);}return saved;
        },()->showProfiles(back),settingsExit),new LayoutParams(-1,-1));
    }
    private void showHotkeyList(Runnable back,int scrollY){
        LinearLayout fields=page(bindings.profile+" · hotkeys",back);
        fields.addView(caption("Tap a binding to edit it. Use ‹ and › to reorder slots, or × to clear one.",13,DIM));
        ScrollView listScroll=settingsScroll;
        for(int i=0;i<15;i++){
            final int slot=i;
            if(i%3==0)fields.addView(caption("ROW "+(i/3+1),11,DIM));
            Button edit=button("","Edit hotkey "+(i+1),()->editHotkey(slot,back,listScroll.getScrollY()));
            edit.setTextSize(14);
            edit.setSingleLine(false);
            edit.setMaxLines(2);
            edit.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            edit.setPadding(dp(10),0,dp(6),0);
            edit.setCompoundDrawablePadding(dp(8));
            edit.setEllipsize(android.text.TextUtils.TruncateAt.END);
            edit.setTag("hotkeyEdit"+slot);
            styleHotkeyRow(edit,slot);
            LinearLayout line=row();
            line.addView(edit,weighted(1,dp(55)));
            Button previous=button("‹","Move hotkey "+(slot+1)+" left",()->moveHotkey(fields,slot,slot-1));
            Button next=button("›","Move hotkey "+(slot+1)+" right",()->moveHotkey(fields,slot,slot+1));
            previous.setEnabled(slot>0);next.setEnabled(slot<14);
            previous.setAlpha(slot>0?1f:.35f);next.setAlpha(slot<14?1f:.35f);
            for(Button arrow:new Button[]{previous,next}){
                arrow.setTextSize(24);
                LayoutParams size=new LayoutParams(dp(44),dp(44));
                size.leftMargin=dp(4);
                line.addView(arrow,size);
            }
            Button clear=button("×","Clear hotkey "+(slot+1),()->confirmClearHotkey(fields,line,slot));
            LayoutParams clearSize=new LayoutParams(dp(40),dp(44));
            clearSize.leftMargin=dp(4);
            line.addView(clear,clearSize);
            fields.addView(line,new LayoutParams(-1,dp(60)));
        }
        if(scrollY>0)listScroll.post(()->listScroll.scrollTo(0,scrollY));
        done(back);
    }
    private void editHotkey(int slot,Runnable back,int scrollY){
        Runnable returnToList=()->showHotkeyList(back,scrollY);
        beginPage();
        ThorActionEditor editor=new ThorActionEditor(getContext(),"Hotkey "+(slot+1),bindings.hotkeys[slot],false,value->{
            bindings.hotkeys[slot]=value;
            bindings.save(getContext());
            returnToList.run();
        },returnToList,sink,settingsExit);
        editor.setImportTarget(bindings.profile,slot,()->{
            bindings=ThorBindings.load(getContext());
            if(editor.getParent()==this)returnToList.run();
            else if(!settingsVisible)buildControls();
        });
        addView(editor,new LayoutParams(-1,-1));
    }
    private void moveHotkey(LinearLayout fields,int from,int to){
        if(from<0||from>=15||to<0||to>=15||from==to)return;
        releaseInputs();ThorInputAction action=bindings.hotkeys[from];bindings.hotkeys[from]=bindings.hotkeys[to];bindings.hotkeys[to]=action;bindings.save(getContext());
        refreshHotkeyRows(fields);
    }
    private boolean emptyHotkey(ThorInputAction action){return action.kind==ThorInputAction.Kind.NONE&&action.label.isEmpty()&&action.visual.mode==ThorHotkeyVisual.Mode.NONE;}
    private void styleHotkeyRow(Button edit,int slot){
        ThorInputAction action=bindings.hotkeys[slot];
        boolean empty=emptyHotkey(action);
        String title=(slot+1)+". "+(empty?"Empty":action.displayLabel(slot));
        android.text.SpannableString text=new android.text.SpannableString(empty?title:title+"\n"+action.description());
        text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),0,title.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if(!empty)text.setSpan(new android.text.style.RelativeSizeSpan(.84f),title.length()+1,text.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        edit.setText(text);
        android.graphics.Bitmap icon=bindings.imagesVisible()&&action.visual.mode!=ThorHotkeyVisual.Mode.NONE
                ?ThorImageStore.load(getContext(),action.visual.image):null;
        android.graphics.drawable.Drawable preview=null;
        if(icon!=null){
            preview=new android.graphics.drawable.BitmapDrawable(getResources(),icon);
            preview.setBounds(0,0,dp(32),dp(32));
        }
        edit.setCompoundDrawablesRelative(preview,null,null,null);
    }
    private void refreshHotkeyRows(LinearLayout fields){
        for(int i=0;i<15;i++){
            Button edit=fields.findViewWithTag("hotkeyEdit"+i);
            if(edit!=null)styleHotkeyRow(edit,i);
        }
    }
    private void confirmClearHotkey(LinearLayout fields,LinearLayout line,int slot){
        List<View> original=new ArrayList<>();for(int i=0;i<line.getChildCount();i++)original.add(line.getChildAt(i));
        Runnable restore=()->{line.removeAllViews();for(View child:original)line.addView(child);refreshHotkeyRows(fields);};
        line.removeAllViews();TextView question=caption("Clear hotkey "+(slot+1)+"?",14,TEXT);question.setSingleLine(true);line.addView(question,new LayoutParams(0,-1,1));
        line.addView(button("Cancel","Cancel clearing hotkey "+(slot+1),restore),new LayoutParams(dp(80),dp(44)));
        Button clear=button("Clear","Confirm clear hotkey "+(slot+1),()->{releaseInputs();bindings.hotkeys[slot]=ThorInputAction.simple(ThorInputAction.Kind.NONE);bindings.save(getContext());restore.run();});LayoutParams size=new LayoutParams(dp(72),dp(44));size.leftMargin=dp(4);line.addView(clear,size);
    }
    private void showGestures(Runnable back){
        LinearLayout fields=page("Edge gestures",back);
        settingsHelp(fields, "Swipe in from the left or right edge to run its action. Choose Disabled to turn an edge off.");
        for(boolean left:new boolean[]{true,false}){
            String name=left?"Left edge →":"← Right edge";ThorInputAction action=left?bindings.left:bindings.right;
            fields.addView(button(name+" · "+action.description(),left?"Edit left edge":"Edit right edge",()->{
                beginPage();addView(new ThorActionEditor(getContext(),name,left?bindings.left:bindings.right,true,value->{if(left)bindings.left=value;else bindings.right=value;bindings.save(getContext());showGestures(back);},()->showGestures(back),sink,settingsExit),new LayoutParams(-1,-1));
            }),new LayoutParams(-1,dp(52)));
        }done(back);
    }
    private void checkLabel(LinearLayout fields,String label,boolean checked,Consumer<Boolean> update){checkLabel(fields,label,checked,update,true);}
    private void checkLabel(LinearLayout fields,String label,boolean checked,Consumer<Boolean> update,boolean clickFeedback){CheckBox box=new ThorToggle(getContext());box.setText(label);box.setChecked(checked);box.setOnCheckedChangeListener((v,on)->update.accept(on));if(clickFeedback)box.setOnClickListener(v->feedback());fields.addView(box,new LayoutParams(-1,-2));}

    private void clearEdge(){if(edgeDown!=null){edgeDown.recycle();edgeDown=null;}edgeTracking=false;edgeConsumed=false;}
    private void replayEdgeDown(){if(edgeDown!=null){MotionEvent down=edgeDown;edgeDown=null;super.dispatchTouchEvent(down);down.recycle();}edgeTracking=false;}
    private boolean overKeyboardToggle(MotionEvent event){
        if(keyboardToggle==null||keyboardToggle.getWidth()==0)return false;
        int[] mine=new int[2],theirs=new int[2];getLocationOnScreen(mine);keyboardToggle.getLocationOnScreen(theirs);
        float x=event.getX()+mine[0]-theirs[0],y=event.getY()+mine[1]-theirs[1];
        return x>=0&&y>=0&&x<=keyboardToggle.getWidth()&&y<=keyboardToggle.getHeight();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        if(inputLocked&&!settingsVisible){
            if(action==MotionEvent.ACTION_DOWN)lockedTouchAllowed=overKeyboardToggle(event);
            if(!lockedTouchAllowed)return true;
            return super.dispatchTouchEvent(event);
        }
        if(action==MotionEvent.ACTION_DOWN){
            clearEdge();
            if (!settingsVisible && !fullscreen) {
                boolean left=event.getX()<=dp(24);
                // The right-edge swipe must not hold back the X button's touch-down.
                boolean right=event.getX()>=getWidth()-dp(24)
                        && (!bindings.holdHideToQuit || event.getY()>=dp(TOOLBAR_HEIGHT_DP));
                ThorInputAction binding=left?bindings.left:bindings.right;
                if((left||right)&&binding.kind!=ThorInputAction.Kind.NONE){edgeLeft=left;edgeTracking=true;edgeDown=MotionEvent.obtain(event);return true;}
            }
        }
        if(edgeConsumed){if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)clearEdge();return true;}
        if(edgeTracking){
            if(action==MotionEvent.ACTION_POINTER_DOWN){replayEdgeDown();return super.dispatchTouchEvent(event);}
            if(action==MotionEvent.ACTION_MOVE){
                float dx=event.getX()-edgeDown.getX(),dy=Math.abs(event.getY()-edgeDown.getY()),distance=edgeLeft?dx:-dx;
                if(dy>=dp(10)&&dy>Math.abs(dx)*1.15f||distance<=-dp(10)){replayEdgeDown();return super.dispatchTouchEvent(event);}
                if(distance>=dp(40)&&distance>=dy*.65f){ThorInputAction binding=edgeLeft?bindings.left:bindings.right;clearEdge();pulse(binding);edgeConsumed=true;return true;}
                return true;
            }
            if(action==MotionEvent.ACTION_UP){replayEdgeDown();return super.dispatchTouchEvent(event);}
            if(action==MotionEvent.ACTION_CANCEL){clearEdge();return true;}
            return true;
        }
        return super.dispatchTouchEvent(event);
    }
    private void slider(LinearLayout fields,String label,int value,int min,int max,java.util.function.IntConsumer update){
        slider(fields,label,value,min,max,update,()->{});
    }
    private void slider(LinearLayout fields,String label,int value,int min,int max,java.util.function.IntConsumer update,Runnable stopped){
        TextView caption=new TextView(getContext());caption.setTextColor(TEXT);caption.setTextSize(14);caption.setPadding(0,dp(10),0,0);caption.setText(label+" · "+value+"%");fields.addView(caption);
        SeekBar seek=new SeekBar(getContext());seek.setContentDescription(label);seek.setProgressTintList(ColorStateList.valueOf(BLUE));seek.setThumbTintList(ColorStateList.valueOf(BLUE));seek.setMax(max-min);seek.setProgress(value-min);fields.addView(seek,new LayoutParams(-1,dp(48)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int progress,boolean user){caption.setText(label+" · "+(progress+min)+"%");update.accept(progress+min);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){stopped.run();}});
    }
    private void check(LinearLayout fields,int label,boolean checked,Consumer<Boolean> update){checkLabel(fields,getContext().getString(label),checked,update);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if (fullscreenShortcuts != null) {
            int width = MeasureSpec.getSize(widthSpec);
            fullscreenShortcuts.getLayoutParams().width = Math.min(dp(152), Math.max(dp(76), width - dp(225)));
        }
        super.onMeasure(widthSpec,heightSpec);
        if (!settingsVisible && (fullscreen || keyboardVisible) && keyboard != null && !keyboardRows.isEmpty()) {
            // ThorPad b219: weighted full-width rows; F/navigation are 42:50 of a
            // regular row. Distribute every available pixel so no empty band remains.
            int height = Math.max(0, keyboard.getMeasuredHeight() - 2 * dp(KEYBOARD_VERTICAL_GUTTER_DP));
            int count = keyboardRows.size();
            boolean compactFunctionRows = extended && !fullscreen;
            float total=count-(compactFunctionRows?0.32f:0f),used=0f;int previous=0;boolean changed=false;
            for(int index=0;index<count;index++){
                LinearLayout row=keyboardRows.get(index);
                used+=compactFunctionRows&&index<2?.84f:1f;
                int bottom=index==count-1?height:Math.round(height*used/total);
                LayoutParams rowSize=(LayoutParams)row.getLayoutParams();
                int rowHeight=Math.max(1,bottom-previous);previous=bottom;
                if(rowSize.height!=rowHeight){rowSize.height=rowHeight;changed=true;}
                row.setGravity(Gravity.CENTER_VERTICAL);
                for(int i=0;i<row.getChildCount();i++){
                    Button key=(Button)row.getChildAt(i);
                    if (ThorTheme.flatGlass(getContext())) {
                        boolean singleCharacter = key.getText().length() == 1;
                        float keyHeight = (rowHeight - 2 * dp(1)) / getResources().getDisplayMetrics().density;
                        key.setTextSize(Math.max(9, Math.min(singleCharacter ? 21 : 15,
                                keyHeight * (singleCharacter ? .5f : .38f))));
                    } else {
                        key.setTextSize(Math.max(9,Math.min(compactFunctionRows&&index<2?12:16,rowHeight/getResources().getDisplayMetrics().density/3.2f)));
                    }
                }
            }
            if(changed)super.onMeasure(widthSpec,heightSpec);
        }
    }
    @Override protected void onDetachedFromWindow(){try{android.content.ClipboardManager cm=(android.content.ClipboardManager)getContext().getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.removePrimaryClipChangedListener(clipListener);}catch(RuntimeException unavailable){}removeCallbacks(singleClipboardTap);releaseInputs();if(!keyboardOnly){sink.padStatsWanted(false);sink.padGpuWanted(false);}super.onDetachedFromWindow();}
    private final android.content.ClipboardManager.OnPrimaryClipChangedListener clipListener=()->ThorClipboard.remember(ThorClipboard.text(getContext()));
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();updateLiveIcons();
        try{android.content.ClipboardManager cm=(android.content.ClipboardManager)getContext().getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.addPrimaryClipChangedListener(clipListener);}catch(RuntimeException unavailable){}
    }
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(liveIcons!=null){if(visibility==VISIBLE)updateLiveIcons();else liveIcons.stop();}}

    /** Separate 44dp scroll lane, like ThorPad's right-hand vertical strip. */
    private final class ScrollStrip extends View {
        private final ThorScrollMomentum inertia=new ThorScrollMomentum(sink::scroll);
        private float lastY,travelled;private int pointer=-1;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ScrollStrip(Context context) {
            super(context);
            if (ThorTheme.flatGlass(context)) setBackground(ThorButtonShape.glassScrollPad(context));
            else if (ThorTexturedSurface.enabled(context)) setBackground(new ThorTexturedSurface(context));
            else setBackground(shape(Color.BLACK));
            setContentDescription(context.getString(R.string.thor_scroll_strip));
            setClickable(true);
            setFocusable(false);
        }
        void cancel(){inertia.stop();pointer=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);paint.setColor(ThorTheme.text(getContext()));paint.setStrokeWidth(dp(2));paint.setStyle(Paint.Style.STROKE);
            float x=getWidth()/2f,span=dp(5);for(int i=0;i<2;i++){float y=getHeight()*(i==0?.14f:.86f),direction=i==0?1:-1;c.drawLine(x-span,y+span*direction,x,y,paint);c.drawLine(x,y,x+span,y+span*direction,paint);}}
        @SuppressLint("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e){
            if(!isEnabled())return false;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:inertia.begin(e.getEventTime());pointer=e.getPointerId(0);lastY=e.getY();travelled=0;getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:int index=e.findPointerIndex(pointer);if(index<0){cancel();return true;}float y=e.getY(index),delta=y-lastY;lastY=y;
                    if(delta!=0){float amount=delta/getResources().getDisplayMetrics().density*3f*scrollSpeed/100f*(config.naturalScroll?1:-1);sink.scroll(amount,0);inertia.record(amount,0,e.getEventTime());travelled+=Math.abs(delta);float tickPx=dp(18);if(travelled>=tickPx){travelled%=tickPx;scrollTick();}}return true;
                case MotionEvent.ACTION_POINTER_UP:if(e.getPointerId(e.getActionIndex())==pointer)cancel();return true;
                case MotionEvent.ACTION_UP:if(bindings.scrollMomentum)inertia.fling(e.getEventTime());else inertia.stop();pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);return true;
                case MotionEvent.ACTION_CANCEL:cancel();return true;
                default:return true;
            }
        }
    }
}
