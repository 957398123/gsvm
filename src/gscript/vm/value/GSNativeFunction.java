package gscript.vm.value;

import java.util.Vector;

/**
 * 本地函数实现
 */
public abstract class GSNativeFunction extends GSValue {

    /**
     * 函数名称
     */
    private String name;
    
    /**
     * 打印信息
     */
    private String print;

    public GSNativeFunction(String name) {
        this.name = name;
        type = 9;
        print = "ƒ " + name + "() { [native code] }";
    }

    public GSValue call(Vector args){
        return GSNull.NULL;
    };

    /**
     * 默认调用无this
     * @param object
     * @param args
     * @return
     */
    public GSValue call(GSObject object,Vector args){
        return call(args);
    }

    public String getStringValue() {
        return print;
    }

    public int getIntValue() {
        return 1;
    }

    public float getFloatValue() {
        return 1;
    }

    public boolean getBoolean() {
        return true;
    }
}
