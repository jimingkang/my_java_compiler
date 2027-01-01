package mjavac.parser;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import mjavac.Log.SyntaxError;
import mjavac.Source;
import mjavac.parser.Tree.*;

/**
 * 语法分析：token → 语法树，递归下降；二元运算用一张优先级表。
 * 三层结构：classDecl（member） → statement → expression，和语法树的三类节点对应。
 */
public class Parser {
    private static final Map<String, Integer> PRECEDENCE = Map.ofEntries(
            Map.entry("||", 1), Map.entry("&&", 2), Map.entry("|", 3), Map.entry("^", 4), Map.entry("&", 5),
            Map.entry("==", 6), Map.entry("!=", 6),
            Map.entry("<", 7), Map.entry(">", 7), Map.entry("<=", 7), Map.entry(">=", 7), Map.entry("instanceof", 7),
            Map.entry("<<", 8), Map.entry(">>", 8), Map.entry(">>>", 8),
            Map.entry("+", 9), Map.entry("-", 9),
            Map.entry("*", 10), Map.entry("/", 10), Map.entry("%", 10));

    private static final Set<String> PRIMITIVES =
            Set.of("int", "long", "double", "float", "boolean", "char", "byte", "short");

    private static final Map<String, Integer> MODIFIERS = Map.of(
            "public", Modifier.PUBLIC, "private", Modifier.PRIVATE, "protected", Modifier.PROTECTED,
            "static", Modifier.STATIC, "final", Modifier.FINAL, "abstract", Modifier.ABSTRACT,
            "synchronized", Modifier.SYNCHRONIZED, "volatile", Modifier.VOLATILE);

    private final Source source;
    private final List<Token> tokens;
    private int p = 0;

    public Parser(Source source) {
        this.source = source;
        this.tokens = new Lexer(source).tokens();
    }

    // ---------------------------------------------------------------- 读 token

    private Token peek() { return tokens.get(p); }
    private Token peek(int n) { return tokens.get(Math.min(p + n, tokens.size() - 1)); }
    private Token next() { return p < tokens.size() - 1 ? tokens.get(p++) : tokens.get(p); }
    private boolean at(String s) { return peek().is(s); }
    private boolean isIdent(Token t) { return t.kind() == Token.Kind.IDENT; }

    private boolean accept(String s) {
        if (!at(s)) return false;
        next();
        return true;
    }

    private Token expect(String s) {
        if (!at(s)) throw new SyntaxError(expectedPos(), "'" + s + "' expected");
        return next();
    }

    /** 缺 ';' 之类的错误报在上一个 token 的末尾，和 javac 一样 */
    private int expectedPos() {
        if (p == 0) return peek().pos();
        Token last = tokens.get(p - 1);
        return last.pos() + last.text().length();
    }

    private String ident() {
        if (!isIdent(peek())) throw new SyntaxError(peek().pos(), "<identifier> expected");
        return next().text();
    }

    private SyntaxError unsupported(String what) {
        return new SyntaxError(peek().pos(), what + " not supported by mjavac");
    }

    // ---------------------------------------------------------------- 文件、类、成员

    public Unit parse() {
        if (at("package")) throw unsupported("packages are");
        List<Import> imports = new ArrayList<>();
        while (at("import")) {
            int pos = next().pos();
            if (at("static")) throw unsupported("static imports are");
            StringBuilder name = new StringBuilder(ident());
            boolean wildcard = false;
            while (accept(".")) {
                if (accept("*")) { wildcard = true; break; }
                name.append('.').append(ident());
            }
            expect(";");
            imports.add(new Import(pos, name.toString(), wildcard));
        }
        List<ClassDecl> classes = new ArrayList<>();
        while (peek().kind() != Token.Kind.EOF) {
            if (accept(";")) continue;
            classes.add(classDecl(modifiers()));
        }
        return new Unit(source, imports, classes);
    }

