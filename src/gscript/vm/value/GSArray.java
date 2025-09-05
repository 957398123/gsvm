package gscript.vm.value;

import java.util.Vector;

public class GSArray extends GSObject {

    public int length;

    public GSArray() {
        length = 0;
        type = 7;
        setProperty("length", new GSInt(0));
        setProperty("push", new Push());
        setProperty("pop", new Pop());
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

    class Push extends GSNativeFunction {

        public Push() {
            super("push");
        }

        public GSValue call(Vector args) {
            if (args != null && args.size() > 0) {
                GSValue value = (GSValue) args.elementAt(0);
                setElement(length, value);
            }
            return GSBool.FALSE;
        }
    }

    class Pop extends GSNativeFunction {

        public Pop() {
            super("pop");
        }

        public GSValue call(Vector args) {
            GSValue value = getElement(--length);
            members.remove(String.valueOf(length));
            return value;
        }
    }

}
