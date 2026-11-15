package com.Pink_Cats.createschematicchecker.audit;

import com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister;
import com.Pink_Cats.createschematicchecker.core.BlueCore;
import com.Pink_Cats.createschematicchecker.core.BlueEngine.NbtFunc;
import com.pinkcats.torque.layer.TorqueLayer;
import com.pinkcats.torque.layer.platform.Platform;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Capture a mutually consistent identity under the configuration read lock. */
public final class RuntimeScanEnvironment {
    public final String digest;
    public final long epoch;
    private RuntimeScanEnvironment(String digest, long epoch) { this.digest = digest; this.epoch = epoch; }

    public static RuntimeScanEnvironment capture() throws IOException {
        long epoch = ScanEpoch.snapshot();
        ScanEpoch.beginCheck(epoch);
        try {
            Platform platform = TorqueLayer.platform();
            String loader = platform.loaderName();
            String minecraft = platform.minecraftVersion();
            String api = platform.apiVersion();
            if (loader == null || loader.isEmpty() || minecraft == null || minecraft.isEmpty() || api == null || api.isEmpty())
                throw new IOException("Incomplete runtime platform identity");
            Map<String, byte[]> parts = new HashMap<>();
            parts.put("platform", (loader + "\n" + minecraft + "\n" + api).getBytes(StandardCharsets.UTF_8));
            parts.put("config", capturePart("configuration", () -> RuntimeConfigSnapshot.capture(ConfigRegister.class)));
            parts.put("code", capturePart("code", () -> RuntimeCodeSnapshot.capture(BlueCore.class, NbtFunc.class, TorqueLayer.class, platform.getClass())));
            parts.put("registry", capturePart("item registry", () -> RuntimeRegistrySnapshot.capture(loader, minecraft)));
            parts.put("mods", capturePart("mod list", () -> RuntimeModSnapshot.capture(loader)));
            return new RuntimeScanEnvironment(ScanIdentity.digest(parts), epoch);
        } catch (RuntimeException error) {
            throw new IOException("Cannot capture scanner environment", error);
        } finally {
            ScanEpoch.endCheck();
        }
    }

    private interface CapturePart { byte[] capture() throws IOException; }

    private static byte[] capturePart(String name, CapturePart capture) throws IOException {
        try {
            return capture.capture();
        } catch (IOException | RuntimeException error) {
            throw new IOException("Cannot capture " + name + " (" + error.getClass().getSimpleName() + ")", error);
        }
    }
}
