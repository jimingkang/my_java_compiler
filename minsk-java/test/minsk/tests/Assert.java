package minsk.tests;

import java.util.List;
import java.util.Objects;

final class Assert {
    /** 一共做了多少次断言 */
    static int count;

    private Assert() {
    }

    interface Action {
        void run() throws Exception;
    }

    static void assertEquals(Object expected, Object actual) {
        count++;
        if (!Objects.equals(expected, actual))
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
    }

    static void assertTrue(boolean condition) {
        assertEquals(true, condition);
    }

    static <T> T assertSingle(List<T> list) {
        assertEquals(1, list.size());
        return list.get(0);
    }

    static void assertThrows(Class<? extends Throwable> expected, Action action) {
        Class<?> actual = null;
        try {
            action.run();
        } catch (Throwable e) {
            actual = e.getClass();
        }
        assertEquals(expected, actual);
    }
}
