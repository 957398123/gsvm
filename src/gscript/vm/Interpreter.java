package gscript.vm;

import gscript.vm.stdlib.ParseInt;
import gscript.vm.stdlib.PrintFunction;
import gscript.vm.value.*;

import java.io.DataInputStream;

import java.util.*;

public class Interpreter {

    /**
     * 操作数为0的指令
     */
    private static final String[] OPERAND_ZERO = {"aaload", "aastore", "avstore", "copy", "decr", "incr", "lda_null", "pop", "putfieldExpr", "return", "swap"};

    /**
     * 操作数为1的指令
     */
    private static final String[] OPERAND_ONE = {"arith_op", "comp", "declare", "false_jump", "getfield", "invoke", "invokeMember", "jump", "loop_jump", "new", "popenv", "pushenv", "putfield", "rela_op", "store"};

    /**
     * 操作数为2的指令
     */
    private static final String[] OPERAND_TWO = {"const", "fstore", "fundef", "fundefload"};

    /**
     * 字符串常量池
     */
    private static final Vector STRING_CONSTANT_POOL = new Vector();

    /**
     * 浮点数常量池
     */
    private static final Vector FLOAT_CONSTANT_POOL = new Vector();

    /**
     * 变量域
     */
    private final Vector scopes;

    /**
     * 全局变量
     */
    private final Env gEnv;

    /**
     * 运行时堆栈
     */
    private final SwapStack runStack;

    public Interpreter() {
        scopes = new Vector();
        gEnv = new Env("global");
        runStack = new SwapStack();
        // 注册标准函数
        registerStdlib();
    }

    private class SwapStack {

        /**
         * 容器
         */
        private final Vector stack = new Vector();

        /**
         * 入栈数据
         *
         * @param item
         */
        public void push(GSValue item) {
            stack.addElement(item);
        }

        /**
         * 复制栈顶元素
         */
        public void copy() {
            stack.addElement(stack.lastElement());
        }

        /**
         * 出栈数据
         *
         * @return
         */
        public GSValue pop() {
            GSValue value = (GSValue) stack.lastElement();
            stack.removeElementAt(stack.size() - 1);
            return value;
        }

        /**
         * 交换栈顶数据
         */
        public void swapTopTwo() {
            if (stack.size() < 2) {
                throw new IllegalStateException("Stack has fewer than 2 elements");
            }
            int top = stack.size() - 1;
            int two = stack.size() - 2;
            Object v1 = stack.elementAt(top);
            Object v2 = stack.elementAt(two);
            stack.setElementAt(v1, two);
            stack.setElementAt(v2, top);
        }
    }

    /**
     * 从域中获取变量，未取到返回null
     *
     * @param name 变量名称
     * @return 变量值
     */
    private GSValue getVariable(String name) {
        for (int i = scopes.size() - 1; i >= 0; --i) {
            Env env = (Env) scopes.elementAt(i);
            if (env.values.containsKey(name)) {
                return (GSValue) env.values.get(name);
            } else if ("function".equals(env.name)) {  // 如果当前function域没有，结束查找
                break;
            }
        }
        // 如果不是this，从全局域查找
        if (!"this".equals(name)) {
            // 查找全局域是否存在
            if (gEnv.values.containsKey(name)) {
                return (GSValue) gEnv.values.get(name);
            }
        }
        return GSNull.NULL;
    }

    /**
     * 往域中设置值（会提升类型到全局）
     *
     * @param name  变量名称
     * @param value 变量值
     */
    private void setVariable(String name, GSValue value) {
        if (scopes.isEmpty()) {
            gEnv.values.put(name, value);
        } else {
            // 从底部往头部查找
            for (int i = scopes.size() - 1; i >= 0; --i) {
                Env env = (Env) scopes.elementAt(i);
                if (env.values.containsKey(name)) {
                    env.values.put(name, value);
                    return;
                }
            }
        }
        // 没找到添加到全局域
        gEnv.values.put(name, value);
    }

    /**
     * 往最近的域设置值
     *
     * @param name  域名称
     * @param value 作用域
     */
    private void setNearEnvVariable(String name, GSValue value) {
        if (scopes.isEmpty()) {
            gEnv.values.put(name, value);
        } else {
            Env env = (Env) scopes.lastElement();
            env.values.put(name, value);
        }
    }

    /**
     * 声明变量
     *
     * @param name 变量名称
     */
    private void declareVariable(String name) {
        Env env;
        if (scopes.isEmpty()) {
            env = gEnv;
        } else {
            env = (Env) scopes.lastElement();
        }
        if (!env.values.containsKey(name)) {
            // 如果未设置值
            env.values.put(name, GSNull.NULL);
        }
    }

    /**
     * 增加域
     *
     * @param env 变量域
     */
    private void addEnv(Env env) {
        scopes.addElement(env);
    }

    /**
     * 减少域
     */
    private void removeLastEnv() {
        scopes.removeElementAt(scopes.size() - 1);
    }

    /**
     * 恢复变量域到最近的循环域
     */
    private void restNearLoopEnv() {
        for (int i = scopes.size() - 1; i >= 0; --i) {
            Env env = (Env) scopes.elementAt(i);
            if (!"loop".equals(env.name)) {
                scopes.removeElementAt(i);
            } else {
                break;
            }
        }
    }

