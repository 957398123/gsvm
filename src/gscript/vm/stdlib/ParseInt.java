package gscript.vm.stdlib;

import gscript.vm.value.*;

import java.util.Vector;

public final class ParseInt extends GSNativeFunction {

    public ParseInt() {
        super("parseInt");
    }

    public GSValue call(Vector args) {
        GSValue value = (GSValue) args.elementAt(0);
        return new GSInt(value.getIntValue());
    }
}
