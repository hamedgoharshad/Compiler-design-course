package com.hamed.cool;

import org.antlr.v4.runtime.CharStreams;

import java.io.IOException;
import java.nio.file.Path;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    /** Exit codes: 0 valid program, 1 errors found, 2 wrong usage. */
    static int run(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: cool <file.cl>");
            return 2;
        }
        CoolCompiler.Result result;
        try {
            result = new CoolCompiler().analyze(CharStreams.fromPath(Path.of(args[0])));
        } catch (IOException e) {
            System.err.println("Cannot read " + args[0]);
            return 2;
        }
        if (!result.isValid()) {
            result.problems().forEach(System.err::println);
            return 1;
        }
        result.classes().userClasses().forEach(System.out::println);
        return 0;
    }
}
