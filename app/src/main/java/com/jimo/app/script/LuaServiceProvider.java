package com.jimo.app.script;

import androidx.annotation.Nullable;

import com.bytecat.algui.ICommandService;

public interface LuaServiceProvider {

    @Nullable
    ICommandService getService();

    boolean connectSync(String packageName, int timeoutSeconds);

    void setService(@Nullable ICommandService service);
}
