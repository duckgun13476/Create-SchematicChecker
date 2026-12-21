package com.Pink_Cats.createschematicchecker.FancyConfig;


import com.Pink_Cats.createschematicchecker.lang.Message;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.Pink_Cats.createschematicchecker.FancyConfig.FileIO.createIfNotExists;
import static com.Pink_Cats.createschematicchecker.database.DataCount.*;
import static com.Pink_Cats.createschematicchecker.lang.CSCLanguage.csc_version;
import static com.Pink_Cats.createschematicchecker.lang.CSCLanguage.translateDirect;
import static com.Pink_Cats.createschematicchecker.network.SimpleJsonParser.UpdateRuleThread;

public class ConfigRegister {

    // 定义 LANGUAGE 为 ConfigValue.String 类型
    static {
        createIfNotExists("config/CSC");
    }
    public static final String CommitBreak = "#----------------------------------------------------------------------";
    static final String ConfigPath = "config/CSC/config.toml";
    private static final String ConfigVersionKey = "ConfigVersion";
    private static final ConfigValue ConfigBuild = new ConfigValue();
    private static final SimpleTomlEditor tomlEditor = ConfigValue.tomlEditor;
    private static final boolean CREATE_6 = ConfigRegister.class.getResource(
            "/com/Pink_Cats/createschematicchecker/mixin/FilterScreenPacketMixin.class") != null;
    public static String DefineLanguage = (String) tomlEditor.ConfigValue_IO("Language", "en_us");

    public static ConfigValue.ConfigString CONFIG_VERSION = ConfigBuild
            .define(ConfigVersionKey, csc_version)
            .comment(CommitBreak)
            .comment("config.ConfigVersion");


    public static ConfigValue.ConfigString LANGUAGE = ConfigBuild
            .define( "Language", "en_us")
            .comment(CommitBreak)
            .comment("config.explain1")
            .comment("config.explain2")
            .comment("config.explain3")
            .comment("config.explain4")
            .comment("config.explain5")
            .comment("config.explain6")
            .comment("config.explain7")
            .comment("config.explain8")
            .comment("config.explain9")
            .comment("config.explain10")
            .comment("config.lang");


    public static ConfigValue.ConfigString UUID = ConfigBuild
            .define( "UUID", java.util.UUID.randomUUID().toString());

    public static ConfigValue.ConfigBoolean ENABLE = ConfigBuild
            .define("core.Enable", true)
            .comment(CommitBreak)
            .comment("config.EnableOrNot");

    public static ConfigValue.ConfigBoolean WHITE_LIST_MOD_ENABLE = ConfigBuild
            .define("core.WhiteListModEnable", true)
            .comment(CommitBreak)
            .comment("config.WhiteListModEnable");

    public static ConfigValue.ConfigBoolean WHITE_LIST_MOD_NOTICE = ConfigBuild
            .define("core.ShowWhitelistModeNotice", true)
            .comment(CommitBreak)
            .comment("config.ShowWhitelistModeNotice");


    public static ConfigValue.ConfigStringArray WHITE_LIST_MOD = ConfigBuild
            .define("core.WhiteListModList", new String[]{
                    "create","minecraft",
                    "createdieselgenerators",
                    "createrailwaysnavigator",
                    "createaddition",
                    "railways",
                    "copycats",
                    "createsifter",
                    "computercraft",
                    "mekanism",
                    "simulated",
                    "aeronautics",
                    "offroad",
                    "yuushya"})
            .comment(CommitBreak)
            .comment("config.WhiteListMod");



