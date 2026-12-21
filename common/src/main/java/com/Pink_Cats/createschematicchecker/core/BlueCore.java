package com.Pink_Cats.createschematicchecker.core;

import com.Pink_Cats.createschematicchecker.core.BlueEngine.NbtFunc;
import com.Pink_Cats.createschematicchecker.lang.Message;
import com.pinkcats.torque.layer.net.minecraft.nbt.CompoundTag;
import com.pinkcats.torque.layer.net.minecraft.nbt.Nbt;

import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister.enable_backup;
import static com.Pink_Cats.createschematicchecker.FancyConfig.ConfigRegister.report_schematic;
import static com.Pink_Cats.createschematicchecker.FancyConfig.FileIO.createIfNotExists;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.NbtInterFace.S_bool;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.NbtInterFace.S_tag;
import static com.Pink_Cats.createschematicchecker.core.BlueEngine.StrFunc.getCurrentDateTime;
import static com.Pink_Cats.createschematicchecker.lang.CSCLanguage.translateDirect;
import static com.Pink_Cats.createschematicchecker.network.OnlineTasks.reportProblem;
import static com.Pink_Cats.createschematicchecker.online.ReportQueue.retainNewSample;
import static com.Pink_Cats.createschematicchecker.event.BlueprintPaths.parseUploadedBlueprint;

public class BlueCore {

    public static final String TRUNCATED_GZIP_NBT = "truncated_gzip_nbt";

    NbtFunc MainCheck = new NbtFunc();
    public Map<String,Object> SchematicBlueCore(String blueprintId, List<String> CheatLog)
    {
        //蓝图路径
        String DefaultPath = "./schematics/uploaded/";
        String path = DefaultPath + blueprintId;
        Message.FD(translateDirect("console.thread.new")+path);
        Message.diag("[Diag][BlueCore][START] blueprintId=" + blueprintId + ", fullPath=" + path);
        try {
            com.Pink_Cats.createschematicchecker.event.BlueprintPaths.UploadedBlueprint uploadedBlueprint = parseUploadedBlueprint(blueprintId);
            path = uploadedBlueprint.path().toString();
            CompoundTag nbt_data;
            try {
                nbt_data = Path_to_CompoundTag(path);
            } catch (Exception e) {
                if (isTruncatedGzipNbt(e)) {
                    return cannotCheckResult(TRUNCATED_GZIP_NBT);
                }
                throw e;
            }
            String User = uploadedBlueprint.user();
            String Blueprint = uploadedBlueprint.fileName();
            Message.diag("[Diag][BlueCore][SPLIT] user=" + User
                    + ", blueprintSegment=" + Blueprint
                    + ", slashCount=" + blueprintId.chars().filter(ch -> ch == '/').count());
            //SchematicOutput(nbt_data);
            if (enable_backup) backup(nbt_data, User, Blueprint);

            Map<String,Object> result = scanCompound(nbt_data, CheatLog);
            boolean CannotCheck = S_bool(result.get("CannotCheck"));
            boolean IsCheat = S_bool(result.get("Cheat"));
            boolean IsProblem = S_bool(result.get("Problem"));
            boolean WhiteListModFiltered = S_bool(result.get("WhiteListModFiltered"));
            Message.diag("[Diag][BlueCore][NBTCHECK] cannotCheck=" + CannotCheck
                    + ", isCheat=" + IsCheat
                    + ", isProblem=" + IsProblem
                    + ", whiteListModFiltered=" + WhiteListModFiltered);

            if (CannotCheck && report_schematic) {
                reportSample(nbt_data, User, Blueprint, "CheckFail");
            } else if (IsProblem && report_schematic) {
                reportSample(nbt_data, User, Blueprint, IsCheat ? "Cheat" : "Problem");
            } else if (WhiteListModFiltered && report_schematic) {
                reportSample(nbt_data, User, Blueprint, "WhitelistFiltered");
            }

            //SchematicOutput(S_tag(result.get("nbt_data")));

            if (!CannotCheck) {
                Message.diag("[Diag][BlueCore][WRITEBACK] outputDir=" + DefaultPath+User+"/"
                        + ", outputFile=" + Blueprint);
                CompoundTag_to_Path(S_tag(result.get("nbt_data")), DefaultPath+User+"/",Blueprint);
            }


            return result;

        } catch (java.util.zip.ZipException e) {

            Message.FW(translateDirect("core.decode.ZipError")+"[" + e.getMessage() + "]");
            Message.diag("[Diag][BlueCore][ZIP_EXCEPTION] blueprintId=" + blueprintId + ", fullPath=" + path + ", error=" + e);
            return cannotCheckResult();
        } catch (Exception e) {
            e.printStackTrace();
            Message.diag("[Diag][BlueCore][EXCEPTION] blueprintId=" + blueprintId + ", fullPath=" + path + ", error=" + e);
            Message.FW("Wrong in BlueCore" + DefaultPath);
            return cannotCheckResult();
        }
    }

