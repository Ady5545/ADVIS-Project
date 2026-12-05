package com.advis.console;

import android.animation.ValueAnimator;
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
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.speech.RecognizerIntent;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;

public final class ConsoleActivity extends Activity {
    private static final int BASE = 0xff141311, PANEL = 0xff211e19, LINE = 0xff463c30;
    private static final int PAPER = 0xfffaf3e5, QUIET = 0xffc0b49e, AMBER = 0xfff8c669;
    private static final int SPEECH = 41;
    private static final int FILL = -1, WRAP = -2;
    private LinearLayout surface, replyPanel, composer;
    private TextView state, reply, submitted;
    private EditText draft;
    private Button openClock;
    private Signal signal;
    private String lastRequest = "", lastReply = "";
    private boolean awaitingVoice, typing;
    private int timerPreview;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null) {
            awaitingVoice = saved.getBoolean("voice");
            lastRequest = saved.getString("request", "");
            lastReply = saved.getString("reply", "");
            timerPreview = saved.getInt("timer");
            typing = saved.getBoolean("typing");
        }
        createConsole(saved == null ? "" : saved.getString("draft", ""));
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
        int pad = dp(24);
        surface.setPadding(pad, dp(15), pad, dp(12));
        scroll.addView(surface, new ScrollView.LayoutParams(FILL, WRAP));

        LinearLayout header = row();
        TextView wordmark = label("ADVIS", 22, PAPER, true);
        wordmark.setLetterSpacing(.10f);
        header.addView(wordmark, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button about = button("About", false);
        about.setOnClickListener(v -> showAbout());
        header.addView(about, new LinearLayout.LayoutParams(WRAP, WRAP));
        surface.addView(header);
        addLine(surface, 12, 18);

        TextView title = label("At your service.", 42, PAPER, false);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setLetterSpacing(-.025f);
        surface.addView(title);
        TextView subtitle = label("A little less to do.", 16, QUIET, false);
        add(surface, subtitle, 3, FILL, WRAP);

        signal = new Signal();
        signal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int height = getResources().getConfiguration().screenHeightDp < 650 ? 154 : 197;
        add(surface, signal, 9, FILL, dp(height));
        state = label("", 13, AMBER, true);
        state.setGravity(Gravity.CENTER);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(surface, state, 0, FILL, WRAP);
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
        add(surface, replyPanel, 15, FILL, WRAP);
        showReply();

        TextView tryIt = label("Try a command", 15, PAPER, true);
        add(surface, tryIt, 18, FILL, WRAP);
        LinearLayout choices = row();
        addChoice(choices, "Battery", "battery", 0);
        addChoice(choices, "Time", "time", 8);
        addChoice(choices, "5 min timer", "timer for five minutes", 8);
        add(surface, choices, 7, FILL, WRAP);

        LinearLayout dock = column();
        dock.setPadding(pad, dp(8), pad, dp(11));
        dock.setBackgroundColor(BASE);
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

        LinearLayout actions = row();
        Button voice = button("Speak to ADVIS", true);
        voice.setOnClickListener(v -> launchVoice());
        actions.addView(voice, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button type = button("Type", false);
        type.setOnClickListener(v -> showComposer(true));
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        typeParams.setMarginStart(dp(8));
        actions.addView(type, typeParams);
        add(dock, actions, 7, FILL, WRAP);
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

    private void showAbout() {
        new AlertDialog.Builder(this).setTitle("ADVIS Console")
            .setMessage("This first build handles time, battery and timer requests on your phone. Typing these needs no account or connection. Voice opens Android’s installed speech provider, which may use the network. ADVIS doesn’t keep a conversation history in this build.")
            .setPositiveButton("Done", null).show();
    }

    private void showComposer(boolean keyboard) {
        typing = true;
        composer.setVisibility(View.VISIBLE);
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
        showReply();
        setState(timerPreview > 0 ? "Awaiting confirmation" : "Ready · microphone off", false);
        signal.markReply();
        replyPanel.requestRectangleOnScreen(new Rect(0, 0, replyPanel.getWidth(), dp(125)), false);
    }

    private String readBattery() {
        Intent data = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (data == null || !data.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) return Command.battery(-1, -1, "");
        String status = switch (data.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            case BatteryManager.BATTERY_STATUS_CHARGING -> "charging";
            case BatteryManager.BATTERY_STATUS_FULL -> "full";
            case BatteryManager.BATTERY_STATUS_DISCHARGING -> "discharging";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "not-charging";
            default -> "";
        };
        return Command.battery(data.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            data.getIntExtra(BatteryManager.EXTRA_SCALE, -1), status);
    }

    private void handOffTimer() {
        int seconds = timerPreview;
        if (seconds <= 0) return;
        timerPreview = 0;
        try {
            startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false).putExtra(AlarmClock.EXTRA_MESSAGE, "ADVIS timer"));
            lastReply = "Sent the timer to Android Clock. Check Clock for its status.";
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            lastReply = "No compatible Clock app was available. No timer was started.";
        }
        setState("Ready · microphone off", false);
        showReply();
    }

    private void showReply() {
        replyPanel.setVisibility(lastReply.isEmpty() ? View.GONE : View.VISIBLE);
        submitted.setText(lastRequest.isEmpty() ? "ADVIS" : "You: " + lastRequest);
        reply.setText(lastReply);
        openClock.setVisibility(timerPreview > 0 ? View.VISIBLE : View.GONE);
    }

    private void setState(String text, boolean voiceRequested) { state.setText(text); signal.visualState(voiceRequested); }
    @Override protected void onPause() { super.onPause(); signal.setForeground(false); }
    @Override protected void onResume() { super.onResume(); if (signal != null) signal.setForeground(true); }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("voice", awaitingVoice);
        out.putBoolean("typing", typing);
        out.putString("draft", draft.getText().toString());
        out.putString("request", lastRequest);
        out.putString("reply", lastReply);
        out.putInt("timer", timerPreview);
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
        if (strong) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setMinWidth(dp(48)); b.setMinHeight(dp(main ? 54 : 48));
        b.setPadding(dp(14), dp(9), dp(14), dp(9));
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(main ? 0x2e402900 : 0x32f8c669),
            shape(main ? AMBER : PANEL, 16, main ? 0 : LINE), null));
        b.setForeground(new android.graphics.drawable.StateListDrawable() {{
            addState(new int[] {android.R.attr.state_focused}, shape(0x00000000, 16, main ? BASE : AMBER));
        }});
        return b;
    }

    private final class Signal extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private final float[] wave = {.08f,.19f,.28f,.48f,.30f,.16f,.08f};
        private Shader glow;
        private long impulse = -1L;
        private boolean requested, foreground;
        Signal() { super(ConsoleActivity.this); }
        void markReply() { impulse = SystemClock.uptimeMillis(); invalidate(); }
        void setForeground(boolean value) { foreground = value; if (value) invalidate(); }
        void visualState(boolean value) { requested = value; invalidate(); }
        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            float r = Math.min(w * .40f, h * .44f);
            glow = r > 0 ? new RadialGradient(w / 2f, h / 2f, r * 1.10f, 0xff382817, BASE, Shader.TileMode.CLAMP) : null;
        }
        @Override public void onDraw(Canvas c) {
            super.onDraw(c);
            float x = getWidth()/2f, y = getHeight()/2f, r = Math.min(x*.80f,y*.88f);
            if (r <= 0) return;
            boolean motion = foreground && ValueAnimator.areAnimatorsEnabled();
            long elapsed = SystemClock.uptimeMillis() - impulse;
            float pulse = motion && impulse >= 0 && elapsed < 620 ? 1 - (float)elapsed/620 : 0;
            p.setStyle(Paint.Style.FILL);
            p.setShader(glow);
            c.drawCircle(x,y,r*1.10f,p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0xff655139); c.drawCircle(x,y,r*.90f,p);
            p.setColor(0xff6c5537); c.drawCircle(x,y,r*.63f,p);
            for (int t=0; t<48; t++) {
                double angle = Math.PI*t/24;
                float length = t%4==0 ? .13f : .06f;
                p.setColor(t%4==0 ? 0xffa78047 : 0xff514334);
                c.drawLine(x+(float)Math.cos(angle)*r,y+(float)Math.sin(angle)*r,
                    x+(float)Math.cos(angle)*r*(1-length),y+(float)Math.sin(angle)*r*(1-length),p);
            }
            p.setStrokeWidth(dp(2)); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(AMBER); arc.set(x-r*.90f,y-r*.90f,x+r*.90f,y+r*.90f);
            c.drawArc(arc, -108 + 60*pulse, 34+20*pulse, false, p);
            c.drawArc(arc, 44 + 60*pulse, 25+14*pulse, false, p);
            p.setStrokeWidth(dp(3));
            for (int i=0;i<wave.length;i++) {
                float magnitude = r*wave[i]*(.55f+.70f*pulse+(requested?.20f:0));
                float left = x+(i-3)*r*.105f;
                c.drawLine(left,y-magnitude/2,left,y+magnitude/2,p);
            }
            if (pulse>0) postInvalidateOnAnimation();
        }
    }
}