    public static ConfigValue.ConfigStringArray BAN_BLOCK = ConfigBuild
            .define("core.BanBlock", new String[]{
                    "create:creative_crate",
                    "create:creative_fluid_tank",
                    "create_integrated_farming:chicken_roost",
                    "create:creative_motor",
                    "create:creative_blaze_cake",
                    "create:handheld_worldshaper",
                    "minecraft:spawner",
                    "twilightforest:giant_obsidian",
                    "twilightforest:giant_leaves",
                    "twilightforest:giant_log",
                    "twilightforest:giant_cobblestone",
                    "twilightforest:huge_lily_pad",
                    "ae2:creative_item_cell",
                    "ae2:creative_fluid_cell",
                    "ae2:creative_energy_cell",
                    "appmek:creative_chemical_cell",
                    "vs_clockwork:creative_gravitron",
                    "createbigcannons:creative_autocannon_ammo_container",
                    "createaddition:creative_energy",
                    "create_connected:creative_fluid_vessel",
                    "destroy:creative_pump",
                    "immersiveengineering:capacitor_creative",
                    "mekanism:creative_bin",
                    "mekanism:creative_fluid_tank",
                    "mekanism:creative_energy_cube",
                    "mekanism:creative_chemical_tank",
                    "numismatics:creative_vendor",
                    "mekanism_extras:upgrade_creative",
                    "the_vmod:physgun",
                    "the_vmod:toolgun",
                    "Item.of('tacz:ammo_box', '{Creative:1b}')",
                    "Item.of('tacz:ammo_box', '{AllTypeCreative:1b}')",
                    "minecraft:command_block",
                    "minecraft:chain_command_block",
                    "minecraft:repeating_command_block",
                    "minecraft:structure_block",
                    "minecraft:kelp" })

            .comment(CommitBreak)
            .comment("core.BanBlock")
            .comment("core.BanBlock2")
            .comment("config.ResourceIdWildcard");

    public static ConfigValue.ConfigStringArray BAN_TAG = ConfigBuild
            .define("core.BanTag", new String[]{
                    "AttributeModifiers", "run_command",
                    "using_converts_to","bundle_contents",
                    "minecraft:container","minecraft:attribute_modifiers"})
            .comment(CommitBreak)
            .comment("config.BanTag");


    public static ConfigValue.ConfigBoolean KILL_ENTITY = ConfigBuild
            .define("core.KillEntity", true)
            .comment(CommitBreak)
            .comment("config.KillEntity")
            .comment("config.KillEntity2")
            .comment("config.KillEntity3");


    public static ConfigValue.ConfigStringArray BAN_ENTITY = ConfigBuild
            .define("core.BanEntity", new String[]{
                    "minecraft:armor_stand",
                    "create:crafting_blueprint"})
            .comment(CommitBreak)
            .comment("config.BanEntity")
            .comment("config.BanEntity2")
            .comment("config.ResourceIdWildcard");

    public static ConfigValue.ConfigStringArray WHITELIST_ENTITY = ConfigBuild
            .define("core.whitelistEntity", new String[]{
                    "create:super_glue"})
            .comment(CommitBreak)
            .comment("config.whitelistEntity")
            .comment("config.whitelistEntity2")
            .comment("config.whitelistEntity3")
            .comment("config.ResourceIdWildcard");


    public static ConfigValue.ConfigBoolean DEBUG_TOTAL_BLOCK = ConfigBuild
            .define("debug.DebugTotalBlock", true)
            .comment(CommitBreak)
            .comment("config.DebugTotalBlock");

    public static ConfigValue.ConfigBoolean DEBUG_CHEAT_FIND = ConfigBuild
            .define("debug.DebugCheatFind", true)
            .comment(CommitBreak)
            .comment("config.DebugCheatFind");

    public static ConfigValue.ConfigBoolean ENABLE_SCHEMATIC_BACKUP = ConfigBuild
            .define("debug.EnableBackup", true)
            .comment(CommitBreak)
            .comment("config.EnableBackup")
            .comment("config.EnableBackup2")
            .comment("config.EnableBackup3");


    public static ConfigValue.ConfigBoolean CHECK_BELT_MISMATCH = ConfigBuild
            .define("function.checkBelt", true)
            .comment(CommitBreak)
            .comment("config.checkBelt")
            .comment("config.checkBelt2");

    public static ConfigValue.ConfigBoolean TRY_REMOVE_PROBLEM_BELT_NOT_KILL = ConfigBuild
            .define("function.TryRemoveBeltNotKill", true)
            .comment(CommitBreak)
            .comment("config.TryRemoveBeltNotKill")
            .comment("config.TryRemoveBeltNotKill2");

    public static ConfigValue.ConfigBoolean TRY_REMOVE_PROBLEM_FLUID_TANK_NOT_KILL = ConfigBuild
            .define("function.TryRemoveFluidTankNotKill", true)
            .comment(CommitBreak)
            .comment("config.TryRemoveFluidTankNotKill")
            .comment("config.TryRemoveFluidTankNotKill2");

