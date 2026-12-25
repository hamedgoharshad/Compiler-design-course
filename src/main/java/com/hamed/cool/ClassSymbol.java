package com.hamed.cool;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A class with the members it declares itself; inherited members are found through {@link ClassTable}. */
public final class ClassSymbol {
    public record Method(String name, List<Parameter> parameters, String returnType) {
    }

    public record Parameter(String name, String type) {
    }

    public record Field(String name, String type) {
    }

    private final String name;
    private final String parent;
    private final Map<String, Field> fields = new LinkedHashMap<>();
    private final Map<String, Method> methods = new LinkedHashMap<>();

    ClassSymbol(String name, String parent) {
        this.name = name;
        this.parent = parent;
    }

    /** @return false when a field with this name is already declared here */
    boolean declare(Field field) {
        return fields.putIfAbsent(field.name(), field) == null;
    }

    /** @return false when a method with this name is already declared here */
    boolean declare(Method method) {
        return methods.putIfAbsent(method.name(), method) == null;
    }

    public String name() {
        return name;
    }

    /** Name of the superclass, or null for Object. */
    public String parent() {
        return parent;
    }

    public Map<String, Field> fields() {
        return Map.copyOf(fields);
    }

    public Map<String, Method> methods() {
        return Map.copyOf(methods);
    }

    @Override
    public String toString() {
        StringBuilder out = new StringBuilder("class " + name);
        if (parent != null) out.append(" inherits ").append(parent);
        fields.values().forEach(f -> out.append("\n  field  ").append(f.name()).append(" : ").append(f.type()));
        methods.values().forEach(m -> {
            out.append("\n  method ").append(m.name()).append('(');
            out.append(String.join(", ", m.parameters().stream().map(p -> p.name() + " : " + p.type()).toList()));
            out.append(") : ").append(m.returnType());
        });
        return out.toString();
    }
}
