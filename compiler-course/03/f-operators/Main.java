import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用法：
 *   java -cp out Main            跑内置测试：两种解析器的结果必须和期望的括号形式一致，并且彼此一致
 *   java -cp out Main -i         交互模式：每行一个表达式，打印括号形式和值（变量会保留）
 */
public class Main {
    /** {表达式, 期望的全括号形式, 期望的值（null 表示只看解析）}；每条都从 a=1 b=2 c=3 d=4 e=5 x=6 y=7 开始算 */
    static final String[][] CASES = {
        // ---- 六条规则就能处理的 ----
        {"1+2*3",               "(1 + (2 * 3))",                        "7"},
        {"(1+2)*3",             "((1 + 2) * 3)",                        "9"},
        // ---- 左结合：循环 ----
        {"10-4-3",              "((10 - 4) - 3)",                       "3"},
        {"100/10/5",            "((100 / 10) / 5)",                     "2"},
        // ---- 各层优先级 ----
        {"1+2<<3",              "((1 + 2) << 3)",                       "24"},
        {"1<<2+3",              "(1 << (2 + 3))",                       "32"},
        {"a<b==c<d",            "((a < b) == (c < d))",                 "1"},
        {"a&b==c",              "(a & (b == c))",                       "0"},   // C 的经典坑：== 比 & 紧
        {"a|b^c&d",             "(a | (b ^ (c & d)))",                  "3"},
        {"a||b&&c",             "(a || (b && c))",                      "1"},
        {"x%4*2+-y",            "(((x % 4) * 2) + (-y))", "-3"},
        // ---- 右结合：递归 ----
        {"a=b=c",               "(a = (b = c))",                        "3"},
        {"a+=b*=c",             "(a += (b *= c))",                      "7"},
        {"a?b:c?d:e",           "(a ? b : (c ? d : e))",                "2"},
        {"0?1:0?2:3",           "(0 ? 1 : (0 ? 2 : 3))",                "3"},
        {"- -a",                "(-(-a))",                              "1"},
        {"!~a",                 "(!(~a))",                              "0"},
        // ---- 逗号最松 ----
        {"a=1,b=2,a+b",         "(((a = 1) , (b = 2)) , (a + b))",      "3"},
        // ---- 前缀、后缀 ----
        {"x++ + ++y",           "((x++) + (++y))",                      "14"},
        {"-x++",                "(-(x++))",                             "-6"},
        {"sizeof a+1",          "((sizeof a) + 1)",                     "5"},
        {"sizeof(int)*2",       "((sizeof(int)) * 2)",                  "8"},
        {"(char)300",           "((char)300)",                          "44"},
        {"(int)a+b",            "(((int)a) + b)",                       "3"},
        // ---- 短路 ----
        {"0 && (a=100)",        "(0 && (a = 100))",                     "0"},
        {"(0 && (a=100)), a",   "((0 && (a = 100)) , a)",               "1"},    // a=100 没有执行
        {"(1 || (a=100)), a",   "((1 || (a = 100)) , a)",               "1"},
        // ---- 只解析不求值：指针、数组、结构体、调用 ----
        {"*p++",                "(*(p++))",                             null},
        {"&a[i]",               "(&(a[i]))",                            null},
        {"p->next->val",        "((p->next)->val)",                     null},
        {"s.a[2].b",            "(((s.a)[2]).b)",                       null},
        {"f(a,b)(c)",           "f(a, b)(c)",                           null},
        {"*p = a[i] += 2",      "((*p) = ((a[i]) += 2))",              null},
    };

    /** 应该报错的表达式 */
    static final String[] ERRORS = {"1 = a", "a + b = c", "++1", "(a+b)++", "a ? b : c = d", "a <<", "(int a", "a $ b"};

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("-i")) { interactive(); return; }

        int pass = 0, fail = 0;
        for (String[] c : CASES) {
            Map<String, Integer> env = initialEnv();
            List<Token> toks = FLexer.tokenize(c[0]);
            String layered = new LayeredParser(toks).parse().show();
            String climbing = new ClimbingParser(toks).parse().show();
            String value = "-";
            if (c[2] != null) value = String.valueOf(new Evaluator(env).eval(new LayeredParser(toks).parse()));
            boolean ok = layered.equals(c[1]) && climbing.equals(c[1]) && (c[2] == null || value.equals(c[2]));
            if (ok) pass++; else fail++;
            System.out.printf("%s %-16s => %-34s = %s%n", ok ? "ok  " : "FAIL", c[0], layered, value);
            if (!ok) System.out.printf("     expected %s = %s ; climbing gave %s%n", c[1], c[2], climbing);
        }
        System.out.println();
        for (String src : ERRORS) {
            try {
                new LayeredParser(FLexer.tokenize(src)).parse();
                System.out.printf("FAIL %-16s => no error%n", src);
                fail++;
            } catch (ParseError e) {
                System.out.printf("ok   %-16s => error: %s%n", src, e.getMessage());
                pass++;
            }
        }
        System.out.println("\n" + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static Map<String, Integer> initialEnv() {
        Map<String, Integer> env = new HashMap<>();
        String[] names = {"a", "b", "c", "d", "e", "x", "y"};
        int[] values = {1, 2, 3, 4, 5, 6, 7};
        for (int i = 0; i < names.length; i++) env.put(names[i], values[i]);
        return env;
    }

    static void interactive() throws Exception {
        Map<String, Integer> env = initialEnv();
        System.out.println("变量初始值 " + env + "，每行输入一个表达式");
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isBlank()) continue;
            try {
                Expr e = new LayeredParser(FLexer.tokenize(line)).parse();
                System.out.println("  " + e.show());
                System.out.println("  = " + new Evaluator(env).eval(e) + "    " + env);
            } catch (ParseError | Evaluator.EvalError err) {
                System.out.println("  error: " + err.getMessage());
            }
        }
    }
}
