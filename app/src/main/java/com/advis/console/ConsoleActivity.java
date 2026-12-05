package com.advis.console;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.KeyguardManager;
import android.app.role.RoleManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.Date;

public final class ConsoleActivity extends Activity {
    private int BASE, PANEL, LINE, CYAN;
    private static final int PAPER = 0xffedf7ff, QUIET = 0xffb5cad7, AMBER = 0xffffce83;
    private DeckProfile profile;
    private static final int SPEECH = 41, ASSISTANT_ROLE = 42;
    private static final int FILL = -1, WRAP = -2;
    private LinearLayout surface, replyPanel, composer, quickActions, nowStrip;
    private FrostedPanel replyGlass, dockShell;
    private ScrollView deckScroll;
    private boolean replyRevealQueued;
    private long replyRevealUntil;
    private int replyRevealStartY;
    private TextView state, reply, submitted, dayDetail, batteryDetail, dayExpanded, batteryExpanded;
    private SegmentDisplay dayValue, batteryValue, nowValue;
    private TextView nowLabel, nowDetail, nextUpTitle;
    private Button nextUpEdit, nextUpDone;
    private String nextTask;
    private LinearLayout timerPendingActions, timerActiveActions;
    private Button timerStop;
    private LocalCountdown countdown;
    private boolean timerFinished, foreground;
    private int renderedTimerMode = -1;
    private final Handler timerClock=new Handler(Looper.getMainLooper());
    private final Runnable timerTick=() -> tickLocalTimer(true);
    private PulseMeter pulseMeter;
    private BackdropGlassView backdrop;
    private LightBayView lightBay;
    private final ArrayList<BackdropGlassView> paneBackdrops=new ArrayList<>();
    private boolean glassEnabled;
    private LinearLayout dayTile, batteryTile, widgetGroup;
    private PowerBars powerBars;
    private Typeface display, body, strong;
    private static final java.util.regex.Pattern CLOCK_READOUT = java.util.regex.Pattern.compile("^([0-9:]+)\\s*(.*)$");
    private final ArrayList<String> recentActions = new ArrayList<>();
    private final Handler statusClock = new Handler(Looper.getMainLooper());
    private final Runnable refreshDashboard = new Runnable() {
        @Override public void run() {
            updateDashboard();
            statusClock.postDelayed(this, 15_000);
        }
    };
    private EditText draft;
    private Button openClock, readReply, voiceButton, useDictation;
    private View focusRoot;
    private ReplySpeech replySpeech;
    private HudView signal;
    private String lastRequest = "", lastReply = "", alternateDictation = "";
    private boolean awaitingVoice, typing, compactMode, speaking, cues;
    private int expandedWidget;
    private int timerPreview;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        profile = DeckProfile.read(getPreferences(MODE_PRIVATE).getString("deck_profile", "STARK"));
        BASE=profile.base; PANEL=profile.glass; LINE=profile.edge; CYAN=profile.ink;
        compactMode=getPreferences(MODE_PRIVATE).getBoolean("compact", false);
        cues=getPreferences(MODE_PRIVATE).getBoolean("cues",false);
        glassEnabled=getPreferences(MODE_PRIVATE).getBoolean("glass",true);
        nextTask=NextUp.title(getPreferences(MODE_PRIVATE).getString("next_up", ""));
        Typeface bodyFace = getResources().getFont(R.font.space_grotesk);
        display = new Typeface.Builder(getAssets(), "fonts/orbitron.ttf")
            .setFontVariationSettings("'wght' 680").build();
        if (display == null) display = typeWeight(getResources().getFont(R.font.oxanium), 700);
        body = typeWeight(bodyFace, 400);
        strong = typeWeight(bodyFace, 600);
        if (saved != null) {
            awaitingVoice = saved.getBoolean("voice");
            lastRequest = saved.getString("request", "");
            lastReply = saved.getString("reply", "");
            timerPreview = saved.getInt("timer");
            countdown=LocalCountdown.restore(saved.getLong("countdown_start",-1),
                saved.getLong("countdown_duration",-1),SystemClock.elapsedRealtime());
            timerFinished=saved.getBoolean("countdown_finished");
            if (countdown!=null || timerFinished) timerPreview=0;
            alternateDictation = saved.getString("alternate", "");
            expandedWidget = saved.getInt("expanded");
            ArrayList<String> restored = saved.getStringArrayList("session_actions");
            if (restored != null) recentActions.addAll(restored);
        }
        createConsole(saved == null ? "" : saved.getString("draft", ""));
        updateDashboard();
        replySpeech = new ReplySpeech(this, this::onReplySpeechState);
        connectSpeechVisuals();
        if (saved == null) enterFromAssist(getIntent());
    }

    private void createConsole(String initialDraft) {
        FrameLayout frame = new FrameLayout(this);
        focusRoot=frame;
        frame.setBackgroundColor(BASE);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets keyboard = insets.getInsets(WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
                if (draft!=null && draft.hasFocus()) setEditing(insets.isVisible(WindowInsets.Type.ime()));
                return insets;
            });
        }
        FrameLayout deckLayers = new FrameLayout(this);
        frame.addView(deckLayers,new FrameLayout.LayoutParams(FILL,FILL));
        lightBay = new LightBayView(this,profile);
        deckLayers.addView(lightBay,new FrameLayout.LayoutParams(FILL,FILL));
        ScrollView scroll = new ScrollView(this);
        deckScroll=scroll;
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if(t!=ot || b!=ob) queueReplyReveal();
        });
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        deckLayers.addView(scroll, new FrameLayout.LayoutParams(FILL, FILL));
        scroll.setOnScrollChangeListener((v, x,y, oldX,oldY) -> refreshBackdrop());
        surface = column();
        int pad = dp(18);
        surface.setPadding(pad, dp(15), pad, dp(12));
        scroll.addView(surface, new ScrollView.LayoutParams(FILL, WRAP));

        LinearLayout header = row();
        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.advis_icon);
        emblem.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(emblem, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout brand = column();
        ImageView wordmark = new ImageView(this);
        wordmark.setImageResource(R.drawable.advis_wordmark);
        wordmark.setColorFilter(CYAN);
        wordmark.setScaleType(ImageView.ScaleType.FIT_START);
        wordmark.setContentDescription("ADVIS");
        TextView product = label("COMMAND DECK", 9, CYAN, true);
        product.setTypeface(display);
        product.setLetterSpacing(.16f);
        brand.addView(wordmark, new LinearLayout.LayoutParams(dp(132),dp(23)));
        add(brand, product, 2, WRAP, WRAP);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(0, WRAP, 1);
        brandParams.setMarginStart(dp(8));
        header.addView(brand, brandParams);
        Button about = button("Mode", false);
        about.setOnClickListener(v -> showDisplaySettings());
        header.addView(about, new LinearLayout.LayoutParams(WRAP, WRAP));
        surface.addView(header);
        addLine(surface, 11, 4);


        LinearLayout instrument = column();
        instrument.setBackground(shape(BASE & 0x00ffffff | 0x73000000, 24, 0));
        instrument.setClipToOutline(true);
        instrument.setPadding(dp(1), dp(1), dp(1), dp(1));
        signal = new HudView(this);
        signal.profile(profile);
        signal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int height = getResources().getConfiguration().screenHeightDp < 650 ? 150 : 236;
        FrameLayout reactorBay = new FrameLayout(this);
        reactorBay.addView(signal, new FrameLayout.LayoutParams(FILL, FILL));
        Button capability = button("Tools", false);
        capability.setContentDescription("Capabilities");
        capability.setTextSize(11);
        capability.setPadding(dp(8),0,dp(8),0);
        capability.setOnClickListener(v -> showCapabilities());
        FrameLayout.LayoutParams cap = new FrameLayout.LayoutParams(WRAP,dp(48),Gravity.BOTTOM|Gravity.END);
        cap.setMargins(dp(7),dp(2),dp(10),dp(4));
        reactorBay.addView(capability,cap);
        reactorBay.setTag("reactorBay");
        instrument.addView(reactorBay, new LinearLayout.LayoutParams(FILL, dp(height)));
        reactorBay.setVisibility(compactMode || typing ? View.GONE : View.VISIBLE);
        LinearLayout stateLine = row();
        stateLine.setPadding(dp(12), dp(10), dp(12), dp(11));
        stateLine.setBackground(shape(PANEL & 0x00ffffff | 0x92000000, 14, 0));
        state = label("", 13, CYAN, true);
        state.setGravity(Gravity.CENTER);
        state.setTypeface(display);
        state.setTextSize(11);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        stateLine.addView(state, new LinearLayout.LayoutParams(0, WRAP, 1));
        pulseMeter = new PulseMeter(this,CYAN);
        pulseMeter.setVisibility(View.GONE);
        stateLine.addView(pulseMeter, new LinearLayout.LayoutParams(dp(52), dp(16)));
        instrument.addView(stateLine);
        add(surface, instrument, 8, FILL, WRAP);
        TextView title = label(greeting(), 25, PAPER, false);
        title.setTypeface(display);
        title.setGravity(compactMode ? Gravity.START : Gravity.CENTER);
        title.setLetterSpacing(-.03f);
        add(surface,title,14,FILL,WRAP);
        TextView subtitle = label("At your service.", 14, QUIET, false);
        subtitle.setGravity(compactMode ? Gravity.START : Gravity.CENTER);
        add(surface, subtitle, 3, FILL, WRAP);
        if (awaitingVoice) setState("Waiting for Android voice", true);
        else setState(timerPreview > 0 ? "Awaiting confirmation" : "Standby · microphone off", false);

        replyPanel = column();

        replyPanel.setPadding(dp(16), dp(13), dp(16), dp(13));
        submitted = label("", 13, QUIET, true);
        reply = label("", 17, PAPER, false);
        reply.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        replyPanel.addView(submitted);
        add(replyPanel, reply, 4, FILL, WRAP);

        readReply = button("Read reply", false);
        readReply.setOnClickListener(v -> {
            if (isLocked()) { setState("Unlock your phone to read the reply",false); return; }
            if (replySpeech == null) return;
            if (replySpeech.active()) replySpeech.stop();
            else replySpeech.read(lastReply);
        });
        add(replyPanel, readReply, 7, WRAP, WRAP);
        replyGlass = new FrostedPanel(this, ambientPane(), replyPanel);
        add(surface, replyGlass, 14, FILL, WRAP);
        showReply();

        add(surface, buildNextUp(), 12, FILL, WRAP);

        TextView widgetRail = label("ON-DEVICE INSTRUMENTS", 10, CYAN, true);
        widgetRail.setTypeface(display);
        widgetRail.setLetterSpacing(.12f);
        add(surface, widgetRail, 14, FILL, WRAP);
        add(surface, deviceOverview(), 6, FILL, WRAP);

        quickActions = column();
        TextView tryIt = label("QUICK ACTIONS", 11, QUIET, true);
        tryIt.setLetterSpacing(.15f);
        quickActions.addView(tryIt);
        LinearLayout choices = row();
        addChoice(choices, "5 min timer", "timer for five minutes", 0);
        addChoice(choices, "Help", "show commands", 8);
        Button session = button("Session log", false);
        session.setPadding(dp(6), dp(10), dp(6), dp(10));
        session.setOnClickListener(v -> showSessionLog());
        LinearLayout.LayoutParams sessionParams = new LinearLayout.LayoutParams(0, FILL, 1);
        sessionParams.setMarginStart(dp(8));
        choices.addView(session, sessionParams);
        add(quickActions, choices, 6, FILL, WRAP);

        LinearLayout dock = column();
        dock.setPadding(pad, dp(8), pad, dp(11));
        dock.setClickable(true);
        backdrop = new BackdropGlassView(this, deckLayers, BASE, LINE, glassEnabled);
        dockShell = new FrostedPanel(this, backdrop, dock);
        dockShell.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int space=Math.max(0,b-t)+dp(8);
            if (scroll.getPaddingBottom()!=space) scroll.setPadding(0,0,0,space);
            if(t!=ot || b!=ob) queueReplyReveal();
            refreshBackdrop();
        });
        nowStrip=buildNowStrip();
        add(dock, nowStrip, 0, FILL, WRAP);
        add(dock,quickActions, 6,FILL,WRAP);
        frame.addView(dockShell, new FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM));
        composer = row();
        useDictation = button("Use voice draft",false);
        useDictation.setOnClickListener(v -> useAlternateDictation());
        add(dock,useDictation,5,WRAP,WRAP);
        updateAlternateDictation();
        draft = new EditText(this) {
            @Override public boolean onKeyPreIme(int code,KeyEvent event) {
                if(code==KeyEvent.KEYCODE_BACK && event.getAction()==KeyEvent.ACTION_UP) {
                    post(() -> focusRoot.requestFocus());
                }
                return super.onKeyPreIme(code,event);
            }
        };
        draft.setSingleLine(true);
        draft.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        draft.setFilters(new InputFilter[]{new InputFilter.LengthFilter(CommandEntry.LIMIT)});
        draft.setText(initialDraft);
        draft.setTextColor(PAPER);
        draft.setHintTextColor(QUIET);
        draft.setHint("Write a command");
        draft.setTextSize(16);
        draft.setTypeface(body);
        draft.setPadding(dp(13),0,dp(13),0);
        draft.setBackground(shape(PANEL,14,LINE));
        draft.setMinHeight(dp(51));
        draft.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        draft.setOnEditorActionListener((v,id,event) -> {
            boolean pressedEnter=event!=null && event.getKeyCode()==KeyEvent.KEYCODE_ENTER
                && event.getAction()==KeyEvent.ACTION_UP;
            if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_SEND && !pressedEnter) return false;
            sendDraft();
            return true;
        });
        draft.setOnFocusChangeListener((v,focused) -> setEditing(focused));
        composer.addView(draft,new LinearLayout.LayoutParams(0,WRAP,1));
        Button send=button("Send",true);
        send.setOnClickListener(v -> sendDraft());
        LinearLayout.LayoutParams sendParams=new LinearLayout.LayoutParams(WRAP,WRAP);
        sendParams.setMarginStart(dp(7));
        composer.addView(send,sendParams);
        add(dock,composer,7,FILL,WRAP);

        voiceButton = button("Speak to ADVIS", false);
        voiceButton.setOnClickListener(v -> {
            if (replySpeech != null && replySpeech.active()) replySpeech.stop();
            else launchVoice();
        });
        add(dock,voiceButton,6,FILL,WRAP);
        frame.setFocusableInTouchMode(true);
        setContentView(frame);
        frame.requestFocus();
        frame.requestApplyInsets();
        updateNowStrip(false);
    }

    private LinearLayout buildNowStrip() {
        LinearLayout strip=column();
        strip.setPadding(dp(11),dp(7),dp(11),dp(6));
        strip.setBackground(shape(PANEL,14,LINE));
        LinearLayout title=row();
        nowLabel=label("NOW",10,AMBER,true);
        nowLabel.setTypeface(display);
        nowLabel.setLetterSpacing(.06f);
        title.addView(nowLabel,new LinearLayout.LayoutParams(0,WRAP,1));
        nowValue=new SegmentDisplay(this);
        nowValue.setInkColor(AMBER);
        nowValue.setTextSizeSp(22);
        nowValue.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host,info);
                info.setContentDescription(timerAccessibilityText());
            }
        });
        title.addView(nowValue,new LinearLayout.LayoutParams(dp(100),dp(29)));
        strip.addView(title);
        nowDetail=label("",12,QUIET,false);
        add(strip,nowDetail,1,FILL,WRAP);

        timerPendingActions=row();
        Button start=button("Start here",true);
        start.setTextSize(13);
        start.setPadding(dp(5),dp(8),dp(5),dp(8));
        start.setOnClickListener(v -> startLocalTimer());
        timerPendingActions.addView(start,new LinearLayout.LayoutParams(0,WRAP,1.15f));
        openClock=button("Clock",false);
        openClock.setContentDescription("Continue in Android Clock");
        openClock.setTextSize(13);
        openClock.setPadding(dp(5),dp(8),dp(5),dp(8));
        openClock.setOnClickListener(v -> handOffTimer());
        LinearLayout.LayoutParams clockParams=new LinearLayout.LayoutParams(0,WRAP,.93f);
        clockParams.setMarginStart(dp(6));
        timerPendingActions.addView(openClock,clockParams);
        Button cancel=button("Cancel",false);
        cancel.setTextSize(13);
        cancel.setPadding(dp(5),dp(8),dp(5),dp(8));
        cancel.setOnClickListener(v -> clearLocalTimer(true));
        LinearLayout.LayoutParams cancelParams=new LinearLayout.LayoutParams(0,WRAP,.92f);
        cancelParams.setMarginStart(dp(6));
        timerPendingActions.addView(cancel,cancelParams);
        add(strip,timerPendingActions,4,FILL,WRAP);

        timerActiveActions=row();
        timerStop=button("Stop timer",false);
        timerStop.setTextSize(13);
        timerStop.setOnClickListener(v -> clearLocalTimer(false));
        timerActiveActions.addView(timerStop,new LinearLayout.LayoutParams(FILL,WRAP));
        add(strip,timerActiveActions,4,FILL,WRAP);
        strip.setVisibility(View.GONE);
        return strip;
    }

    private String timerAccessibilityText() {
        if(timerPreview>0) return "Timer duration: " + timerPreview + " seconds. Not started.";
        if(countdown!=null)
            return "Timer remaining: " + countdown.remainingSeconds(SystemClock.elapsedRealtime()) + " seconds.";
        return timerFinished ? "Timer finished." : "";
    }

    private void updateNowStrip(boolean animate) {
        if(nowStrip==null) return;
        boolean preview=timerPreview>0;
        boolean running=countdown!=null;
        int mode=preview ? 1 : running ? 2 : timerFinished ? 3 : 0;
        boolean wasVisible=nowStrip.getVisibility()==View.VISIBLE;
        long now=SystemClock.elapsedRealtime();
        if(mode!=renderedTimerMode) {
            renderedTimerMode=mode;
            nowStrip.setVisibility(mode!=0 ? View.VISIBLE : View.GONE);
            timerPendingActions.setVisibility(preview ? View.VISIBLE : View.GONE);
            timerActiveActions.setVisibility(running || timerFinished ? View.VISIBLE : View.GONE);
            if(mode!=0) {
                nowLabel.setText(preview ? "NOW  /  TIMER PREVIEW" : running ? "NOW  /  ADVIS TIMER" : "NOW  /  TIMER FINISHED");
                nowLabel.setTextColor(preview ? AMBER : CYAN);
                nowValue.setInkColor(preview ? AMBER : CYAN);
                nowDetail.setText(preview ? "Start in ADVIS, or use Clock for an alert."
                    : running ? "In-app countdown. No background alarm."
                    : "Your in-app timer has ended.");
                timerStop.setText(timerFinished ? "Dismiss" : "Stop timer");
            }
        }
        signal.timerProgress(running ? countdown.fraction(now) : -1f);
        if(mode==0) return;
        int seconds=preview ? timerPreview : running ? countdown.remainingSeconds(now) : 0;
        // The digits are painted into a fixed-size view. Timer changes must not trigger
        // continual window-content announcements or relayout while typing.
        nowValue.setVisualText(DeckState.duration(seconds));
        if(animate && !wasVisible) reveal(nowStrip,230);
    }

    private void startLocalTimer() {
        if(isLocked() || timerPreview<=0 || countdown!=null) return;
        countdown=LocalCountdown.start(timerPreview,SystemClock.elapsedRealtime());
        if(countdown==null) return;
        timerPreview=0;
        timerFinished=false;
        lastRequest="";
        lastReply="";
        showReply();
        setState("Timer running · microphone off",false);
        signal.cue(HudMotion.Cue.IGNITE);
        cueFeedback();
        record("Started in-app timer");
        tickLocalTimer(false);
    }

    private void tickLocalTimer(boolean allowForegroundCue) {
        timerClock.removeCallbacks(timerTick);
        long now=SystemClock.elapsedRealtime();
        if(countdown!=null && countdown.remainingMillis(now)==0) {
            countdown=null;
            timerFinished=true;
            if(!awaitingVoice && !speaking) setState("Timer finished · microphone off",false);
            if(allowForegroundCue && foreground && !isLocked()) {
                signal.cue(HudMotion.Cue.RESULT);
                cueFeedback();
            }
            record("In-app timer finished");
        }
        updateNowStrip(false);
        if(foreground && countdown!=null) {
            long delay=countdown.nextTickMillis(SystemClock.elapsedRealtime());
            timerClock.postDelayed(timerTick,Math.max(24,delay+12));
        }
    }

    private void clearLocalTimer(boolean preview) {
        if(isLocked()) return;
        if(replySpeech!=null) replySpeech.stop();
        boolean finished=timerFinished;
        countdown=null;
        timerPreview=0;
        timerFinished=false;
        timerClock.removeCallbacks(timerTick);
        if(!preview || lastReply.isEmpty()) {
            lastRequest="";
            lastReply=preview ? "Timer preview dismissed. Nothing was sent to Clock."
                : finished ? "" : "In-app timer stopped.";
        }
        if(!preview && !finished) record("Stopped in-app timer");
        showReply();
        updateNowStrip(false);
        setState(preview ? "Timer preview canceled · microphone off" : "Ready · microphone off",false);
        signal.cue(HudMotion.Cue.RESULT);
        revealNewReply(170);
    }

    private void applyCompactness() {
        View bay = surface.findViewWithTag("reactorBay");
        if (bay != null) bay.setVisibility(compactMode || typing ? View.GONE : View.VISIBLE);
        refreshBackdrop();
    }

    private void showDisplaySettings() {
        deckDialog(new AlertDialog.Builder(this).setTitle("Deck preferences")
            .setItems(new String[]{compactMode ? "Full reactor view" : "Compact console", "Theme: " + profile.label,
                "Extra sound and haptic cues: " + (cues ? "On" : "Off"),
                "Glass effects: " + (glassEnabled ? "On" : "Off"),
                "Android assistant", "Capabilities", "About ADVIS"}, (d,i) -> {
                if (i==0) {
                    getPreferences(MODE_PRIVATE).edit().putBoolean("compact", !compactMode).apply();
                    recreate();
                } else if (i==1) chooseProfile();
                else if (i==2) {
                    cues=!cues;
                    getPreferences(MODE_PRIVATE).edit().putBoolean("cues",cues).apply();
                    if(cues) cueFeedback();
                } else if (i==3) {
                    getPreferences(MODE_PRIVATE).edit().putBoolean("glass", !glassEnabled).apply();
                    recreate();
                } else if (i==4) showAssistantSetup();
                else if (i==5) showCapabilities();
                else if (i==6) showAbout();
            })
            .setNegativeButton("Close",null));
    }

    private void chooseProfile() {
        DeckProfile[] all=DeckProfile.values();
        String[] choices = new String[all.length];
        for(int i=0;i<all.length;i++) choices[i]=all[i].label;
        deckDialog(new AlertDialog.Builder(this).setTitle("Deck theme")
            .setSingleChoiceItems(choices,profile.ordinal(),(d,i) -> {
                d.dismiss();
                if(all[i]!=profile) {
                    getPreferences(MODE_PRIVATE).edit().putString("deck_profile",all[i].name()).apply();
                    recreate();
                }
            }).setNegativeButton("Cancel",null));
    }

    private void showCapabilities() {
        deckDialog(new AlertDialog.Builder(this).setTitle("Available on this phone")
            .setMessage("""
                LOCAL TOOLS
                Time, battery, countdown, and Next Up (one task saved on this phone)

                VOICE INPUT
                Uses Android’s speech provider when installed. Review the draft before sending.

                READ REPLY
                Uses an installed offline English voice. Text stays visible if none is available.

                CLOCK HANDOFF
                ADVIS can run an in-app countdown, or open Android Clock for a timer. It does not track Clock’s countdown.
                """)
            .setPositiveButton("Done",null));
    }

    private AlertDialog deckDialog(AlertDialog.Builder builder) {
        AlertDialog dialog=builder.show();
        if(dialog.getWindow()!=null) {
            GlassSurface panel=glass(22,PANEL,CYAN);
            if (glassEnabled && Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled()) {
                panel.setAlpha(228);
                dialog.getWindow().setBackgroundBlurRadius(dp(20));
            }
            dialog.getWindow().setBackgroundDrawable(panel);
            dialog.getWindow().setDimAmount(.62f);
        }
        return dialog;
    }

    private GlassSurface glass(int radius,int color,int accent) {
        return new GlassSurface(dp(radius), dp(1), color, accent);
    }

    private void reveal(View v, long millis) {
        v.animate().cancel();
        if (!ValueAnimator.areAnimatorsEnabled()) { v.setAlpha(1); v.setTranslationY(0); return; }
        v.setAlpha(.72f);
        v.setTranslationY(dp(4));
        v.animate().alpha(1).translationY(0).setDuration(millis).start();
    }

    private BackdropGlassView ambientPane() {
        BackdropGlassView pane=new BackdropGlassView(this,lightBay,PANEL,LINE,glassEnabled,true);
        paneBackdrops.add(pane);
        return pane;
    }

    private void refreshBackdrop() {
        for(BackdropGlassView pane:paneBackdrops) pane.refresh();
        if(backdrop!=null) backdrop.refresh();
    }

    private void cueFeedback() {
        if (!cues || voiceButton == null) return;
        voiceButton.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        voiceButton.playSoundEffect(SoundEffectConstants.CLICK);
    }

    private void connectSpeechVisuals() {
        replySpeech.setVisualization(new ReplySpeech.Visualization() {
            @Override public void onEnvelope(float[] levels, int sampleRateHz) {
                if (pulseMeter==null || !speaking) return;
                pulseMeter.levels(levels);
                pulseMeter.setVisibility(levels!=null && levels.length>0 ? View.VISIBLE : View.GONE);
            }
            @Override public void onRange(int start, int end) {
                if (!speaking || reply==null || start<0 || end<=start || end>lastReply.length()) return;
                SpannableString highlight=new SpannableString(lastReply);
                highlight.setSpan(new ForegroundColorSpan(CYAN),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                reply.setText(highlight);
            }
            @Override public void onClear() {
                if (pulseMeter != null) {
                    pulseMeter.levels(null);
                    pulseMeter.setVisibility(View.GONE);
                }
                if(reply!=null) reply.setText(lastReply);
            }
        });
    }

    private void addChoice(LinearLayout row, String caption, String command, int left) {
        Button choice = button(caption, false);
        choice.setPadding(dp(6), dp(10), dp(6), dp(10));
        choice.setOnClickListener(v -> process(command));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, FILL, 1);
        lp.setMarginStart(dp(left));
        row.addView(choice, lp);
    }

    private FrostedPanel buildNextUp() {
        LinearLayout content=column();
        content.setPadding(dp(13),dp(9),dp(8),dp(8));
        boolean stacked=getResources().getConfiguration().fontScale>=1.35f
            || getResources().getConfiguration().screenWidthDp<350;
        LinearLayout layout=stacked ? column() : row();
        LinearLayout copy=column();
        TextView eyebrow=label("NEXT UP",10,CYAN,true);
        eyebrow.setTypeface(display);
        eyebrow.setLetterSpacing(.12f);
        if(Build.VERSION.SDK_INT >= 28) eyebrow.setAccessibilityHeading(true);
        copy.addView(eyebrow);
        nextUpTitle=label("",16,PAPER,true);
        nextUpTitle.setMaxLines(2);
        nextUpTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nextUpTitle.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(copy,nextUpTitle,4,FILL,WRAP);
        layout.addView(copy, stacked ? new LinearLayout.LayoutParams(FILL,WRAP)
            : new LinearLayout.LayoutParams(0,WRAP,1));

        LinearLayout actions=row();
        nextUpEdit=button("Pin task",false);
        nextUpEdit.setPadding(dp(10),0,dp(10),0);
        nextUpEdit.setOnClickListener(v -> showNextUpEditor());
        actions.addView(nextUpEdit,new LinearLayout.LayoutParams(WRAP,WRAP));
        nextUpDone=button("Done",false);
        nextUpDone.setContentDescription("Complete Next Up task");
        nextUpDone.setPadding(dp(10),0,dp(10),0);
        nextUpDone.setOnClickListener(v -> {
            if(isLocked() || nextTask.isEmpty()) return;
            saveNextUp("");
            cueFeedback();
        });
        LinearLayout.LayoutParams doneParams=new LinearLayout.LayoutParams(WRAP,WRAP);
        doneParams.setMarginStart(dp(6));
        actions.addView(nextUpDone,doneParams);
        LinearLayout.LayoutParams actionParams=new LinearLayout.LayoutParams(WRAP,WRAP);
        if(!stacked) actionParams.setMarginStart(dp(8));
        layout.addView(actions,actionParams);
        content.addView(layout);
        updateNextUp();
        return new FrostedPanel(this,ambientPane(),content);
    }

    private void updateNextUp() {
        if(nextUpTitle==null) return;
        boolean locked=isLocked();
        boolean occupied=!nextTask.isEmpty();
        nextUpTitle.setText(locked ? "Unlock to view" : occupied ? nextTask : "Nothing pinned");
        nextUpEdit.setText(occupied && !locked ? "Edit" : "Pin task");
        nextUpEdit.setContentDescription(occupied && !locked ? "Edit Next Up task" : "Pin task");
        nextUpEdit.setEnabled(!locked);
        nextUpDone.setVisibility(occupied && !locked ? View.VISIBLE : View.GONE);
    }

    private void saveNextUp(String title) {
        nextTask=title;
        android.content.SharedPreferences.Editor editor=getPreferences(MODE_PRIVATE).edit();
        if(title.isEmpty()) editor.remove("next_up"); else editor.putString("next_up", title);
        editor.apply();
        updateNextUp();
        refreshBackdrop();
    }

    private void showNextUpEditor() {
        if(isLocked()) return;
        LinearLayout panel=column();
        panel.setPadding(dp(22),dp(8),dp(22),dp(6));
        add(panel,label("One task, stored on this phone. No alert is set.",14,QUIET,false),0,FILL,WRAP);
        EditText edit=new EditText(this);
        edit.setHint("Task title");
        edit.setSingleLine(true);
        edit.setTextColor(PAPER);
        edit.setHintTextColor(QUIET);
        edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(NextUp.LIMIT)});
        edit.setText(nextTask);
        edit.setSelection(edit.length());
        add(panel,edit,8,FILL,WRAP);
        AlertDialog dialog=deckDialog(new AlertDialog.Builder(this).setTitle(nextTask.isEmpty() ? "Pin next task" : "Edit next task")
            .setView(panel).setNegativeButton("Cancel",null).setPositiveButton("Save task",null));
        Button save=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setEnabled(!NextUp.title(edit.getText().toString()).isEmpty());
        edit.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {
                save.setEnabled(!NextUp.title(s.toString()).isEmpty());
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        save.setOnClickListener(v -> {
            String title=NextUp.title(edit.getText().toString());
            if(isLocked() || title.isEmpty()) return;
            saveNextUp(title);
            cueFeedback();
            dialog.dismiss();
        });
        edit.requestFocus();
        if(dialog.getWindow()!=null)
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private LinearLayout deviceOverview() {
        boolean stacked = compactMode || getResources().getConfiguration().screenWidthDp < 350
            || getResources().getConfiguration().fontScale >= 1.4f;
        LinearLayout overview = stacked ? column() : row();
        widgetGroup=overview;
        overview.setBaselineAligned(false);
        dayTile = tile("LOCAL TIME", () -> toggleWidget(1));
        dayValue = tileValue(dayTile);
        dayDetail = tileDetail(dayTile);
        dayExpanded = label("This follows Android’s clock and time format.",12,QUIET,false);
        add(dayTile,dayExpanded,7,FILL,WRAP);
        dayExpanded.setVisibility(expandedWidget==1 ? View.VISIBLE : View.GONE);
        batteryTile = tile("DEVICE POWER", () -> toggleWidget(2));
        batteryValue = tileValue(batteryTile);
        powerBars = new PowerBars();
        powerBars.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(batteryTile, powerBars, 5, FILL, dp(5));
        batteryDetail = tileDetail(batteryTile);
        batteryExpanded = label("Battery data comes from this device, not a remote status feed.",12,QUIET,false);
        add(batteryTile,batteryExpanded,7,FILL,WRAP);
        batteryExpanded.setVisibility(expandedWidget==2 ? View.VISIBLE : View.GONE);
        FrostedPanel dayPane = new FrostedPanel(this,ambientPane(),dayTile);
        FrostedPanel powerPane = new FrostedPanel(this,ambientPane(),batteryTile);
        if (stacked) {
            add(overview, dayPane, 0, FILL, WRAP);
            add(overview, powerPane, 8, FILL, WRAP);
        } else {
            overview.addView(dayPane, new LinearLayout.LayoutParams(0, FILL, .94f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, FILL, 1.06f);
            lp.setMarginStart(dp(8));
            overview.addView(powerPane, lp);
        }
        return overview;
    }

    private LinearLayout tile(String caption, Runnable action) {
        LinearLayout tile = column();
        tile.setMinimumHeight(dp(94));
        tile.setPadding(dp(13), dp(12), dp(13), dp(11));
        tile.setForeground(new RippleDrawable(ColorStateList.valueOf(0x328becff), null,shape(0xffffffff,18,0)));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> action.run());
        tile.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
        TextView label = label(caption + "  ›", 10, CYAN, true);
        label.setTypeface(display);
        label.setLetterSpacing(.1f);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(label);
        return tile;
    }

    private SegmentDisplay tileValue(LinearLayout parent) {
        SegmentDisplay value = new SegmentDisplay(this);
        value.setInkColor(PAPER);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(parent, value, 6, FILL, dp(29));
        return value;
    }

    private void toggleWidget(int target) {
        if (ValueAnimator.areAnimatorsEnabled() && widgetGroup != null) {
            android.transition.TransitionSet change = new android.transition.TransitionSet()
                .setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER)
                .addTransition(new android.transition.ChangeBounds())
                .addTransition(new android.transition.Fade());
            change.setDuration(200);
            android.transition.TransitionManager.beginDelayedTransition(widgetGroup,change);
        }
        expandedWidget = expandedWidget == target ? 0 : target;
        dayExpanded.setVisibility(expandedWidget == 1 ? View.VISIBLE : View.GONE);
        batteryExpanded.setVisibility(expandedWidget == 2 ? View.VISIBLE : View.GONE);
        updateDashboard();
        refreshBackdrop();
    }

    private TextView tileDetail(LinearLayout parent) {
        TextView detail = label("", 12, QUIET, false);
        detail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(parent, detail, 4, FILL, WRAP);
        return detail;
    }

    private void updateDashboard() {
        Date now = new Date();
        String time = android.text.format.DateFormat.getTimeFormat(this).format(now);
        String date = android.text.format.DateFormat.getMediumDateFormat(this).format(now);
        String compactTime=time.trim();
        java.util.regex.Matcher clock=CLOCK_READOUT.matcher(compactTime);
        if (clock.matches()) {
            dayValue.setText(clock.group(1));
            dayValue.setQuietText(clock.group(2));
        } else {
            dayValue.setText(compactTime);
            dayValue.setQuietText("");
        }
        dayDetail.setText(date);
        dayTile.setContentDescription("Local time, " + time + ", " + date + ", " + (expandedWidget==1?"expanded":"collapsed"));
        PowerReading power = readPower();
        String percentage = power.percent() < 0 ? "—" : power.percent() + "%";
        batteryValue.setText(power.percent() < 0 ? "—" : String.valueOf(power.percent()));
        batteryValue.setQuietText(power.percent() < 0 ? "" : "%");
        batteryDetail.setText(power.dashboardStatus());
        powerBars.setPercent(power.percent());
        batteryTile.setContentDescription("Device power, " + (power.percent() < 0 ? "" : percentage + ", ") + power.dashboardStatus() + ", " + (expandedWidget==2?"expanded":"collapsed"));
        refreshBackdrop();
    }

    private void showSessionLog() {
        LinearLayout content = column();
        content.setPadding(dp(18), dp(12), dp(18), dp(5));
        TextView intro = label("Recent commands in this session only.", 14, QUIET, false);
        content.addView(intro);
        if (recentActions.isEmpty()) add(content, label("No commands yet.", 17, PAPER, false), 13, FILL, WRAP);
        else for (String entry : recentActions) add(content, label(entry, 15, PAPER, false), 12, FILL, WRAP);
        ScrollView scroller = new ScrollView(this);
        scroller.addView(content);
        deckDialog(new AlertDialog.Builder(this).setTitle("Session log").setView(scroller)
            .setPositiveButton("Done", null));
    }

    private void record(String action) {
        recentActions.add(0, android.text.format.DateFormat.getTimeFormat(this).format(new Date()) + "  ·  " + action);
        if (recentActions.size() > 8) recentActions.remove(recentActions.size() - 1);
    }

    private static String greeting() {
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning.";
        if (hour < 17) return "Good afternoon.";
        return "Good evening.";
    }

    private void onReplySpeechState(ReplySpeech.State speechState) {
        boolean active = speechState == ReplySpeech.State.PREPARING || speechState == ReplySpeech.State.SPEAKING;
        speaking = speechState == ReplySpeech.State.SPEAKING;
        if (reply!=null) reply.setAccessibilityLiveRegion(active ? View.ACCESSIBILITY_LIVE_REGION_NONE : View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (!active) {
            pulseMeter.levels(null);
            pulseMeter.setVisibility(View.GONE);
            if (reply != null) reply.setText(lastReply);
        }
        voiceButton.setText(active ? "Stop reply" : "Speak to ADVIS");
        readReply.setText(active ? "Stop reading" : "Read reply");
        switch (speechState) {
            case PREPARING -> setState("Preparing spoken reply", false);
            case SPEAKING -> {
                setState("Speaking · microphone off", false);
                signal.cue(HudMotion.Cue.VOICE);
            }
            case UNAVAILABLE -> setState("Offline voice unavailable · reply on screen", false);
            default -> setState(timerPreview > 0 ? "Awaiting confirmation" : "Ready · microphone off", false);
        }
    }

    private void showAbout() {
        deckDialog(new AlertDialog.Builder(this).setTitle("ADVIS Console")
            .setMessage("This first build handles time, battery and timer requests on your phone. Typing these needs no account or connection. Read reply uses an installed offline English voice when available. Voice opens Android’s installed speech provider, which may use the network. ADVIS doesn’t keep a conversation history in this build.")
            .setPositiveButton("Done", null));
    }

    private void showComposer(boolean keyboard) {
        if(replySpeech!=null) replySpeech.stop();
        if(keyboard) {
            draft.requestFocus();
            draft.post(() -> getSystemService(InputMethodManager.class).showSoftInput(draft,InputMethodManager.SHOW_IMPLICIT));
        }
    }

    private void setEditing(boolean editing) {
        if(typing==editing) return;
        if(editing && replySpeech!=null) replySpeech.stop();
        typing=editing;
        applyCompactness();
        quickActions.setVisibility(typing ? View.GONE : View.VISIBLE);
    }

    private void updateAlternateDictation() {
        if(useDictation!=null) useDictation.setVisibility(alternateDictation.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void useAlternateDictation() {
        if(alternateDictation.isEmpty()) return;
        draft.setText(alternateDictation);
        draft.setSelection(draft.length());
        alternateDictation="";
        updateAlternateDictation();
        setState("Review your voice draft · microphone off",false);
    }

    private void sendDraft() {
        if(isLocked()) { setState("Unlock your phone to send a command",false); return; }
        String text=CommandEntry.command(draft.getText().toString());
        if(text.isEmpty()) { draft.setError("Enter a command first"); return; }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(draft.getWindowToken(),0);
        draft.setText("");
        alternateDictation="";
        updateAlternateDictation();
        focusRoot.requestFocus();
        setEditing(false);
        process(text);
    }

    private boolean isLocked() {
        KeyguardManager guard=getSystemService(KeyguardManager.class);
        return guard!=null && guard.isKeyguardLocked();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        enterFromAssist(intent);
    }

    private void enterFromAssist(Intent intent) {
        if (intent==null || !Intent.ACTION_ASSIST.equals(intent.getAction())) return;
        // An exported activity cannot trust who constructed this Intent. No extras are read
        // and even a correctly chosen system shortcut never opens the microphone on its own.
        setState(isLocked() ? "Unlock your phone to use ADVIS" : "Assistant shortcut · tap Speak or write",false);
    }

    private void showAssistantSetup() {
        String current="Choose ADVIS as your default assistant to open it with a supported Android shortcut.";
        if(Build.VERSION.SDK_INT>=29) {
            RoleManager roles=getSystemService(RoleManager.class);
            if(roles!=null && roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && roles.isRoleHeld(RoleManager.ROLE_ASSISTANT))
                current="Android reports ADVIS is your default assistant. Use the assistant shortcut your phone supports.";
        }
        deckDialog(new AlertDialog.Builder(this).setTitle("Android assistant")
            .setMessage(current + "\n\nThe shortcut opens the console. You still tap Speak to start voice input. Saying ADVIS does not wake this build, and a powered-off phone cannot listen.")
            .setPositiveButton("Android setup",(d,w)->openAssistantPicker())
            .setNegativeButton("Close",null));
    }

    private void openAssistantPicker() {
        if(Build.VERSION.SDK_INT>=29) {
            RoleManager roles=getSystemService(RoleManager.class);
            if(roles!=null && roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)
                    && !roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                try { startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),ASSISTANT_ROLE); return; }
                catch (ActivityNotFoundException | SecurityException unavailable) { /* Use visible settings below. */ }
            }
        }
        try { startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)); }
        catch(ActivityNotFoundException | SecurityException unavailable) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch(ActivityNotFoundException | SecurityException failed) { setState("Android setup isn’t available",false); }
        }
    }

    private void launchVoice() {
        if (awaitingVoice) return;
        if (isLocked()) { setState("Unlock your phone to speak to ADVIS",false); return; }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "What can I do for you?")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            awaitingVoice = true;
            setState("Waiting for Android voice", true);
            signal.cue(HudMotion.Cue.VOICE);
            startActivityForResult(intent, SPEECH);
        } catch (ActivityNotFoundException | SecurityException error) {
            awaitingVoice = false;
            setState("Voice unavailable · type instead", false);
            showComposer(true);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == ASSISTANT_ROLE) {
            if(Build.VERSION.SDK_INT>=29) {
                RoleManager roles=getSystemService(RoleManager.class);
                boolean selected=roles!=null && roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)
                    && roles.isRoleHeld(RoleManager.ROLE_ASSISTANT);
                setState(selected ? "Default assistant set · microphone off" : "Default assistant unchanged",false);
            }
            return;
        }
        if (request != SPEECH) return;
        awaitingVoice = false;
        ArrayList<String> options = result == RESULT_OK && data != null ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
        String transcript = options == null || options.isEmpty() ? "" : options.get(0);
        if (transcript == null || transcript.trim().isEmpty()) {
            setState("No voice input · microphone off", false);
            return;
        }
        // A speech result is a draft, never an automatic instruction.
        CommandEntry.Dictation merged=CommandEntry.merge(draft.getText().toString(),transcript);
        draft.setText(merged.draft());
        alternateDictation=merged.alternative();
        updateAlternateDictation();
        setState(alternateDictation.isEmpty() ? "Review your draft · microphone off"
            : "Typed draft kept · voice draft available",false);
    }

    private void process(String input) {
        if(isLocked()) { setState("Unlock your phone to use ADVIS",false); return; }
        if (replySpeech != null) replySpeech.stop();
        if (countdown!=null && countdown.remainingMillis(SystemClock.elapsedRealtime())==0) tickLocalTimer(false);
        Command.Match command = Command.parse(input);
        if(command.kind()==Command.Kind.NEXT_UP) { showNextUpEditor(); return; }
        lastRequest = input;
        boolean prepared=false;
        switch (command.kind()) {
            case TIME -> {
                lastReply="It’s " + android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date()) + ".";
                record("Read local time");
            }
            case BATTERY -> {
                lastReply=readBattery();
                record("Read battery");
            }
            case TIMER -> {
                switch (DeckState.timerRequest(countdown!=null,timerPreview)) {
                    case KEEP_RUNNING -> lastReply="There’s already a timer running. Stop it before starting another.";
                    case KEEP_PREVIEW -> lastReply="A timer is already waiting. Start it or cancel it before choosing another.";
                    case PREPARE -> {
                        timerFinished=false;
                        timerPreview=command.seconds();
                        lastRequest="";
                        lastReply="";
                        prepared=true;
                        record("Prepared timer");
                    }
                }
            }
            case HELP -> lastReply="Try battery, time, timer for five minutes, or next up to pin a task.";
            case UNKNOWN -> lastReply="I don’t have an action for that yet. Try battery, time, or “set a timer for five minutes”.";
            case NEXT_UP -> { /* Opened above without changing a pending timer or reply. */ }
        }
        updateDashboard();
        showReply();
        updateNowStrip(prepared);
        revealNewReply(180);
        refreshBackdrop();
        cueFeedback();
        setState(timerPreview > 0 ? "Awaiting confirmation" : "Ready · microphone off", false);
        signal.cue(prepared ? HudMotion.Cue.CONFIRM : HudMotion.Cue.RESULT);
    }

    private PowerReading readPower() {
        Intent data = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (data == null) return PowerReading.of(-1, -1, -1, false);
        return PowerReading.of(data.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            data.getIntExtra(BatteryManager.EXTRA_SCALE, -1), data.getIntExtra(BatteryManager.EXTRA_STATUS, -1),
            data.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true));
    }

    private String readBattery() {
        PowerReading power = readPower();
        return Command.battery(power.percent(), 100, power.state());
    }

    private void handOffTimer() {
        if(isLocked()) { setState("Unlock your phone to open Clock",false); return; }
        if (replySpeech != null) replySpeech.stop();
        int seconds = timerPreview;
        if (seconds <= 0) return;
        lastRequest="";
        try {
            startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false).putExtra(AlarmClock.EXTRA_MESSAGE, "ADVIS timer"));
            timerPreview=0;
            lastReply = "Sent the timer to Android Clock. Check Clock for its status.";
            record("Opened Clock for a timer");
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            lastReply = "No compatible Clock app was available. No timer was started. You can still use Start here.";
        }
        updateNowStrip(false);
        setState(timerPreview > 0 ? "Awaiting confirmation" : "Ready · microphone off",false);
        signal.cue(HudMotion.Cue.RESULT);
        showReply();
    }

    private void revealNewReply(long motionMs) {
        if(lastReply.isEmpty()) {
            replyRevealUntil=0;
            return;
        }
        reveal(replyPanel,motionMs);
        // An IME exit can lay out the full-height scroll and the floating dock
        // again. Reconcile only that short window, not timer ticks or resuming.
        replyRevealStartY=deckScroll.getScrollY();
        replyRevealUntil=SystemClock.uptimeMillis()+1200;
        queueReplyReveal();
    }

    private void queueReplyReveal() {
        if(replyRevealQueued || dockShell==null || deckScroll==null || replyGlass==null
            || !foreground || SystemClock.uptimeMillis()>=replyRevealUntil) return;
        replyRevealQueued=true;
        deckScroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                ViewTreeObserver observer=deckScroll.getViewTreeObserver();
                if(observer.isAlive()) observer.removeOnPreDrawListener(this);
                replyRevealQueued=false;
                if(!foreground || !replyGlass.isShown()
                    || SystemClock.uptimeMillis()>=replyRevealUntil) return true;
                int[] location=new int[2];
                deckScroll.getLocationInWindow(location);
                int safeTop=location[1]+dp(8);
                int scrollBottom=location[1]+deckScroll.getHeight();
                dockShell.getLocationInWindow(location);
                int safeBottom=Math.min(scrollBottom,location[1])-dp(8);
                replyGlass.getLocationInWindow(location);
                // Re-evaluate from the original scroll position so the keyboard
                // closing doesn't leave the view higher than it needed to move.
                int moved=deckScroll.getScrollY()-replyRevealStartY;
                int delta=ReplyViewport.scrollDelta(location[1]+moved,
                    location[1]+moved+replyGlass.getHeight(),safeTop,safeBottom);
                if(delta!=moved) deckScroll.scrollTo(0,replyRevealStartY+delta);
                return true;
            }
        });
        deckScroll.invalidate();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        // Once the owner interacts again, a late IME layout cannot move their scroll.
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN) replyRevealUntil=0;
        return super.dispatchTouchEvent(event);
    }

    private void showReply() {
        replyGlass.setVisibility(lastReply.isEmpty() ? View.GONE : View.VISIBLE);
        submitted.setText(lastRequest.isEmpty() ? "ADVIS" : "You: " + lastRequest);
        reply.setText(lastReply);
        readReply.setVisibility(lastReply.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void setState(String text, boolean voiceRequested) {
        state.setText(text);
        state.setTextColor(timerPreview > 0 ? AMBER : CYAN);
        signal.state(DeckState.reactor(voiceRequested, speaking, timerPreview));
    }
    @Override protected void onPause() {
        super.onPause();
        foreground=false;
        replyRevealUntil=0;
        timerClock.removeCallbacks(timerTick);
        statusClock.removeCallbacks(refreshDashboard);
        if (replySpeech != null) replySpeech.stop();
        signal.setForeground(false);
    }
    @Override protected void onResume() {
        super.onResume();
        foreground=true;
        updateNextUp();
        if (signal != null) signal.setForeground(true);
        tickLocalTimer(false);
        statusClock.removeCallbacks(refreshDashboard);
        refreshDashboard.run();
        refreshBackdrop();
    }
    @Override protected void onDestroy() {
        timerClock.removeCallbacks(timerTick);
        if (replySpeech != null) replySpeech.close();
        super.onDestroy();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("voice", awaitingVoice);
        out.putString("alternate",alternateDictation);
        out.putString("draft", draft.getText().toString());
        out.putString("request", lastRequest);
        out.putString("reply", lastReply);
        out.putInt("timer", timerPreview);
        if(countdown!=null) {
            out.putLong("countdown_start",countdown.beganMs());
            out.putLong("countdown_duration",countdown.durationMs());
        }
        out.putBoolean("countdown_finished",timerFinished);
        out.putInt("expanded", expandedWidget);
        out.putStringArrayList("session_actions", new ArrayList<>(recentActions));
        super.onSaveInstanceState(out);
    }

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private int dp(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private void add(LinearLayout to, View what, int top, int width, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.topMargin = dp(top); to.addView(what, p);
    }
    private void addLine(LinearLayout to, int top, int bottom) {
        View line = new View(this);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(FILL, dp(1));
        lp.topMargin = dp(top); lp.bottomMargin = dp(bottom); to.addView(line, lp);
    }
    private TextView label(String text, int size, int color, boolean strong) {
        TextView t = new TextView(this); t.setText(text); t.setTextColor(color); t.setTextSize(size);
        t.setIncludeFontPadding(false);
        t.setTypeface(strong ? this.strong : body);
        return t;
    }
    private GradientDrawable shape(int fill, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private Button button(String text, boolean main) {
        Button b = new Button(this); b.setText(text); b.setAllCaps(false); b.setTextSize(main ? 16 : 14);
        b.setTextColor(main ? BASE : PAPER); b.setLetterSpacing(0);
        b.setTypeface(strong);
        b.setMinWidth(dp(48)); b.setMinHeight(dp(main ? 54 : 48));
        b.setPadding(dp(14), dp(9), dp(14), dp(9));
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(main ? 0x2e00374b : 0x328becff),
            main ? shape(CYAN,16,0) : shape(PANEL,16,0), null));
        b.setForeground(new android.graphics.drawable.StateListDrawable() {{
            addState(new int[] {android.R.attr.state_focused}, shape(0x00000000, 16, main ? BASE : CYAN));
        }});
        return b;
    }

    private static Typeface typeWeight(Typeface face, int weight) {
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(face, weight, false);
        return Typeface.create(face, weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
    }

    private final class PowerBars extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int percent = -1;
        PowerBars() { super(ConsoleActivity.this); }
        void setPercent(int value) { percent = value; invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            float gap = dp(3), unit = (getWidth() - 9*gap)/10;
            if (unit < 1) return;
            for (int i=0; i<10; i++) {
                float left = i*(unit+gap);
                ink.setColor(LINE);
                canvas.drawRoundRect(left, 0, left+unit, getHeight(), 2, 2, ink);
                float fraction = Math.max(0f, Math.min(1f, (percent-i*10)/10f));
                if (fraction <= 0) continue;
                ink.setColor(percent < 20 ? 0xffffce83 : CYAN);
                canvas.drawRoundRect(left, 0, left+unit*fraction, getHeight(), 2, 2, ink);
            }
        }
    }

}