    private Modifiers modifiers() {
        int pos = peek().pos(), flags = 0;
        boolean override = false;
        while (true) {
            if (at("@")) {
                next();
                if (!ident().equals("Override")) throw new SyntaxError(pos, "annotations other than @Override are not supported by mjavac");
                override = true;
                continue;
            }
            Integer flag = peek().kind() == Token.Kind.KEYWORD ? MODIFIERS.get(peek().text()) : null;
            if (flag == null) return new Modifiers(pos, flags, override);
            if ((flags & flag) != 0) throw new SyntaxError(peek().pos(), "repeated modifier");
            flags |= flag;
            next();
        }
    }

    private ClassDecl classDecl(Modifiers mods) {
        int pos = peek().pos();
        boolean isInterface = accept("interface");
        if (!isInterface) {
            if (at("enum")) throw unsupported("enums are");
            if (!at("class")) throw new SyntaxError(pos, "class or interface expected");
            next();
        }
        String name = ident();
        rejectGenerics();
        TypeName superclass = null;
        List<TypeName> interfaces = new ArrayList<>();
        if (accept("extends")) {
            if (isInterface) interfaces = typeList();
            else superclass = typeName(false);
        }
        if (!isInterface && accept("implements")) interfaces = typeList();
        if (isInterface) mods = new Modifiers(mods.pos(), mods.flags() | Modifier.INTERFACE | Modifier.ABSTRACT, mods.override());

        List<Member> members = new ArrayList<>();
        expect("{");
        while (!at("}")) {
            if (peek().kind() == Token.Kind.EOF) throw new SyntaxError(peek().pos(), "reached end of file while parsing");
            if (!accept(";")) member(name, isInterface, members);
        }
        next();
        return new ClassDecl(pos, mods, name, superclass, interfaces, members);
    }

    private List<TypeName> typeList() {
        List<TypeName> list = new ArrayList<>();
        do list.add(typeName(false)); while (accept(","));
        return list;
    }

    /** 成员只看开头分不出来：int x; 和 int x() {...} 要读到名字后面的 "(" 才知道是方法 */
    private void member(String className, boolean inInterface, List<Member> out) {
        if (at("static") && peek(1).is("{")) {
            int pos = next().pos();
            out.add(new InitBlock(pos, true, block()));
            return;
        }
        if (at("{")) {
            out.add(new InitBlock(peek().pos(), false, block()));
            return;
        }
        if (at("default")) throw unsupported("default methods are");
        Modifiers mods = modifiers();
        if (at("class") || at("interface") || at("enum")) throw unsupported("nested classes are");
        rejectGenerics();

        int pos = peek().pos();
        if (isIdent(peek()) && peek(1).is("(")) {
            if (!next().text().equals(className)) throw new SyntaxError(pos, "invalid method declaration; return type required");
            if (inInterface) throw new SyntaxError(pos, "interfaces cannot have constructors");
            List<Param> params = params();
            List<TypeName> thrown = accept("throws") ? typeList() : List.of();
            out.add(new MethodDecl(pos, mods, null, "<init>", params, thrown, block()));
            return;
        }

        TypeName type = at("void") ? new TypeName(next().pos(), "void", 0) : typeName(true);
        pos = peek().pos();
        String name = ident();
        if (at("(")) {
            List<Param> params = params();
            List<TypeName> thrown = accept("throws") ? typeList() : List.of();
            Block body = null;
            if (at("{")) body = block();
            else expect(";");
            out.add(new MethodDecl(pos, mods, type, name, params, thrown, body));
            return;
        }
        while (true) {
            TypeName t = withTrailingDims(type);
            Expr init = accept("=") ? variableInit() : null;
            out.add(new FieldDecl(pos, mods, t, name, init));
            if (!accept(",")) break;
            pos = peek().pos();
            name = ident();
        }
        expect(";");
    }

