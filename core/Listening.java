package dev.joycon2.driver;

final class Listening {
    static boolean shouldStart(boolean fromSetup, boolean enabled, boolean saved, boolean permitted) {
        return permitted && (fromSetup || (enabled && saved));
    }
}