    public static ConfigValue.ConfigBoolean FIX_QUARK_LAVA_FLUIDLOGGED_DUPLICATION = ConfigBuild
            .define("function.fixQuarkLavaFluidloggedDuplication", false)
            .comment(CommitBreak)
            .comment("config.fixQuarkLavaFluidloggedDuplication");

    public static ConfigValue.ConfigBoolean VALIDATE_CHAIN_CONVEYOR_RIDING_PACKET = !CREATE_6 ? null : ConfigBuild
            .define("function.validateChainConveyorRidingPacket", true)
            .comment(CommitBreak)
            .comment("config.validateChainConveyorRidingPacket");

    public static ConfigValue.ConfigBoolean VALIDATE_FILTER_SCREEN_PACKET = !CREATE_6 ? null : ConfigBuild
            .define("function.validateFilterScreenPacket", true)
            .comment(CommitBreak)
            .comment("config.validateFilterScreenPacket");

    public static ConfigValue.ConfigBoolean BLOCK_RADIAL_WRENCH_MENU_PACKET = !CREATE_6 ? null : ConfigBuild
            .define("function.blockRadialWrenchMenuPacket", false)
            .comment(CommitBreak)
            .comment("config.blockRadialWrenchMenuPacket");

    public static ConfigValue.ConfigInt MAX_BELT_CHEAT_LIMIT = ConfigBuild
            .define("function.maxBeltCheatLimit", 10)
            .comment(CommitBreak)
            .comment("config.maxBeltCheatLimit")
            .comment("config.maxBeltCheatLimit2");


    private static final int DEFAULT_CONVEYOR_DISTANCE = 50;
    public static ConfigValue.ConfigInt MAX_CONVEYOR_CHEAT_DISTANCE_LIMIT = ConfigBuild
            .define("function.maxConveyorCheatDistanceLimit", DEFAULT_CONVEYOR_DISTANCE)
            .comment(CommitBreak)
            .comment("config.maxConveyorCheatDistanceLimit")
            .comment("config.maxConveyorCheatDistanceLimit2");


    public static ConfigValue.ConfigInt MAX_CONVEYOR_CHEAT_LIMIT = ConfigBuild
            .define("function.maxConveyorCheatLimit", 10)
            .comment(CommitBreak)
            .comment("config.maxConveyorCheatLimit")
            .comment("config.maxConveyorCheatLimit2");

    public static ConfigValue.ConfigInt MAX_CONVEYOR_DEGREE = ConfigBuild
            .define("function.maxConveyorAllowDegree",45)
            .comment(CommitBreak)
            .comment("config.maxConveyorAllowDegree");


    public static ConfigValue.ConfigBoolean ENABLE_AUTO_UPDATE = ConfigBuild
            .define("online.enableAutoUpdate", false)
            .comment(CommitBreak)
            .comment("config.online.enableAutoUpdate1")
            .comment("config.online.enableAutoUpdate2")
            .comment("config.online.enableAutoUpdate3")
            .comment("config.online.enableAutoUpdate4")
            .comment("config.online.enableAutoUpdate5");

    public static ConfigValue.ConfigBoolean ENABLE_MANUAL_CONFIG= ConfigBuild
            .define("online.enableManualConfig", false)
            .comment(CommitBreak)
            .comment("config.online.enableManualConfig1")
            .comment("config.online.enableManualConfig2")
            .comment("config.online.enableManualConfig3")
            .comment("config.online.enableManualConfig4")
            .comment("config.online.enableManualConfig5")
            .comment("config.online.enableManualConfig6")
            .comment("config.online.enableManualConfig7")
            .comment("config.online.enableManualConfig8");

    public static ConfigValue.ConfigBoolean UPDATE_INFO= ConfigBuild
            .define("online.UpdateInfo", true)
            .comment(CommitBreak)
            .comment("config.online.UpdateInfo");

    public static ConfigValue.ConfigBoolean REPORT_SCHEMATIC= ConfigBuild
            .define("online.report", true)
            .comment(CommitBreak)
            .comment("config.debug.report");

    public static ConfigValue.ConfigString REPORT_ENDPOINT = ConfigBuild
            .define("online.reportEndpoint", "https://api.torqueflux.com/v2/uploadfile/")
            .comment(CommitBreak)
            .comment("config.online.reportEndpoint");

