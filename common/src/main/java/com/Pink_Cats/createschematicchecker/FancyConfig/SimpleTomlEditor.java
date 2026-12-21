package com.Pink_Cats.createschematicchecker.FancyConfig;

import com.Pink_Cats.createschematicchecker.lang.CSCLanguage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Edits CSC's scalar and string-array TOML without reserializing user entries. */
public final class SimpleTomlEditor {
    private final Path path;
    private final Map<String, Object> defaults = new LinkedHashMap<>();
    private final Map<String, List<String>> comments = new HashMap<>();
    private Document current;

    public SimpleTomlEditor(String filePath) {
        path = Paths.get(filePath).toAbsolutePath();
        current = read();
    }

    private static String readUtf8(Path path) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Files.readAllBytes(path))).toString();
    }

    private Document read() {
        try {
            return new Document(Files.notExists(path) ? "" : readUtf8(path));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Object ConfigValue_IO(String key, Object fallback) {
        defaults.putIfAbsent(key, fallback);
        Object value = current.value(key, defaults.get(key));
        if (fallback instanceof String[] && current.raw.containsKey(key)) return current.raw.get(key);
        return value;
    }

    void insertCommentAboveKeyIfMissing(String key, String comment) {
        comments.computeIfAbsent(key, k -> new ArrayList<>()).add(comment);
    }

    void reload() {
        reconcile(read(), null, null);
    }

    void setScalarValue(String key, boolean value) {
        if (!(defaults.get(key) instanceof Boolean)) throw new IllegalArgumentException(key);
        reconcile(read(), key, value);
    }

    void finishRegistration() {
        reconcile(current, null, null);
    }

    private void reconcile(Document doc, String override, Boolean setting) {
        for (Map.Entry<String, Object> entry : defaults.entrySet())
            doc.value(entry.getKey(), entry.getValue());

        boolean upgrading = defaults.containsKey("ConfigVersion")
                && !Objects.equals(defaults.get("ConfigVersion"), doc.value("ConfigVersion", ""));
        doc.refreshHelp("ConfigVersion", "config.ConfigVersion");
        doc.refreshHelp("Language", "config.explain1", "config.lang");
        for (int i = 2; i <= 10; i++) doc.removeHelp("Language", "config.explain" + i);
        doc.removeHelp("core.KillEntity", "config.KillEntity2", "config.KillEntity3");
        doc.removeHelp("core.whitelistEntity", "config.whitelistEntity2", "config.whitelistEntity3");
        doc.refreshHelp("core.Enable", "config.EnableOrNot");
        doc.refreshHelp("core.ShowWhitelistModeNotice", "config.ShowWhitelistModeNotice");
        doc.refreshHelp("core.BanTag", "config.BanTag");
        doc.refreshHelp("core.BanEntity", "config.BanEntity", "config.BanEntity2");
        doc.refreshHelp("core.whitelistEntity", "config.whitelistEntity");
        doc.refreshHelp("debug.DebugTotalBlock", "config.DebugTotalBlock");
        doc.refreshHelp("function.checkBelt", "config.checkBelt", "config.checkBelt2");
        doc.refreshHelp("function.TryRemoveBeltNotKill", "config.TryRemoveBeltNotKill", "config.TryRemoveBeltNotKill2");
        doc.refreshHelp("function.maxBeltCheatLimit", "config.maxBeltCheatLimit", "config.maxBeltCheatLimit2");
        doc.refreshHelp("function.maxConveyorCheatDistanceLimit", "config.maxConveyorCheatDistanceLimit",
                "config.maxConveyorCheatDistanceLimit2");
        doc.refreshHelp("function.maxConveyorCheatLimit", "config.maxConveyorCheatLimit", "config.maxConveyorCheatLimit2");
        doc.refreshHelp("function.maxConveyorAllowDegree", "config.maxConveyorAllowDegree");
        doc.refreshHelp("online.enableAutoUpdate", "config.online.enableAutoUpdate1", "config.online.enableAutoUpdate2",
                "config.online.enableAutoUpdate3", "config.online.enableAutoUpdate4", "config.online.enableAutoUpdate5");
        doc.refreshHelp("online.UpdateInfo", "config.online.UpdateInfo");
        for (String key : doc.raw.keySet()) {
            if (!defaults.containsKey(key)) {
                if (upgrading) doc.retire(doc.starts.get(key), doc.ends.get(key));
            } else if (key.equals(override)) {
                doc.replace(key, setting.toString());
            } else if (key.equals("ConfigVersion") && !defaults.get(key).equals(doc.value(key, ""))) {
                doc.replace(key, format(defaults.get(key)));
            }
        }
        Map<String,List<String>> additions = new LinkedHashMap<>();
        Set<String> sections = new HashSet<>();
        for (String key : defaults.keySet()) {
            int dot = key.lastIndexOf('.');
            String section = dot < 0 ? "" : key.substring(0, dot);
            sections.add(section);
            if (doc.raw.containsKey(key)) continue;
            List<String> lines = additions.computeIfAbsent(section, k -> new ArrayList<>());
            String indent = section.isEmpty() ? "" : "    ";
            for (String comment : comments.getOrDefault(key, Collections.emptyList()))
                for (String line : comment.split("\\R")) lines.add(indent + "# " + line);
            Object value = key.equals(override) ? setting : defaults.get(key);
            lines.add(indent + key.substring(dot + 1) + " = " + format(value));
        }
        doc.tables.forEach((table, line) -> {
            if (upgrading && !sections.contains(table)) doc.retire(line, line);
        });
        Map<Integer,List<String>> inserts = new TreeMap<>(Comparator.reverseOrder());
        List<String> newTables = new ArrayList<>();
        additions.forEach((section, lines) -> {
            Integer at = doc.sectionEnds.get(section);
            if (at == null) {
                newTables.add("[" + section + "]");
                newTables.addAll(lines);
                return;
            }
            inserts.computeIfAbsent(at, k -> new ArrayList<>()).addAll(lines);
        });
        doc.collectRetired(upgrading ? RetiredConfigEntries.collect(doc.original, defaults.keySet()) : null);
        inserts.forEach((at, lines) -> doc.lines.addAll(at, lines));
        doc.lines.removeIf(Objects::isNull);
        doc.lines.addAll(newTables);
        if (!doc.footer.isEmpty()) {
            while (!doc.lines.isEmpty() && doc.lines.get(doc.lines.size() - 1).trim().isEmpty()) {
                doc.lines.remove(doc.lines.size() - 1);
            }
            doc.lines.addAll(Collections.nCopies(4, ""));
            doc.lines.addAll(doc.footer);
        }
        String text = doc.render();
        Document next = new Document(text);
        if (!next.raw.keySet().containsAll(defaults.keySet())) throw new IllegalArgumentException("Missing CSC config keys");
        for (Map.Entry<String,Object> entry : defaults.entrySet()) {
            String key = entry.getKey();
            Object expected = key.equals(override) ? setting : key.equals("ConfigVersion") ?
                    entry.getValue() : doc.value(key, entry.getValue());
            if (!Objects.deepEquals(expected, next.value(key, entry.getValue())))
                throw new IllegalArgumentException("CSC config roundtrip: " + key);
        }
        if (!text.equals(doc.original)) {
            Path backup = save(doc, text);
            if (backup != null && doc.raw.containsKey("ConfigVersion") && defaults.containsKey("ConfigVersion")) {
                String previous = (String) doc.value("ConfigVersion", "");
                String version = (String) defaults.get("ConfigVersion");
                if (!previous.equals(version)) ConfigArchiveNotice.markArchived(previous, version, backup);
            }
        }
        current = next;
    }

    private Path save(Document doc, String text) {
        Path backup = null;
        try {
            Path tmp = Files.createTempFile(path.getParent(), "config-", ".tmp");
            try {
                Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
                if (!readUtf8(tmp).equals(text)) throw new IOException("CSC config write mismatch");
                if (Files.exists(path)) {
                    if (!readUtf8(path).equals(doc.original)) throw new IOException("CSC config changed");
                    backup = Files.createTempFile(path.getParent(), "config_old_", ".toml");
                    Files.write(backup, doc.original.getBytes(StandardCharsets.UTF_8));
                    if (!readUtf8(backup).equals(doc.original)) throw new IOException("CSC backup mismatch");
                } else if (!doc.original.isEmpty()) throw new IOException("CSC config missing");
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return backup;
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String format(Object value) {
        if (value instanceof String[]) {
            StringJoiner join = new StringJoiner(", ", "[", "]");
            for (String s : (String[]) value) join.add(format(s));
            return join.toString();
        }
        if (value instanceof String) return "\"" + value.toString().replace("\\", "\\\\")
                .replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
        return value.toString();
    }

    private static final class Document {
        private static final Pattern TABLE = Pattern.compile("\\[\\s*([\\w.-]+)\\s*]\\s*(?:#.*)?");
        private static final Pattern KEY = Pattern.compile("\\s*([\\w.-]+)\\s*=\\s*(.*)");
        private static final List<String> LANGUAGES = Arrays.asList("en_us", "zh_cn", "zh_tw", "ja_jp");
        static final String FOOTER = "# --- CSC: inactive settings (not loaded) ---";
        final List<String> footer = new ArrayList<>();
        final SortedMap<Integer,Integer> retired = new TreeMap<>();
        final String original, newline;
        final List<String> lines;
        final Map<String,String> raw = new LinkedHashMap<>();
        final Map<String,Integer> starts = new HashMap<>(), ends = new HashMap<>();
        final Map<String,Integer> tables = new HashMap<>(), sectionEnds = new HashMap<>();

        Document(String text) {
            original = text;
            newline = text.contains("\r\n") ? "\r\n" : "\n";
            lines = new ArrayList<>(Arrays.asList(text.replaceFirst("^\\uFEFF", "").split("\\r?\\n", -1)));
            if (lines.get(lines.size()-1).isEmpty()) lines.remove(lines.size()-1);
            String section = "";
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).equals(FOOTER)) {
                    int end = i + 1;
                    while (end < lines.size() && lines.get(end).trim().startsWith("#")) end++;
                    footer.addAll(lines.subList(i, end));
                    while (i > 0 && lines.get(i - 1).trim().isEmpty()) i--;
                    lines.subList(i, end).clear();
                    i--;
                    continue;
                }
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                Matcher header = TABLE.matcher(line);
                if (header.matches()) {
                    sectionEnds.put(section, i);
                    section = header.group(1);
                    if (tables.put(section, i) != null) throw invalid(i);
                    continue;
                }
                Matcher pair = KEY.matcher(line);
                if (!pair.matches()) throw invalid(i);
                String key = (section.isEmpty() ? "" : section + ".") + pair.group(1);
                if (starts.put(key, i) != null) throw invalid(i);
                StringBuilder value = new StringBuilder();
                int depth = 0;
                do {
                    String part = value.length() == 0 ? pair.group(2) : lines.get(i);
                    int end = commentIndex(part);
                    char quote = 0;
                    for (int j = 0; j < end; j++) {
                        char ch = part.charAt(j);
                        if (quote != 0) {
                            if (quote == '"' && ch == '\\') j++;
                            else if (ch == quote) quote = 0;
                        } else if (ch == '"' || ch == '\'') quote = ch;
                        else if (ch == '[') depth++;
                        else if (ch == ']' && --depth < 0) throw invalid(i);
                    }
                    if (quote != 0) throw invalid(i);
                    value.append(part, 0, end).append('\n');
                    if (depth == 0) break;
                    if (++i == lines.size()) throw invalid(i-1);
                } while (true);
                String token = value.toString().trim();
                if (token.isEmpty()) throw invalid(i);
                raw.put(key, token);
                ends.put(key, i);
            }
            sectionEnds.put(section, lines.size());
        }

        private static IllegalArgumentException invalid(int index) {
            return new IllegalArgumentException("Invalid CSC TOML at line " + (index + 1));
        }

        Object value(String key, Object fallback) {
            String token = raw.get(key);
            if (token == null) return fallback;
            if (fallback instanceof String[]) return TomlStringArray.parse(token);
            if (fallback instanceof String && (token.startsWith("\"") || token.startsWith("'"))) {
                String[] strings = TomlStringArray.parse("[" + token + "]");
                if (strings.length == 1) return strings[0];
            }
            if (fallback instanceof Boolean && ("true".equals(token) || "false".equals(token)))
                return Boolean.valueOf(token);
            if (fallback instanceof Integer && token.matches("[+-]?[0-9]+")) return Integer.valueOf(token);
            throw invalid(starts.get(key));
        }

        private static int commentIndex(String line) {
            char quote = 0;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (quote != 0) {
                    if (quote == '"' && c == '\\') i++;
                    else if (c == quote) quote = 0;
                } else if (c == '"' || c == '\'') quote = c;
                else if (c == '#') return i;
            }
            return line.length();
        }

        // Only exact CSC text attached to the corresponding key is owned by the mod.
        private int findHelp(int first, String text) {
            if (text == null || text.trim().isEmpty()) return -1;
            text = text.trim();
            for (int i = first - 1; i >= 0; i--) {
                String line = lines.get(i);
                if (line == null) continue;
                if (!line.trim().startsWith("#")) break;
                String content = line.trim().substring(1).trim();
                if (content.equals(text)) return i;
                if (content.equals(ConfigRegister.CommitBreak) || KEY.matcher(content).matches()) break;
            }
            return -1;
        }

        void removeHelp(String key, String... messages) {
            Integer first = starts.get(key);
            if (first == null) return;
            for (String message : messages) {
                for (String language : LANGUAGES) {
                    int index = findHelp(first, CSCLanguage.getTranslation(language, "legacy." + message));
                    if (index < 0) continue;
                    lines.set(index, null);
                    break;
                }
            }
        }

        void refreshHelp(String key, String... messages) {
            Integer first = starts.get(key);
            if (first == null) return;
            for (String message : messages) refreshHelpLine(first, message);
        }

        private void refreshHelpLine(int first, String message) {
            for (String language : LANGUAGES) {
                int index = findHelp(first, CSCLanguage.getTranslation(language, "legacy." + message));
                if (index < 0 && message.startsWith("config.online.enableAutoUpdate"))
                    index = findHelp(first, CSCLanguage.getTranslation(language, "retired." + message));
                if (index < 0 && message.equals("config.online.enableAutoUpdate1"))
                    index = findHelp(first, CSCLanguage.getTranslation(language, "previous." + message));
                if (index < 0) continue;
                String updated = CSCLanguage.getTranslation(language, message);
                String line = lines.get(index);
                if (updated != null) lines.set(index, line.substring(0, line.indexOf('#')) + "# " + updated);
                break;
            }
        }

        void retire(int first, int last) {
            retired.put(first, last);
        }

        void collectRetired(List<String> archivedEntries) {
            if (retired.isEmpty()) return;
            footer.clear();
            footer.add(FOOTER);
            if (archivedEntries != null) footer.addAll(archivedEntries);
            for (Map.Entry<Integer,Integer> range : retired.entrySet()) {
                for (int i = range.getKey(); i <= range.getValue(); i++) lines.set(i, null);
            }
        }

        void replace(String key, String replacement) {
            int i = starts.get(key);
            String line = lines.get(i);
            int start = line.indexOf('=') + 1;
            int end = commentIndex(line);
            String old = line.substring(start, end).trim();
            int pos = line.indexOf(old, start);
            lines.set(i, line.substring(0, pos) + replacement + line.substring(pos + old.length()));
        }

        String render() {
            String bom = original.startsWith("\uFEFF") ? "\uFEFF" : "";
            String tail = original.isEmpty() || original.endsWith("\n") ? newline : "";
            return bom + String.join(newline, lines) + tail;
        }
    }
}
