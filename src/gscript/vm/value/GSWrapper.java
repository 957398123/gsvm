package gscript.vm.value;

public abstract class GSWrapper extends GSObject{

    public GSWrapper() {
        this.type = 10;
    }

    public abstract Object getValue();

    public boolean eq(GSValue object) {
        if(object == null || object.type == 8){
            Object value = getValue();
            if(value == null){
                return true;
            }
        }
        return this == object;
    }
}