    /**
     * 恢复变量域到最近的函数域
     */
    private void restNearFunctionEnv() {
        for (int i = scopes.size() - 1; i >= 0; --i) {
            Env env = (Env) scopes.elementAt(i);
            if ("function".equals(env.name)) {
                scopes.removeElementAt(i);
                break;
            } else {
                scopes.removeElementAt(i);
            }
        }
    }

    /**
     * 设置全局对象
     *
     * @param name
     * @param fun
     */
    public void setGlobalVariable(String name, GSValue fun) {
        gEnv.values.put(name, fun);
    }

    /**
     * 获取全局对象
     *
     * @param name
     * @return
     */
    public GSValue getGlobalVariable(String name) {
        return (GSValue) gEnv.values.get(name);
    }

    /**
     * 注册标准库
     */
    private void registerStdlib() {
        setGlobalVariable("println", new PrintFunction());
        setGlobalVariable("parseInt", new ParseInt());
    }

    /**
     * 执行函数
     *
     * @param fun
     * @param args
     */
    private void callFunction(GSFunction fun, Vector args) {
        if (fun.isClassFormat) {
            callFunction(fun.bcodes, args);
        } else {
            callFunction(fun.codes, args);
        }
    }

    /**
     * 执行文本指令函数
     *
     * @param args
     */
    private void callFunction(String[][] codes, Vector args) {
        int ip = 0;
        while (ip < codes.length) {
            String[] bytes = codes[ip++];
            String code = bytes[0];
            if ("const".equals(code)) {   // 加载变量到栈顶
                GSValue obj = null;
                String type = bytes[1];
                String value = bytes[2];
                if ("a".equals(type)) {   // 从变量域中加载变量值
                    obj = getVariable(value);
                } else if ("i".equals(type)) {
                    obj = new GSInt(Integer.parseInt(value));  // 加载整数到栈顶
                } else if ("f".equals(type)) {  // 加载浮点数到栈顶
                    obj = new GSFloat(Float.parseFloat(value));
                } else if ("s".equals(type)) {  // 加载字符串到栈顶
                    obj = new GSStr(value);
                } else if ("b".equals(type)) {  // 加载布尔型到栈顶
                    if ("true".equals(value)) {
                        obj = GSBool.TRUE;
                    } else {
                        obj = GSBool.FALSE;
                    }
                }
                runStack.push(obj);
            } else if ("store".equals(code)) {  // 存储变量（会提升到全局）
                setVariable(bytes[1], runStack.pop());
            } else if ("arith_op".equals(code)) {  // 算数运算
                GSValue v2 = runStack.pop();
                String type = bytes[1];
                if ("plus".equals(type)) {
                    GSValue v1 = runStack.pop();
                    if (v1.type == 5 || v2.type == 5) {
                        String value = v1.getStringValue() + v2.getStringValue();
                        runStack.push(new GSStr(value));
                    } else {
                        if (v1.type < 3 && v2.type < 3) {
                            runStack.push(new GSInt(v1.getIntValue() + v2.getIntValue()));
                        } else {  // 提升为float
                            runStack.push(new GSFloat(v1.getFloatValue() + v2.getFloatValue()));
                        }
                    }
                } else if ("minus".equals(type)) {
                    GSValue v1 = runStack.pop();
                    if (v1.type == 3 || v2.type == 3) { // 提升为float
                        runStack.push(new GSFloat(v1.getFloatValue() - v2.getFloatValue()));
                    } else {
                        runStack.push(new GSInt(v1.getIntValue() - v2.getIntValue()));
                    }
                } else if ("mul".equals(type)) {
                    GSValue v1 = runStack.pop();
                    if (v1.type == 3 || v2.type == 3) {  // 提升为float
                        runStack.push(new GSFloat(v1.getFloatValue() * v2.getFloatValue()));
                    } else {
                        runStack.push(new GSInt(v1.getIntValue() * v2.getIntValue()));
                    }
                } else if ("div".equals(type)) {
                    GSValue v1 = runStack.pop();
                    if (v1.type == 3 || v2.type == 3) {  // 提升为float
                        runStack.push(new GSFloat(v1.getFloatValue() / v2.getFloatValue()));
                    } else {
                        runStack.push(new GSInt(v1.getIntValue() / v2.getIntValue()));
                    }
                } else if ("modulo".equals(type)) {
                    GSValue v1 = runStack.pop();
                    if (v1.type == 3 || v2.type == 3) {  // 提升为float
                        runStack.push(new GSFloat(v1.getFloatValue() % v2.getFloatValue()));
                    } else {
                        runStack.push(new GSInt(v1.getIntValue() % v2.getIntValue()));
                    }
                } else if ("neg".equals(type)) {
                    if (v2.type == 3) {
                        runStack.push(new GSFloat(-v2.getFloatValue()));
                    } else {
                        runStack.push(new GSInt(-v2.getIntValue()));
                    }
                } else if ("ls".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(new GSInt(v1.getIntValue() << v2.getIntValue()));
                } else if ("rs".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(new GSInt(v1.getIntValue() >> v2.getIntValue()));
                }
            } else if ("rela_op".equals(codes)) {  // 逻辑操作
                String type = bytes[1];
                GSValue v2 = runStack.pop();
                if ("b_and".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(new GSInt(v1.getIntValue() & v2.getIntValue()));
                } else if ("b_or".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(new GSInt(v1.getIntValue() | v2.getIntValue()));
                } else if ("b_xor".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(new GSInt(v1.getIntValue() ^ v2.getIntValue()));
                } else if ("b_not".equals(type)) {
                    runStack.push(new GSInt(~v2.getIntValue()));
                } else if ("l_and".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(GSBool.getGSBool(v1.getBoolean() && v2.getBoolean()));
                } else if ("l_or".equals(type)) {
                    GSValue v1 = runStack.pop();
                    runStack.push(GSBool.getGSBool(v1.getBoolean() || v2.getBoolean()));
                } else if ("l_not".equals(type)) {
                    runStack.push(GSBool.getGSBool(!v2.getBoolean()));
                }
            } else if ("incr".equals(code)) {
                GSValue v1 = runStack.pop();
                if (v1.type == 3) {
                    runStack.push(new GSFloat(v1.getFloatValue() + 1));
                } else {
                    runStack.push(new GSInt(v1.getIntValue() + 1));
                }
            } else if ("decr".equals(codes)) {
                GSValue v1 = runStack.pop();
                if (v1.type == 3) {
                    runStack.push(new GSFloat(v1.getFloatValue() - 1));
                } else {
                    runStack.push(new GSInt(v1.getIntValue() - 1));
                }
            } else if ("getfield".equals(code)) {
                GSObject obj = (GSObject) runStack.pop();
                String name = bytes[1];
                runStack.push(obj.getProperty(name));
            } else if ("putfield".equals(code)) {
                String name = bytes[1];
                GSValue value = runStack.pop();
                GSObject obj = (GSObject) runStack.pop();
                obj.setProperty(name, value);
            } else if ("putfieldExpr".equals(code)) {
                GSValue expr = runStack.pop();
                GSValue value = runStack.pop();
                GSObject ref = (GSObject) runStack.pop();
                ref.setProperty(expr.getStringValue(), value);
            } else if ("invoke".equals(code)) {  // 函数调用
                int num = Integer.parseInt(bytes[1]);
                Vector params = null;
                if (num > 0) {
                    params = new Vector();
                    do {
                        params.insertElementAt(runStack.pop(), 0);
                        --num;
                    } while (num > 0);
                }
                GSValue funRef = runStack.pop();
                // 调用函数时要创建函数域
                if (funRef.type == 6) {
                    GSFunction funCall = (GSFunction) funRef;
                    // 创建函数域
                    addEnv(new Env("function"));
                    callFunction(funCall, params);
                } else if (funRef.type == 9) {
                    // 本地函数不需要创建域，因为不会操作操作数栈
                    GSNativeFunction funCall = (GSNativeFunction) funRef;
                    // 调用本地函数需要手动设置返回值
                    runStack.push(funCall.call(params));
                }
            } else if ("invokeMember".equals(code)) {  // 函数调用
                int num = Integer.parseInt(bytes[1]);
                Vector params = null;
                if (num > 0) {
                    params = new Vector();
                    do {
                        params.insertElementAt(runStack.pop(), 0);
                        --num;
                    } while (num > 0);
                }
                GSValue funRef = runStack.pop();
                GSObject objRef = (GSObject) runStack.pop();
                // 调用函数时要创建函数域
                if (funRef.type == 6) {  //
                    // 创建函数域
                    addEnv(new Env("function"));
                    // 入参this
                    setNearEnvVariable("this", objRef);
                    // 调用函数
                    callFunction((GSFunction) funRef, params);
                } else if (funRef.type == 9) {
                    // 本地函数不需要创建域，因为不会操作操作数栈
                    GSNativeFunction funCall = (GSNativeFunction) funRef;
                    // 调用本地函数需要手动设置返回值
                    runStack.push(funCall.call(objRef, params));
                }
                break;
            } else if ("copy".equals(code)) {
                runStack.copy();
            } else if ("swap".equals(code)) {
                runStack.swapTopTwo();
            } else if ("pop".equals(code)) {
                runStack.pop();
            } else if ("aaload".equals(code)) {
                // 这里需要做判断，因为有可能是a[1]或者a["zz"]这种，在这里判断，而不是语法树修改成属性访问
                GSValue key = runStack.pop();
                // 这里还需要判断是数组还是对象
                GSObject ref = (GSObject) runStack.pop();
                runStack.push(ref.getProperty(key.getStringValue()));
            } else if ("aastore".equals(code)) {
                GSValue value = runStack.pop();
                GSValue key = runStack.pop();
                GSValue ref = runStack.pop();
                // 这里还需要判断是数组还是对象
                if (ref.type == 7) {  // 如果是数组
                    GSArray array = (GSArray) ref;
                    array.setElement(key.getIntValue(), value);
                } else {
                    GSObject obj = (GSObject) ref;
                    obj.setProperty(key.getStringValue(), value);
                }
            } else if ("avstore".equals(code)) {
                GSValue value = runStack.pop();
                GSValue key = runStack.pop();
                GSValue ref = runStack.pop();
                // 这里还需要判断是数组还是对象
                if (ref.type == 7) {  // 如果是数组
                    GSArray array = (GSArray) ref;
                    array.setElement(key.getIntValue(), value);
                } else {
                    GSObject obj = (GSObject) ref;
                    obj.setProperty(key.getStringValue(), value);
                }
                runStack.push(value);
            } else if ("fundef".equals(code)) {
                int len = Integer.parseInt(bytes[1]);
                String funcName = "anonymous";
                if (bytes.length == 3) {
                    funcName = bytes[2];
                }
                String[][] src = new String[len][];
                System.arraycopy(codes, ip, src, 0, len);
                setNearEnvVariable(funcName, new GSFunction(funcName, src));
                ip += len;
            } else if ("fundefload".equals(code)) {  // 定义函数并添加到栈顶
                int len = Integer.parseInt(bytes[1]);
                String funcName = "anonymous";
                if (bytes.length == 3) {
                    funcName = bytes[2];
                }
                String[][] src = new String[len][];
                System.arraycopy(codes, ip, src, 0, len);
                runStack.push(new GSFunction(funcName, src));
                ip += len;
            } else if ("fstore".equals(code)) {  // 设置实参
                String name = bytes[1];
                int index = Integer.parseInt(bytes[2]);
                if (index < args.size()) {
                    setNearEnvVariable(name, (GSValue) args.elementAt(index));
                } else {
                    setNearEnvVariable(name, GSNull.NULL);
                }
            } else if ("declare".equals(code)) {
                String name = bytes[1];
                declareVariable(name);
            } else if ("pushenv".equals(code)) {
                String name = bytes[1];
                addEnv(new Env(name));
            } else if ("popenv".equals(code)) {
                String name = bytes[1];
                if ("loop".equals(name)) {
                    restNearLoopEnv();
                } else {
                    removeLastEnv();
                }
            } else if ("comp".equals(code)) {
                String type = bytes[1];
                GSValue v2 = runStack.pop();
                GSValue v1 = runStack.pop();
                if ("eq".equals(type)) {
                    runStack.push(GSBool.getGSBool(v1.eq(v2)));
                } else if ("neq".equals(type)) {
                    runStack.push(GSBool.getGSBool(v1.neq(v2)));
                } else if ("gt".equals(type)) {
                    runStack.push(GSBool.getGSBool(v1.gt(v2)));
                } else if ("ge".equals(type)) {
                    runStack.push(GSBool.getGSBool(v1.ge(v2)));
                } else if ("lt".equals(type)) {
                    runStack.push(GSBool.getGSBool(v1.lt(v2)));
                } else if ("le".equals(type)) {
                    runStack.push(GSBool.getGSBool(v1.le(v2)));
                }
            } else if ("jump".equals(codes)) {
                int line = Integer.parseInt(bytes[1]);
                ip = ip + line - 1;
            } else if ("false_jump".equals(codes)) {
                int line = Integer.parseInt(bytes[1]);
                GSValue value = runStack.pop();
                if (!value.getBoolean()) {
                    // 这里要减去自增
                    ip = ip + line - 1;
                }
            } else if ("loop_jump".equals(code)) {
                restNearLoopEnv();
                int line = Integer.parseInt(bytes[1]);
                ip = ip + line - 1;
            } else if ("lda_null".equals(code)) {
                runStack.push(GSNull.NULL);
            } else if ("new".equals(code)) {
                String type = bytes[1];
                GSValue value = GSNull.NULL;
                if ("Object".equals(type)) {
                    value = new GSObject();
                } else if ("Array".equals(type)) {
                    value = new GSArray();
                }
                runStack.push(value);
            } else if ("return".equals(code)) {
                // 销毁函数域
                restNearFunctionEnv();
                return;
            }
        }
    }

