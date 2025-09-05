package gscript.vm.value;

import gscript.vm.Interpreter;
import gscript.vm.GSException;
import java.util.Vector;

public class GSNull extends GSObject {

    private GSNull() {
        this.type = 8;
    }

    public static final GSNull NULL = new GSNull();

    public void setProperty(String name, GSValue value) {
        throw new GSException("Cannot set properties of null (setting '" + name + "')");
    }

    public GSValue getProperty(String name) {
        throw new GSException("Cannot read properties of null (setting '" + name + "')");
    }

    public void callFunction(Interpreter context, GSFunction name, Vector args) {
        throw new GSException("Cannot read properties of null (setting '" + name + "')");
    }

    public String getStringValue() {
        return "null";
    }

    public boolean getBoolean() {
        return false;
    }
    
    public boolean eq(GSValue object) {
        return object.type == 8;
    }

    public boolean neq(GSValue object) {
        return object.type != 8;
    }
}
