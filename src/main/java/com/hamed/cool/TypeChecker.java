package com.hamed.cool;

import com.hamed.cool.CoolParser.BindingContext;
import com.hamed.cool.CoolParser.BranchContext;
import com.hamed.cool.CoolParser.ExprContext;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.hamed.cool.ClassTable.BOOL;
import static com.hamed.cool.ClassTable.INT;
import static com.hamed.cool.ClassTable.OBJECT;
import static com.hamed.cool.ClassTable.SELF_TYPE;
import static com.hamed.cool.ClassTable.STRING;

/**
 * Second pass: resolves names and infers the static type of every expression.
 *
 * <p>Each visit method returns the type of the expression. {@link #UNKNOWN} marks one that
 * already produced an error; it fits everywhere, so a single mistake is reported once.
 */
final class TypeChecker extends CoolBaseVisitor<String> {
    private static final String UNKNOWN = "<unknown>";
    private static final Set<String> BASIC = Set.of(INT, STRING, BOOL);

    private final ClassTable table;
    private final Problems problems;
    private final Deque<Map<String, String>> scopes = new ArrayDeque<>();
    private String currentClass;

    TypeChecker(ClassTable table, Problems problems) {
        this.table = table;
        this.problems = problems;
    }

    @Override
    public String visitClassDefinition(CoolParser.ClassDefinitionContext ctx) {
        currentClass = ctx.name.getText();
        return visitChildren(ctx);
    }

    @Override
    public String visitField(CoolParser.FieldContext ctx) {
        if (ctx.expr() != null) {
            requireConforms(visit(ctx.expr()), typeOf(ctx.type), ctx.expr());
        }
        return null;
    }

    @Override
    public String visitMethod(CoolParser.MethodContext ctx) {
        Map<String, String> parameters = new HashMap<>();
        ctx.formal().forEach(formal -> parameters.put(formal.name.getText(), typeOf(formal.type)));
        scopes.push(parameters);
        requireConforms(visit(ctx.expr()), typeOf(ctx.type), ctx.expr());
        scopes.pop();
        return null;
    }

    @Override
    public String visitVariable(CoolParser.VariableContext ctx) {
        return lookup(ctx.name);
    }

    @Override
    public String visitAssignment(CoolParser.AssignmentContext ctx) {
        String value = visit(ctx.expr());
        if (ctx.name.getText().equals("self")) {
            problems.add(Problem.Kind.BAD_SELF, ctx.name, "cannot assign to self");
            return value;
        }
        requireConforms(value, lookup(ctx.name), ctx.expr());
        return value;
    }

    @Override
    public String visitLet(CoolParser.LetContext ctx) {
        int opened = 0;
        for (BindingContext binding : ctx.binding()) {
            String type = declaredType(binding.type, true);
            // The initializer cannot see the variable it initializes.
            if (binding.expr() != null) requireConforms(visit(binding.expr()), type, binding.expr());
            pushVariable(binding.name, type);
            opened++;
        }
        String result = visit(ctx.expr());
        while (opened-- > 0) scopes.pop();
        return result;
    }

    @Override
    public String visitTypeCase(CoolParser.TypeCaseContext ctx) {
        visit(ctx.subject);
        String result = null;
        Set<String> seen = new HashSet<>();
        for (BranchContext branch : ctx.branch()) {
            String type = declaredType(branch.type, false);
            if (!seen.add(branch.type.getText())) {
                problems.add(Problem.Kind.DUPLICATE_NAME, branch.type,
                        "case has two branches for " + branch.type.getText());
            }
            pushVariable(branch.name, type);
            String branchType = visit(branch.expr());
            scopes.pop();
            result = result == null ? branchType : join(result, branchType);
        }
        return result;
    }

    @Override
    public String visitConditional(CoolParser.ConditionalContext ctx) {
        requireExactly(BOOL, ctx.condition);
        return join(visit(ctx.whenTrue), visit(ctx.whenFalse));
    }

    @Override
    public String visitLoop(CoolParser.LoopContext ctx) {
        requireExactly(BOOL, ctx.condition);
        visit(ctx.body);
        return OBJECT;
    }

    @Override
    public String visitBlock(CoolParser.BlockContext ctx) {
        String last = UNKNOWN;
        for (ExprContext expr : ctx.expr()) last = visit(expr);
        return last;
    }

    @Override
    public String visitDispatch(CoolParser.DispatchContext ctx) {
        String receiver = visit(ctx.expr(0));
        String lookupType = receiver;
        if (ctx.staticType != null) {
            lookupType = declaredType(ctx.staticType, false);
            requireConforms(receiver, lookupType, ctx.expr(0));
        }
        return call(receiver, lookupType, ctx.name, ctx.args);
    }

    @Override
    public String visitSelfDispatch(CoolParser.SelfDispatchContext ctx) {
        return call(SELF_TYPE, SELF_TYPE, ctx.name, ctx.args);
    }

