package com.hamed.cool;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** All classes of a program, including the built-in ones, and the inheritance questions about them. */
public final class ClassTable {
    static final String OBJECT = "Object";
    static final String IO = "IO";
    static final String INT = "Int";
    static final String STRING = "String";
    static final String BOOL = "Bool";
    static final String SELF_TYPE = "SELF_TYPE";
    static final Set<String> BUILT_IN = Set.of(OBJECT, IO, INT, STRING, BOOL);
    static final Set<String> SEALED = Set.of(INT, STRING, BOOL, SELF_TYPE);

    private final Map<String, ClassSymbol> classes = new LinkedHashMap<>();

    ClassTable() {
        ClassSymbol object = new ClassSymbol(OBJECT, null);
        object.declare(method("abort", OBJECT));
        object.declare(method("type_name", STRING));
        object.declare(method("copy", SELF_TYPE));
        ClassSymbol io = new ClassSymbol(IO, OBJECT);
        io.declare(method("out_string", SELF_TYPE, STRING));
        io.declare(method("out_int", SELF_TYPE, INT));
        io.declare(method("in_string", STRING));
        io.declare(method("in_int", INT));
        ClassSymbol string = new ClassSymbol(STRING, OBJECT);
        string.declare(method("length", INT));
        string.declare(method("concat", STRING, STRING));
        string.declare(method("substr", STRING, INT, INT));
        for (ClassSymbol symbol : List.of(object, io, string,
                new ClassSymbol(INT, OBJECT), new ClassSymbol(BOOL, OBJECT))) {
            classes.put(symbol.name(), symbol);
        }
    }

    private static ClassSymbol.Method method(String name, String returnType, String... parameterTypes) {
        List<ClassSymbol.Parameter> parameters = new ArrayList<>();
        for (String type : parameterTypes) {
            parameters.add(new ClassSymbol.Parameter("arg" + parameters.size(), type));
        }
        return new ClassSymbol.Method(name, parameters, returnType);
    }

    /** @return false when the class already exists */
    boolean declare(ClassSymbol symbol) {
        return classes.putIfAbsent(symbol.name(), symbol) == null;
    }

    public Optional<ClassSymbol> find(String name) {
        return Optional.ofNullable(classes.get(name));
    }

    /** The classes the program itself defines, in source order. */
    public List<ClassSymbol> userClasses() {
        return classes.values().stream().filter(c -> !BUILT_IN.contains(c.name())).toList();
    }

    /** The class and its ancestors, nearest first. Stops at a missing parent or an inheritance cycle. */
    List<ClassSymbol> ancestry(String name) {
        List<ClassSymbol> chain = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        ClassSymbol current = classes.get(name);
        while (current != null && seen.add(current.name())) {
            chain.add(current);
            current = current.parent() == null ? null : classes.get(current.parent());
        }
        return chain;
    }

    boolean isInCycle(String name) {
        List<ClassSymbol> chain = ancestry(name);
        String last = chain.get(chain.size() - 1).parent();
        return last != null && chain.stream().anyMatch(c -> c.name().equals(last));
    }

    Optional<ClassSymbol.Method> findMethod(String className, String method) {
        return ancestry(className).stream()
                .map(c -> c.methods().get(method)).filter(m -> m != null).findFirst();
    }

    Optional<ClassSymbol.Field> findField(String className, String field) {
        return ancestry(className).stream()
                .map(c -> c.fields().get(field)).filter(f -> f != null).findFirst();
    }

    boolean isSubclass(String child, String parent) {
        return ancestry(child).stream().anyMatch(c -> c.name().equals(parent));
    }

    /** Closest class that both types inherit from. */
    String commonAncestor(String a, String b) {
        return ancestry(a).stream().map(ClassSymbol::name).filter(name -> isSubclass(b, name))
                .findFirst().orElse(OBJECT);
    }
}