    /**
     * 执行二进制函数
     *
     * @param codes
     * @param args
     */
    private void callFunction(int[][] codes, Vector args) {
        int ip = 0;
        while (ip < codes.length) {
            int[] bytes = codes[ip++];
            int code = bytes[0];
            switch (code) {
                case 0x01: {  // arith_op
                    GSValue v2 = runStack.pop();
                    int type = bytes[1];
                    switch (type) {
                        case 0x01: {
                            GSValue v1 = runStack.pop();
                            if (v1.type == 5 || v2.type == 5) {
                                String value = v1.getStringValue() + v2.getStringValue();
                                runStack.push(new GSStr(value));
                            } else {
                                if (v1.type < 3 && v2.type < 3) {
                                    runStack.push(new GSInt(v1.getIntValue() + v2.getIntValue()));
                                } else {  // 提升为float
                                    runStack.push(new GSFloat(v1.getFloatValue() + v2.getFloatValue()));
                                }
                            }
                            break;
                        }
                        case 0x02: {
                            GSValue v1 = runStack.pop();
                            if (v1.type == 3 || v2.type == 3) { // 提升为float
                                runStack.push(new GSFloat(v1.getFloatValue() - v2.getFloatValue()));
                            } else {
                                runStack.push(new GSInt(v1.getIntValue() - v2.getIntValue()));
                            }
                            break;
                        }
                        case 0x03: {
                            GSValue v1 = runStack.pop();
                            if (v1.type == 3 || v2.type == 3) {  // 提升为float
                                runStack.push(new GSFloat(v1.getFloatValue() * v2.getFloatValue()));
                            } else {
                                runStack.push(new GSInt(v1.getIntValue() * v2.getIntValue()));
                            }
                            break;
                        }
                        case 0x04: {
                            GSValue v1 = runStack.pop();
                            if (v1.type == 3 || v2.type == 3) {  // 提升为float
                                runStack.push(new GSFloat(v1.getFloatValue() / v2.getFloatValue()));
                            } else {
                                runStack.push(new GSInt(v1.getIntValue() / v2.getIntValue()));
                            }
                            break;
                        }
                        case 0x05: {
                            GSValue v1 = runStack.pop();
                            if (v1.type == 3 || v2.type == 3) {  // 提升为float
                                runStack.push(new GSFloat(v1.getFloatValue() % v2.getFloatValue()));
                            } else {
                                runStack.push(new GSInt(v1.getIntValue() % v2.getIntValue()));
                            }
                            break;
                        }
                        case 0x06: {
                            if (v2.type == 3) {
                                runStack.push(new GSFloat(-v2.getFloatValue()));
                            } else {
                                runStack.push(new GSInt(-v2.getIntValue()));
                            }
                            break;
                        }
                        case 0x07: {
                            GSValue v1 = runStack.pop();
                            runStack.push(new GSInt(v1.getIntValue() << v2.getIntValue()));
                            break;
                        }
                        case 0x08: {
                            GSValue v1 = runStack.pop();
                            runStack.push(new GSInt(v1.getIntValue() >> v2.getIntValue()));
                            break;
                        }
                    }
                    break;
                }
                case 0x02: {  // aaload
                    // 这里需要做判断，因为有可能是a[1]或者a["zz"]这种，在这里判断，而不是语法树修改成属性访问
                    GSValue key = runStack.pop();
                    // 这里还需要判断是数组还是对象
                    GSObject ref = (GSObject) runStack.pop();
                    runStack.push(ref.getProperty(key.getStringValue()));
                    break;
                }
                case 0x03: {  // aastore
                    GSValue value = runStack.pop();
                    GSValue key = runStack.pop();
                    GSValue ref = runStack.pop();
                    // 这里还需要判断是数组还是对象
                    if (ref.type == 7) {  // 如果是数组
                        GSArray array = (GSArray) ref;
                        array.setElement(key.getIntValue(), value);
                    } else {
                        GSObject obj = (GSObject) ref;
                        obj.setProperty(key.getStringValue(), value);
                    }
                    break;
                }
                case 0x04: {  // avstore
                    GSValue value = runStack.pop();
                    GSValue key = runStack.pop();
                    GSValue ref = runStack.pop();
                    // 这里还需要判断是数组还是对象
                    if (ref.type == 7) {  // 如果是数组
                        GSArray array = (GSArray) ref;
                        array.setElement(key.getIntValue(), value);
                    } else {
                        GSObject obj = (GSObject) ref;
                        obj.setProperty(key.getStringValue(), value);
                    }
                    runStack.push(value);
                    break;
                }
                case 0x05: {  // const
                    GSValue obj = null;
                    int type = bytes[1];
                    switch (type) {
                        case 0x01: {
                            String value = (String) STRING_CONSTANT_POOL.elementAt(bytes[2]);
                            obj = getVariable(value);
                            break;
                        }
                        case 0x02: {
                            obj = new GSInt(bytes[2]);
                            break;
                        }
                        case 0x03: {
                            Float value = (Float) FLOAT_CONSTANT_POOL.elementAt(bytes[2]);
                            obj = new GSFloat(value.floatValue());
                            break;
                        }
                        case 0x04: {
                            String value = (String) STRING_CONSTANT_POOL.elementAt(bytes[2]);
                            obj = new GSStr(value);
                            break;
                        }
                        case 0x05: {
                            if (bytes[2] == 0) {
                                obj = GSBool.FALSE;
                            } else {
                                obj = GSBool.TRUE;
                            }
                            break;
                        }
                    }
                    runStack.push(obj);
                    break;
                }
                case 0x06: {  // copy
                    runStack.copy();
                    break;
                }
                case 0x07: {  // comp
                    int type = bytes[1];
                    GSValue v2 = runStack.pop();
                    GSValue v1 = runStack.pop();
                    boolean res = false;
                    switch (type) {
                        case 0x01: {
                            runStack.push(GSBool.getGSBool(v1.eq(v2)));
                            break;
                        }
                        case 0x02: {
                            runStack.push(GSBool.getGSBool(v1.neq(v2)));
                            break;
                        }
                        case 0x03: {
                            runStack.push(GSBool.getGSBool(v1.gt(v2)));
                            break;
                        }
                        case 0x04: {
                            runStack.push(GSBool.getGSBool(v1.ge(v2)));
                            break;
                        }
                        case 0x05: {
                            runStack.push(GSBool.getGSBool(v1.lt(v2)));
                            break;
                        }
                        case 0x06: {
                            runStack.push(GSBool.getGSBool(v1.le(v2)));
                            break;
                        }
                    }
                    break;
                }
                case 0x08: {  // declare
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    declareVariable(name);
                    break;
                }
                case 0x09: {  // decr
                    GSValue v1 = runStack.pop();
                    if (v1.type == 3) {
                        runStack.push(new GSFloat(v1.getFloatValue() - 1));
                    } else {
                        runStack.push(new GSInt(v1.getIntValue() - 1));
                    }
                    break;
                }
                case 0x0A: {  // false_jump
                    GSValue value = runStack.pop();
                    if (!value.getBoolean()) {
                        // 这里要减去自增
                        ip = ip + bytes[1] - 1;
                    }
                    break;
                }
                case 0x0B: {  // fstore
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    if (bytes[2] < args.size()) {
                        setNearEnvVariable(name, (GSValue) args.elementAt(bytes[2]));
                    } else {
                        setNearEnvVariable(name, GSNull.NULL);
                    }
                    break;
                }
                case 0x0C: {  // fundef
                    int len = bytes[1];
                    String funcName = "anonymous";
                    if (bytes.length == 3) {
                        funcName = (String) STRING_CONSTANT_POOL.elementAt(bytes[2]);
                    }
                    int[][] src = new int[len][];
                    System.arraycopy(codes, ip, src, 0, len);
                    setNearEnvVariable(funcName, new GSFunction(funcName, src));
                    ip += len;
                    break;
                }
                case 0x0D: {  // fundefload
                    int len = bytes[1];
                    String funcName = "anonymous";
                    if (bytes.length == 3) {
                        funcName = (String) STRING_CONSTANT_POOL.elementAt(bytes[2]);
                    }
                    int[][] src = new int[len][];
                    System.arraycopy(codes, ip, src, 0, len);
                    runStack.push(new GSFunction(funcName, src));
                    ip += len;
                    break;
                }
                case 0x0E: {  // getfield
                    GSObject obj = (GSObject) runStack.pop();
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    runStack.push(obj.getProperty(name));
                    break;
                }
                case 0x0F: {  // incr
                    GSValue v1 = runStack.pop();
                    if (v1.type == 3) {
                        runStack.push(new GSFloat(v1.getFloatValue() + 1));
                    } else {
                        runStack.push(new GSInt(v1.getIntValue() + 1));
                    }
                    break;
                }
                case 0x10: {  // invoke
                    int num = bytes[1];
                    Vector params = null;
                    if (num > 0) {
                        params = new Vector();
                        do {
                            params.insertElementAt(runStack.pop(), 0);
                            --num;
                        } while (num > 0);
                    }
                    GSValue funRef = runStack.pop();
                    // 调用函数时要创建函数域
                    if (funRef.type == 6) {
                        GSFunction funCall = (GSFunction) funRef;
                        // 创建函数域
                        addEnv(new Env("function"));
                        callFunction(funCall, params);
                    } else if (funRef.type == 9) {
                        // 本地函数不需要创建域，因为不会操作操作数栈
                        GSNativeFunction funCall = (GSNativeFunction) funRef;
                        // 调用本地函数需要手动设置返回值
                        runStack.push(funCall.call(params));
                    }
                    break;
                }
                case 0x11: {  // invokeMember
                    int num = bytes[1];
                    Vector params = null;
                    if (num > 0) {
                        params = new Vector();
                        do {
                            params.insertElementAt(runStack.pop(), 0);
                            --num;
                        } while (num > 0);
                    }
                    GSValue funRef = runStack.pop();
                    GSObject objRef = (GSObject) runStack.pop();
                    // 调用函数时要创建函数域
                    if (funRef.type == 6) {  //
                        // 创建函数域
                        addEnv(new Env("function"));
                        // 入参this
                        setNearEnvVariable("this", objRef);
                        // 调用函数
                        callFunction((GSFunction) funRef, params);
                    } else if (funRef.type == 9) {
                        GSNativeFunction funCall = (GSNativeFunction) funRef;
                        // 调用本地函数需要手动设置返回值
                        runStack.push(funCall.call(objRef, params));
                    }
                    break;
                }
                case 0x12: {  // jump
                    int line = bytes[1];
                    ip = ip + line - 1;
                    break;
                }
                case 0x13: {  // loop_jump
                    restNearLoopEnv();
                    ip = ip + bytes[1] - 1;
                    break;
                }
                case 0x14: {  // lda_null
                    runStack.push(GSNull.NULL);
                    break;
                }
                case 0x15: {  // new
                    String type = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    GSValue value = GSNull.NULL;
                    if ("Object".equals(type)) {
                        value = new GSObject();
                    } else if ("Array".equals(type)) {
                        value = new GSArray();
                    }
                    runStack.push(value);
                    break;
                }
                case 0x16: {  // pop
                    runStack.pop();
                    break;
                }
                case 0x17: {  // popenv
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    if ("loop".equals(name)) {
                        restNearLoopEnv();
                    } else {
                        removeLastEnv();
                    }
                    break;
                }
                case 0x18: {  // pushenv
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    addEnv(new Env(name));
                    break;
                }
                case 0x19: {  // putfield
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    GSValue value = runStack.pop();
                    GSObject obj = (GSObject) runStack.pop();
                    obj.setProperty(name, value);
                    break;
                }
                case 0x1A: {  // putfieldExpr
                    GSValue expr = runStack.pop();
                    GSValue value = runStack.pop();
                    GSObject ref = (GSObject) runStack.pop();
                    ref.setProperty(expr.getStringValue(), value);
                    break;
                }
                case 0x1B: {  // rela_op
                    int type = bytes[1];
                    GSValue v2 = runStack.pop();
                    switch (type) {
                        case 0x01: {
                            GSValue v1 = runStack.pop();
                            runStack.push(new GSInt(v1.getIntValue() & v2.getIntValue()));
                            break;
                        }
                        case 0x02: {
                            GSValue v1 = runStack.pop();
                            runStack.push(new GSInt(v1.getIntValue() | v2.getIntValue()));
                            break;
                        }
                        case 0x03: {
                            GSValue v1 = runStack.pop();
                            runStack.push(new GSInt(v1.getIntValue() ^ v2.getIntValue()));
                            break;
                        }
                        case 0x04: {
                            runStack.push(new GSInt(~v2.getIntValue()));
                            break;
                        }
                        case 0x05: {
                            GSValue v1 = runStack.pop();
                            runStack.push(GSBool.getGSBool(v1.getBoolean() && v2.getBoolean()));
                            break;
                        }
                        case 0x06: {
                            GSValue v1 = runStack.pop();
                            runStack.push(GSBool.getGSBool(v1.getBoolean() || v2.getBoolean()));
                            break;
                        }
                        case 0x07: {
                            runStack.push(GSBool.getGSBool(!v2.getBoolean()));
                            break;
                        }
                    }
                    break;
                }
                case 0x1C: {  // return
                    // 销毁函数域
                    restNearFunctionEnv();
                    return;
                }
                case 0x1D: {  // store
                    String name = (String) STRING_CONSTANT_POOL.elementAt(bytes[1]);
                    setVariable(name, runStack.pop());
                    break;
                }
                case 0x1E: {  // swap
                    runStack.swapTopTwo();
                    break;
                }
            }
        }
    }

