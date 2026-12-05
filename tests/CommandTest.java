package com.advis.console;

public final class CommandTest {
    static int done;
    private static void expect(Object actual, Object expected) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + " but got " + actual);
        done++;
    }

    public static void main(String[] args) {
        expect(Command.parse("Battery level?").kind(), Command.Kind.BATTERY);
        expect(Command.parse(" ADVIS, what time is it? ").kind(), Command.Kind.TIME);
        expect(Command.parse("set a timer for five minutes"), new Command.Match(Command.Kind.TIMER, 300));
        expect(Command.parse("timer 15 seconds"), new Command.Match(Command.Kind.TIMER, 15));
        expect(Command.parse("timer for 1440 minutes").seconds(), 86400);
        expect(Command.parse("timer for 1441 minutes").kind(), Command.Kind.UNKNOWN);
        expect(Command.parse("timer for 0 minutes").kind(), Command.Kind.UNKNOWN);
        expect(Command.parse("do not set a timer for five minutes").kind(), Command.Kind.UNKNOWN);
        expect(Command.parse("would you set a timer for five minutes").kind(), Command.Kind.UNKNOWN);
        expect(Command.parse("send my contacts").kind(), Command.Kind.UNKNOWN);
        expect(Command.parse(null).kind(), Command.Kind.UNKNOWN);
        expect(Command.battery(63,100,"charging"), "Battery at 63%. It’s charging.");
        expect(Command.battery(100,100,"full"), "Battery at 100%. It reports a full charge.");
        expect(Command.battery(50,100,""), "Battery at 50%. Charging status is unavailable.");
        expect(Command.battery(101,100,"full"), "This device didn’t report a battery reading.");
        expect(HudMotion.frame(HudMotion.Cue.WAKE, 0, true, true), new HudMotion.Frame(0f, true));
        expect(HudMotion.frame(HudMotion.Cue.WAKE, 760, true, true), new HudMotion.Frame(1f, false));
        expect(HudMotion.frame(HudMotion.Cue.RESULT, 120, false, true), new HudMotion.Frame(1f, false));
        expect(HudMotion.frame(HudMotion.Cue.VOICE, 90, true, false), new HudMotion.Frame(1f, false));
        expect(HudMotion.frame(HudMotion.Cue.CONFIRM, -1, true, true).phase(), 0f);
        expect(HudMotion.frame(HudMotion.Cue.RESULT, 240, true, true).phase(), .875f);
        expect(PowerReading.of(63,100,3,true), new PowerReading(63, "discharging"));
        expect(PowerReading.of(100,100,5,true).dashboardStatus(), "Full charge");
        expect(PowerReading.of(100,100,2,false).dashboardStatus(), "Unavailable");
        expect(PowerReading.of(50,100,-1,true).dashboardStatus(), "Charge state unknown");
        SpeechTurn speech = new SpeechTurn();
        expect(speech.matches(null), false);
        String first = speech.begin();
        expect(speech.matches(first), true);
        expect(speech.finish(first), true);
        expect(speech.matches(first), false);
        String second = speech.begin();
        expect(speech.finish(first), false);
        expect(speech.matches(second), true);
        expect(speech.finish(second), true);
        System.out.println(done + " assertions passed");
    }
}
