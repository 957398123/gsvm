package gscript.vm;

import java.util.Hashtable;

public class Env {
    /**
     * function,block,loop
     */
    public String name;

    public Hashtable values = new Hashtable();

    public Env(String name){
        this.name = name;
    }
}
