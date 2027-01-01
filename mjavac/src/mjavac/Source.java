package mjavac;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 一个源文件。语法树里只存字符偏移 pos，报错时在这里换算成行号。 */
public record Source(String path, String text) {
    public static Source read(String path) throws IOException {
        return new Source(path, Files.readString(Path.of(path)));
    }

    public String fileName() { return Path.of(path).getFileName().toString(); }

    public int line(int pos) {
        int line = 1;
        for (int i = 0; i < pos && i < text.length(); i++) if (text.charAt(i) == '\n') line++;
        return line;
    }

    /** pos 所在的那一行，加上指向它的 ^ */
    public String snippet(int pos) {
        pos = Math.min(pos, text.length());
        int start = text.lastIndexOf('\n', pos - 1) + 1;
        int end = text.indexOf('\n', pos);
        String lineText = text.substring(start, end < 0 ? text.length() : end);
        StringBuilder caret = new StringBuilder();
        for (int i = start; i < pos; i++) caret.append(text.charAt(i) == '\t' ? '\t' : ' ');
        return lineText.stripTrailing() + "\n" + caret + "^";
    }
}
