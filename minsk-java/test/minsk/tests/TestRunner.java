package minsk.tests;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

/** 一个最小的测试框架：执行每个测试类里带 @Test 的方法。有失败时退出码为 1。 */
public final class TestRunner {
    private static final List<Class<?>> TEST_CLASSES = List.of(
            SourceTextTests.class,
            LexerTests.class,
            SyntaxFactTests.class,
            ParserTests.class,
            EvaluationTests.class,
            EmitterTests.class);

    private TestRunner() {
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        var failures = 0;

        for (var testClass : TEST_CLASSES) {
            var passed = 0;
            var assertionsBefore = Assert.count;

            for (var method : testClass.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(Test.class))
                    continue;

                try {
                    method.invoke(testClass.getDeclaredConstructor().newInstance());
                    passed++;
                } catch (InvocationTargetException e) {
                    failures++;
                    System.out.println("FAILED " + testClass.getSimpleName() + "." + method.getName());
                    e.getCause().printStackTrace(System.out);
                }
            }

            System.out.printf("%-16s %3d 个测试通过，%d 次断言%n", testClass.getSimpleName(), passed, Assert.count - assertionsBefore);
        }

        System.out.println(failures == 0 ? "全部通过" : failures + " 个测试失败");
        System.exit(failures == 0 ? 0 : 1);
    }
}
