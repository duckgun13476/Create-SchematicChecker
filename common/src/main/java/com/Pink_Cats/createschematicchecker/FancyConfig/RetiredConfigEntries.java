package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps obsolete configuration values visible without loading them. */
final class RetiredConfigEntries {
    private static final String MARKER = "# --- CSC: inactive settings (not loaded) ---";
    private static final Pattern TABLE = Pattern.compile("\\[\\s*([\\w.-]+)\\s*]\\s*(?:#.*)?");
    private static final Pattern KEY = Pattern.compile("\\s*([\\w.-]+)\\s*=\\s*(.*)");

    private RetiredConfigEntries() {}

    static void appendFromArchive(Path archive, Path config, Set<String> supported) {
        try {
            String old = new String(Files.readAllBytes(archive), StandardCharsets.UTF_8);
            List<String> retired = collect(old, supported);
            if (retired.isEmpty()) return;
            String current = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
            String newline = current.contains("\r\n") ? "\r\n" : "\n";
            String result = current + (current.endsWith("\n") || current.isEmpty() ? "" : newline)
                    + newline + MARKER + newline + String.join(newline, retired) + newline;
            Path temp = Files.createTempFile(config.toAbsolutePath().getParent(), "csc-retired-", ".tmp");
            try {
                Files.write(temp, result.getBytes(StandardCharsets.UTF_8));
                Files.move(temp, config, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to preserve retired CSC configuration", ex);
        }
    }

    static List<String> collect(String original, Set<String> supported) {
        String[] lines = original.replaceFirst("^\\uFEFF", "").split("\\r?\\n", -1);
        List<String> retired = new ArrayList<>();
        String section = "";
        String lastSection = null;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.equals(MARKER)) {
                for (i++; i < lines.length && lines[i].trim().startsWith("#"); i++) retired.add(lines[i]);
                i--;
                continue;
            }
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            Matcher table = TABLE.matcher(trimmed);
            if (table.matches()) {
                section = table.group(1);
                continue;
            }
            Matcher key = KEY.matcher(line);
            if (!key.matches()) throw new IllegalArgumentException("Unsupported config at line " + (i + 1));
            String fullKey = section.isEmpty() ? key.group(1) : section + "." + key.group(1);
            int first = i;
            int depth = arrayDepth(key.group(2), 0);
            while (depth > 0 && ++i < lines.length) depth = arrayDepth(lines[i], depth);
            if (depth != 0 || i >= lines.length) throw new IllegalArgumentException("Invalid array at line " + (first + 1));
            if (supported.contains(fullKey)) continue;
            if (!section.equals(lastSection)) {
                retired.add(section.isEmpty() ? "# (root)" : "# [" + section + "]");
                lastSection = section;
            }
            for (int j = first; j <= i; j++) retired.add("# " + lines[j]);
        }
        return retired;
    }

    private static int arrayDepth(String line, int depth) {
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (quote == '"' && c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (c == '#') break;
            else if (c == '"' || c == '\'') quote = c;
            else if (c == '[') depth++;
            else if (c == ']') depth--;
            if (depth < 0) throw new IllegalArgumentException("Unexpected closing bracket");
        }
        if (quote != 0) throw new IllegalArgumentException("Unclosed quoted value");
        return depth;
    }
}
