package gscript.vm.value;

public class GSFloat extends GSValue {

    public float value;

    public GSFloat(float value) {
        type = 3;
        this.value = value;
    }

    public String getStringValue() {
        return value + "";
    }

    public int getIntValue() {
        return (int) value;
    }

    public float getFloatValue() {
        return value;
    }

    public boolean getBoolean() {
        return value != 0;
    }

    public boolean eq(GSValue object) {
        return value == object.getFloatValue();
    }

    public boolean neq(GSValue object) {
        return value != object.getFloatValue();
    }

    public boolean gt(GSValue object) {
        return value > object.getFloatValue();
    }

    public boolean ge(GSValue object) {
        return value >= object.getFloatValue();
    }

    public boolean lt(GSValue object) {
        return value < object.getFloatValue();
    }

    public boolean le(GSValue object) {
        return value <= object.getFloatValue();
    }
}
