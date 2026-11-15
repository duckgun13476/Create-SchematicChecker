package com.Pink_Cats.createschematicchecker.audit;

import com.Pink_Cats.createschematicchecker.core.BlueCore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import static com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister.white_list_mod_enable;

/** Runs the version's real checker without invoking the upload or writeback path. */
public final class CoreScanCheck implements BatchScanner.Check {
    private final long epoch;

    public CoreScanCheck(long epoch) { this.epoch = epoch; }

    @Override
    public BatchScanner.Outcome scan(Path source, byte[] bytes) throws Exception {
        ScanEpoch.beginCheck(epoch);
        try {
            List<String> log = new ArrayList<>();
            Map<String, Object> result = new BlueCore().scanBytes(bytes, log);
            if (result == null) throw new IOException("Core returned no scan result");
            boolean cheat = flag(result, "Cheat");
            boolean problem = flag(result, "Problem");
            boolean cannotCheck = flag(result, "CannotCheck");
            Object filteredValue = result.get("WhiteListModFiltered");
            boolean filteredKnown = filteredValue instanceof Boolean;
            boolean filtered = filteredKnown && (Boolean) filteredValue;
            String status = cheat || problem || cannotCheck || (!filteredKnown && white_list_mod_enable)
                    ? "REVIEW" : filtered ? "FILTERED" : "PASS";
            StringBuilder details = new StringBuilder();
            details.append("source64=").append(base64(source.toAbsolutePath().normalize().toString()));
            details.append("\ncheat=").append(cheat).append("\nproblem=").append(problem)
                    .append("\ncannotCheck=").append(cannotCheck)
                    .append("\nwhitelistFiltered=").append(filteredKnown ? Boolean.toString(filtered) : "unknown");
            Object reason = result.get("FailureReason");
            if (reason != null) details.append("\nreason64=").append(base64(reason.toString()));
            int count = 0;
            for (String entry : log) {
                if (count++ >= 256 || details.length() >= 131072) {
                    details.append("\nlogTruncated=true");
                    break;
                }
                String item = entry == null ? "null" : entry;
                if (item.length() > 4096) item = item.substring(0, 4096);
                details.append("\nlog64=").append(base64(item));
            }
            return new BatchScanner.Outcome(status, details.toString());
        } finally {
            ScanEpoch.endCheck();
        }
    }

    private static boolean flag(Map<String, Object> result, String key) throws IOException {
        Object value = result.get(key);
        if (!(value instanceof Boolean)) throw new IOException("Core returned invalid " + key);
        return (Boolean) value;
    }

    private static String base64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
