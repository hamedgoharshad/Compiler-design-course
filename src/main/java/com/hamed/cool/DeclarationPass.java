package com.hamed.cool;

import com.hamed.cool.CoolParser.ClassDefinitionContext;
import com.hamed.cool.CoolParser.FieldContext;
import com.hamed.cool.CoolParser.FormalContext;
import com.hamed.cool.CoolParser.MethodContext;
import org.antlr.v4.runtime.Token;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * First pass: records every class and member, then checks inheritance and overriding.
 * Bodies are left to {@link TypeChecker}, so classes can be used before they are defined.
 */
final class DeclarationPass {
    private final ClassTable table = new ClassTable();
    private final Problems problems;

    DeclarationPass(Problems problems) {
        this.problems = problems;
    }

    ClassTable run(CoolParser.ProgramContext program) {
        Map<ClassDefinitionContext, ClassSymbol> declared = new IdentityHashMap<>();
        for (ClassDefinitionContext definition : program.classDefinition()) {
            String name = definition.name.getText();
            ClassSymbol symbol = new ClassSymbol(name,
                    definition.parent == null ? ClassTable.OBJECT : definition.parent.getText());
            if (name.equals(ClassTable.SELF_TYPE) || !table.declare(symbol)) {
                problems.add(Problem.Kind.CLASS_REDEFINED, definition.name,
                        "class " + name + " has been defined already");
                continue;
            }
            declared.put(definition, symbol);
            declareMembers(definition, symbol);
        }
        for (ClassDefinitionContext definition : program.classDefinition()) {
            if (declared.containsKey(definition)) {
                checkParent(definition);
                checkMembers(definition, declared.get(definition));
            }
        }
        checkEntryPoint(program.getStart());
        return table;
    }

    private void declareMembers(ClassDefinitionContext definition, ClassSymbol symbol) {
        for (var feature : definition.feature()) {
            if (feature instanceof FieldContext field) {
                String name = field.name.getText();
                if (name.equals("self")) {
                    problems.add(Problem.Kind.BAD_SELF, field.name, "self cannot be the name of a field");
                } else if (!symbol.declare(new ClassSymbol.Field(name, field.type.getText()))) {
                    problems.add(Problem.Kind.FIELD_REDEFINED, field.name,
                            "field " + name + " has been defined already");
                }
            } else if (feature instanceof MethodContext method) {
                String name = method.name.getText();
                if (!symbol.declare(new ClassSymbol.Method(name, parameters(method), method.type.getText()))) {
                    problems.add(Problem.Kind.METHOD_REDEFINED, method.name,
                            "method " + name + " has been defined already");
                }
            }
        }
    }

    private List<ClassSymbol.Parameter> parameters(MethodContext method) {
        List<ClassSymbol.Parameter> parameters = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (FormalContext formal : method.formal()) {
            String name = formal.name.getText();
            if (name.equals("self")) {
                problems.add(Problem.Kind.BAD_SELF, formal.name, "self cannot be the name of a parameter");
            } else if (!names.add(name)) {
                problems.add(Problem.Kind.DUPLICATE_NAME, formal.name, "parameter " + name + " is declared twice");
            }
            parameters.add(new ClassSymbol.Parameter(name, formal.type.getText()));
        }
        return parameters;
    }

    private void checkParent(ClassDefinitionContext definition) {
        if (definition.parent == null) return;
        String parent = definition.parent.getText();
        if (ClassTable.SEALED.contains(parent)) {
            problems.add(Problem.Kind.BAD_INHERITANCE, definition.parent, "cannot inherit from " + parent);
        } else if (table.find(parent).isEmpty()) {
            problems.add(Problem.Kind.CLASS_NOT_FOUND, definition.parent, "cannot find class " + parent);
        } else if (table.isInCycle(definition.name.getText())) {
            problems.add(Problem.Kind.BAD_INHERITANCE, definition.parent,
                    "class " + definition.name.getText() + " is part of an inheritance cycle");
        }
    }

    private void checkMembers(ClassDefinitionContext definition, ClassSymbol symbol) {
        boolean inheritsNormally = !table.isInCycle(symbol.name());
        for (var feature : definition.feature()) {
            if (feature instanceof FieldContext field) {
                checkType(field.type, true);
                if (inheritsNormally && table.findField(symbol.parent(), field.name.getText()).isPresent()) {
                    problems.add(Problem.Kind.FIELD_REDEFINED, field.name,
                            "field " + field.name.getText() + " is already defined in a parent class");
                }
            } else if (feature instanceof MethodContext method) {
                method.formal().forEach(formal -> checkType(formal.type, false));
                checkType(method.type, true);
                if (inheritsNormally) checkOverride(method, symbol);
            }
        }
    }

    private void checkOverride(MethodContext method, ClassSymbol symbol) {
        String name = method.name.getText();
        ClassSymbol.Method own = symbol.methods().get(name);
        table.findMethod(symbol.parent(), name).ifPresent(inherited -> {
            List<String> ownTypes = own.parameters().stream().map(ClassSymbol.Parameter::type).toList();
            List<String> inheritedTypes = inherited.parameters().stream().map(ClassSymbol.Parameter::type).toList();
            if (!ownTypes.equals(inheritedTypes) || !own.returnType().equals(inherited.returnType())) {
                problems.add(Problem.Kind.BAD_OVERRIDE, method.name,
                        "method " + name + " does not match the signature it overrides");
            }
        });
    }

    private void checkType(Token type, boolean selfTypeAllowed) {
        String name = type.getText();
        if (name.equals(ClassTable.SELF_TYPE) ? !selfTypeAllowed : table.find(name).isEmpty()) {
            problems.add(Problem.Kind.CLASS_NOT_FOUND, type, "cannot find class " + name);
        }
    }

    private void checkEntryPoint(Token start) {
        boolean valid = table.find("Main").isPresent()
                && table.findMethod("Main", "main").filter(m -> m.parameters().isEmpty()).isPresent();
        if (!valid) {
            problems.add(Problem.Kind.NO_ENTRY_POINT, start, "class Main needs a method main() without parameters");
        }
    }
}
