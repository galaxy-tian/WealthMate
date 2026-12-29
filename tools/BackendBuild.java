import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.stream.Collectors;
import java.util.zip.*;
import javax.tools.*;

/** Offline production build. Call with JDK 21 from the project root via rebuild.mjs. */
class BackendBuild {
    static final Path libs = Path.of("lib"), fundJar = Path.of("fund-server.jar");
    static final Path lombok = libs.resolve("lombok-1.18.34.jar");
    static Path out;

    static List<Path> jars(Path directory) throws IOException {
        try(var stream = Files.list(directory)) {
            return stream.filter(p -> p.toString().endsWith(".jar")).sorted().toList();
        }
    }

    static void require(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }

    static void compile(String module, List<Path> dependencies, String target, String mainClass) throws IOException {
        Path src = Path.of("source",module,"src","main");
        Path dest = Files.createDirectories(out.resolve(target));
        List<Path> sources;
        try(var stream = Files.walk(src.resolve("java"))) {
            sources = stream.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        require(!sources.isEmpty(), "No Java sources in " + src);
        require(Files.isRegularFile(lombok), "Missing " + lombok);
        for (Path path : dependencies) require(Files.isRegularFile(path), "Missing " + path);
        System.out.printf("%s: %d Java sources, %d dependencies%n", module,sources.size(),dependencies.size());
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null,null,StandardCharsets.UTF_8)) {
            files.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(dest));
            files.setLocationFromPaths(StandardLocation.CLASS_PATH, dependencies);
            files.setLocationFromPaths(StandardLocation.ANNOTATION_PROCESSOR_PATH, List.of(lombok));
            var options = List.of("--release", module.equals("fund") ? "17" : "21", "-parameters", "-encoding", "UTF-8","-proc:full");
            boolean ok = compiler.getTask(null,files,null,options,null,files.getJavaFileObjectsFromPaths(sources)).call();
            require(ok, "Compilation failed: " + module);
        }
        Path resources = src.resolve("resources");
        try (var stream = Files.walk(resources)) {
            for (Path resource : stream.filter(Files::isRegularFile).toList()) {
                Path to = dest.resolve(resources.relativize(resource));
                Files.createDirectories(to.getParent());
                Files.copy(resource,to);
            }
        }
        require(Files.isRegularFile(dest.resolve(mainClass.replace('.','/') + ".class")), "Missing entry point for " + module);
        if (!module.equals("fund")) {
            var names = sources.stream().map(p -> p.toString().replace('\\','/')).collect(Collectors.joining("\n","","\n"));
            Files.writeString(out.resolve(module + "-sources.txt"), names, StandardCharsets.UTF_8);
        }
    }

    // Keep the Boot loader and dependency jars. Do not read any old application class into javac.
    static void fund() throws IOException {
        Path deps = Files.createDirectories(out.resolve("fund-libs"));
        Path result = out.resolve("fund-server.jar");
        try (JarFile boot = new JarFile(fundJar.toFile())) {
            for (JarEntry entry : Collections.list(boot.entries())) {
                String name = entry.getName();
                if (!name.startsWith("BOOT-INF/lib/") || !name.endsWith(".jar")) continue;
                try (InputStream in = boot.getInputStream(entry)) {
                    Files.copy(in,deps.resolve(Path.of(name).getFileName()));
                }
            }
            var cp = new ArrayList<>(jars(deps));
            require(!cp.isEmpty(), "Missing fund dependencies");
            cp.add(lombok);
            String main = boot.getManifest().getMainAttributes().getValue("Start-Class");
            compile("fund",cp,"fund-classes",main);
            try (JarOutputStream jar = new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(result)))) {
                for (JarEntry old : Collections.list(boot.entries())) {
                    String name = old.getName();
                    if (name.startsWith("BOOT-INF/classes/") && !name.equals("BOOT-INF/classes/")) continue;
                    JarEntry entry = new JarEntry(name);
                    entry.setTime(old.getTime());
                    // The Spring Boot loader requires nested jars to use stored compression.
                    if (old.getMethod()==ZipEntry.STORED || name.endsWith(".jar")) {
                        entry.setMethod(ZipEntry.STORED);
                        entry.setSize(old.getSize());
                        entry.setCrc(old.getCrc());
                    }
                    jar.putNextEntry(entry);
                    try(InputStream in = boot.getInputStream(old)) { in.transferTo(jar); }
                    jar.closeEntry();
                }
                Path classes = out.resolve("fund-classes");
                try (var stream = Files.walk(classes)) {
                    for (Path file : stream.sorted().toList()) {
                        if (file.equals(classes)) continue;
                        String name = "BOOT-INF/classes/" + classes.relativize(file).toString().replace('\\','/');
                        boolean dir = Files.isDirectory(file);
                        jar.putNextEntry(new JarEntry(dir ? name + "/" : name));
                        if (!dir) Files.copy(file,jar);
                        jar.closeEntry();
                    }
                }
            }
        }
    }
    public static void main(String[] args) throws IOException {
        out = Path.of(args[0]);
        compile("trade", jars(libs), "server", "com.example.advisor.AdvisorApplication");
        var paths = Files.readAllLines(Path.of("factor-cp.txt")).stream().map(String::trim)
            .filter(s -> !s.isEmpty()).map(s -> Path.of(s)).toList();
        compile("factor", paths, "factor", "com.factor.FactorManagementSubsystemApplication");
        fund();
    }
}
