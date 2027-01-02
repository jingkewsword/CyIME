import com.kingzcheung.xime.rime.RimeEngine;
import java.io.File;
import java.util.Arrays;
import java.util.List;

/** Run with the host JNI directory and an isolated, deployed copy of the three production schemas. */
public final class ShortSymbolProbe {
    public static void main(String[] args) {
        System.load(new File(args[0], "librime_jni.so").getAbsolutePath());
        RimeEngine engine = new RimeEngine();
        engine.nativeInitialize(args[1], args[1]);
        try {
            if (!engine.nativeCreateSession()) throw new AssertionError("session");
            engine.nativeSetIncognito(true);
            for (String schema : List.of("rime_ice", "double_pinyin_ziranma", "cyime_migala3_t9")) {
                if (!engine.nativeSwitchSchema(schema)) throw new AssertionError(schema);
                engine.nativeSetOption("ascii_mode", false);
                engine.nativeSetOption("emoji", true);
                int column = schema.equals("rime_ice") ? 0 : schema.equals("double_pinyin_ziranma") ? 1 : 2;
                check(engine, column, "右", "→", "you", "yb", "91");
                check(engine, column, "上下", "↕", "shangxia", "uhxw", "8594");
                check(engine, column, "左下", "↙", "zuoxia", "zoxw", "9694");
                check(engine, column, "大于等于", "≥", "dayudengyu", "dayudgyu", "32983898");
                check(engine, column, "勾选", "☑", "gouxuan", "gbxr", "4197");
            }
        } finally {
            engine.nativeDestroy();
        }
    }

    private static void check(RimeEngine engine, int column, String word, String symbol, String... codes) {
        boolean t9 = column == 2;
        List<String> baseline = null;
        for (boolean enabled : new boolean[]{false, true}) {
            if (t9) {
                engine.nativeT9ClearComposition(1);
                engine.nativeT9FlushRimeInput();
            }
            engine.nativeProcessKey(0xff1b, 0);
            engine.nativeSetOption("cyime_symbol_names", enabled);
            for (char c : codes[column].toCharArray()) {
                if (!engine.nativeProcessKey(c, 0)) throw new AssertionError(codes[column]);
                if (t9) engine.nativeT9FlushRimeInput();
            }
            String[][] rows = engine.nativeInspectCandidates(60);
            List<String> texts = Arrays.stream(rows).map(row -> row[0]).toList();
            List<String> words = texts.stream().filter(s -> Character.isLetter(s.codePointAt(0))).limit(6).toList();
            if (!texts.contains(word)) throw new AssertionError(word + texts);
            if (!enabled) {
                if (texts.contains(symbol)) throw new AssertionError(symbol);
                baseline = words;
                continue;
            }
            if (!words.equals(baseline) || texts.indexOf(symbol) != 3 ||
                    texts.stream().limit(6).filter(List.of("→", "↑", "↕", "↙", "←", "≥", ">", "☑", "✔")::contains).count() != 1)
                throw new AssertionError(codes[column] + texts);
            if (t9) {
                // Comment-free T9 choices go straight to the editor only when no digits remain.
                if (!rows[3][1].isBlank() || engine.nativeT9LeavesDigits(symbol)) throw new AssertionError(symbol);
            } else if (!engine.nativeSelectCandidateByGlobalIndex(3) || !symbol.equals(engine.nativeCommit())) {
                throw new AssertionError(symbol);
            }
        }
    }
}