    private List<Param> params() {
        List<Param> list = new ArrayList<>();
        expect("(");
        if (!at(")")) {
            do {
                boolean isFinal = accept("final");
                TypeName type = typeName(true);
                if (at("...")) throw unsupported("varargs declarations are");
                int pos = peek().pos();
                String name = ident();
                list.add(new Param(pos, isFinal, withTrailingDims(type), name));
            } while (accept(","));
        }
        expect(")");
        return list;
    }

    // ---------------------------------------------------------------- 类型

    private TypeName typeName(boolean arrayAllowed) {
        int pos = peek().pos();
        String name;
        if (peek().kind() == Token.Kind.KEYWORD && PRIMITIVES.contains(peek().text())) name = next().text();
        else name = qualifiedName();
        rejectGenerics();
        TypeName t = new TypeName(pos, name, 0);
        return arrayAllowed ? withTrailingDims(t) : t;
    }

    private String qualifiedName() {
        StringBuilder name = new StringBuilder(ident());
        while (at(".") && isIdent(peek(1))) {
            next();
            name.append('.').append(next().text());
        }
        return name.toString();
    }

    private TypeName withTrailingDims(TypeName t) {
        int dims = t.dims();
        while (at("[") && peek(1).is("]")) { next(); next(); dims++; }
        return new TypeName(t.pos(), t.name(), dims);
    }

    private void rejectGenerics() {
        if (at("<")) throw unsupported("generics are");
    }

    /** 从第 i 个 token 起如果是一个类型，返回它后面那个 token 的位置，否则返回 -1。只向前看，不移动。 */
    private int skipType(int i) {
        if (peek(i).kind() == Token.Kind.KEYWORD && PRIMITIVES.contains(peek(i).text())) {
            i++;
        } else if (isIdent(peek(i))) {
            i++;
            while (peek(i).is(".") && isIdent(peek(i + 1))) i += 2;
        } else {
            return -1;
        }
        while (peek(i).is("[") && peek(i + 1).is("]")) i += 2;
        return i;
    }

    /** 声明和表达式都能以名字开头。"类型 名字" 连着出现就是声明：Dog d / a.b.C[] x；d.run() 不是。 */
    private boolean atLocalVar() {
        if (at("final")) return true;
        if (isIdent(peek()) && peek(1).is("<") && isIdent(peek(2)) && (peek(3).is(">") || peek(3).is(","))
                && (isIdent(peek(4)) || peek(3).is(","))) {
            next();
            rejectGenerics();
        }
        int i = skipType(0);
        return i > 0 && isIdent(peek(i));
    }

    // ---------------------------------------------------------------- 语句

    private Block block() {
        int pos = expect("{").pos();
        List<Stmt> stmts = new ArrayList<>();
        while (!at("}")) blockStatement(stmts);
        return new Block(pos, stmts, next().pos());
    }

    /** int a = 1, b = 2; 会产生两条 LocalVar，所以结果追加到列表里 */
    private void blockStatement(List<Stmt> out) {
        if (peek().kind() == Token.Kind.EOF) throw new SyntaxError(peek().pos(), "reached end of file while parsing");
        if (at("class") || at("interface") || at("abstract")) throw unsupported("local classes are");
        if (atLocalVar()) {
            localVars(out);
            expect(";");
        } else {
            out.add(statement());
        }
    }

    private void localVars(List<Stmt> out) {
        boolean isFinal = accept("final");
        TypeName type = typeName(true);
        do {
            int pos = peek().pos();
            String name = ident();
            TypeName t = withTrailingDims(type);
            Expr init = accept("=") ? variableInit() : null;
            out.add(new LocalVar(pos, isFinal, t, name, init));
        } while (accept(","));
    }

    private Expr variableInit() { return at("{") ? arrayInit(null) : expression(); }

