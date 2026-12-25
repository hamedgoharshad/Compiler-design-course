package com.hamed.cool;

import com.hamed.cool.Problem.Kind;
import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CoolCompilerTest {
    private static final String MAIN = "class Main { main() : Object { 0 }; };\n";

    private final CoolCompiler compiler = new CoolCompiler();

    @Test
    public void exampleProgramsAreValid() throws IOException {
        for (String file : List.of("examples/shapes.cl", "examples/list.cl")) {
            assertEquals(file, List.of(), compiler.analyze(Files.readString(Path.of(file))).problems());
        }
    }

    @Test
    public void buildsTheSymbolTable() {
        var result = compiler.analyze("class A inherits IO { x : Int <- 1; f(a : Int, b : A) : Bool { true }; };" + MAIN);
        assertTrue(result.problems().toString(), result.isValid());
        assertEquals("""
                class A inherits IO
                  field  x : Int
                  method f(a : Int, b : A) : Bool""", result.classes().userClasses().get(0).toString());
    }

    @Test
    public void classesMayBeUsedBeforeTheirDefinition() {
        accepts("class A { b : B <- new B; }; class B inherits A { };");
    }

    @Test
    public void syntaxErrorsAreReportedWithTheirPosition() {
        var problems = compiler.analyze("class A {\n  x Int;\n};").problems();
        assertEquals(Kind.SYNTAX, problems.get(0).kind());
        assertEquals(2, problems.get(0).line());
        rejects("class A { s : String <- \"unterminated; };", Kind.SYNTAX);
    }

    @Test
    public void commentsNestAndKeywordsIgnoreCase() {
        accepts("(* a (* nested *) comment *) CLASS A { -- line\n f() : Int { IF tRUE THEN 1 ELSE 2 FI }; };");
    }

    @Test
    public void duplicateDeclarations() {
        rejects("class A { }; class A { };", Kind.CLASS_REDEFINED);
        rejects("class Int { };", Kind.CLASS_REDEFINED);
        rejects("class A { x : Int; x : Bool; };", Kind.FIELD_REDEFINED);
        rejects("class A { x : Int; }; class B inherits A { x : Int; };", Kind.FIELD_REDEFINED);
        rejects("class A { f() : Int { 1 }; f() : Int { 2 }; };", Kind.METHOD_REDEFINED);
        rejects("class A { f(a : Int, a : Int) : Int { 1 }; };", Kind.DUPLICATE_NAME);
    }

    @Test
    public void inheritance() {
        rejects("class A inherits Nope { };", Kind.CLASS_NOT_FOUND);
        rejects("class A inherits Int { };", Kind.BAD_INHERITANCE);
        rejects("class A inherits A { };", Kind.BAD_INHERITANCE);
        rejects("class A inherits B { }; class B inherits A { };", Kind.BAD_INHERITANCE, Kind.BAD_INHERITANCE);
        rejects("class A { f(a : Int) : Int { a }; }; class B inherits A { f() : Int { 1 }; };", Kind.BAD_OVERRIDE);
        accepts("class A { f() : Int { 1 }; }; class B inherits A { f() : Int { 2 }; };");
    }

    @Test
    public void unknownNames() {
        rejects("class A { x : Nope; };", Kind.CLASS_NOT_FOUND);
        rejects("class A { f() : Object { new Nope }; };", Kind.CLASS_NOT_FOUND);
        rejects("class A { f() : Int { y }; };", Kind.VARIABLE_NOT_FOUND);
        rejects("class A { f() : Object { g() }; };", Kind.METHOD_NOT_FOUND);
        rejects("class A { f() : Int { \"x\".size() }; };", Kind.METHOD_NOT_FOUND);
    }

    @Test
    public void letScopesEndWithTheirBody() {
        accepts("class A { f() : Int { let x : Int <- 1, y : Int <- x in x + y }; };");
        rejects("class A { f() : Int { { let x : Int in x; x; } }; };", Kind.VARIABLE_NOT_FOUND);
        rejects("class A { f() : Int { let x : Int <- x in x }; };", Kind.VARIABLE_NOT_FOUND);
    }

    @Test
    public void typeMismatches() {
        rejects("class A { x : Int <- \"one\"; };", Kind.TYPE_MISMATCH);
        rejects("class A { f() : Int { true }; };", Kind.TYPE_MISMATCH);
        rejects("class A { f() : Int { 1 + \"2\" }; };", Kind.TYPE_MISMATCH);
        rejects("class A { f() : Bool { 1 = \"1\" }; };", Kind.TYPE_MISMATCH);
        rejects("class A { f() : Object { if 1 then 2 else 3 fi }; };", Kind.TYPE_MISMATCH);
        rejects("class A { f(a : Int) : Int { a }; g() : Int { f(true) }; };", Kind.TYPE_MISMATCH);
        rejects("class A { f(a : Int) : Int { a }; g() : Int { f() }; };", Kind.WRONG_ARGUMENTS);
        accepts("class A { f() : Bool { (new A) = (new Main) }; };");
    }

    @Test
    public void branchesJoinToTheClosestCommonParent() {
        String classes = "class P { }; class C inherits P { }; class D inherits P { };";
        accepts(classes + "class A { f(b : Bool) : P { if b then new C else new D fi }; };");
        rejects(classes + "class A { f(b : Bool) : C { if b then new C else new D fi }; };", Kind.TYPE_MISMATCH);
        accepts(classes + "class A { f(p : Object) : P { case p of c : C => c; d : D => d; esac }; };");
        rejects(classes + "class A { f(p : Object) : P { case p of c : C => c; d : C => d; esac }; };", Kind.DUPLICATE_NAME);
    }

    @Test
    public void selfType() {
        accepts("class A { me() : SELF_TYPE { self }; }; class B inherits A { f() : B { (new B).me() }; };");
        rejects("class A { me() : SELF_TYPE { new A }; };", Kind.TYPE_MISMATCH);
        rejects("class A { f() : Object { self <- new A }; };", Kind.BAD_SELF);
        rejects("class A { f(a : SELF_TYPE) : Int { 1 }; };", Kind.CLASS_NOT_FOUND);
    }

    @Test
    public void staticDispatch() {
        String classes = "class P { f() : Int { 1 }; }; class C inherits P { f() : Int { 2 }; };";
        accepts(classes + "class A { g() : Int { (new C)@P.f() }; };");
        rejects(classes + "class A { g() : Int { (new P)@C.f() }; };", Kind.TYPE_MISMATCH);
    }

    @Test
    public void operatorPrecedence() {
        accepts("class A { f() : Bool { not 1 + 2 * 3 < 4 }; };");
        accepts("class A { x : Int; f() : Int { x <- 1 + let y : Int <- 2 in y + 3 }; };");
    }

    @Test
    public void programNeedsAnEntryPoint() {
        assertEquals(List.of(Kind.NO_ENTRY_POINT), kinds("class A { };"));
        assertEquals(List.of(Kind.NO_ENTRY_POINT), kinds("class Main { main(a : Int) : Int { a }; };"));
    }

    private void accepts(String source) {
        assertEquals(source, List.of(), compiler.analyze(source + MAIN).problems());
    }

    private void rejects(String source, Kind... expected) {
        List<Kind> actual = kinds(source + MAIN);
        if (expected.length == 1 && expected[0] == Kind.SYNTAX) {
            assertTrue(source, actual.contains(Kind.SYNTAX));
        } else {
            assertEquals(source, List.of(expected), actual);
        }
    }

    private List<Kind> kinds(String source) {
        return compiler.analyze(source).problems().stream().map(Problem::kind).toList();
    }
}
