import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public class Extractors {
    record Job(Path source, String[] arguments) {
        String className() {
            String file = source.getFileName().toString();
            return file.substring(0, file.length() - ".java".length());
        }
    }

    public static void main(String[] args) throws Exception {
        List<Job> jobs = new ArrayList<>();
        for (int next = 0; next < args.length; ) {
            int count = Integer.parseInt(args[next + 1]);
            jobs.add(new Job(Path.of(args[next]), Arrays.copyOfRange(args, next + 2, next + 2 + count)));
            next += 2 + count;
        }
        Path classes = Files.createTempDirectory("calcite-extractors");
        try {
            compile(jobs, classes);
            URL[] urls = {classes.toUri().toURL()};
            try (URLClassLoader loader = new URLClassLoader(urls, Extractors.class.getClassLoader())) {
                for (Job job : jobs) {
                    try {
                        loader.loadClass(job.className())
                            .getMethod("main", String[].class)
                            .invoke(null, (Object) job.arguments());
                    } catch (InvocationTargetException failure) {
                        throw new IllegalStateException(job.source() + " failed", failure.getCause());
                    }
                }
            }
        } finally {
            try (Stream<Path> files = Files.walk(classes)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            }
        }
    }

    private static void compile(List<Job> jobs, Path classes) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        List<String> options = List.of(
            "-d", classes.toString(), "-proc:none", "-cp", System.getProperty("java.class.path"));
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null)) {
            List<Path> sources = jobs.stream().map(Job::source).toList();
            boolean compiled = compiler
                .getTask(null, files, null, options, null, files.getJavaFileObjectsFromPaths(sources))
                .call();
            if (!compiled) {
                throw new IllegalStateException("the extractors do not compile");
            }
        }
    }
}
