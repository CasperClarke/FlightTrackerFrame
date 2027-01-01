package android.util;

/** Says nothing: the one of android.jar only fails. */
public final class Log {
    public static int i(String tag, String text) { return 0; }
    public static int w(String tag, String text) { return 0; }
    public static int w(String tag, String text, Throwable e) { return 0; }
}
