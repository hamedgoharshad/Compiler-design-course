package com.hamed.cool;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.util.List;

/** Front end for COOL: lexing, parsing, declarations and type checking. */
public final class CoolCompiler {

    /** @param classes null when the source has syntax errors */
    public record Result(ClassTable classes, List<Problem> problems) {
        public boolean isValid() {
            return problems.isEmpty();
        }
    }

    public Result analyze(String source) {
        return analyze(CharStreams.fromString(source));
    }

    public Result analyze(CharStream source) {
        Problems problems = new Problems();
        CoolLexer lexer = new CoolLexer(source);
        lexer.removeErrorListeners();
        lexer.addErrorListener(problems);
        CoolParser parser = new CoolParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(problems);

        CoolParser.ProgramContext program = parser.program();
        // The tree is incomplete after a syntax error, so the later passes would report noise.
        if (!problems.isEmpty()) return new Result(null, problems.sorted());

        ClassTable classes = new DeclarationPass(problems).run(program);
        new TypeChecker(classes, problems).visit(program);
        return new Result(classes, problems.sorted());
    }
}
