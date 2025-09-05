package gscript.vm.value;

public class GSStr extends GSValue {

    private final String value;

    public GSStr(String value) {
        this.type = 5;
        this.value = value;
    }

    public String getStringValue() {
        return value;
    }

    public int getIntValue() {
        return Integer.parseInt(value);
    }

    public float getFloatValue() {
        return 1;
    }

    public boolean getBoolean() {
        return "true".equals(value);
    }

    public boolean eq(GSValue object) {
        if (object.type == 5) {
            return value.equals(object.getStringValue());
        } else {
            return false;
        }
    }

    public boolean neq(GSValue object) {
        return !eq(object);
    }
}
