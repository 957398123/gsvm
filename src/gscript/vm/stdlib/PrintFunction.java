package gscript.vm.stdlib;

import gscript.vm.value.*;

import java.util.Vector;

public final class PrintFunction extends GSNativeFunction {

    public PrintFunction() {
        super("println");
    }

    public GSValue call(Vector args) {
        GSValue value = (GSValue) args.elementAt(0);
        System.out.println(value.getStringValue());
        return GSNull.NULL;
    }
}
