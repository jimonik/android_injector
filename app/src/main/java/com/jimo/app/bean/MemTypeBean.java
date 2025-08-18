package com.jimo.app.bean;

public class MemTypeBean {
    public String name;
    public int value;

    public MemTypeBean(String s, int i) {
        name=s;
        value=i;
    }

    public String getName() {
        return name;
    }

    public int getValue() {
        return value;
    }
}
