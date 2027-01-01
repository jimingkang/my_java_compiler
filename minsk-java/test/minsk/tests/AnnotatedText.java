package minsk.tests;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import minsk.codeanalysis.text.TextSpan;

/** 带位置标记的源码：{@code var [x] = 5} 解析成源码 {@code var x = 5} 和位置 4..5。标记可以嵌套。 */
record AnnotatedText(String text, List<TextSpan> spans) {
    static AnnotatedText parse(String annotated) {
        var text = new StringBuilder();
        var spans = new ArrayList<TextSpan>();
        var starts = new ArrayDeque<Integer>();

        // 原版要自己去掉公共缩进；Java 的文本块已经做了，只剩末尾的换行要去掉
        for (var c : annotated.stripTrailing().toCharArray()) {
            if (c == '[') {
                starts.push(text.length());
            } else if (c == ']') {
                if (starts.isEmpty())
                    throw new IllegalArgumentException("Too many ']' in text");
                spans.add(TextSpan.fromBounds(starts.pop(), text.length()));
            } else {
                text.append(c);
            }
        }

        if (!starts.isEmpty())
            throw new IllegalArgumentException("Missing ']' in text");

        return new AnnotatedText(text.toString(), spans);
    }
}
