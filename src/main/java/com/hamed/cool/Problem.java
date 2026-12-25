package com.hamed.cool;

/** A syntax or semantic error with its position in the source. */
public record Problem(Kind kind, int line, int column, String message) implements Comparable<Problem> {

    public enum Kind {
        SYNTAX(100),
        CLASS_REDEFINED(101),
        METHOD_REDEFINED(102),
        METHOD_NOT_FOUND(103),
        FIELD_REDEFINED(104),
        CLASS_NOT_FOUND(105),
        VARIABLE_NOT_FOUND(106),
        BAD_INHERITANCE(107),
        BAD_OVERRIDE(108),
        TYPE_MISMATCH(109),
        WRONG_ARGUMENTS(110),
        DUPLICATE_NAME(111),
        BAD_SELF(112),
        NO_ENTRY_POINT(113);

        private final int code;

        Kind(int code) {
            this.code = code;
        }
    }

    @Override
    public int compareTo(Problem other) {
        return line != other.line ? Integer.compare(line, other.line) : Integer.compare(column, other.column);
    }

    @Override
    public String toString() {
        return "Error" + kind.code + " in line " + line + ":" + column + ", " + message;
    }
}