    private ArrayInit arrayInit(TypeName type) {
        int pos = expect("{").pos();
        List<Expr> elements = new ArrayList<>();
        while (!at("}")) {
            elements.add(variableInit());
            if (!accept(",")) break;
        }
        expect("}");
        return new ArrayInit(pos, type, elements);
    }

    private Expr parenthesized() {
        expect("(");
        Expr e = expression();
        expect(")");
        return e;
    }

    private Stmt statement() {
        Token t = peek();
        int pos = t.pos();
        if (t.kind() != Token.Kind.KEYWORD && t.kind() != Token.Kind.OP) return expressionStatement();
        switch (t.text()) {
            case "{": return block();
            case ";": next(); return new Block(pos, List.of(), pos);
            case "if": {
                next();
                Expr cond = parenthesized();
                Stmt then = statement();
                return new If(pos, cond, then, accept("else") ? statement() : null);
            }
            case "while": {
                next();
                Expr cond = parenthesized();
                return new While(pos, cond, statement());
            }
            case "do": {
                next();
                Stmt body = statement();
                expect("while");
                Expr cond = parenthesized();
                expect(";");
                return new DoWhile(pos, body, cond);
            }
            case "for": return forStatement();
            case "return": {
                next();
                Expr value = at(";") ? null : expression();
                expect(";");
                return new Return(pos, value);
            }
            case "throw": {
                next();
                Expr value = expression();
                expect(";");
                return new Throw(pos, value);
            }
            case "break": next(); noLabel(); expect(";"); return new Break(pos);
            case "continue": next(); noLabel(); expect(";"); return new Continue(pos);
            case "switch": return switchStatement();
            case "try": return tryStatement();
            case "synchronized": {
                next();
                Expr lock = parenthesized();
                return new Synchronized(pos, lock, block());
            }
            case "assert": throw unsupported("assert is");
            case "else": throw new SyntaxError(pos, "illegal start of expression: 'else' without 'if'");
            case "this": case "super":
                if (peek(1).is("(")) {
                    next();
                    List<Expr> args = args();
                    expect(";");
                    return new CtorCall(pos, t.text().equals("super"), args);
                }
                return expressionStatement();
            default: return expressionStatement();
        }
    }

    private void noLabel() {
        if (isIdent(peek())) throw unsupported("labels are");
    }

    private Stmt expressionStatement() {
        int pos = peek().pos();
        if (isIdent(peek()) && peek(1).is(":")) throw unsupported("labels are");
        Expr e = statementExpression();
        expect(";");
        return new ExprStmt(pos, e);
    }

    /** a + b; 不是合法的语句：只有赋值、自增、调用和 new 可以单独成句 */
    private Expr statementExpression() {
        Expr e = expression();
        if (e instanceof Assign || e instanceof CompoundAssign || e instanceof IncDec || e instanceof Call || e instanceof New) return e;
        throw new SyntaxError(e.pos(), "not a statement");
    }

    private Stmt forStatement() {
        int pos = next().pos();
        expect("(");
        List<Stmt> init = new ArrayList<>();
        if (atLocalVar()) {
            int i = skipType(at("final") ? 1 : 0);
            if (i > 0 && peek(i + 1).is(":")) {
                boolean isFinal = accept("final");
                TypeName type = typeName(true);
                int varPos = peek().pos();
                LocalVar var = new LocalVar(varPos, isFinal, type, ident(), null);
                expect(":");
                Expr array = expression();
                expect(")");
                return new ForEach(pos, var, array, statement());
            }
            localVars(init);
        } else if (!at(";")) {
            for (Expr e : expressionList()) init.add(new ExprStmt(e.pos(), e));
        }
        expect(";");
        Expr cond = at(";") ? null : expression();
        expect(";");
        List<Expr> step = at(")") ? List.of() : expressionList();
        expect(")");
        return new For(pos, init, cond, step, statement());
    }

    private List<Expr> expressionList() {
        List<Expr> list = new ArrayList<>();
        do list.add(statementExpression()); while (accept(","));
        return list;
    }