    public static ConfigValue.ConfigString REPORT_TOKEN = ConfigBuild
            .define("online.reportToken", newReportToken())
            .comment("config.online.reportToken");

    public static ConfigValue.ConfigBoolean ENABLE_DEBUG= ConfigBuild
            .define("debug.problem", false)
            .comment(CommitBreak)
            .comment("config.debug.problem");

    static {
        tomlEditor.finishRegistration();
        CONFIG_VERSION.reload();
    }


    public static String language = LANGUAGE.getDefaultValue();
    public static String user_uuid = UUID.getDefaultValue();
    public static boolean enable_csc = ENABLE.getDefaultValue();
    public static String[] ban_block = BAN_BLOCK.getDefaultValue();
    public static String[] ban_tag = BAN_TAG.getDefaultValue();
    public static boolean kill_entity = KILL_ENTITY.getDefaultValue();
    public static boolean debug_total_block = DEBUG_TOTAL_BLOCK.getDefaultValue();
    public static boolean check_belt = CHECK_BELT_MISMATCH.getDefaultValue();
    public static boolean remove_belt_instead_kill = TRY_REMOVE_PROBLEM_BELT_NOT_KILL.getDefaultValue();
    public static boolean remove_fluid_tank_instead_kill = TRY_REMOVE_PROBLEM_FLUID_TANK_NOT_KILL.getDefaultValue();
    public static boolean fix_quark_lava_fluidlogged_duplication = FIX_QUARK_LAVA_FLUIDLOGGED_DUPLICATION.getDefaultValue();
    public static boolean validate_chain_conveyor_riding_packet = CREATE_6 && VALIDATE_CHAIN_CONVEYOR_RIDING_PACKET.getDefaultValue();
    public static boolean validate_filter_screen_packet = CREATE_6 && VALIDATE_FILTER_SCREEN_PACKET.getDefaultValue();
    public static boolean block_radial_wrench_menu_packet = CREATE_6 && BLOCK_RADIAL_WRENCH_MENU_PACKET.getDefaultValue();
    public static String[] ban_entity = BAN_ENTITY.getDefaultValue();
    public static String[] whitelist_entity = WHITELIST_ENTITY.getDefaultValue();
    public static boolean enable_backup = ENABLE_SCHEMATIC_BACKUP.getDefaultValue();
    public static boolean enable_auto_config_update = ENABLE_AUTO_UPDATE.getDefaultValue();
    public static boolean enable_manual_config = ENABLE_MANUAL_CONFIG.getDefaultValue();
    public static int maxBeltCheatLimit = Math.max(0, MAX_BELT_CHEAT_LIMIT.getDefaultValue());
    public static int maxConveyorCheatLimit = Math.max(0, MAX_CONVEYOR_CHEAT_LIMIT.getDefaultValue());
    public static int maxConveyorCheatDistanceLimit = configuredConveyorDistance();
    // Injected from Create when the loader/version exposes this server setting.
    // A negative value means that this Create version has no chain-conveyor limit.
    public static int create_chain_conveyor_length = -1;
    public static boolean DebugCheatFind = DEBUG_CHEAT_FIND.getDefaultValue();
    public static boolean update_info = UPDATE_INFO.getDefaultValue();
    public static boolean enable_debug = ENABLE_DEBUG.getDefaultValue();
    public static volatile boolean report_schematic = REPORT_SCHEMATIC.getDefaultValue();
    public static String report_endpoint = REPORT_ENDPOINT.getDefaultValue();
    public static String report_token = REPORT_TOKEN.getDefaultValue();
    public static int max_conveyor_degree = Math.max(0, MAX_CONVEYOR_DEGREE.getDefaultValue());

    public static boolean CheckRunCommand = false;

    public static String[] white_list_mod = WHITE_LIST_MOD.getDefaultValue();
    public static boolean white_list_mod_enable = WHITE_LIST_MOD_ENABLE.getDefaultValue();
    public static boolean white_list_mod_notice = WHITE_LIST_MOD_NOTICE.getDefaultValue();


    public static String[][] ID_match_rule;
    public static String[][] Operate_match_rule;

    public static String[][] Operate_modify_rule_local;
    public static String[][] ID_modify_rule_local;
    public static String[][] Operate_modify_rule_online;
    public static String[][] ID_modify_rule_online;
    public static String[][] Operate_modify_rule_manual;
    public static String[][] ID_modify_rule_manual;


