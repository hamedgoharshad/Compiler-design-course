grammar Cool;

program : classDefinition+ EOF ;

classDefinition
    : CLASS name=TYPE (INHERITS parent=TYPE)? '{' (feature ';')* '}' ';'
    ;

feature
    : name=ID '(' (formal (',' formal)*)? ')' ':' type=TYPE '{' expr '}'  # method
    | name=ID ':' type=TYPE ('<-' expr)?                                  # field
    ;

formal : name=ID ':' type=TYPE ;

// Alternatives are ordered by precedence, highest first.
expr
    : expr ('@' staticType=TYPE)? '.' name=ID '(' (args+=expr (',' args+=expr)*)? ')'  # dispatch
    | name=ID '(' (args+=expr (',' args+=expr)*)? ')'                                 # selfDispatch
    | IF condition=expr THEN whenTrue=expr ELSE whenFalse=expr FI                      # conditional
    | WHILE condition=expr LOOP body=expr POOL                                         # loop
    | '{' (expr ';')+ '}'                                                              # block
    | CASE subject=expr OF branch+ ESAC                                                # typeCase
    | NEW type=TYPE                                                                    # instantiation
    | '(' expr ')'                                                                     # parentheses
    | '~' expr                                                                         # negation
    | ISVOID expr                                                                      # voidTest
    | left=expr op=('*' | '/') right=expr                                              # arithmetic
    | left=expr op=('+' | '-') right=expr                                              # arithmetic
    | left=expr op=('<' | '<=' | '=') right=expr                                       # comparison
    | NOT expr                                                                         # not
    | <assoc=right> name=ID '<-' expr                                                  # assignment
    | LET binding (',' binding)* IN expr                                               # let
    | name=ID                                                                          # variable
    | INTEGER                                                                          # integer
    | STRING                                                                           # string
    | (TRUE | FALSE)                                                                   # bool
    ;

binding : name=ID ':' type=TYPE ('<-' expr)? ;

branch : name=ID ':' type=TYPE '=>' expr ';' ;

// Keywords are case-insensitive, except that true and false start with a lowercase letter.
CLASS    : [cC][lL][aA][sS][sS] ;
INHERITS : [iI][nN][hH][eE][rR][iI][tT][sS] ;
IF       : [iI][fF] ;
THEN     : [tT][hH][eE][nN] ;
ELSE     : [eE][lL][sS][eE] ;
FI       : [fF][iI] ;
WHILE    : [wW][hH][iI][lL][eE] ;
LOOP     : [lL][oO][oO][pP] ;
POOL     : [pP][oO][oO][lL] ;
LET      : [lL][eE][tT] ;
IN       : [iI][nN] ;
CASE     : [cC][aA][sS][eE] ;
OF       : [oO][fF] ;
ESAC     : [eE][sS][aA][cC] ;
NEW      : [nN][eE][wW] ;
ISVOID   : [iI][sS][vV][oO][iI][dD] ;
NOT      : [nN][oO][tT] ;
TRUE     : 't' [rR][uU][eE] ;
FALSE    : 'f' [aA][lL][sS][eE] ;

INTEGER : [0-9]+ ;
TYPE    : [A-Z] [A-Za-z0-9_]* ;
ID      : [a-z] [A-Za-z0-9_]* ;
STRING  : '"' ('\\' . | ~["\\\r\n\u0000])* '"' ;

// Block comments may be nested.
BLOCK_COMMENT : '(*' (BLOCK_COMMENT | .)*? '*)' -> skip ;
LINE_COMMENT  : '--' ~[\r\n]* -> skip ;
WHITESPACE    : [ \t\r\n\f\u000B]+ -> skip ;