    /**
     * 调用全局域里面定义的的函数
     *
     * @param funName
     */
    public void callGlobalFunction(String funName, Vector args) {
        if (gEnv.values.containsKey(funName)) {
            Vector params = null;
            GSValue value = (GSValue) gEnv.values.get(funName);
            if (args != null) {
                params = new Vector();
                // 转换参数，这里暂时不转换数组
                for (int i = 0; i < args.size(); ++i) {
                    Object v = args.elementAt(i);
                    if (v instanceof GSValue) {
                        params.addElement(v);
                    } else if (v instanceof String) {
                        params.addElement(new GSStr((String) v));
                    } else if (v instanceof Integer) {
                        params.addElement(new GSInt(((Integer) v).intValue()));
                    } else if (v instanceof Float) {
                        params.addElement(new GSFloat(((Float) v).floatValue()));
                    } else if (v instanceof Boolean) {
                        params.addElement(GSBool.getGSBool(((Boolean) v).booleanValue()));
                    } else {
                        params.addElement(GSNull.NULL);
                    }
                }
            }
            if (value.type == 6) {
                addEnv(new Env("function"));
                // 因为里面定义好的函数都有return，不需要手动销毁
                callFunction((GSFunction) value, params);
                // 不返回结果
                runStack.pop();
            } else if (value.type == 9) {
                GSNativeFunction funRef = (GSNativeFunction) value;
                funRef.call(params);
                runStack.pop();
            }
        }
    }

