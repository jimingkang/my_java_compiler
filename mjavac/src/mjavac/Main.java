package mjavac;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import mjavac.gen.ClassWriter;
import mjavac.parser.Lexer;
import mjavac.parser.Parser;
import mjavac.parser.Token;
import mjavac.parser.Tree;
import mjavac.parser.TreePrinter;
import mjavac.semantic.Attr;
import mjavac.semantic.Check;
import mjavac.semantic.Enter;
import mjavac.semantic.Flow;
import mjavac.semantic.Trace;
import mjavac.semantic.Typed;
import mjavac.semantic.TypedPrinter;
import mjavac.semantic.Types;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.SymbolPrinter;

/**
 * mjavac 的入口，也是整个编译过程的目录：
 *
 *   Lexer → Parser → Enter → Check → Attr → Flow → Gen → ClassWriter
 *   token   语法树   登记符号  类之间  方法体  流程   字节码   .class
 *
 * 各阶段的名字和真 javac 里的类名相同。
 */
public final class Main {
    private static final String USAGE = """
            用法: mjavac [选项] 文件.java ...
              -d 目录     .class 放到哪里（默认是当前目录）
              --tokens    打印词法分析的结果，然后停止
              --ast       打印语法树，然后停止
              --symbols   打印符号表：每个类有哪些字段和方法，然后停止
              --trace     打印每个名字是怎么找到的
              --typed     打印类型树（语义分析的结果）
            --trace 和 --typed 不写 .class 文件
            """;

    public static void main(String[] args) throws IOException {
        System.exit(run(args));
    }

    private static int run(String[] args) throws IOException {
        Path outDir = Path.of(".");
        List<String> files = new ArrayList<>();
        List<String> options = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-d") && i + 1 < args.length) outDir = Path.of(args[++i]);
            else if (Set.of("--tokens", "--ast", "--symbols", "--trace", "--typed").contains(args[i])) options.add(args[i]);
            else if (args[i].startsWith("-")) { System.err.print("未知选项 " + args[i] + "\n" + USAGE); return 2; }
            else files.add(args[i]);
        }
        if (files.isEmpty()) {
            System.err.print(USAGE);
            return 2;
        }

        List<Source> sources = new ArrayList<>();
        for (String f : files) {
            try {
                sources.add(Source.read(f));
            } catch (NoSuchFileException e) {
                System.err.println("error: file not found: " + f);
                return 2;
            }
        }
        Log log = new Log();
        Map<String, byte[]> output = compile(sources, log, options);
        if (log.hasErrors()) {
            System.out.flush();
            log.print(System.err);
            return 1;
        }
        if (!output.isEmpty()) Files.createDirectories(outDir);
        for (Map.Entry<String, byte[]> e : output.entrySet()) Files.write(outDir.resolve(e.getKey() + ".class"), e.getValue());
        return 0;
    }

    /** 编译一组源文件，返回 类名 → class 文件内容。有错误时错误在 log 里，返回空表。 */
    public static Map<String, byte[]> compile(List<Source> sources, Log log, List<String> options) {
        // ---- 语法：每个文件各自分析
        List<Tree.Unit> units = new ArrayList<>();
        for (Source source : sources) {
            try {
                if (options.contains("--tokens"))
                    for (Token t : new Lexer(source).tokens()) System.out.println(source.line(t.pos()) + "\t" + t.kind() + "\t" + t.text());
                else units.add(new Parser(source).parse());
            } catch (Log.SyntaxError e) {
                log.error(source, e.pos, e.getMessage());
            }
        }
        if (options.contains("--ast")) for (Tree.Unit u : units) System.out.print(TreePrinter.print(u));
        if (log.hasErrors() || options.contains("--tokens") || options.contains("--ast")) return Map.of();

        // ---- 语义：所有文件放在一起，因为类之间可以互相引用
        ClassTable classes = new ClassTable();
        Types types = new Types(classes);
        Enter enter = new Enter(classes, log);
        enter.run(units);
        new Check(classes, types, log).run();
        if (options.contains("--symbols")) {
            System.out.print(SymbolPrinter.print(classes));
            return Map.of();
        }
        Attr attr = new Attr(classes, types, enter, log, new Trace(options.contains("--trace") ? System.out : null));
        List<Typed.ClassBody> bodies = new ArrayList<>();
        for (ClassSymbol c : classes.sourceClasses()) bodies.add(attr.attribClass(c));
        if (log.hasErrors()) return Map.of();                    // 类型树不完整，流程检查没有意义
        for (Typed.ClassBody b : bodies) new Flow(classes, types, log).analyze(b);
        if (log.hasErrors()) return Map.of();
        if (options.contains("--typed")) for (Typed.ClassBody b : bodies) System.out.print(TypedPrinter.print(b));
        if (!options.isEmpty()) return Map.of();

        // ---- 生成
        Map<String, byte[]> output = new LinkedHashMap<>();
        for (Typed.ClassBody b : bodies) {
            try {
                output.put(b.symbol().internalName, new ClassWriter(b).toBytes());
            } catch (IllegalStateException e) {                  // 超出 class 文件的限制，例如方法超过 64 KB
                log.error(b.symbol().source, b.symbol().tree.pos(), e.getMessage());
            }
        }
        return output;
    }
}
