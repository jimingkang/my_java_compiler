package minsk.codeanalysis.syntax;

import java.util.Iterator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * 带分隔符的列表，例如实参 {@code a, b, c}。
 * 内部按"节点 逗号 节点 逗号 节点"存放，遍历时只给出节点，逗号也没有丢。
 */
public final class SeparatedSyntaxList<T extends SyntaxNode> implements Iterable<T> {
    private final List<SyntaxNode> nodesAndSeparators;

    SeparatedSyntaxList(List<SyntaxNode> nodesAndSeparators) {
        this.nodesAndSeparators = List.copyOf(nodesAndSeparators);
    }

    public int size() {
        return (nodesAndSeparators.size() + 1) / 2;
    }

    @SuppressWarnings("unchecked")
    public T get(int index) {
        return (T) nodesAndSeparators.get(index * 2);
    }

    public SyntaxToken getSeparator(int index) {
        if (index < 0 || index >= size() - 1)
            throw new IndexOutOfBoundsException(index);

        return (SyntaxToken) nodesAndSeparators.get(index * 2 + 1);
    }

    public List<SyntaxNode> getWithSeparators() {
        return nodesAndSeparators;
    }

    @Override
    public Iterator<T> iterator() {
        return IntStream.range(0, size()).mapToObj(this::get).iterator();
    }
}
