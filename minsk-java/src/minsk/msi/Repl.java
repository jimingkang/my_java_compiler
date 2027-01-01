package minsk.msi;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import minsk.io.ConsoleColor;
import minsk.io.TextWriter;
import minsk.runtime.MinskRuntime;

/**
 * 与具体语言无关的 REPL：读入一段输入（可能多行）、分发 # 命令。
 *
 * 与原版不同：原版用 Console.ReadKey 逐键处理，自己实现了光标移动、翻历史记录和边输入边着色。
 * Java 标准库不能逐键读终端，所以这里按行读入，一行输入完之后再把它重画成彩色的。
 */
abstract class Repl {
    protected final TextWriter out = TextWriter.to(System.out);
    private final boolean isTerminal = TextWriter.isTerminal();
    private final List<Method> metaCommands;

    protected Repl() {
        metaCommands = Stream.concat(Arrays.stream(Repl.class.getDeclaredMethods()), Arrays.stream(getClass().getDeclaredMethods()))
                .filter(m -> m.isAnnotationPresent(MetaCommand.class))
                .sorted(Comparator.comparing(m -> m.getAnnotation(MetaCommand.class).name()))
                .toList();
        metaCommands.forEach(m -> m.setAccessible(true));
    }

    public void run() {
        while (true) {
            var text = readSubmission();
            if (text == null)
                return;
            if (text.isEmpty())
                continue;

            if (!text.contains("\n") && text.startsWith("#"))
                evaluateMetaCommand(text);
            else
                evaluateSubmission(text);
        }
    }

    /** 读入一段完整的输入；输入流结束时返回 null */
    private String readSubmission() {
        var lines = new ArrayList<String>();

        while (true) {
            var prompt = lines.isEmpty() ? "» " : "· ";
            out.write(ConsoleColor.Green, prompt);
            System.out.flush();

            String line;
            try {
                line = MinskRuntime.reader().readLine();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }

            if (line == null) {
                out.writeLine();
                return lines.isEmpty() ? null : String.join("\n", lines);
            }

            lines.add(line);

            if (isTerminal) {
                // 光标上移一行，清掉刚输入的内容，重画成彩色的
                System.out.print("\u001B[1A\r\u001B[K");
                out.write(ConsoleColor.Green, prompt);
                renderLine(lines, lines.size() - 1);
                out.writeLine();
            }

            var text = String.join("\n", lines);
            if (text.startsWith("#") || isCompleteSubmission(text))
                return text;
        }
    }

    private void evaluateMetaCommand(String input) {
        var args = parseArguments(input.substring(1));
        var commandName = args.isEmpty() ? "" : args.remove(0);

        var command = metaCommands.stream()
                .filter(m -> m.getAnnotation(MetaCommand.class).name().equals(commandName))
                .findFirst().orElse(null);
        if (command == null) {
            out.writeLine(ConsoleColor.Red, "Invalid command " + input + ".");
            return;
        }

        if (args.size() != command.getParameterCount()) {
            out.writeLine(ConsoleColor.Red, "error: invalid number of arguments");
            out.writeLine(ConsoleColor.Red, "usage: " + usage(command));
            return;
        }

        try {
            command.invoke(this, args.toArray());
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException cause)
                throw cause;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 按空格切开；双引号里的空格保留，两个双引号表示一个双引号 */
    private static List<String> parseArguments(String input) {
        var args = new ArrayList<String>();
        var inQuotes = false;
        var sb = new StringBuilder();

        for (var position = 0; position < input.length(); position++) {
            var c = input.charAt(position);
            var l = position + 1 >= input.length() ? '\0' : input.charAt(position + 1);

            if (Character.isWhitespace(c) && !inQuotes) {
                commitArgument(args, sb);
            } else if (c != '"') {
                sb.append(c);
            } else if (!inQuotes) {
                inQuotes = true;
            } else if (l == '"') {
                sb.append(c);
                position++;
            } else {
                inQuotes = false;
            }
        }

        commitArgument(args, sb);
        return args;
    }

    private static void commitArgument(List<String> args, StringBuilder sb) {
        if (!sb.toString().isBlank())
            args.add(sb.toString());
        sb.setLength(0);
    }

    private static String usage(Method command) {
        // 参数名要靠 javac -parameters 才能保留下来
        var parameters = Arrays.stream(command.getParameters()).map(p -> " <" + p.getName() + ">").collect(Collectors.joining());
        return "#" + command.getAnnotation(MetaCommand.class).name() + parameters;
    }

    @MetaCommand(name = "help", description = "Shows help")
    protected void evaluateHelp() {
        var width = metaCommands.stream().mapToInt(m -> usage(m).length()).max().orElse(0);
        for (var command : metaCommands) {
            var usage = usage(command);
            out.writeIdentifier(usage + " ".repeat(width - usage.length() + 3));
            out.writePunctuation(command.getAnnotation(MetaCommand.class).description());
            out.writeLine();
        }
    }

    protected void renderLine(List<String> lines, int lineIndex) {
        out.write(lines.get(lineIndex));
    }

    protected abstract boolean isCompleteSubmission(String text);

    protected abstract void evaluateSubmission(String text);
}
