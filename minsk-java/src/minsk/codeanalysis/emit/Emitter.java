package minsk.codeanalysis.emit;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import minsk.codeanalysis.binding.BoundAssignmentExpression;
import minsk.codeanalysis.binding.BoundBinaryExpression;
import minsk.codeanalysis.binding.BoundBinaryOperatorKind;
import minsk.codeanalysis.binding.BoundBlockStatement;
import minsk.codeanalysis.binding.BoundCallExpression;
import minsk.codeanalysis.binding.BoundConditionalGotoStatement;
import minsk.codeanalysis.binding.BoundConversionExpression;
import minsk.codeanalysis.binding.BoundExpression;
import minsk.codeanalysis.binding.BoundExpressionStatement;
import minsk.codeanalysis.binding.BoundGotoStatement;
import minsk.codeanalysis.binding.BoundLabelStatement;
import minsk.codeanalysis.binding.BoundLiteralExpression;
import minsk.codeanalysis.binding.BoundProgram;
import minsk.codeanalysis.binding.BoundReturnStatement;
import minsk.codeanalysis.binding.BoundStatement;
import minsk.codeanalysis.binding.BoundUnaryExpression;
import minsk.codeanalysis.binding.BoundVariableDeclaration;
import minsk.codeanalysis.binding.BoundVariableExpression;
import minsk.codeanalysis.symbols.BuiltinFunctions;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.GlobalVariableSymbol;
import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.runtime.MinskRuntime;

/**
 * 代码生成：把降级后的绑定树翻译成 JVM 字节码，打包成可以直接运行的 jar。
 *
 * 原版用 Mono.Cecil 库生成 .NET 的 IL。IL 和 JVM 字节码都是基于栈的，思路可以照搬：
 * 先算左边（结果留在栈上），再算右边，最后一条指令弹出两个、压回一个。主要差别有三处：
 *
 * 1. IL 有 ceq / clt / cgt，直接把比较结果压栈；JVM 只有"比较并跳转"，要用跳转拼出 0 或 1。
 * 2. IL 装箱用 box 指令；JVM 调用 Integer.valueOf / Boolean.valueOf。
 * 3. .NET 自带 Console、Convert；这里调用 {@link MinskRuntime}，并把它一起放进 jar。
 *
 * 每个 Minsk 函数变成 Program 类的一个静态方法。
 */
public final class Emitter {
    private static final String PROGRAM = "Program";
    private static final String RUNTIME = MinskRuntime.class.getName().replace('.', '/');

    /**
     * class 文件版本 49（Java 5）。从版本 51 起，class 文件必须带 StackMapTable（每个跳转目标处栈和局部变量的类型），
     * 计算它很繁琐；版本 49 不需要，现在的 JVM 仍然支持，会自己推导类型来校验。
     */
    private static final int CLASS_FILE_VERSION = 49;

    private static final int ACC_PUBLIC = 0x0001;
    private static final int ACC_PRIVATE = 0x0002;
    private static final int ACC_STATIC = 0x0008;
    private static final int ACC_FINAL = 0x0010;
    private static final int ACC_SUPER = 0x0020;

    private record Member(int access, String name, String descriptor, byte[] code, int maxStack, int maxLocals) {
    }

    private final ConstantPool pool = new ConstantPool();
    private final List<Member> fields = new ArrayList<>();
    private final List<Member> methods = new ArrayList<>();
    private final Map<VariableSymbol, String> globals = new HashMap<>();
    private final Map<VariableSymbol, Integer> locals = new HashMap<>();

    private Emitter() {
    }

    public static void emit(BoundProgram program, Path outputPath) throws IOException {
        var classFile = emitClass(program);

        var manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, PROGRAM);