    private Stmt switchStatement() {
        int pos = next().pos();
        Expr selector = parenthesized();
        expect("{");
        List<Case> cases = new ArrayList<>();
        while (!accept("}")) {
            int casePos = peek().pos();
            Expr label = null;
            if (!accept("default")) {
                if (!at("case")) throw new SyntaxError(casePos, "case, default, or '}' expected");
                next();
                label = conditional();
                if (at(",")) throw unsupported("multiple case labels are");
            }
            if (at("->")) throw unsupported("arrow cases are");
            expect(":");
            List<Stmt> stmts = new ArrayList<>();
            while (!at("case") && !at("default") && !at("}")) blockStatement(stmts);
            cases.add(new Case(casePos, label, stmts));
        }
        return new Switch(pos, selector, cases);
    }

    private Stmt tryStatement() {
        int pos = next().pos();
        if (at("(")) throw unsupported("try-with-resources is");
        Block body = block();
        List<Catch> catches = new ArrayList<>();
        while (at("catch")) {
            int catchPos = next().pos();
            expect("(");
            boolean isFinal = accept("final");
            TypeName type = typeName(false);
            if (at("|")) throw unsupported("multi-catch is");
            int paramPos = peek().pos();
            String name = ident();
            expect(")");
            catches.add(new Catch(catchPos, new Param(paramPos, isFinal, type, name), block()));
        }
        Block finallyBody = accept("finally") ? block() : null;
        if (catches.isEmpty() && finallyBody == null)
            throw new SyntaxError(pos, "'try' without 'catch', 'finally' or resource declarations");
        return new Try(pos, body, catches, finallyBody);
    }

    // ---------------------------------------------------------------- 表达式

    /** 赋值，右结合：a = b = c 是 a = (b = c) */
    private Expr expression() {
        Expr left = conditional();
        Token t = peek();
        if (t.kind() != Token.Kind.OP) return left;
        if (t.is("->") || t.is("::")) throw unsupported("lambdas are");
        if (t.is("=")) {
            next();
            return new Assign(t.pos(), left, expression());
        }
        String s = t.text();
        if (s.endsWith("=") && PRECEDENCE.containsKey(s.substring(0, s.length() - 1))) {
            next();
            return new CompoundAssign(t.pos(), s.substring(0, s.length() - 1), left, expression());
        }
        return left;
    }

    private Expr conditional() {
        Expr cond = binary(0);
        if (!at("?")) return cond;
        int pos = next().pos();
        Expr then = expression();
        expect(":");
        return new Conditional(pos, cond, then, conditional());
    }

    /** 优先级爬升：只收下优先级比 parent 高的运算符，所以同级左结合 */
    private Expr binary(int parent) {
        Expr left = unary();
        while (true) {
            Token op = peek();
            int prec = op.kind() == Token.Kind.OP || op.is("instanceof") ? PRECEDENCE.getOrDefault(op.text(), 0) : 0;
            if (prec <= parent) return left;
            next();
            if (op.is("instanceof")) {
                TypeName type = typeName(true);
                if (isIdent(peek())) throw unsupported("instanceof patterns are");
                left = new InstanceOf(op.pos(), left, type);
            } else {
                left = new Binary(op.pos(), op.text(), left, binary(prec));
            }
        }
    }

    private static boolean isMin(Token t) {
        return Integer.valueOf(Integer.MIN_VALUE).equals(t.value()) && t.text().startsWith("2")
                || Long.valueOf(Long.MIN_VALUE).equals(t.value()) && t.text().startsWith("9");
    }