    public static String CannonDelay = "10";
    public static String MaxBelt = "20";
    public static String MaxIndex = "19";
    public static String MaxEject = "32";
    public static String MaxChassisRange = "16";

    public static long GuardTime;
    public static int  CheckCount;
    public static int  ProblemCount;
    public static int CheatCount;
    public static String CreateVersion = "0.5";

    private static int configuredConveyorDistance() {
        int distance = MAX_CONVEYOR_CHEAT_DISTANCE_LIMIT.getDefaultValue();
        return distance < 3 ? DEFAULT_CONVEYOR_DISTANCE : distance;
    }

    public static int effectiveChainConveyorDistanceLimit() {
        return create_chain_conveyor_length >= 0
                ? create_chain_conveyor_length
                : maxConveyorCheatDistanceLimit;
    }



    public static void CSC_Variables_Load(){
        Map<String, String> CSCVariables= LoadVariables();
        GuardTime = Long.parseLong(CSCVariables.get("GuardTime"));
        CheckCount = Integer.parseInt(CSCVariables.get("CheckCount"));
        ProblemCount = Integer.parseInt(CSCVariables.get("ProblemCount"));
        CheatCount = Integer.parseInt(CSCVariables.get("CheatCount"));

    }


    public static void  CSC_Variables_Save(){
        Map<String, String> variables = new HashMap<>();
        variables.put("GuardTime", String.valueOf(GuardTime));
        variables.put("CheckCount", String.valueOf(CheckCount));
        variables.put("ProblemCount", String.valueOf(ProblemCount));
        variables.put("CheatCount", String.valueOf(CheatCount));
        WriteVariables(variables);
    }



    public static List<String> CSC_INIT(List<String> log) {
        com.Pink_Cats.createschematicchecker.audit.ScanEpoch.beginMutation();
        try {
        white_list_mod = WHITE_LIST_MOD.getDefaultValue();
        white_list_mod_enable = WHITE_LIST_MOD_ENABLE.getDefaultValue();
        white_list_mod_notice = WHITE_LIST_MOD_NOTICE.getDefaultValue();
        enable_debug = ENABLE_DEBUG.getDefaultValue();
        update_info = UPDATE_INFO.getDefaultValue();
        DebugCheatFind = DEBUG_CHEAT_FIND.getDefaultValue();
        maxConveyorCheatDistanceLimit = configuredConveyorDistance();
        maxConveyorCheatLimit = Math.max(0, MAX_CONVEYOR_CHEAT_LIMIT.getDefaultValue());
        maxBeltCheatLimit = Math.max(0, MAX_BELT_CHEAT_LIMIT.getDefaultValue());
        language = LANGUAGE.getDefaultValue();
        DefineLanguage = language;
        user_uuid = UUID.getDefaultValue();
        enable_csc = ENABLE.getDefaultValue();
        ban_block = BAN_BLOCK.getDefaultValue();
        ban_tag = BAN_TAG.getDefaultValue();
        kill_entity = KILL_ENTITY.getDefaultValue();
        debug_total_block = DEBUG_TOTAL_BLOCK.getDefaultValue();
        check_belt = CHECK_BELT_MISMATCH.getDefaultValue();
        remove_belt_instead_kill = TRY_REMOVE_PROBLEM_BELT_NOT_KILL.getDefaultValue();
        remove_fluid_tank_instead_kill = TRY_REMOVE_PROBLEM_FLUID_TANK_NOT_KILL.getDefaultValue();
        fix_quark_lava_fluidlogged_duplication = FIX_QUARK_LAVA_FLUIDLOGGED_DUPLICATION.getDefaultValue();
        validate_chain_conveyor_riding_packet = CREATE_6 && VALIDATE_CHAIN_CONVEYOR_RIDING_PACKET.getDefaultValue();
        validate_filter_screen_packet = CREATE_6 && VALIDATE_FILTER_SCREEN_PACKET.getDefaultValue();
        block_radial_wrench_menu_packet = CREATE_6 && BLOCK_RADIAL_WRENCH_MENU_PACKET.getDefaultValue();
        whitelist_entity = WHITELIST_ENTITY.getDefaultValue();
        ban_entity = BAN_ENTITY.getDefaultValue();
        enable_backup = ENABLE_SCHEMATIC_BACKUP.getDefaultValue();
        enable_auto_config_update = ENABLE_AUTO_UPDATE.getDefaultValue();
        enable_manual_config = ENABLE_MANUAL_CONFIG.getDefaultValue();
        report_endpoint = REPORT_ENDPOINT.getDefaultValue();
        report_token = REPORT_TOKEN.getDefaultValue();
        report_schematic = REPORT_SCHEMATIC.getDefaultValue();

        max_conveyor_degree = Math.max(0, MAX_CONVEYOR_DEGREE.getDefaultValue());

        UpdateRuleThread(log);
        return log;
        } finally { com.Pink_Cats.createschematicchecker.audit.ScanEpoch.endMutation(); }
    }


