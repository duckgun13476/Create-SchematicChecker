package com.Pink_Cats.createschematicchecker.bootstrap;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileLocator;
import net.minecraftforge.fml.loading.moddiscovery.ModFile;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.ModDirTransformerDiscoverer;
import net.minecraftforge.forgespi.locating.IModFile;
import net.minecraftforge.forgespi.locating.IModLocator;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.DirectoryStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Makes the packaged TorqueAPI visible to legacy Forge's normal mod sorter. */
public final class EmbeddedTorqueLocator extends AbstractJarFileLocator {
    @Override
    public String name() {
        return "csc-embedded-torque";
    }

    @Override
    public void initArguments(Map<String, ?> arguments) {
    }

    @Override
    public List<IModFile> scanMods() {
        try {
            Path self = Paths.get(EmbeddedTorqueLocator.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            List<IModFile> mods = new ArrayList<>();
            // Forge excludes locator providers by Path equality, which can
            // differ when the game directory is reached through a junction.
            // Register CSC only when the ordinary mods-folder scan skips it.
            Path candidate = FMLPaths.MODSDIR.get().resolve(self.getFileName());
            boolean scannedNormally = Files.exists(candidate) && Files.isSameFile(candidate, self)
                    && !ModDirTransformerDiscoverer.allExcluded().contains(candidate);
            if (!scannedNormally) {
                mods.add(open(self));
            }
            if (hasExternalTorque(FMLPaths.MODSDIR.get(), self)) {
                return mods;
            }
            try (ZipFile archive = new ZipFile(self.toFile())) {
                ZipEntry embedded = null;
                Enumeration<? extends ZipEntry> entries = archive.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (!entry.isDirectory() && name.startsWith("META-INF/libraries/TorqueAPI-")
                            && name.endsWith(".jar")) {
                        if (embedded != null) {
                            throw new IllegalStateException("Multiple embedded TorqueAPI jars");
                        }
                        embedded = entry;
                    }
                }
                if (embedded == null) {
                    throw new IllegalStateException("Missing embedded TorqueAPI jar");
                }
                Path extracted = Files.createTempFile("csc-torque-api-", ".jar");
                extracted.toFile().deleteOnExit();
                try (InputStream input = archive.getInputStream(embedded)) {
                    Files.copy(input, extracted, StandardCopyOption.REPLACE_EXISTING);
                }
                if (!declaresTorque(extracted)) {
                    throw new IllegalStateException("Embedded library does not declare TorqueAPI");
                }
                mods.add(open(extracted));
            }
            return mods;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load CSC's embedded TorqueAPI", exception);
        }
    }

    static boolean hasExternalTorque(Path mods, Path self) throws Exception {
        if (!Files.isDirectory(mods)) return false;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(mods)) {
            for (Path jar : entries) {
                if (Files.isRegularFile(jar)
                        && jar.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")
                        && !Files.isSameFile(jar, self) && declaresTorque(jar)) return true;
            }
        }
        return false;
    }

    static boolean declaresTorque(Path path) throws Exception {
        try (ZipFile jar = new ZipFile(path.toFile())) {
            ZipEntry entry = jar.getEntry("META-INF/mods.toml");
            if (entry == null) return false;
            try (InputStream input = jar.getInputStream(entry)) {
                List<? extends UnmodifiableConfig> mods = new TomlParser().parse(input).get("mods");
                if (mods == null) return false;
                for (UnmodifiableConfig mod : mods) {
                    if ("torqueapi".equals(mod.get("modId"))) return true;
                }
                return false;
            }
        }
    }

    private IModFile open(Path path) throws ReflectiveOperationException {
        ModFile mod;
        try {
            // Forge 1.16 moved the public constructor to this factory.
            Method factory = ModFile.class.getMethod("newFMLInstance", Path.class, IModLocator.class);
            mod = (ModFile) factory.invoke(null, path, this);
        } catch (NoSuchMethodException oldForge) {
            mod = ModFile.class.getConstructor(Path.class, IModLocator.class).newInstance(path, this);
        }
        modJars.compute(mod, (key, previous) -> createFileSystem(key));
        return mod;
    }
}
