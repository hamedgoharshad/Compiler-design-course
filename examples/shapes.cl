(* Overriding, SELF_TYPE and case. *)
class Shape inherits IO {
    name : String <- "shape";

    area() : Int { 0 };

    describe() : SELF_TYPE {
        {
            out_string(name).out_string(" with area ").out_int(area()).out_string("\n");
            self;
        }
    };
};

class Rectangle inherits Shape {
    width : Int;
    height : Int;

    init(w : Int, h : Int) : SELF_TYPE {
        {
            name <- "rectangle";
            width <- w;
            height <- h;
            self;
        }
    };

    area() : Int { width * height };
};

class Main {
    main() : Object {
        let shape : Shape <- (new Rectangle).init(3, 4) in
            case shape of
                r : Rectangle => r.describe();
                s : Shape => s.describe();
            esac
    };
};
