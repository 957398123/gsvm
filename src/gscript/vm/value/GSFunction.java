package gscript.vm.value;

/**
 * 函数实现，暂时不实现闭包
 */
public class GSFunction extends GSObject {

    /**
     * 函数名称
     */
    public String name;

    /**
     * 函数指令
     */
    public String[][] codes;
    
    /**
     * 函数指令
     */
    public int[][] bcodes;
    
    /**
     * 函数指令格式
     */
    public boolean isClassFormat = false;
    
    /**
     * 打印信息
     */
    public String print;

    public GSFunction(String name, String[][] codes) {
        this.type = 6;
        this.name = name;
        this.codes = codes;
        print = "ƒ " + name + "(){}";
    }
    
    public GSFunction(String name, int[][] codes) {
        this.type = 6;
        this.name = name;
        this.bcodes = codes;
        this.isClassFormat = true;
        print = "ƒ " + name + "(){}";
    }

    public String getStringValue() {
        return print;
    }
}
