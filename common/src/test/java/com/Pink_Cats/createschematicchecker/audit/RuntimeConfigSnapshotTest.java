package com.Pink_Cats.createschematicchecker.audit;

import java.util.Arrays;

public final class RuntimeConfigSnapshotTest {
    public static final class FakeConfig {
        public static String[][] rules = {{"a", "b"}};
        public static boolean enabled = true;
        public static int CheckCount = 0;
        public static String report_token = "private";
    }
    public static void main(String[] args) throws Exception {
        byte[] first = RuntimeConfigSnapshot.capture(FakeConfig.class);
        FakeConfig.CheckCount++;
        FakeConfig.report_token = "changed";
        if (!Arrays.equals(first, RuntimeConfigSnapshot.capture(FakeConfig.class))) throw new AssertionError("non-scanning data included");
        FakeConfig.rules[0][1] = "changed";
        if (Arrays.equals(first, RuntimeConfigSnapshot.capture(FakeConfig.class))) throw new AssertionError("rule change ignored");
        System.out.println("CONFIG_SNAPSHOT_TEST_PASS");
    }
}