    /**
     * 供外部环境调用脚本函数
     *
     * @param fun
     * @param args
     */
    public void externalCallFunction(GSFunction fun, Vector args) {
        Vector params = null;
        if (args != null) {
            params = new Vector();
            // 转换参数，这里暂时不转换数组
            for (int i = 0; i < args.size(); ++i) {
                Object v = args.elementAt(i);
                if (v instanceof GSValue) {
                    params.addElement(v);
                } else if (v instanceof String) {
                    params.addElement(new GSStr((String) v));
                } else if (v instanceof Integer) {
                    params.addElement(new GSInt(((Integer) v).intValue()));
                } else if (v instanceof Float) {
                    params.addElement(new GSFloat(((Float) v).floatValue()));
                } else if (v instanceof Boolean) {
                    params.addElement(GSBool.getGSBool(((Boolean) v).booleanValue()));
                } else {
                    params.addElement(GSNull.NULL);
                }
            }
        }
        addEnv(new Env("function"));
        // 因为里面定义好的函数都有return，不需要手动销毁
        callFunction(fun, params);
        // 不返回结果
        runStack.pop();
    }


    /**
     * 执行字节码 将字节码封装为匿名函数执行
     *
     * @param codes 字节码
     */
    public void eval(String[] codes) {
        GSFunction fun;
        fun = getFunctionFromText("anonymous", codes);
        callFunction(fun, null);
    }

