package com.hamed.cool;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import java.util.ArrayList;
import java.util.List;

/** Collects problems from the lexer, the parser and the semantic passes. */
final class Problems extends BaseErrorListener {
    private final List<Problem> problems = new ArrayList<>();

    void add(Problem.Kind kind, Token at, String message) {
        problems.add(new Problem(kind, at.getLine(), at.getCharPositionInLine(), message));
    }

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object symbol, int line, int column,
                            String message, RecognitionException e) {
        problems.add(new Problem(Problem.Kind.SYNTAX, line, column, message));
    }

    boolean isEmpty() {
        return problems.isEmpty();
    }

    List<Problem> sorted() {
        return problems.stream().sorted().toList();
    }
}