    /** Read and check one schematic without performing upload, backup, report or writeback. */
    public Map<String, Object> scanPath(Path path, List<String> cheatLog) {
        try {
            return scanCompound(Path_to_CompoundTag(path.toString()), cheatLog);
        } catch (Exception error) {
            if (isTruncatedGzipNbt(error)) {
                return cannotCheckResult(TRUNCATED_GZIP_NBT);
            }
            return cannotCheckResult();
        }
    }

    /** Scan the same immutable byte snapshot that the caller hashes for its ledger. */
    public Map<String, Object> scanBytes(byte[] bytes, List<String> cheatLog) {
        try (ByteArrayInputStream input = new ByteArrayInputStream(bytes)) {
            return scanCompound(Nbt.readCompressed(input), cheatLog);
        } catch (Exception error) {
            return cannotCheckResult(isTruncatedGzipNbt(error) ? TRUNCATED_GZIP_NBT : "scan_input_error");
        }
    }

    /** Check the supplied in-memory NBT. The checker may sanitize this object. */
    public Map<String, Object> scanCompound(CompoundTag nbtData, List<String> cheatLog) {
        return MainCheck.NBTCheck(nbtData, cheatLog);
    }

    private Map<String, Object> cannotCheckResult() {
        return cannotCheckResult(null);
    }

    private Map<String, Object> cannotCheckResult(String failureReason) {
        Map<String, Object> result = new HashMap<>();
        result.put("CannotCheck", true);
        result.put("Problem", true);
        result.put("Cheat", false);
        if (failureReason != null) {
            result.put("FailureReason", failureReason);
        }
        return result;
    }

    private static boolean isTruncatedGzipNbt(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof EOFException
                    && "Unexpected end of ZLIB input stream".equals(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }

    public void backup(CompoundTag data, String user, String blueprint) throws IOException {
        Path directory = Paths.get("config", "CSC", "backup", user);
        Files.createDirectories(directory);
        Path file = Files.createTempFile(directory, getCurrentDateTime() + "_", "_" + blueprint);
        Message.diag("[Diag][BlueCore][BACKUP] outputDir=" + directory + ", outputFile=" + file.getFileName());
        try (OutputStream output = Files.newOutputStream(file)) {
            Nbt.writeCompressed(data, output);
        } catch (IOException failure) {
            Files.deleteIfExists(file);
            throw failure;
        }
    }

    private void reportSample(CompoundTag nbtData, String user, String blueprint, String classification) throws IOException {
        String outputDirectory = "config/CSC/report-queue/" + user + "/";
        String outputFile = classification + "_" + getCurrentDateTime() + blueprint;
        Message.diag("[Diag][BlueCore][REPORT] outputDir=" + outputDirectory + ", outputFile=" + outputFile);
        CompoundTag_to_Path(nbtData, outputDirectory, outputFile);
        File sample = new File(outputDirectory, outputFile);
        if (retainNewSample(sample)) {
            reportProblem(sample.getPath());
        } else {
            sample.delete();
        }
    }




    //tool func
    public CompoundTag Path_to_CompoundTag(String SchematicPath) throws IOException {
        File BluePrint = new File(SchematicPath);
        try (FileInputStream fileStream = new FileInputStream(BluePrint)) {
            return Nbt.readCompressed(fileStream);
        }
    }


    public void CompoundTag_to_Path(CompoundTag compoundTag, String outputPath,String file) throws IOException {
        createIfNotExists(outputPath);
        File outputFile = new File(outputPath,file);
        Message.diag("[Diag][BlueCore][FILE_WRITE] outputPath=" + outputPath
                + ", file=" + file
                + ", absoluteTarget=" + outputFile.getAbsolutePath()
                + ", parentExists=" + (outputFile.getParentFile() != null && outputFile.getParentFile().exists()));
        try (FileOutputStream fileOutputStream = new FileOutputStream(outputFile)) {
            Nbt.writeCompressed(compoundTag, fileOutputStream);
        }
    }




}
