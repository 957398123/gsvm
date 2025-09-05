package gscript.vm.value;

public class GSInt extends GSValue {

    public int value;

    public GSInt(int value) {
        this.type = 2;
        this.value = value;
    }

    public String getStringValue() {
        return value + "";
    }

    public int getIntValue() {
        return value;
    }

    public float getFloatValue() {
        return (float) value;
    }

    public boolean getBoolean() {
        return value != 0;
    }

    public boolean eq(GSValue object) {
        return value == object.getIntValue();
    }

    public boolean neq(GSValue object) {
        return value != object.getIntValue();
    }

    public boolean gt(GSValue object) {
        return value > object.getIntValue();
    }

    public boolean ge(GSValue object) {
        return value >= object.getIntValue();
    }

    public boolean lt(GSValue object) {
        return value < object.getIntValue();
    }

    public boolean le(GSValue object) {
        return value <= object.getIntValue();
    }
}
