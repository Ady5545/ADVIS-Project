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
        expect(DeckState.reactor(true,false,300), DeckState.Reactor.CONFIRM);
        expect(DeckState.reactor(false,true,3), DeckState.Reactor.CONFIRM);
        expect(DeckState.reactor(false,true,0), DeckState.Reactor.SPEAKING);
        expect(DeckState.reactor(true,false,0), DeckState.Reactor.VOICE);
        expect(DeckState.reactor(false,false,0), DeckState.Reactor.IDLE);
        expect(DeckState.duration(300), "05:00");
        expect(DeckState.duration(3661), "1:01:01");
        expect(DeckProfile.read("STEALTH"), DeckProfile.STEALTH);
        expect(DeckProfile.read("unknown"), DeckProfile.STARK);
        SpeechEnvelope envelope = new SpeechEnvelope();
        expect(envelope.aroundPlayback(0,0) == null, true);
        envelope.configure(8000, SpeechEnvelope.Encoding.U8, 1);
        byte[] voiceBytes = new byte[512];
        java.util.Arrays.fill(voiceBytes, (byte)128);
        voiceBytes[270]=0;
        envelope.append(voiceBytes);
        expect(envelope.aroundPlayback(0,0).levels()[7],0f);
        expect(envelope.aroundPlayback(256,0).levels()[7],1f);
        expect(envelope.aroundPlayback(256,0).sampleRateHz(),8000);
        expect(envelope.aroundPlayback(513,0) == null,true);
        int[] backdrop = {0xff000000,0xffff0000,0xff000000};
        BackdropPixels.blur(backdrop,new int[3],3,1,1);
        expect(backdrop[0],0xff550000);
        expect(backdrop[1],0xff550000);
        expect(backdrop[2],0xff550000);
        int[] flat = {0xff123456,0xff123456,0xff123456,0xff123456};
        BackdropPixels.blur(flat,new int[4],2,2,4);
        expect(flat[0],0xff123456);
        expect(flat[3],0xff123456);
        expect(CommandEntry.merge("", "battery"), new CommandEntry.Dictation("battery",""));
        expect(CommandEntry.merge("time", "battery"), new CommandEntry.Dictation("time","battery"));
        expect(CommandEntry.merge("time", "  "), new CommandEntry.Dictation("time",""));
        expect(CommandEntry.command(" battery  "), "battery");
        expect(CommandEntry.command("x".repeat(399)+"😀").length(),399);
        System.out.println(done + " assertions passed");
    }
}
