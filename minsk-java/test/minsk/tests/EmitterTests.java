package minsk.tests;

import static minsk.tests.Assert.assertEquals;
import static minsk.tests.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;

import minsk.codeanalysis.Compilation;
import minsk.codeanalysis.syntax.SyntaxTree;

/**
 * 原版没有代码生成的测试。这里把同一个程序分别解释执行、编译成 jar 再执行，两边的输出都必须等于期望值。
 */
final class EmitterTests {
    @Test
    void emitsExpressions() {
        assertOutput("print(1 + 2 * 3) print(-7 / 2) print(~5) print(6 & 3 | 8 ^ 1)", "7\n-3\n-6\n11\n");
        assertOutput("print(any(1 < 2)) print(any(!(1 >= 2)))", "True\nTrue\n");
        assertOutput("print(string(\"a\" == \"a\") + string(\"a\" != \"a\"))", "TrueFalse\n");
        assertOutput("print(100) print(1000) print(100000) print(-129)", "100\n1000\n100000\n-129\n");
    }

    @Test
    void emitsNonConstantExpressions() {
        assertOutput("""
                function ops(a: int, b: int) {
                    print(a + b) print(a - b) print(a * b) print(a / b)
                    print(a & b) print(a | b) print(a ^ b) print(-a) print(~a)
                    print(a == b) print(a != b) print(a < b) print(a <= b) print(a > b) print(a >= b)
                }
                function main() { ops(7, 2) }
                """,
                "9\n5\n14\n3\n2\n7\n5\n-7\n-8\nFalse\nTrue\nFalse\nFalse\nTrue\nTrue\n");
    }

    @Test
    void emitsConversions() {
        assertOutput("print(int(\"12\") + 1) print(string(12) + \"!\") print(bool(\"true\")) let x: any = \"s\" print(string(x))",
                     "13\n12!\nTrue\ns\n");
    }

    @Test
    void emitsAnyEquality() {
        assertOutput("let a: any = 1 let b: any = \"1\" print(a == b) print(a != b) print(a == a)", "False\nTrue\nTrue\n");
    }

    @Test
    void emitsStringConcatenation() {
        assertOutput("""
                function f(a: string, b: string) {
                    print("" + a + "") print(a + b) print(a + "x" + "y" + b + "z") print((a + b) + (b + a))
                }
                f("1", "2")
                """,
                "1\n12\n1xy2z\n1221\n");
    }

    @Test
    void emitsControlFlow() {
        assertOutput("""
                function main() {
                    for i = 1 to 10 {
                        if i == 3 continue
                        if i == 6 break
                        print(i)
                    }
                    var n = 3
                    while n > 0 n -= 1
                    do { n += 2 } while n < 5
                    print(n)
                }
                """,
                "1\n2\n4\n5\n6\n");
    }

    @Test
    void emitsRecursion() {
        assertOutput("function fib(n: int): int { if n < 2 return n return fib(n - 1) + fib(n - 2) } print(fib(15))", "610\n");
    }

    /** 原版的代码生成器遇到这种程序会崩溃 */
    @Test
    void emitsGlobalVariablesUsedInFunctions() {
        assertOutput("var count = 0 function next(): int { count += 1 return count } next() next() print(next())", "3\n");
    }

    /** 到不了的循环：声明被当作死代码去掉了，循环体还在 */
    @Test
    void emitsUnreachableLoop() {
        assertOutput("function main() { if false { for i = 0 to 3 print(i) } print(\"x\") }", "x\n");
    }

    /** 超过 256 个局部变量要用 wide 指令 */
    @Test
    void emitsManyLocals() {
        var text = new StringBuilder("function main() { var v0 = 1 ");
        for (var i = 1; i <= 300; i++)
            text.append("var v" + i + " = v" + (i - 1) + " + 1 ");
        assertOutput(text + "print(v300) }", "301\n");
    }

    @Test
    void emitReportsErrors() throws IOException {
        var path = Files.createTempFile("minsk", ".jar");
        try {
            var diagnostics = Compilation.create(SyntaxTree.parse("print(x)")).emit(path);
            assertEquals("Variable 'x' doesn't exist.", Assert.assertSingle(diagnostics).message());
            assertEquals(0L, Files.size(path));
        } finally {
            Files.delete(path);
        }
    }

    private static void assertOutput(String text, String expected) {
        var evaluated = capture(() -> {
            var result = Compilation.create(SyntaxTree.parse(text)).evaluate(new HashMap<>());
            assertTrue(!Compilation.hasErrors(result.diagnostics()));
        });
        assertEquals(expected, evaluated);

        var emitted = capture(() -> {
            var path = Files.createTempFile("minsk", ".jar");
            try {
                assertTrue(!Compilation.hasErrors(Compilation.create(SyntaxTree.parse(text)).emit(path)));
                // 不用当前类加载器做父加载器，确保 jar 自己是完整的
                try (var loader = new URLClassLoader(new URL[] { path.toUri().toURL() }, ClassLoader.getPlatformClassLoader())) {
                    loader.loadClass("Program").getMethod("main", String[].class).invoke(null, (Object) new String[0]);
                }
            } finally {
                Files.delete(path);
            }
        });
        assertEquals(expected, emitted);
    }

    private static String capture(Assert.Action action) {
        var original = System.out;
        var buffer = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
        try {
            action.run();
        } catch (Exception e) {
            throw new AssertionError(e);
        } finally {
            System.setOut(original);
        }
        return buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
