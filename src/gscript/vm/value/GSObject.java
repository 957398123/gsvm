package gscript.vm.value;

import java.util.Hashtable;

public class GSObject extends GSValue {

    protected Hashtable members;

    public GSObject() {
        type = 4;
        members = new Hashtable();
    }

    /**
     * 获取对象成员，属性或者函数
     *
     * @param name
     * @return
     */
    public GSValue getProperty(String name) {
        GSValue value = (GSValue)members.get(name);
        if (value == null) {
            return GSNull.NULL;
        } else {
            return value;
        }
    }

    /**
     * 设置属性
     *
     * @param name
     * @param value
     */
    public void setProperty(String name, GSValue value) {
        members.put(name, value);
    }

    public String getStringValue() {
        return "[object Object]";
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