    public static List<String> CSC_RELOAD() {
        com.Pink_Cats.createschematicchecker.audit.ScanEpoch.beginMutation();
        try {
        tomlEditor.reload();
        Message.FM(translateDirect("console.reload1"));
        List<String> list = new ArrayList<String>();
        CONFIG_VERSION.reload();
        WHITE_LIST_MOD.reload();
        WHITE_LIST_MOD_ENABLE.reload();
        WHITE_LIST_MOD_NOTICE.reload();
        ENABLE_DEBUG.reload();
        UPDATE_INFO.reload();
        DEBUG_CHEAT_FIND.reload();
        MAX_CONVEYOR_CHEAT_DISTANCE_LIMIT.reload();
        MAX_CONVEYOR_CHEAT_LIMIT.reload();
        MAX_BELT_CHEAT_LIMIT.reload();
        LANGUAGE.reload();
        UUID.reload();
        ENABLE.reload();
        BAN_BLOCK.reload();
        BAN_TAG.reload();
        KILL_ENTITY.reload();
        DEBUG_TOTAL_BLOCK.reload();
        CHECK_BELT_MISMATCH.reload();
        TRY_REMOVE_PROBLEM_BELT_NOT_KILL.reload();
        TRY_REMOVE_PROBLEM_FLUID_TANK_NOT_KILL.reload();
        FIX_QUARK_LAVA_FLUIDLOGGED_DUPLICATION.reload();
        if (CREATE_6) {
            VALIDATE_CHAIN_CONVEYOR_RIDING_PACKET.reload();
            VALIDATE_FILTER_SCREEN_PACKET.reload();
            BLOCK_RADIAL_WRENCH_MENU_PACKET.reload();
        }
        WHITELIST_ENTITY.reload();
        BAN_ENTITY.reload();
        ENABLE_SCHEMATIC_BACKUP.reload();
        ENABLE_AUTO_UPDATE.reload();
        ENABLE_MANUAL_CONFIG.reload();
        REPORT_SCHEMATIC.reload();
        REPORT_ENDPOINT.reload();
        REPORT_TOKEN.reload();
        MAX_CONVEYOR_DEGREE.reload();
        CSC_INIT(list);
        WhitelistModeNotice.updateForCurrentStartup(white_list_mod_notice, white_list_mod_enable);
        Message.FM(translateDirect("console.reload2"));
        return list;
        } finally { com.Pink_Cats.createschematicchecker.audit.ScanEpoch.endMutation(); }
    }

    public static void setWhiteListModeNotice(boolean enabled) {
        com.Pink_Cats.createschematicchecker.audit.ScanEpoch.beginMutation();
        try {
        tomlEditor.setScalarValue(WHITE_LIST_MOD_NOTICE.getKey(), enabled);
        white_list_mod_notice = enabled;
        WHITE_LIST_MOD_NOTICE.setValue(enabled);
        } finally { com.Pink_Cats.createschematicchecker.audit.ScanEpoch.endMutation(); }
    }

    public static void setWhiteListModEnable(boolean enabled) {
        com.Pink_Cats.createschematicchecker.audit.ScanEpoch.beginMutation();
        try {
        tomlEditor.setScalarValue(WHITE_LIST_MOD_ENABLE.getKey(), enabled);
        white_list_mod_enable = enabled;
        WHITE_LIST_MOD_ENABLE.setValue(enabled);
        } finally { com.Pink_Cats.createschematicchecker.audit.ScanEpoch.endMutation(); }
    }

    private static String newReportToken() {
        return java.util.UUID.randomUUID().toString() + java.util.UUID.randomUUID().toString();
    }

}
