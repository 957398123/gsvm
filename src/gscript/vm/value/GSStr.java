package gscript.vm.value;

import java.util.Vector;

class StrLength extends GSNativeFunction {

    public StrLength() {
        super("length");
    }

    public GSValue call(GSObject object, Vector args) {
        GSStr str = (GSStr) object;
        return new GSInt(str.getStringValue().length());
    }
}

class StrSubstring extends GSNativeFunction {

    public StrSubstring() {
        super("substring");
    }

    public GSValue call(GSObject object, Vector args) {
        GSStr str = (GSStr) object;
        if (args != null && args.size() > 1) {
            int beginIndex = ((GSValue) args.elementAt(0)).getIntValue();
            int endIndex = ((GSValue) args.elementAt(1)).getIntValue();
            if (endIndex == -1) {
                return new GSStr(str.getStringValue().substring(beginIndex));
            } else {
                return new GSStr(str.getStringValue().substring(beginIndex, endIndex));
            }
        }
        return GSNull.NULL;
    }
}

class StrGetBoolean extends GSNativeFunction {

    public StrGetBoolean() {
        super("getBoolean");
    }

    public GSValue call(GSObject object, Vector args) {
        return GSBool.getGSBool("true".equals(object.getStringValue()));
    }
}

class StrGetIntValue extends GSNativeFunction {

    public StrGetIntValue() {
        super("getIntValue");
    }

    public GSValue call(GSObject object, Vector args) {
        return new GSInt(Integer.parseInt(object.getStringValue()));
    }
}

public class GSStr extends GSObject {

    private final String value;

    private static final StrLength length = new StrLength();

    private static final StrSubstring substring = new StrSubstring();

    private static final StrGetBoolean getBoolean = new StrGetBoolean();

    private static final StrGetIntValue getIntValue = new StrGetIntValue();

    public GSStr(String value) {
        this.type = 5;
        this.value = value;
        setProperty("length", length);
        setProperty("substring", substring);
        setProperty("getBoolean", getBoolean);
        setProperty("getIntValue", getIntValue);
    }

    public String getStringValue() {
        return value;
    }

    public int getIntValue() {
        return Integer.parseInt(value);
    }

    public float getFloatValue() {
        return Float.parseFloat(value);
    }

    public boolean getBoolean() {
        return "true".equals(value);
    }

    public boolean eq(GSValue object) {
        if (object.type == 5) {
            return value.equals(object.getStringValue());
        } else if (object.type == 2) {
            return object.getIntValue() == getIntValue();
        } else {
            return false;
        }
    }

    public boolean neq(GSValue object) {
        return !eq(object);
    }

    public boolean gt(GSValue object) {
        if (object.type == 2) {
            return getIntValue()> object.getIntValue();
        }
        return false;
    }

    public boolean ge(GSValue object) {
        if (object.type == 2) {
            return getIntValue() >= object.getIntValue();
        }
        return false;
    }

    public boolean lt(GSValue object) {
        if (object.type == 2) {
            return getIntValue() < object.getIntValue();
        }
        return false;
    }

    public boolean le(GSValue object) {
        if (object.type == 2) {
            return getIntValue() <= object.getIntValue();
        }
        return false;
    }
}
