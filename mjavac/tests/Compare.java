import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import mjavac.Log;
import mjavac.Main;
import mjavac.Source;

/**
 * 用真 javac 当标准答案。
 *   java Compare run 文件...        两边都编译、运行，输出必须逐字相同
 *   java Compare errors 文件...     两边都必须拒绝，而且报错的行号相同
 *   java Compare mutate 次数 种子 文件...   随机改坏源码，两边必须同时接受或同时拒绝；都接受时运行输出也要相同
 */
public class Compare {
    /** classes 为 null 表示编译失败 */
    record Result(Map<String, byte[]> classes, TreeMap<Integer, String> errors) { }

    private static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();

    static Result mjavac(String name, String text) {
        Log log = new Log();
        Map<String, byte[]> out = Main.compile(List.of(new Source(name, text)), log, List.of());
        TreeMap<Integer, String> errors = new TreeMap<>();
        for (Log.Error e : log.errors()) errors.putIfAbsent(e.source().line(e.pos()), e.message());
        return new Result(errors.isEmpty() ? out : null, errors);
    }

    static Result javac(String name, String text) {
        Map<String, ByteArrayOutputStream> out = new HashMap<>();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaFileObject source = new SimpleJavaFileObject(URI.create("string:///" + name), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignore) { return text; }
        };
        JavaFileManager files = new ForwardingJavaFileManager<>(JAVAC.getStandardFileManager(null, null, null)) {
            @Override public JavaFileObject getJavaFileForOutput(Location l, String c, JavaFileObject.Kind k, FileObject s) {
                return new SimpleJavaFileObject(URI.create("mem:///" + c), k) {
                    @Override public ByteArrayOutputStream openOutputStream() {
                        ByteArrayOutputStream b = new ByteArrayOutputStream();
                        out.put(c, b);
                        return b;
                    }
                };
            }
        };
        boolean ok = JAVAC.getTask(null, files, diagnostics, List.of("-proc:none", "-nowarn", "-Xmaxerrs", "1000"), null, List.of(source)).call();
        TreeMap<Integer, String> errors = new TreeMap<>();
        for (Diagnostic<?> d : diagnostics.getDiagnostics())
            if (d.getKind() == Diagnostic.Kind.ERROR) errors.putIfAbsent((int) d.getLineNumber(), d.getMessage(null).replace('\n', ' '));
        Map<String, byte[]> classes = new TreeMap<>();
        out.forEach((k, v) -> classes.put(k, v.toByteArray()));
        return new Result(ok ? classes : null, errors);
    }

    // ---------------------------------------------------------------- 运行

    static class Loader extends ClassLoader {
        private final Map<String, byte[]> classes;
        Loader(Map<String, byte[]> classes) { super(ClassLoader.getPlatformClassLoader()); this.classes = classes; }
        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] b = classes.get(name);
            if (b == null) throw new ClassNotFoundException(name);
            return defineClass(name, b, 0, b.length);
        }
    }

    /** 每次运行有自己的输出缓冲区；被测程序新开的线程会继承它，所以可以同时运行很多个 */
    private static final InheritableThreadLocal<ByteArrayOutputStream> OUTPUT = new InheritableThreadLocal<>();
    private static final PrintStream CONSOLE = System.out;
    private static final OutputStream SWITCH = new OutputStream() {
        @Override public void write(int b) { write(new byte[] { (byte) b }, 0, 1); }
        @Override public void write(byte[] b, int off, int len) {
            ByteArrayOutputStream o = OUTPUT.get();
            if (o == null) CONSOLE.write(b, off, len);
            else if (o.size() > 200_000) throw new Error("output");              // 死循环里不停打印
            else o.write(b, off, len);
        }
    };

    /** 在本进程里运行 main，返回输出（包括没有被捕获的异常和它的行号）；超时返回 null */
    static String run(Map<String, byte[]> classes, String mainClass, int timeout) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Thread t = new Thread(null, () -> {
            OUTPUT.set(bytes);
            try {
                java.lang.reflect.Method main = Class.forName(mainClass, true, new Loader(classes)).getDeclaredMethod("main", String[].class);
                main.setAccessible(true);                        // main 所在的类不一定是 public
                main.invoke(null, (Object) new String[0]);
            } catch (java.lang.reflect.InvocationTargetException e) {
                describe(e.getCause());
            } catch (ExceptionInInitializerError e) {
                describe(e.getCause());
            } catch (ReflectiveOperationException | LinkageError e) {
                System.out.println("cannot run: " + e);
            }
        }, "run", 1 << 20);
        t.setDaemon(true);
        t.start();
        t.join(timeout);
        System.out.flush();
        return t.isAlive() ? null : bytes.toString(StandardCharsets.UTF_8);
    }

    private static void describe(Throwable e) {
        boolean deep = e instanceof StackOverflowError;
        System.out.println("exception " + e.getClass() + (deep ? "" : " at " + Stream.of(e.getStackTrace())
                .filter(f -> f.getFileName() != null && !f.getClassName().contains(".") && !f.getClassName().equals("Compare"))
                .map(f -> f.getMethodName() + ":" + f.getLineNumber()).toList()));
    }

    private static boolean sameOutput(Path f) throws Exception {
        String name = f.getFileName().toString(), text = Files.readString(f), mainClass = name.replace(".java", "");
        Result a = mjavac(name, text), b = javac(name, text);
        if (a.classes == null || b.classes == null) return fail(f, "编译失败: mjavac " + a.errors + " javac " + b.errors);
        String x = run(a.classes, mainClass, 20_000), y = run(b.classes, mainClass, 20_000);
        if (x == null || !x.equals(y)) return fail(f, "输出不同\n--- mjavac\n" + x + "\n--- javac\n" + y);
        System.out.println("ok   " + f + "  （" + x.lines().count() + " 行输出）");
        return true;
    }

    private static boolean sameErrors(Path f) throws Exception {
        String name = f.getFileName().toString(), text = Files.readString(f);
        Result a = mjavac(name, text), b = javac(name, text);
        if (a.errors.isEmpty() || !a.errors.keySet().equals(b.errors.keySet())) return fail(f, "报错的行不同\n  mjavac " + a.errors + "\n  javac  " + b.errors);
        System.out.println("ok   " + f + "  （" + a.errors.size() + " 处错误）");
        return true;
    }

    private static boolean fail(Path f, String why) {
        System.out.println("FAIL " + f + "  " + why);
        return false;
    }

    // ---------------------------------------------------------------- 随机改坏

    private static final List<String> INSERT = List.of("static", "final", "private", "abstract", "public", "(", ")", "!", "-", "this", "super",
            "return;", "break;", "null", "0", "1L", "'a'", "\"s\"", "true", "int", "long", "String", "Object", "void", "+", "==", "&&", "=", ".", "this.", "super.", "(int)", "(Object)");

    static String mutate(String text, Random r) {
        List<mjavac.parser.Token> tokens = new mjavac.parser.Lexer(new Source("x", text)).tokens();
        int count = r.nextInt(5) == 0 ? 2 : 1;
        for (int n = 0; n < count; n++) {
            mjavac.parser.Token t = tokens.get(r.nextInt(tokens.size() - 1));
            int start = t.pos(), end = start + t.text().length();
            if (end > text.length() || !text.startsWith(t.text(), start)) continue;
            String with;
            switch (r.nextInt(9)) {
                case 0: with = ""; break;
                case 1: with = INSERT.get(r.nextInt(INSERT.size())) + " " + t.text(); break;
                case 2: with = INSERT.get(r.nextInt(INSERT.size())); break;
                case 3: { // 删掉一整条语句
                    int semi = text.indexOf(';', start);
                    if (semi < 0) continue;
                    end = semi + 1;
                    with = "";
                    break;
                }
                case 4: case 5: { // 交换两条语句
                    int a = text.indexOf(';', start), b = a < 0 ? -1 : text.indexOf(';', a + 1);
                    if (b < 0) continue;
                    text = text.substring(0, a + 1) + text.substring(a + 1, b + 1) + text.substring(a + 1, b + 1) + text.substring(b + 1);
                    start = a + 1;
                    end = b + 1;
                    with = "";
                    if (r.nextBoolean()) with = text.substring(a + 1, b + 1);   // 或者重复一条
                    break;
                }
                default: { // 换成同一种类的另一个 token，这样多半仍是合法的语法
                    List<String> same = tokens.stream().filter(o -> o.kind() == t.kind()).map(mjavac.parser.Token::text).toList();
                    with = same.get(r.nextInt(same.size()));
                }
            }
            text = text.substring(0, start) + " " + with + " " + text.substring(end);
            try {
                tokens = new mjavac.parser.Lexer(new Source("x", text)).tokens();
            } catch (Log.SyntaxError e) {
                return text;
            }
        }
        return text;
    }

    /** javac 接受而 mjavac 因为"明确不支持"而拒绝的，不算差异 */
    private static boolean isUnsupported(Result r) {
        return r.errors.values().stream().anyMatch(m -> m.contains("not supported by mjavac") || m.contains("only supports"));
    }

    private static boolean mutations(int count, long seed, List<Path> files) throws Exception {
        List<String> names = new ArrayList<>(), texts = new ArrayList<>();
        for (Path f : files) { names.add(f.getFileName().toString()); texts.add(Files.readString(f)); }
        AtomicInteger bothOk = new AtomicInteger(), bothBad = new AtomicInteger(), sameLine = new AtomicInteger(), unsupported = new AtomicInteger(), timeouts = new AtomicInteger(), different = new AtomicInteger();
        IntStream.range(0, count).parallel().forEach(i -> {
            Random r = new Random(seed * 1_000_003 + i);
            int k = r.nextInt(names.size());
            String name = names.get(k), text = mutate(texts.get(k), r);
            Result b = javac(name, text);
            String problem = null;
            Result a = null;
            try {
                a = mjavac(name, text);
                if (a.classes != null && b.classes == null) problem = "mjavac 接受，javac 拒绝: " + b.errors;
                else if (a.classes == null && b.classes != null) {
                    if (isUnsupported(a)) { unsupported.incrementAndGet(); return; }
                    problem = "mjavac 拒绝，javac 接受: " + a.errors;
                } else if (a.classes != null) {
                    bothOk.incrementAndGet();
                    Loader loader = new Loader(a.classes);
                    for (String c : a.classes.keySet()) verify(loader.loadClass(c));
                    String main = name.replace(".java", ""), y = run(b.classes, main, 1000), x = y == null ? null : run(a.classes, main, 10_000);
                    if (y == null) timeouts.incrementAndGet();
                    else if (!y.equals(x) && y.equals(run(b.classes, main, 1000))) problem = "输出不同:\n" + firstDifference(x, y);
                } else {
                    bothBad.incrementAndGet();
                    if (a.errors.firstKey().equals(b.errors.firstKey())) sameLine.incrementAndGet();
                    else if (System.getenv("LINES") != null) synchronized (Compare.class) { System.out.println("行不同 " + i + " " + name + "\n  m " + a.errors + "\n  j " + b.errors + "\n  " + diff(texts.get(k), text)); }
                }
            } catch (Throwable e) {
                problem = "mjavac 崩溃或 class 校验失败: " + e + (e.getStackTrace().length > 0 ? " " + e.getStackTrace()[0] : "");
            }
            if (problem == null) return;
            different.incrementAndGet();
            synchronized (Compare.class) { System.out.println("DIFF #" + i + " " + name + " " + problem + "\n  " + diff(texts.get(k), text)); }
        });
        System.out.println(count + " 个变体：都接受 " + bothOk + "（运行输出也相同，其中死循环没有比较的 " + timeouts + "），都拒绝 " + bothBad + "（第一处错误在同一行 " + sameLine + "），用到不支持的语法 " + unsupported + "，判断不同 " + different);
        return different.get() == 0;
    }

    /** 让 JVM 校验这个类的字节码，但不执行它的静态初始化：查询方法列表之前，JVM 会先链接（校验）这个类 */
    private static void verify(Class<?> c) { c.getDeclaredMethods(); }

    private static String firstDifference(String x, String y) {
        if (x == null) return "mjavac 版超时";
        List<String> p = x.lines().toList(), q = y.lines().toList();
        for (int i = 0; i < Math.min(p.size(), q.size()); i++) if (!p.get(i).equals(q.get(i))) return "  mjavac: " + p.get(i) + "\n  javac:  " + q.get(i);
        return "行数不同 " + p.size() + " " + q.size();
    }

    private static String diff(String a, String b) {
        List<String> x = a.lines().toList(), y = b.lines().toList();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(x.size(), y.size()); i++) if (!x.get(i).equals(y.get(i))) sb.append(i + 1).append(": ").append(y.get(i).strip()).append("\n  ");
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(SWITCH, true, StandardCharsets.UTF_8));
        boolean ok = true;
        boolean mutate = args[0].equals("mutate");
        List<Path> files = Stream.of(args).skip(mutate ? 3 : 1).map(Path::of).toList();
        if (mutate) ok = mutations(Integer.parseInt(args[1]), Long.parseLong(args[2]), files);
        else for (Path f : files) ok &= args[0].equals("run") ? sameOutput(f) : sameErrors(f);
        System.exit(ok ? 0 : 1);
    }
}