        try (var jar = new JarOutputStream(Files.newOutputStream(outputPath), manifest);
             var runtime = MinskRuntime.class.getResourceAsStream("MinskRuntime.class")) {
            jar.putNextEntry(new JarEntry(PROGRAM + ".class"));
            jar.write(classFile);
            jar.closeEntry();

            jar.putNextEntry(new JarEntry(RUNTIME + ".class"));
            runtime.transferTo(jar);
            jar.closeEntry();
        }
    }

    /** 生成 Program.class 的内容 */
    public static byte[] emitClass(BoundProgram program) throws IOException {
        var emitter = new Emitter();

        for (var entry : program.functions().entrySet())
            emitter.emitFunction(entry.getKey(), entry.getValue());

        if (program.mainFunction() != null)
            emitter.emitEntryPoint(program.mainFunction());

        return emitter.writeClass();
    }

    private byte[] writeClass() throws IOException {
        var thisClass = pool.classRef(PROGRAM);
        var superClass = pool.classRef("java/lang/Object");

        // 先写方法和字段，写的过程中常量池还会增加；常量池在文件里排在前面，所以分两个缓冲区
        var bodyBytes = new ByteArrayOutputStream();
        var body = new DataOutputStream(bodyBytes);
        body.writeShort(ACC_PUBLIC | ACC_FINAL | ACC_SUPER);
        body.writeShort(thisClass);
        body.writeShort(superClass);
        body.writeShort(0);    // 接口数
        writeMembers(body, fields);
        writeMembers(body, methods);
        body.writeShort(0);    // 类属性数

        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.writeInt(0xCAFEBABE);
        out.writeShort(0);
        out.writeShort(CLASS_FILE_VERSION);
        pool.writeTo(out);
        bodyBytes.writeTo(out);
        return bytes.toByteArray();
    }

    private void writeMembers(DataOutputStream out, List<Member> members) throws IOException {
        out.writeShort(members.size());
        for (var member : members) {
            out.writeShort(member.access());
            out.writeShort(pool.utf8(member.name()));
            out.writeShort(pool.utf8(member.descriptor()));

            if (member.code() == null) {
                out.writeShort(0);
                continue;
            }

            out.writeShort(1);
            out.writeShort(pool.utf8("Code"));
            out.writeInt(12 + member.code().length);
            out.writeShort(member.maxStack());
            out.writeShort(member.maxLocals());
            out.writeInt(member.code().length);
            out.write(member.code());
            out.writeShort(0);    // 异常表
            out.writeShort(0);    // Code 的属性
        }
    }

    // ---------------- 类型 ----------------

    private static String descriptor(TypeSymbol type) {
        if (type == TypeSymbol.Any)
            return "Ljava/lang/Object;";
        else if (type == TypeSymbol.Bool)
            return "Z";
        else if (type == TypeSymbol.Int)
            return "I";
        else if (type == TypeSymbol.String)
            return "Ljava/lang/String;";
        else if (type == TypeSymbol.Void)
            return "V";
        else
            throw new IllegalStateException("Unexpected type " + type);
    }

    private static String descriptor(FunctionSymbol function) {
        var result = new StringBuilder("(");
        for (var parameter : function.parameters())
            result.append(descriptor(parameter.type()));
        return result.append(")").append(descriptor(function.type())).toString();
    }

    /** bool 在 JVM 的栈上就是 int */
    private static boolean isIntLike(TypeSymbol type) {
        return type == TypeSymbol.Int || type == TypeSymbol.Bool;
    }

    // ---------------- 函数 ----------------

    private void emitFunction(FunctionSymbol function, BoundBlockStatement body) {
        locals.clear();
        for (var parameter : function.parameters())
            locals.put(parameter, parameter.ordinal());

        var code = new CodeBuilder(pool);
        for (var statement : body.statements())
            emitStatement(code, statement);

        methods.add(new Member(ACC_PRIVATE | ACC_STATIC, function.name(), descriptor(function), code.toByteArray(), code.maxStack(), locals.size()));
    }

    /** JVM 的入口必须是 main(String[])，它只负责调用 Minsk 的 main() */
    private void emitEntryPoint(FunctionSymbol main) {
        var code = new CodeBuilder(pool);
        code.emitInvoke(Op.Invokestatic, PROGRAM, main.name(), descriptor(main), 0);
        code.emit(Op.Return);
        methods.add(new Member(ACC_PUBLIC | ACC_STATIC, "main", "([Ljava/lang/String;)V", code.toByteArray(), code.maxStack(), 1));
    }

    // ---------------- 变量 ----------------

    /**
     * 全局变量变成静态字段。不同作用域里的全局变量可以同名，所以名字后面加编号。
     *
     * 与原版不同：原版把全局变量当成 main 的局部变量，别的函数一用到它，编译器就会因为找不到而崩溃。
     */
    private String globalField(VariableSymbol variable) {
        return globals.computeIfAbsent(variable, v -> {
            var name = v.name() + "$" + globals.size();
            fields.add(new Member(ACC_PRIVATE | ACC_STATIC, name, descriptor(v.type()), null, 0, 0));
            return name;
        });
    }

    private void emitLoad(CodeBuilder code, VariableSymbol variable) {
        if (variable instanceof GlobalVariableSymbol)
            code.emitField(Op.Getstatic, PROGRAM, globalField(variable), descriptor(variable.type()));
        else
            code.emitLocal(isIntLike(variable.type()) ? Op.Iload : Op.Aload, localSlot(variable));
    }

    private void emitStore(CodeBuilder code, VariableSymbol variable) {
        if (variable instanceof GlobalVariableSymbol) {
            code.emitField(Op.Putstatic, PROGRAM, globalField(variable), descriptor(variable.type()));
        } else {
            code.emitLocal(isIntLike(variable.type()) ? Op.Istore : Op.Astore, localSlot(variable));
        }
    }

    /**
     * 第一次遇到某个变量时给它分配一个位置。
     *
     * 读变量时也可能是第一次遇到：死代码删除去掉了永远到不了的声明，但同样到不了的循环体因为互相跳转而留了下来。
     * 原版在这种情况下会因为找不到变量而崩溃。
     */
    private int localSlot(VariableSymbol variable) {
        var slot = locals.get(variable);
        if (slot == null) {
            slot = locals.size();
            locals.put(variable, slot);
        }
        return slot;
    }

    // ---------------- 语句 ----------------

    private void emitStatement(CodeBuilder code, BoundStatement node) {
        switch (node.kind()) {
            case NopStatement:
                code.emit(Op.Nop);
                break;
            case VariableDeclaration:
                emitVariableDeclaration(code, (BoundVariableDeclaration) node);
                break;
            case LabelStatement:
                code.markLabel(((BoundLabelStatement) node).label());
                break;
            case GotoStatement:
                code.emitJump(Op.Goto, ((BoundGotoStatement) node).label());
                break;
            case ConditionalGotoStatement:
                emitConditionalGotoStatement(code, (BoundConditionalGotoStatement) node);
                break;
            case ReturnStatement:
                emitReturnStatement(code, (BoundReturnStatement) node);
                break;
            case ExpressionStatement:
                emitExpressionStatement(code, (BoundExpressionStatement) node);
                break;
            default:
                throw new IllegalStateException("Unexpected node kind " + node.kind());
        }
    }

    private void emitVariableDeclaration(CodeBuilder code, BoundVariableDeclaration node) {
        emitExpression(code, node.initializer());
        emitStore(code, node.variable());
    }

    private void emitConditionalGotoStatement(CodeBuilder code, BoundConditionalGotoStatement node) {
        emitExpression(code, node.condition());
        code.emitJump(node.jumpIfTrue() ? Op.Ifne : Op.Ifeq, node.label());
    }

    private void emitReturnStatement(CodeBuilder code, BoundReturnStatement node) {
        if (node.expression() == null) {
            code.emit(Op.Return);
            return;
        }

        emitExpression(code, node.expression());
        code.emit(isIntLike(node.expression().type()) ? Op.Ireturn : Op.Areturn);
    }

    private void emitExpressionStatement(CodeBuilder code, BoundExpressionStatement node) {
        emitExpression(code, node.expression());

        // 表达式的值没人用，要从栈上弹掉
        if (node.expression().type() != TypeSymbol.Void)
            code.emit(Op.Pop);
    }

    // ---------------- 表达式：执行完后，结果留在栈顶 ----------------

    private void emitExpression(CodeBuilder code, BoundExpression node) {
        if (node.constantValue() != null) {
            emitConstantExpression(code, node);
            return;
        }

        switch (node.kind()) {
            case VariableExpression:
                emitLoad(code, ((BoundVariableExpression) node).variable());
                break;
            case AssignmentExpression:
                emitAssignmentExpression(code, (BoundAssignmentExpression) node);
                break;
            case UnaryExpression:
                emitUnaryExpression(code, (BoundUnaryExpression) node);
                break;
            case BinaryExpression:
                emitBinaryExpression(code, (BoundBinaryExpression) node);
                break;
            case CallExpression:
                emitCallExpression(code, (BoundCallExpression) node);
                break;
            case ConversionExpression:
                emitConversionExpression(code, (BoundConversionExpression) node);
                break;
            default:
                throw new IllegalStateException("Unexpected node kind " + node.kind());
        }
    }

    private void emitConstantExpression(CodeBuilder code, BoundExpression node) {
        var value = node.constantValue().value();
        if (value instanceof Boolean b)
            code.emitInt(b ? 1 : 0);
        else if (value instanceof Integer i)
            code.emitInt(i);
        else
            code.emitString((String) value);

        // let a: any = 1 之后，a 是类型为 any 的常量
        if (node.type() == TypeSymbol.Any)
            emitBox(code, value instanceof Boolean ? TypeSymbol.Bool : value instanceof Integer ? TypeSymbol.Int : TypeSymbol.String);
    }

    private void emitAssignmentExpression(CodeBuilder code, BoundAssignmentExpression node) {
        emitExpression(code, node.expression());
        code.emit(Op.Dup);    // 赋值表达式本身也有值
        emitStore(code, node.variable());
    }

    private void emitUnaryExpression(CodeBuilder code, BoundUnaryExpression node) {
        emitExpression(code, node.operand());

        switch (node.op().kind()) {
            case Identity:
                break;
            case Negation:
                code.emit(Op.Ineg);
                break;
            case LogicalNegation:
                code.emitInt(1);
                code.emit(Op.Ixor);
                break;
            case OnesComplement:
                // JVM 没有按位取反指令，用 x ^ -1
                code.emitInt(-1);
                code.emit(Op.Ixor);
                break;
        }
    }

    private void emitBinaryExpression(CodeBuilder code, BoundBinaryExpression node) {
        if (isStringConcat(node)) {
            emitStringConcatExpression(code, node);
            return;
        }

        emitExpression(code, node.left());
        emitExpression(code, node.right());

        var isIntLike = isIntLike(node.left().type());

        switch (node.op().kind()) {
            case Addition:
                code.emit(Op.Iadd);
                break;
            case Subtraction:
                code.emit(Op.Isub);
                break;
            case Multiplication:
                code.emit(Op.Imul);
                break;
            case Division:
                code.emit(Op.Idiv);
                break;
            // 和原版一样，&& 和 || 没有短路：两边都会执行（原版的 TODO，issue #111）
            case LogicalAnd:
            case BitwiseAnd:
                code.emit(Op.Iand);
                break;
            case LogicalOr:
            case BitwiseOr:
                code.emit(Op.Ior);
                break;
            case BitwiseXor:
                code.emit(Op.Ixor);
                break;
            case Equals:
                if (isIntLike)
                    emitComparison(code, Op.IfIcmpeq);
                else
                    emitObjectsEqual(code);
                break;
            case NotEquals:
                if (isIntLike) {
                    emitComparison(code, Op.IfIcmpne);
                } else {
                    emitObjectsEqual(code);
                    code.emitInt(1);
                    code.emit(Op.Ixor);
                }
                break;
            case Less:
                emitComparison(code, Op.IfIcmplt);
                break;
            case LessOrEquals:
                emitComparison(code, Op.IfIcmple);
                break;
            case Greater:
                emitComparison(code, Op.IfIcmpgt);
                break;
            case GreaterOrEquals:
                emitComparison(code, Op.IfIcmpge);
                break;
        }

        // any == any 的结果类型在运算符表里写的是 any（原版如此），所以要装箱
        if (node.type() == TypeSymbol.Any)
            emitBox(code, TypeSymbol.Bool);
    }

    private static void emitObjectsEqual(CodeBuilder code) {
        code.emitInvoke(Op.Invokestatic, "java/util/Objects", "equals", "(Ljava/lang/Object;Ljava/lang/Object;)Z", 2);
    }

    /**
     * <pre>
     *     if_icmpXX isTrue
     *     iconst_0
     *     goto end
     * isTrue:
     *     iconst_1
     * end:
     * </pre>
     */
    private static void emitComparison(CodeBuilder code, Op jump) {
        var isTrue = new Object();
        var end = new Object();

        code.emitJump(jump, isTrue);
        code.emitInt(0);
        code.emitJump(Op.Goto, end);
        code.markLabel(isTrue);
        code.adjustStack(-1);    // 走到这里的那条路没有执行 iconst_0
        code.emitInt(1);
        code.markLabel(end);
    }

    // ---------------- 字符串拼接 ----------------

    private static boolean isStringConcat(BoundExpression node) {
        return node instanceof BoundBinaryExpression b &&
               b.op().kind() == BoundBinaryOperatorKind.Addition &&
               b.type() == TypeSymbol.String;
    }

    /**
     * 先把整棵拼接树摊平成一个列表，再合并相邻的常量，最后一次拼完。
     * 例如 a + "x" + "y" 的树是 (a + "x") + "y"，常量折叠看不到 "x" 和 "y" 相邻，摊平后才看得到。
     */
    private void emitStringConcatExpression(CodeBuilder code, BoundBinaryExpression node) {
        var flattened = new ArrayList<BoundExpression>();
        flatten(node, flattened);
        var nodes = foldConstants(node, flattened);

        if (nodes.isEmpty()) {
            code.emitString("");
        } else if (nodes.size() == 1) {
            emitExpression(code, nodes.get(0));
        } else if (nodes.size() == 2) {
            emitExpression(code, nodes.get(0));
            emitExpression(code, nodes.get(1));
            code.emitInvoke(Op.Invokevirtual, "java/lang/String", "concat", "(Ljava/lang/String;)Ljava/lang/String;", 2);
        } else {
            var builder = "java/lang/StringBuilder";
            code.emitNew(builder);
            code.emit(Op.Dup);
            code.emitInvoke(Op.Invokespecial, builder, "<init>", "()V", 1);
            for (var n : nodes) {
                emitExpression(code, n);
                code.emitInvoke(Op.Invokevirtual, builder, "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", 2);
            }
            code.emitInvoke(Op.Invokevirtual, builder, "toString", "()Ljava/lang/String;", 1);
        }
    }

    /** (a + b) + (c + d) 变成 [a, b, c, d] */
    private static void flatten(BoundExpression node, List<BoundExpression> result) {
        if (isStringConcat(node)) {
            var binary = (BoundBinaryExpression) node;
            flatten(binary.left(), result);
            flatten(binary.right(), result);
        } else {
            result.add(node);
        }
    }

    /** [a, "foo", "bar", b, ""] 变成 [a, "foobar", b] */
    private static List<BoundExpression> foldConstants(BoundExpression parent, List<BoundExpression> nodes) {
        var result = new ArrayList<BoundExpression>();
        var pending = new StringBuilder();

        for (var node : nodes) {
            if (node.constantValue() != null) {
                pending.append((String) node.constantValue().value());
                continue;
            }

            if (pending.length() > 0) {
                result.add(new BoundLiteralExpression(parent.syntax(), pending.toString()));
                pending.setLength(0);
            }
            result.add(node);
        }

        if (pending.length() > 0)
            result.add(new BoundLiteralExpression(parent.syntax(), pending.toString()));

        return result;
    }

    // ---------------- 调用和转换 ----------------

    private void emitCallExpression(CodeBuilder code, BoundCallExpression node) {
        var function = node.function();

        for (var argument : node.arguments())
            emitExpression(code, argument);

        // 内置函数在 MinskRuntime 里有同名的方法
        var isBuiltin = BuiltinFunctions.getAll().contains(function);
        code.emitInvoke(Op.Invokestatic, isBuiltin ? RUNTIME : PROGRAM, function.name(), descriptor(function), function.parameters().size());
    }

    private void emitConversionExpression(CodeBuilder code, BoundConversionExpression node) {
        var from = node.expression().type();
        var to = node.type();

        emitExpression(code, node.expression());

        emitBox(code, from);

        if (to == TypeSymbol.Any)
            return;
        else if (to == TypeSymbol.Bool)
            code.emitInvoke(Op.Invokestatic, RUNTIME, "toBool", "(Ljava/lang/Object;)Z", 1);
        else if (to == TypeSymbol.Int)
            code.emitInvoke(Op.Invokestatic, RUNTIME, "toInt", "(Ljava/lang/Object;)I", 1);
        else if (to == TypeSymbol.String)
            code.emitInvoke(Op.Invokestatic, RUNTIME, "toString", "(Ljava/lang/Object;)Ljava/lang/String;", 1);
        else
            throw new IllegalStateException("Unexpected conversion from " + from + " to " + to);
    }

    /** 把栈顶的基本类型装箱成对象；已经是对象的不用处理 */
    private static void emitBox(CodeBuilder code, TypeSymbol type) {
        if (type == TypeSymbol.Bool)
            code.emitInvoke(Op.Invokestatic, "java/lang/Boolean", "valueOf", "(Z)Ljava/lang/Boolean;", 1);
        else if (type == TypeSymbol.Int)
            code.emitInvoke(Op.Invokestatic, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", 1);
    }
}