    private String call(String receiver, String lookupType, Token name, List<ExprContext> arguments) {
        List<String> argumentTypes = arguments.stream().map(this::visit).toList();
        if (lookupType.equals(UNKNOWN)) return UNKNOWN;
        ClassSymbol.Method method = table.findMethod(concrete(lookupType), name.getText()).orElse(null);
        if (method == null) {
            problems.add(Problem.Kind.METHOD_NOT_FOUND, name,
                    "cannot find method " + name.getText() + " in class " + concrete(lookupType));
            return UNKNOWN;
        }
        if (argumentTypes.size() != method.parameters().size()) {
            problems.add(Problem.Kind.WRONG_ARGUMENTS, name, "method " + name.getText() + " takes "
                    + method.parameters().size() + " argument(s) but got " + argumentTypes.size());
        } else {
            for (int i = 0; i < argumentTypes.size(); i++) {
                requireConforms(argumentTypes.get(i), known(method.parameters().get(i).type()), arguments.get(i));
            }
        }
        return method.returnType().equals(SELF_TYPE) ? receiver : known(method.returnType());
    }

    @Override
    public String visitInstantiation(CoolParser.InstantiationContext ctx) {
        return declaredType(ctx.type, true);
    }

    @Override
    public String visitParentheses(CoolParser.ParenthesesContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public String visitNegation(CoolParser.NegationContext ctx) {
        requireExactly(INT, ctx.expr());
        return INT;
    }

    @Override
    public String visitVoidTest(CoolParser.VoidTestContext ctx) {
        visit(ctx.expr());
        return BOOL;
    }

    @Override
    public String visitNot(CoolParser.NotContext ctx) {
        requireExactly(BOOL, ctx.expr());
        return BOOL;
    }

    @Override
    public String visitArithmetic(CoolParser.ArithmeticContext ctx) {
        requireExactly(INT, ctx.left);
        requireExactly(INT, ctx.right);
        return INT;
    }

    @Override
    public String visitComparison(CoolParser.ComparisonContext ctx) {
        if (!ctx.op.getText().equals("=")) {
            requireExactly(INT, ctx.left);
            requireExactly(INT, ctx.right);
            return BOOL;
        }
        String left = visit(ctx.left);
        String right = visit(ctx.right);
        boolean basic = BASIC.contains(left) || BASIC.contains(right);
        if (basic && !left.equals(right) && !left.equals(UNKNOWN) && !right.equals(UNKNOWN)) {
            problems.add(Problem.Kind.TYPE_MISMATCH, ctx.op, "cannot compare " + left + " with " + right);
        }
        return BOOL;
    }

    @Override
    public String visitInteger(CoolParser.IntegerContext ctx) {
        return INT;
    }

    @Override
    public String visitString(CoolParser.StringContext ctx) {
        return STRING;
    }

    @Override
    public String visitBool(CoolParser.BoolContext ctx) {
        return BOOL;
    }

    private String lookup(Token name) {
        String text = name.getText();
        if (text.equals("self")) return SELF_TYPE;
        for (Map<String, String> scope : scopes) {
            if (scope.containsKey(text)) return scope.get(text);
        }
        return table.findField(currentClass, text)
                .map(field -> known(field.type()))
                .orElseGet(() -> {
                    problems.add(Problem.Kind.VARIABLE_NOT_FOUND, name, "cannot find variable " + text);
                    return UNKNOWN;
                });
    }

    private void pushVariable(Token name, String type) {
        if (name.getText().equals("self")) {
            problems.add(Problem.Kind.BAD_SELF, name, "self cannot be the name of a variable");
        }
        scopes.push(Map.of(name.getText(), type));
    }

    /** Type of a class member; a missing class was already reported by the declaration pass. */
    private String typeOf(Token type) {
        return known(type.getText());
    }

    private String known(String type) {
        return type.equals(SELF_TYPE) || table.find(type).isPresent() ? type : UNKNOWN;
    }

    /** Type named inside an expression; reports it when it does not exist. */
    private String declaredType(Token type, boolean selfTypeAllowed) {
        String name = type.getText();
        if (name.equals(SELF_TYPE) ? selfTypeAllowed : table.find(name).isPresent()) return name;
        problems.add(Problem.Kind.CLASS_NOT_FOUND, type, "cannot find class " + name);
        return UNKNOWN;
    }

    private String concrete(String type) {
        return type.equals(SELF_TYPE) ? currentClass : type;
    }

    private String join(String a, String b) {
        if (a.equals(UNKNOWN) || b.equals(UNKNOWN)) return UNKNOWN;
        return a.equals(b) ? a : table.commonAncestor(concrete(a), concrete(b));
    }

    private boolean conforms(String actual, String expected) {
        if (actual.equals(UNKNOWN) || expected.equals(UNKNOWN) || actual.equals(expected)) return true;
        return !expected.equals(SELF_TYPE) && table.isSubclass(concrete(actual), expected);
    }

    private void requireConforms(String actual, String expected, ParserRuleContext at) {
        if (!conforms(actual, expected)) {
            problems.add(Problem.Kind.TYPE_MISMATCH, at.getStart(), "expected " + expected + " but found " + actual);
        }
    }

    private void requireExactly(String expected, ExprContext expr) {
        String actual = visit(expr);
        if (!actual.equals(expected) && !actual.equals(UNKNOWN)) {
            problems.add(Problem.Kind.TYPE_MISMATCH, expr.getStart(), "expected " + expected + " but found " + actual);
        }
    }
}
