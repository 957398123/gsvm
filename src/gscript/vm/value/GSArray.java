package gscript.vm.value;

import java.util.Vector;

class Push extends GSNativeFunction {

    public Push() {
        super("push");
    }

    public GSValue call(GSObject object, Vector args) {
        GSArray array = (GSArray) object;
        if (args != null && args.size() > 0) {
            GSValue value = (GSValue) args.elementAt(0);
            array.setElement(array.length, value);
            return GSBool.TRUE;
        }
        return GSBool.FALSE;
    }
}

class Pop extends GSNativeFunction {

    public Pop() {
        super("pop");
    }

    public GSValue call(GSObject object, Vector args) {
        GSArray array = (GSArray) object;
        GSValue value = array.getElement(--array.length);
        array.members.remove(String.valueOf(array.length));
        return value;
    }
}

public class GSArray extends GSObject {

    private static final Push push = new Push();

    private static final Pop pop = new Pop();

    public int length;

    public GSArray() {
        length = 0;
        type = 7;
        setProperty("length", new GSInt(0));
        setProperty("push", push);
        setProperty("pop", pop);
    }

    public GSValue getElement(int index) {
        if (index < 0 || index >= length) {
            return GSNull.NULL;
        }
        return (GSValue) members.get(String.valueOf(index));
    }

    public void setElement(int index, GSValue value) {
        // 如果越界
        if (index < 0) {  // 报错
            // 这里模仿js返回null，不处理
        } else if (index >= length) {
            // 更新数组长度
            length = index + 1;
            setProperty("length", new GSInt(length));
        }
        // 保存属性值
        setProperty(String.valueOf(index), value);
    }

    public String[] toStringArray() {
        String[] strings = {};
        if (length > 0) {
            strings = new String[length];
            for (int i = 0; i < length; i++) {
                strings[i] = getElement(i).getStringValue();
            }
        }
        return strings;
    }

    public int[] toIntArray() {
        int[] ints = {};
        if (length > 0) {
            ints = new int[length];
            for (int i = 0; i < length; i++) {
                ints[i] = getElement(i).getIntValue();
            }
        }
        return ints;
    }

    public byte[] toByteArray() {
        byte[] bytes = {};
        if (length > 0) {
            bytes = new byte[length];
            for (int i = 0; i < length; i++) {
                bytes[i] = (byte) getElement(i).getIntValue();
            }
        }
        return bytes;
    }

    public boolean[] toBoolArray() {
        boolean[] booleans = {};
        if (length > 0) {
            booleans = new boolean[length];
            for (int i = 0; i < length; i++) {
                booleans[i] = getElement(i).getBoolean();
            }
        }
        return booleans;
    }

}
