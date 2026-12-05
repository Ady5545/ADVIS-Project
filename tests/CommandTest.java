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
        System.out.println(done + " assertions passed");
    }
}
