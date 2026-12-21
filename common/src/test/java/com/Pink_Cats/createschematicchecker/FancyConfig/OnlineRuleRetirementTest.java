package com.Pink_Cats.createschematicchecker.FancyConfig;

import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister.*;

/** Run in a fresh JVM and working directory, without contacting any service. */
public final class OnlineRuleRetirementTest {
    public static void main(String[] args) throws Exception {
        URL.setURLStreamHandlerFactory(protocol -> {
            if (!protocol.equals("https") && !protocol.equals("http")) return null;
            return new URLStreamHandler() {
                protected URLConnection openConnection(URL url) {
                    throw new AssertionError("Unexpected request on config load: " + url.getPath());
                }
            };
        });
        Path dir = Path.of("config", "CSC");
        Path cache = Files.createDirectories(dir.resolve("online")).resolve("rule_2026_12_01_00_00_00.json");
        CSC_RELOAD();
        Path userRules = dir.resolve("user_rule.json");
        String local = Files.readString(userRules).replace("path.path", "custom.path");
        String old = local.replace("custom.path", "cached.path");
        Files.writeString(cache, old);
        Files.writeString(userRules, local);
        Path config = dir.resolve("config.toml");
        for (boolean heartbeat : new boolean[]{true, false}) {
            for (boolean manual : new boolean[]{true, false}) {
                Files.writeString(config, "[online]\nenableAutoUpdate = " + heartbeat
                        + "\nenableManualConfig = " + manual + "\nreport = " + !heartbeat + "\n");
                CSC_RELOAD();
                if (enable_auto_config_update != heartbeat || report_schematic == heartbeat)
                    throw new AssertionError("Heartbeat or reporting setting changed");
                for (String[][] rules : new String[][][]{ID_match_rule, Operate_match_rule}) {
                    String active = Arrays.deepToString(rules);
                    if (active.contains("cached.path") || active.contains("custom.path") != manual)
                        throw new AssertionError("Wrong rules after reload");
                }
                if (!Files.readString(cache).equals(old)) throw new AssertionError("Old cache changed");
            }
        }
        System.out.println("ONLINE_RULE_RETIREMENT_PASS");
    }
}
