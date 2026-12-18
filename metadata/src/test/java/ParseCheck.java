import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

public class ParseCheck {
    public static void main(String[] args) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var fm = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
             var paths = Files.walk(Path.of("src/main/java"))) {
            var files = paths.filter(p -> p.toString().endsWith(".java")).toList();
            var task = (JavacTask)compiler.getTask(null, fm, diagnostics, null, null, fm.getJavaFileObjectsFromPaths(files));
            int count = 0;
            for (var unit : task.parse()) {
                String path = unit.getPackageName().toString().replace('.', '/') + "/"
                    + ((com.sun.source.tree.ClassTree)unit.getTypeDecls().get(0)).getSimpleName() + ".java";
                if (!unit.getSourceFile().toUri().getPath().endsWith(path)) throw new AssertionError(path);
                count++;
            }
            diagnostics.getDiagnostics().forEach(System.err::println);
            if (count != 61 || !diagnostics.getDiagnostics().isEmpty()) throw new AssertionError(count);
            System.out.println("Parsed and checked paths: " + count);
        }
    }
}
