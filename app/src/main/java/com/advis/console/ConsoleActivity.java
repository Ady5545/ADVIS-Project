package com.advis.console;

import android.app.Activity;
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
import android.provider.AlarmClock;
import android.speech.RecognizerIntent;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.Date;

public final class ConsoleActivity extends Activity {
    private static final int BASE = 0xff050c16, PANEL = 0xff0e1d2d, LINE = 0xff29516c;
    private static final int PAPER = 0xffedf7ff, QUIET = 0xffa6bed1, CYAN = 0xff8becff;
    private static final int SPEECH = 41;
    private static final int FILL = -1, WRAP = -2;
    private LinearLayout surface, replyPanel, composer, quickActions;
    private TextView state, reply, submitted, dayValue, dayDetail, batteryValue, batteryDetail;
    private LinearLayout dayTile, batteryTile;
    private PowerBars powerBars;
    private Typeface display, wordmarkFace, body, strong;
    private final ArrayList<String> recentActions = new ArrayList<>();
    private final Handler statusClock = new Handler(Looper.getMainLooper());
    private final Runnable refreshDashboard = new Runnable() {
        @Override public void run() {
            updateDashboard();
            statusClock.postDelayed(this, 15_000);
        }
    };
    private EditText draft;
    private Button openClock, readReply, voiceButton;
    private ReplySpeech replySpeech;
    private HudView signal;
    private String lastRequest = "", lastReply = "";
    private boolean awaitingVoice, typing;
    private int timerPreview;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        Typeface bodyFace = getResources().getFont(R.font.space_grotesk);
        wordmarkFace = new Typeface.Builder(getAssets(), "fonts/orbitron.ttf")
            .setFontVariationSettings("'wght' 900").build();
        display = new Typeface.Builder(getAssets(), "fonts/orbitron.ttf")
            .setFontVariationSettings("'wght' 680").build();
        if (display == null) display = typeWeight(getResources().getFont(R.font.oxanium), 700);
        if (wordmarkFace == null) wordmarkFace = display;
        body = typeWeight(bodyFace, 400);
        strong = typeWeight(bodyFace, 600);
        if (saved != null) {
            awaitingVoice = saved.getBoolean("voice");
            lastRequest = saved.getString("request", "");
            lastReply = saved.getString("reply", "");
            timerPreview = saved.getInt("timer");
            typing = saved.getBoolean("typing");
            ArrayList<String> restored = saved.getStringArrayList("session_actions");
            if (restored != null) recentActions.addAll(restored);
        }
        createConsole(saved == null ? "" : saved.getString("draft", ""));
        updateDashboard();
        replySpeech = new ReplySpeech(this, this::onReplySpeechState);
    }

    private void createConsole(String initialDraft) {
        LinearLayout frame = column();
        frame.setBackgroundColor(BASE);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets keyboard = insets.getInsets(WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
                return insets;
            });
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        frame.addView(scroll, new LinearLayout.LayoutParams(FILL, 0, 1));
        surface = column();
        int pad = dp(22);
        surface.setPadding(pad, dp(15), pad, dp(12));
        scroll.addView(surface, new ScrollView.LayoutParams(FILL, WRAP));

        LinearLayout header = row();
        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.advis_icon);
        emblem.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(emblem, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout brand = column();
        TextView wordmark = label("ADVIS", 30, PAPER, true);
        wordmark.setTypeface(wordmarkFace);
        wordmark.setLetterSpacing(.095f);
        TextView product = label("COMMAND DECK", 9, CYAN, true);
        product.setTypeface(display);
        product.setLetterSpacing(.16f);
        brand.addView(wordmark);
        add(brand, product, 2, WRAP, WRAP);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(0, WRAP, 1);
        brandParams.setMarginStart(dp(8));
        header.addView(brand, brandParams);
        Button about = button("About", false);
        about.setOnClickListener(v -> showAbout());
        header.addView(about, new LinearLayout.LayoutParams(WRAP, WRAP));
        surface.addView(header);
        addLine(surface, 11, 14);

        TextView title = label(greeting(), 29, PAPER, false);
        title.setTypeface(display);
        title.setLetterSpacing(-.025f);
        surface.addView(title);
        TextView subtitle = label("At your service. Speak or type a command.", 14, QUIET, false);
        add(surface, subtitle, 3, FILL, WRAP);

        LinearLayout instrument = column();
        instrument.setBackground(shape(0xff07111c, 24, LINE));
        instrument.setClipToOutline(true);
        instrument.setPadding(dp(1), dp(1), dp(1), dp(1));
        signal = new HudView(this);
        signal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int height = getResources().getConfiguration().screenHeightDp < 650 ? 143 : 219;
        instrument.addView(signal, new LinearLayout.LayoutParams(FILL, dp(height)));
        LinearLayout stateLine = row();
        stateLine.setPadding(dp(12), dp(10), dp(12), dp(11));
        stateLine.setBackgroundColor(PANEL);
        state = label("", 13, CYAN, true);
        state.setGravity(Gravity.CENTER);
        state.setTypeface(display);
        state.setTextSize(11);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        stateLine.addView(state, new LinearLayout.LayoutParams(FILL, WRAP));
        instrument.addView(stateLine);
        add(surface, instrument, 16, FILL, WRAP);
        if (awaitingVoice) setState("Waiting for Android voice", true);
        else setState(timerPreview > 0 ? "Awaiting confirmation" : "Standby · microphone off", false);

        replyPanel = column();
        replyPanel.setBackground(shape(PANEL, 20, LINE));
        replyPanel.setPadding(dp(16), dp(13), dp(16), dp(13));
        submitted = label("", 13, QUIET, true);
        reply = label("", 17, PAPER, false);
        reply.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        replyPanel.addView(submitted);
        add(replyPanel, reply, 4, FILL, WRAP);
        openClock = button("Continue in Clock", false);
        openClock.setOnClickListener(v -> handOffTimer());
        add(replyPanel, openClock, 8, FILL, WRAP);
        readReply = button("Read reply", false);
        readReply.setOnClickListener(v -> {
            if (replySpeech == null) return;
            if (replySpeech.active()) replySpeech.stop();
            else replySpeech.read(lastReply);
        });
        add(replyPanel, readReply, 7, WRAP, WRAP);
        add(surface, replyPanel, 15, FILL, WRAP);
        showReply();

        add(surface, deviceOverview(), 14, FILL, WRAP);

        quickActions = column();
        TextView tryIt = label("QUICK ACTIONS", 11, QUIET, true);
        tryIt.setLetterSpacing(.15f);
        quickActions.addView(tryIt);
        LinearLayout choices = row();
        addChoice(choices, "5 min timer", "timer for five minutes", 0);
        addChoice(choices, "Commands", "show commands", 8);
        Button session = button("Session log", false);
        session.setPadding(dp(6), dp(10), dp(6), dp(10));
        session.setOnClickListener(v -> showSessionLog());
        LinearLayout.LayoutParams sessionParams = new LinearLayout.LayoutParams(0, FILL, 1);
        sessionParams.setMarginStart(dp(8));
        choices.addView(session, sessionParams);
        add(quickActions, choices, 6, FILL, WRAP);

        LinearLayout dock = column();
        dock.setPadding(pad, dp(8), pad, dp(11));
        dock.setBackgroundColor(BASE);
        dock.addView(quickActions);
        frame.addView(dock, new LinearLayout.LayoutParams(FILL, WRAP));
        composer = row();
        draft = new EditText(this);
        draft.setSingleLine(true);
        draft.setFilters(new InputFilter[] { new InputFilter.LengthFilter(400) });
        draft.setText(initialDraft);
        draft.setTextColor(PAPER);
        draft.setHintTextColor(QUIET);
        draft.setHint("Type a command");
        draft.setTextSize(16);
        draft.setTypeface(body);
        draft.setPadding(dp(13), 0, dp(13), 0);
        draft.setBackground(shape(PANEL, 14, LINE));
        draft.setMinHeight(dp(52));
        draft.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        draft.setOnEditorActionListener((v, id, event) -> {
            if (id != android.view.inputmethod.EditorInfo.IME_ACTION_SEND) return false;
            sendDraft();
            return true;
        });
        composer.addView(draft, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button send = button("Send", true);
        send.setOnClickListener(v -> sendDraft());
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        sendParams.setMarginStart(dp(8));
        composer.addView(send, sendParams);
        add(dock, composer, 0, FILL, WRAP);
        composer.setVisibility(typing ? View.VISIBLE : View.GONE);
        quickActions.setVisibility(typing ? View.GONE : View.VISIBLE);

        LinearLayout actions = row();
        voiceButton = button("Speak to ADVIS", true);
        voiceButton.setOnClickListener(v -> {
            if (replySpeech != null && replySpeech.active()) replySpeech.stop();
            else launchVoice();
        });
        actions.addView(voiceButton, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button type = button("Type", false);
        type.setOnClickListener(v -> showComposer(true));
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        typeParams.setMarginStart(dp(8));
        actions.addView(type, typeParams);
        add(dock, actions, 9, FILL, WRAP);
        frame.setFocusableInTouchMode(true);
        setContentView(frame);
        frame.requestFocus();
        frame.requestApplyInsets();
    }

    private void addChoice(LinearLayout row, String caption, String command, int left) {
        Button choice = button(caption, false);
        choice.setPadding(dp(6), dp(10), dp(6), dp(10));
        choice.setOnClickListener(v -> process(command));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, FILL, 1);
        lp.setMarginStart(dp(left));
        row.addView(choice, lp);
    }

    private LinearLayout deviceOverview() {
        boolean stacked = getResources().getConfiguration().screenWidthDp < 350
            || getResources().getConfiguration().fontScale >= 1.4f;
        LinearLayout overview = stacked ? column() : row();
        overview.setBaselineAligned(false);
        dayTile = tile("LOCAL TIME", () -> process("time"));
        dayValue = tileValue(dayTile);
        dayDetail = tileDetail(dayTile);
        batteryTile = tile("DEVICE POWER", () -> process("battery"));
        batteryValue = tileValue(batteryTile);
        powerBars = new PowerBars();
        powerBars.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(batteryTile, powerBars, 5, FILL, dp(5));
        batteryDetail = tileDetail(batteryTile);
        if (stacked) {
            add(overview, dayTile, 0, FILL, WRAP);
            add(overview, batteryTile, 8, FILL, WRAP);
        } else {
            overview.addView(dayTile, new LinearLayout.LayoutParams(0, FILL, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, FILL, 1);
            lp.setMarginStart(dp(8));
            overview.addView(batteryTile, lp);
        }
        return overview;
    }

    private LinearLayout tile(String caption, Runnable action) {
        LinearLayout tile = column();
        tile.setMinimumHeight(dp(108));
        tile.setPadding(dp(13), dp(12), dp(13), dp(11));
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x328becff), shape(PANEL, 19, LINE), null));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> action.run());
        tile.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
        TextView label = label(caption, 10, CYAN, true);
        label.setTypeface(display);
        label.setLetterSpacing(.1f);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(label);
        return tile;
    }

    private TextView tileValue(LinearLayout parent) {
        TextView value = label("", 25, PAPER, true);
        value.setTypeface(display);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(parent, value, 6, FILL, WRAP);
        return value;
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
        dayValue.setText(time);
        dayDetail.setText(date);
        dayTile.setContentDescription("Local time, " + time + ", " + date);
        PowerReading power = readPower();
        String percentage = power.percent() < 0 ? "—" : power.percent() + "%";
        batteryValue.setText(percentage);
        batteryDetail.setText(power.dashboardStatus());
        powerBars.setPercent(power.percent());
        batteryTile.setContentDescription("Device power, " + (power.percent() < 0 ? "" : percentage + ", ") + power.dashboardStatus());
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
        new AlertDialog.Builder(this).setTitle("Session log").setView(scroller)
            .setPositiveButton("Done", null).show();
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
        new AlertDialog.Builder(this).setTitle("ADVIS Console")
            .setMessage("This first build handles time, battery and timer requests on your phone. Typing these needs no account or connection. Read reply uses an installed offline English voice when available. Voice opens Android’s installed speech provider, which may use the network. ADVIS doesn’t keep a conversation history in this build.")
            .setPositiveButton("Done", null).show();
    }

    private void showComposer(boolean keyboard) {
        if (replySpeech != null) replySpeech.stop();
        typing = true;
        composer.setVisibility(View.VISIBLE);
        quickActions.setVisibility(View.GONE);
        draft.requestFocus();
        if (keyboard) draft.post(() -> getSystemService(InputMethodManager.class).showSoftInput(draft, InputMethodManager.SHOW_IMPLICIT));
    }

    private void sendDraft() {
        String text = draft.getText().toString().trim();
        if (text.isEmpty()) { draft.setError("Enter a command first"); return; }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(draft.getWindowToken(), 0);
        draft.setText("");
        typing = false;
        composer.setVisibility(View.GONE);
        quickActions.setVisibility(View.VISIBLE);
        process(text);
    }

    private void launchVoice() {
        if (awaitingVoice) return;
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
        if (request != SPEECH) return;
        awaitingVoice = false;
        ArrayList<String> options = result == RESULT_OK && data != null ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
        String transcript = options == null || options.isEmpty() ? "" : options.get(0);
        if (transcript == null || transcript.trim().isEmpty()) {
            setState("No voice input · microphone off", false);
            return;
        }
        // A speech result is a draft, never an automatic instruction.
        if (draft.length() == 0) draft.setText(transcript);
        setState("Review your draft · microphone off", false);
        showComposer(false);
    }

    private void process(String input) {
        if (replySpeech != null) replySpeech.stop();
        lastRequest = input;
        timerPreview = 0;
        Command.Match command = Command.parse(input);
        lastReply = switch (command.kind()) {
            case TIME -> "It’s " + android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date()) + ".";
            case BATTERY -> readBattery();
            case TIMER -> {
                timerPreview = command.seconds();
                int mins = timerPreview / 60;
                int secs = timerPreview % 60;
                yield "Timer ready for " + (mins > 0 ? mins + " min" : "") +
                    (secs > 0 ? (mins > 0 ? " " : "") + secs + " sec" : "") + ". Continue in Clock to set it.";
            }
            case HELP -> "I can check your battery, tell the time, or prepare an Android Clock timer.";
            case UNKNOWN -> "I don’t have an action for that yet. Try battery, time, or “set a timer for five minutes”.";
        };
        switch (command.kind()) {
            case TIME -> record("Read local time");
            case BATTERY -> record("Read battery");
            case TIMER -> record("Prepared timer");
            default -> { }
        }
        updateDashboard();
        showReply();
        setState(timerPreview > 0 ? "Awaiting confirmation" : "Ready · microphone off", false);
        signal.cue(timerPreview > 0 ? HudMotion.Cue.CONFIRM : HudMotion.Cue.RESULT);
        replyPanel.requestRectangleOnScreen(new Rect(0, 0, replyPanel.getWidth(), dp(125)), false);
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
        if (replySpeech != null) replySpeech.stop();
        int seconds = timerPreview;
        if (seconds <= 0) return;
        timerPreview = 0;
        try {
            startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false).putExtra(AlarmClock.EXTRA_MESSAGE, "ADVIS timer"));
            lastReply = "Sent the timer to Android Clock. Check Clock for its status.";
            record("Opened Clock for a timer");
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            lastReply = "No compatible Clock app was available. No timer was started.";
        }
        setState("Ready · microphone off", false);
        signal.cue(HudMotion.Cue.RESULT);
        showReply();
    }

    private void showReply() {
        replyPanel.setVisibility(lastReply.isEmpty() ? View.GONE : View.VISIBLE);
        submitted.setText(lastRequest.isEmpty() ? "ADVIS" : "You: " + lastRequest);
        reply.setText(lastReply);
        openClock.setVisibility(timerPreview > 0 ? View.VISIBLE : View.GONE);
        readReply.setVisibility(lastReply.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void setState(String text, boolean voiceRequested) { state.setText(text); signal.waiting(voiceRequested); }
    @Override protected void onPause() {
        super.onPause();
        statusClock.removeCallbacks(refreshDashboard);
        if (replySpeech != null) replySpeech.stop();
        signal.setForeground(false);
    }
    @Override protected void onResume() {
        super.onResume();
        if (signal != null) signal.setForeground(true);
        statusClock.removeCallbacks(refreshDashboard);
        refreshDashboard.run();
    }
    @Override protected void onDestroy() {
        if (replySpeech != null) replySpeech.close();
        super.onDestroy();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("voice", awaitingVoice);
        out.putBoolean("typing", typing);
        out.putString("draft", draft.getText().toString());
        out.putString("request", lastRequest);
        out.putString("reply", lastReply);
        out.putInt("timer", timerPreview);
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
            shape(main ? CYAN : PANEL, 16, main ? 0 : LINE), null));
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