    private Expr unary() {
        Token t = peek();
        if (t.is("-") && isMin(peek(1))) {          // -2147483648：数字本身超出 int，加上负号才合法
            next();
            return new Literal(t.pos(), next().value());
        }
        if (t.is("!") || t.is("-") || t.is("+") || t.is("~")) {
            next();
            return new Unary(t.pos(), t.text(), unary());
        }
        if (t.is("++") || t.is("--")) {
            next();
            return new IncDec(t.pos(), t.text(), true, unary());
        }
        if (t.is("(") && atCast()) {
            next();
            TypeName type = typeName(true);
            expect(")");
            return new Cast(t.pos(), type, unary());
        }
        Expr e = postfix(primary());
        while (at("++") || at("--")) {
            Token op = next();
            e = new IncDec(op.pos(), op.text(), false, e);
        }
        return e;
    }

    /** (Dog) x 是转换，(a) + b 是括号。规则：括号里是类型，且后面跟着的东西能开始一个操作数。 */
    private boolean atCast() {
        int i = skipType(1);
        if (i < 0 || !peek(i).is(")")) return false;
        if (PRIMITIVES.contains(peek(1).text()) || peek(i - 1).is("]")) return true;
        Token after = peek(i + 1);
        return switch (after.kind()) {
            case IDENT, LITERAL -> true;
            case KEYWORD -> Set.of("this", "super", "new", "true", "false", "null").contains(after.text());
            case OP -> after.is("(") || after.is("!") || after.is("~");
            case EOF -> false;
        };
    }

    private Expr primary() {
        Token t = next();
        int pos = t.pos();
        switch (t.kind()) {
            case LITERAL:
                if (isMin(t)) throw new SyntaxError(pos, "integer number too large");
                return new Literal(pos, t.value());
            case IDENT:
                if (at("->")) throw unsupported("lambdas are");
                if (at("(")) return new Call(pos, null, t.text(), args());
                return new Ident(pos, t.text());
            case KEYWORD:
                switch (t.text()) {
                    case "true": return new Literal(pos, true);
                    case "false": return new Literal(pos, false);
                    case "null": return new Literal(pos, null);
                    case "this": return new This(pos);
                    case "super":
                        if (!at(".")) throw new SyntaxError(expectedPos(), "'.' expected");
                        return new Super(pos);
                    case "new": return creator(pos);
                    default: break;
                }
                break;
            case OP:
                if (t.is("(")) {
                    Expr e = expression();
                    expect(")");
                    return e;
                }
                break;
            case EOF:
                throw new SyntaxError(pos, "reached end of file while parsing");
        }
        throw new SyntaxError(pos, "illegal start of expression");
    }

    private Expr creator(int pos) {
        TypeName type = typeName(false);
        if (at("(")) {
            List<Expr> args = args();
            if (at("{")) throw unsupported("anonymous classes are");
            return new New(pos, type, args);
        }
        if (at("[") && peek(1).is("]")) return arrayInit(withTrailingDims(type));
        List<Expr> dims = new ArrayList<>();
        int total = 0;
        if (!at("[")) throw new SyntaxError(expectedPos(), "'(' or '[' expected");
        while (at("[") && !peek(1).is("]")) {
            next();
            dims.add(expression());
            expect("]");
            total++;
        }
        while (at("[") && peek(1).is("]")) { next(); next(); total++; }
        return new NewArray(pos, new TypeName(type.pos(), type.name(), total), dims);
    }

    private Expr postfix(Expr e) {
        while (true) {
            Token t = peek();
            if (t.is(".")) {
                next();
                if (at("class")) throw unsupported("class literals are");
                String name = ident();
                e = at("(") ? new Call(t.pos(), e, name, args()) : new Select(t.pos(), e, name);
            } else if (t.is("[") && !(e instanceof NewArray)) {
                next();
                Expr index = expression();
                expect("]");
                e = new Index(t.pos(), e, index);
            } else if (t.is("::")) {
                throw unsupported("method references are");
            } else {
                return e;
            }
        }
    }

    private List<Expr> args() {
        List<Expr> list = new ArrayList<>();
        expect("(");
        if (!at(")")) do list.add(expression()); while (accept(","));
        expect(")");
        return list;
    }
}
