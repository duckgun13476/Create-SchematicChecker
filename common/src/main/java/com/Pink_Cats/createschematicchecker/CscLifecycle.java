package com.Pink_Cats.createschematicchecker;

import com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister;
import com.Pink_Cats.createschematicchecker.FancyConfig.ConfigArchiveNotice;
import com.Pink_Cats.createschematicchecker.FancyConfig.WhitelistModeNotice;
import com.Pink_Cats.createschematicchecker.lang.Message;
import com.Pink_Cats.createschematicchecker.event.SchematicScanTasks;
import com.Pink_Cats.createschematicchecker.network.OnlineTasks;
import com.pinkcats.torque.layer.TorqueLayer;
import com.pinkcats.torque.layer.platform.Platform;

import java.util.List;

import static com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister.*;
import static com.Pink_Cats.createschematicchecker.core.attach.Math.StringToInt;
import static com.Pink_Cats.createschematicchecker.database.SingleLog.CSC_MES;
import static com.Pink_Cats.createschematicchecker.database.SingleLog.CSC_WARN;
import static com.Pink_Cats.createschematicchecker.lang.CSCLanguage.translateDirect;

public class CscLifecycle {
    public interface CreateConfigSource {
        String cannonDelay();

        String maxBeltLength();

        String maxEjectorDistance();

        String maxChassisRange();

        /**
         * @return Create's configured chain-conveyor length, or -1 when that
         * configuration does not exist on this Create version.
         */
        int maxChainConveyorLength();
    }

    private final CreateConfigSource createConfig;

    public CscLifecycle(CreateConfigSource createConfig) {
        this.createConfig = createConfig;
    }

    public void commonSetup() {
        Message.FM(translateDirect("console.LoadingConfig"));
        List<String> log = List.of();
        CSC_Variables_Load();
        CSC_INIT(log);
    }

    public void serverStarting() {
        SchematicScanTasks.startServer();
        OnlineTasks.startServer();
        injectCreateConfig();
        com.Pink_Cats.createschematicchecker.audit.CscBatchService.serverStarted();
        CSC_MES.reopen();
        CSC_WARN.reopen();
        Message.FM("   _____  _____  _____ ");
        Message.FM("  / ____|/ ____|/ ____|");
        Message.FM(" | |    | (___ | |     " + "   " + translateDirect("console.CscVersion"));
        Message.FM(" | |     \\___ \\| |     " + "   " + platformVersionLine());
        Message.FM(" | |____ ____) | |____ " + "   " + translateDirect("console.feedback"));
        Message.FM("  \\_____|_____/ \\_____|");
        Message.FM("                       ");
        WhitelistModeNotice.markForCurrentStartup(white_list_mod_notice, white_list_mod_enable);
    }

    public void serverStopping() {
        com.Pink_Cats.createschematicchecker.audit.CscBatchService.serverStopping();
        // Stop accepting work before any shutdown I/O. Upload scans otherwise can
        // still submit a problem report after the server has begun stopping.
        SchematicScanTasks.stopServer();
        OnlineTasks.stopServer();
        CSC_Variables_Save();
        ConfigArchiveNotice.clear();
        WhitelistModeNotice.clear();
        Message.FM(translateDirect("console.csc.StopServer"));
        CSC_MES.close();
        CSC_WARN.close();
    }

    public void configReloading() {
        try {
            CSC_RELOAD();
        } catch (Exception ex) {
            Message.FE(translateDirect("console.ConfigReloadError"));
        }
    }

    private String platformVersionLine() {
        try {
            Platform platform = TorqueLayer.platform();
            return translateDirect("console.McVersion") + " "
                    + platform.minecraftVersion() + " "
                    + platform.loaderName();
        } catch (IllegalStateException ex) {
            return translateDirect("console.McVersion");
        }
    }

    private void injectCreateConfig() {
        com.Pink_Cats.createschematicchecker.audit.ScanEpoch.beginMutation();
        try {
            CannonDelay = createConfig.cannonDelay();
            MaxBelt = createConfig.maxBeltLength();
            MaxIndex = String.valueOf(StringToInt(ConfigRegister.MaxBelt) - 1);
            MaxEject = createConfig.maxEjectorDistance();
            MaxChassisRange = createConfig.maxChassisRange();
            ConfigRegister.create_chain_conveyor_length = createConfig.maxChainConveyorLength();
            CreateVersion = ConfigRegister.create_chain_conveyor_length >= 0 ? "6.0" : "0.5";
        } catch (Exception ex) {
            Message.FE(translateDirect("console.ConfigInjectCreateError"));
        } finally {
            com.Pink_Cats.createschematicchecker.audit.ScanEpoch.endMutation();
        }
    }
}
