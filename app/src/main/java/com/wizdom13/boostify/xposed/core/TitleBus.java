package com.wizdom13.boostify.xposed.core;

import androidx.annotation.Nullable;

public final class TitleBus {
    private TitleBus() {}
    private static volatile String lastTitle;

    public static void set(@Nullable String t) { lastTitle = t; }
    public static @Nullable String get() { return lastTitle; }
    public static void clear() { lastTitle = null; }
}