    /**
     * 从字节码数组获取函数
     *
     * @param name
     * @param codes
     * @return
     */
    public static GSFunction getFunctionFromText(String name, String[] codes) {
        String[][] cover = new String[codes.length][];
        for (int i = 0; i < cover.length; ++i) {
            int start = 0;
            int end = 0;
            end = codes[i].indexOf(' ', start);
            String code;
            if (end == -1) {
                code = codes[i];
            } else {
                code = codes[i].substring(start, end);
            }
            // 单指令
            if (isCodeSet(OPERAND_ZERO, code)) {
                cover[i] = new String[]{codes[i]};
            } else if (isCodeSet(OPERAND_ONE, code)) {
                String v1 = codes[i].substring(end + 1);
                cover[i] = new String[]{code, v1};
            } else if (isCodeSet(OPERAND_TWO, code)) {
                start = end + 1;
                end = codes[i].indexOf(' ', start);
                String v1 = codes[i].substring(start, end);
                String v2 = codes[i].substring(end + 1);
                cover[i] = new String[]{code, v1, v2};
            }
        }
        return new GSFunction(name, cover);
    }

    /**
     * 从流中加载函数并运行
     *
     * @param stream
     */
    public void runFunctionFromStream(DataInputStream stream) {
        GSFunction fun = Interpreter.getFunctionFromStream("anonymous", stream);
        callFunction(fun, null);
    }

