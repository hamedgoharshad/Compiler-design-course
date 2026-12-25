(* A linked list of integers and a loop over it. *)
class List {
    isEmpty() : Bool { true };
    head() : Int { { abort(); 0; } };
    tail() : List { { abort(); self; } };
    cons(value : Int) : List { (new Cons).init(value, self) };
};

class Cons inherits List {
    first : Int;
    rest : List;

    init(value : Int, others : List) : List {
        {
            first <- value;
            rest <- others;
            self;
        }
    };

    isEmpty() : Bool { false };
    head() : Int { first };
    tail() : List { rest };
};

class Main inherits IO {
    main() : Object {
        let list : List <- (new List).cons(3).cons(2).cons(1), sum : Int <- 0 in {
            while not list.isEmpty() loop {
                sum <- sum + list.head();
                list <- list.tail();
            } pool;
            out_int(sum);
        }
    };
};
