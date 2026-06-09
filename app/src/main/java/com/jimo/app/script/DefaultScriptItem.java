package com.jimo.app.script;

public class DefaultScriptItem {

    public final String id;
    public final String title;
    public final String description;
    public final String code;

    public DefaultScriptItem(String id, String title, String description, String code) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.code = code;
    }

    public String catalogRef() {
        return ScriptRef.catalog(id);
    }
}
