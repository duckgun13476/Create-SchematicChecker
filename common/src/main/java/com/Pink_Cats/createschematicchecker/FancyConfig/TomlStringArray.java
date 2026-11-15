package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.util.ArrayList;
import java.util.List;

/** Strict reader for the string arrays used by CSC's configuration. */
final class TomlStringArray {
    private TomlStringArray() { }

    static boolean isComplete(String text) {
        char quote = 0;
        boolean escape = false, comment = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (comment) { if (c == '\n' || c == '\r') comment = false; continue; }
            if (quote != 0) {
                if (escape) escape = false;
                else if (quote == '"' && c == '\\') escape = true;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') quote = c;
            else if (c == '#') comment = true;
            else if (c == ']') return true;
        }
        return false;
    }

    static String[] parse(String text) {
        if (text == null) throw new IllegalArgumentException("Missing string array");
        int i = skip(text, 0);
        if (i == text.length() || text.charAt(i++) != '[') throw invalid();
        List<String> values = new ArrayList<>();
        while (true) {
            i = skip(text, i);
            if (i >= text.length()) throw invalid();
            if (text.charAt(i) == ']') {
                if (skip(text, i + 1) != text.length()) throw invalid();
                return values.toArray(new String[0]);
            }
            char quote = text.charAt(i++);
            if (quote != '"' && quote != '\'') throw invalid();
            StringBuilder item = new StringBuilder();
            boolean closed = false;
            while (i < text.length()) {
                char c = text.charAt(i++);
                if (c == quote) { closed = true; break; }
                if (c == '\n' || c == '\r') throw invalid();
                if (quote == '"' && c == '\\') {
                    if (i >= text.length()) throw invalid();
                    char e = text.charAt(i++);
                    switch (e) {
                        case 'b': item.append('\b'); break;
                        case 't': item.append('\t'); break;
                        case 'n': item.append('\n'); break;
                        case 'f': item.append('\f'); break;
                        case 'r': item.append('\r'); break;
                        case '"': case '\\': item.append(e); break;
                        case 'u': case 'U':
                            int digits = e == 'u' ? 4 : 8;
                            if (i + digits > text.length()) throw invalid();
                            int cp;
                            try { cp = (int) Long.parseLong(text.substring(i, i + digits), 16); }
                            catch (NumberFormatException error) { throw invalid(); }
                            if (!Character.isValidCodePoint(cp) || cp >= 0xD800 && cp <= 0xDFFF) throw invalid();
                            item.appendCodePoint(cp); i += digits; break;
                        default: throw invalid();
                    }
                } else item.append(c);
            }
            if (!closed) throw invalid();
            values.add(item.toString());
            i = skip(text, i);
            if (i >= text.length()) throw invalid();
            if (text.charAt(i) == ']') continue;
            if (text.charAt(i++) != ',') throw invalid();
        }
    }

    private static int skip(String s, int i) {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c != '#') break;
            while (i < s.length() && s.charAt(i) != '\n' && s.charAt(i) != '\r') i++;
        }
        return i;
    }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid TOML string array"); }
}
