package mjavac.symbol;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import mjavac.parser.Tree;

/**
 * 全局的类表：类名 → ClassSymbol。这是符号表的最外层。
 * 源码里的类由 Enter 放进来；JDK 的类用到时才用反射读进来（真 javac 是去读 JDK 的 .class 文件，得到的信息一样）。
 */
public final class ClassTable {
    private static final ClassLoader PLATFORM = ClassLoader.getPlatformClassLoader();
    private static final int SYNTHETIC = 0x1000;

    private final Map<String, ClassSymbol> sourceClasses = new LinkedHashMap<>();
    private final Map<String, ClassSymbol> libraryClasses = new HashMap<>();   // 键是 java.lang.String

    public final ClassSymbol object = library("java.lang.Object");
    public final ClassSymbol string = library("java.lang.String");
    public final ClassSymbol throwable = library("java.lang.Throwable");

    public ClassSymbol declare(ClassSymbol c) { return sourceClasses.putIfAbsent(c.name, c); }
    public Collection<ClassSymbol> sourceClasses() { return sourceClasses.values(); }

    /** 把源码里的类名变成符号，找不到返回 null。查找顺序：单个 import → 源码里的类 → java.lang 和 import xxx.* */
    public ClassSymbol find(String name, List<Tree.Import> imports) {
        if (name.indexOf('.') >= 0) return publicLibrary(name);
        for (Tree.Import i : imports)
            if (!i.wildcard() && i.name().endsWith("." + name)) return publicLibrary(i.name());
        ClassSymbol c = sourceClasses.get(name);
        if (c != null) return c;
        c = publicLibrary("java.lang." + name);
        for (Tree.Import i : imports)
            if (c == null && i.wildcard()) c = publicLibrary(i.name() + "." + name);
        return c;
    }

    private ClassSymbol publicLibrary(String name) {
        ClassSymbol c = library(name);
        return c != null && Modifier.isPublic(c.flags) ? c : null;
    }

    public ClassSymbol library(String name) {
        ClassSymbol known = libraryClasses.get(name);
        if (known != null) return known;
        try {
            return load(Class.forName(name, false, PLATFORM));
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private ClassSymbol load(Class<?> c) {
        ClassSymbol sym = libraryClasses.get(c.getName());
        if (sym == null) {
            sym = new ClassSymbol(c.getSimpleName(), c.getName().replace('.', '/'), c.getModifiers(), null);
            ClassSymbol s = sym;
            sym.setCompleter(() -> fill(s, c));
            libraryClasses.put(c.getName(), sym);
        }
        return sym;
    }

    private void fill(ClassSymbol sym, Class<?> c) {
        sym.setSuperclass(c == Object.class ? null : c.getSuperclass() == null ? object : load(c.getSuperclass()));
        for (Class<?> i : c.getInterfaces()) sym.interfaces().add(load(i));
        for (Field f : c.getDeclaredFields())
            if (visible(f.getModifiers()))
                sym.fields().put(f.getName(), new FieldSymbol(sym, f.getName(), f.getModifiers(), type(f.getType()), null, 0));
        Method[] methods = c.getDeclaredMethods();
        Arrays.sort(methods, Comparator.comparing(Method::toString));            // 反射给出的顺序不固定，排好序让输出稳定
        for (Method m : methods)
            if (visible(m.getModifiers()))
                sym.methods().add(new MethodSymbol(sym, m.getName(), m.getModifiers(), types(m.getParameterTypes()),
                        type(m.getReturnType()), classes(m.getExceptionTypes()), null));
        for (Constructor<?> k : c.getDeclaredConstructors())
            if (visible(k.getModifiers()))
                sym.methods().add(new MethodSymbol(sym, "<init>", k.getModifiers(), types(k.getParameterTypes()),
                        Type.Prim.VOID, classes(k.getExceptionTypes()), null));
    }

    /** JDK 的 private 和包内成员对我们的代码永远不可见；SYNTHETIC 是编译器生成的桥接方法 */
    private static boolean visible(int flags) {
        return (flags & (Modifier.PUBLIC | Modifier.PROTECTED)) != 0 && (flags & SYNTHETIC) == 0;
    }

    private Type type(Class<?> c) {
        if (c.isArray()) return new Type.Array(type(c.getComponentType()));
        if (c.isPrimitive()) return Type.Prim.valueOf(c.getName().toUpperCase());
        return load(c);
    }

    private List<Type> types(Class<?>[] cs) {
        List<Type> list = new ArrayList<>();
        for (Class<?> c : cs) list.add(type(c));
        return list;
    }

    private List<ClassSymbol> classes(Class<?>[] cs) {
        List<ClassSymbol> list = new ArrayList<>();
        for (Class<?> c : cs) list.add(load(c));
        return list;
    }
}