    /**
     * 判断是否指令集合
     *
     * @param codes
     * @param code
     * @return
     */
    private static boolean isCodeSet(String[] codes, String code) {
        for (int i = 0; i < codes.length; ++i) {
            if (codes[i].equals(code)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 从流中获取函数
     *
     * @param name
     * @param stream
     * @return
     */
    public static GSFunction getFunctionFromStream(String name, DataInputStream stream) {
        int[][] byteCode = null;
        try {
            // 首先读取魔数
            int magic = stream.readInt();
            // 读取指令长度
            int cLen = stream.readInt();
            // 创建指令容器
            byteCode = new int[cLen][];
            // 循环转换数据
            for (int i = 0; i < cLen; ++i) {
                byte code = stream.readByte();
                switch (code) {
                    case 0x1E:
                    case 0x1C:
                    case 0x1A:
                    case 0x16:
                    case 0x14:
                    case 0x0F:
                    case 0x09:
                    case 0x06:
                    case 0x04:
                    case 0x03:
                    case 0x02: {  // 单指令
                        byteCode[i] = new int[]{code};
                        break;
                    }
                    case 0x13:
                    case 0x12:
                    case 0x11:
                    case 0x10:
                    case 0x0A: {  // 一个操作数的指令，带一个int
                        int v1 = stream.readInt();
                        byteCode[i] = new int[]{code, v1};
                        break;
                    }
                    case 0x1B:
                    case 0x07:
                    case 0x01: {  // 一个操作数的指令，带一个byte
                        int v1 = stream.readByte();
                        byteCode[i] = new int[]{code, v1};
                        break;
                    }
                    case 0x1D:
                    case 0x19:
                    case 0x18:
                    case 0x17:
                    case 0x15:
                    case 0x0E:
                    case 0x08: {  // 一个操作数的指令，带字符串
                        int len = stream.readInt();
                        byte[] bytes = new byte[len];
                        stream.readFully(bytes);
                        String ident = new String(bytes, "UTF-8");
                        int offset = getStringConstantPool(ident);
                        byteCode[i] = new int[]{code, offset};
                        break;
                    }
                    case 0x05: {  // const指令
                        byte type = stream.readByte();
                        switch (type) {
                            case 0x04:
                            case 0x01: {
                                int len = stream.readInt();
                                byte[] bytes = new byte[len];
                                stream.readFully(bytes);
                                String ident = new String(bytes, "UTF-8");
                                int offset = getStringConstantPool(ident);
                                byteCode[i] = new int[]{code, type, offset};
                                break;
                            }
                            case 0x02: {
                                int value = stream.readInt();
                                byteCode[i] = new int[]{code, type, value};
                                break;
                            }
                            case 0x03: {
                                float value = stream.readFloat();
                                int offset = getFloatConstantPool(value);
                                byteCode[i] = new int[]{code, type, offset};
                                break;
                            }
                            case 0x05: {
                                int value = stream.readByte();
                                byteCode[i] = new int[]{code, type, value};
                                break;
                            }
                        }
                        break;
                    }
                    case 0x0B: {  // fstore
                        int len = stream.readInt();
                        byte[] bytes = new byte[len];
                        stream.readFully(bytes);
                        String ident = new String(bytes, "UTF-8");
                        int offset = getStringConstantPool(ident);
                        int index = stream.readInt();
                        byteCode[i] = new int[]{code, offset, index};
                        break;
                    }
                    case 0x0D:  // fundefload
                    case 0x0C: {  // fundef
                        int num = stream.readInt();
                        int len = stream.readInt();
                        byte[] bytes = new byte[len];
                        stream.readFully(bytes);
                        String ident = new String(bytes, "UTF-8");
                        int offset = getStringConstantPool(ident);
                        byteCode[i] = new int[]{code, num, offset};
                        break;
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new GSFunction(name, byteCode);
    }

    /**
     * 设置字符串到常量池
     *
     * @return
     */
    private static int getStringConstantPool(String value) {
        if (STRING_CONSTANT_POOL.contains(value)) {
            return STRING_CONSTANT_POOL.indexOf(value);
        } else {
            STRING_CONSTANT_POOL.addElement(value);
            return STRING_CONSTANT_POOL.size() - 1;
        }
    }

    /**
     * 设置浮点数常量池
     *
     * @return
     */
    private static int getFloatConstantPool(float value) {
        Float f = new Float(value);
        if (FLOAT_CONSTANT_POOL.contains(f)) {
            return FLOAT_CONSTANT_POOL.indexOf(f);
        } else {
            FLOAT_CONSTANT_POOL.addElement(f);
            return FLOAT_CONSTANT_POOL.size() - 1;
        }
    }

}
