package com.jimo.app.editor;

import android.os.Bundle;

import androidx.annotation.NonNull;

import io.github.rosemoe.sora.lang.EmptyLanguage;
import io.github.rosemoe.sora.lang.completion.CompletionHelper;
import io.github.rosemoe.sora.lang.completion.CompletionItem;
import io.github.rosemoe.sora.lang.completion.CompletionPublisher;
import io.github.rosemoe.sora.lang.completion.SimpleCompletionItem;
import io.github.rosemoe.sora.text.CharPosition;
import io.github.rosemoe.sora.text.ContentReference;
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme;

import java.util.ArrayList;
import java.util.List;

/**
 * 简单的 Lua 语言支持
 * 提供代码补全功能
 */
public class SimpleLuaLanguage extends EmptyLanguage {

    // Lua 关键字
    private static final String[] KEYWORDS = {
        "and", "break", "do", "else", "elseif", "end", "false", "for", "function",
        "if", "in", "local", "nil", "not", "or", "repeat", "return", "then",
        "true", "until", "while"
    };

    // Lua 内置函数
    private static final String[] BUILTIN_FUNCTIONS = {
        "assert", "collectgarbage", "dofile", "error", "getmetatable", "ipairs",
        "load", "loadfile", "next", "pairs", "pcall", "print", "rawequal",
        "rawget", "rawlen", "rawset", "require", "select", "setmetatable",
        "tonumber", "tostring", "type", "xpcall"
    };

    // 自定义函数（内存操作）
    private static final String[] CUSTOM_FUNCTIONS = {
        "connect", "setMemoryArea", "search", "write", "improve",
        "clearResults", "getResultCount", "readAddr", "writeAddr",
        "freeze", "startFreeze", "stopFreeze", "getModuleBase",
        "jump", "sleep"
    };

    // TYPE 常量
    private static final String[] TYPE_CONSTANTS = {
        "TYPE.BYTE", "TYPE.WORD", "TYPE.DWORD", "TYPE.QWORD", 
        "TYPE.FLOAT", "TYPE.DOUBLE"
    };

    // AREA 常量
    private static final String[] AREA_CONSTANTS = {
        "AREA.ALL", "AREA.JAVA_HEAP", "AREA.C_HEAP", "AREA.C_ALLOC",
        "AREA.ANONYMOUS", "AREA.JAVA", "AREA.STACK", "AREA.CODE_APP"
    };

    @Override
    public void requireAutoComplete(@NonNull ContentReference content, 
                                    @NonNull CharPosition position, 
                                    @NonNull CompletionPublisher publisher, 
                                    @NonNull Bundle extraArguments) {
        // 获取当前输入的前缀
        String prefix = CompletionHelper.computePrefix(content, position, this::isIdentifierPart);
        
        List<CompletionItem> items = new ArrayList<>();
        
        // 如果前缀为空或很短，显示所有常用项
        if (prefix.length() == 0) {
            // 空前缀时显示最常用的提示
            items.add(new SimpleCompletionItem("if", EditorColorScheme.KEYWORD, "if"));
            items.add(new SimpleCompletionItem("for", EditorColorScheme.KEYWORD, "for"));
            items.add(new SimpleCompletionItem("function", EditorColorScheme.KEYWORD, "function"));
            items.add(new SimpleCompletionItem("local", EditorColorScheme.KEYWORD, "local"));
            items.add(new SimpleCompletionItem("print()", EditorColorScheme.FUNCTION_NAME, "print"));
            items.add(new SimpleCompletionItem("connect()", EditorColorScheme.FUNCTION_NAME, "connect"));
            items.add(new SimpleCompletionItem("search()", EditorColorScheme.FUNCTION_NAME, "search"));
            items.add(new SimpleCompletionItem("write()", EditorColorScheme.FUNCTION_NAME, "write"));
        } else {
            String lowerPrefix = prefix.toLowerCase();
            
            // 添加关键字
            for (String keyword : KEYWORDS) {
                if (keyword.toLowerCase().startsWith(lowerPrefix)) {
                    items.add(new SimpleCompletionItem(
                        keyword, 
                        EditorColorScheme.KEYWORD, 
                        keyword
                    ));
                }
            }
            
            // 添加内置函数
            for (String func : BUILTIN_FUNCTIONS) {
                if (func.toLowerCase().startsWith(lowerPrefix)) {
                    items.add(new SimpleCompletionItem(
                        func + "()", 
                        EditorColorScheme.FUNCTION_NAME,
                        func
                    ));
                }
            }
            
            // 添加自定义函数
            for (String func : CUSTOM_FUNCTIONS) {
                if (func.toLowerCase().startsWith(lowerPrefix)) {
                    items.add(new SimpleCompletionItem(
                        func + "()", 
                        EditorColorScheme.FUNCTION_NAME, 
                        func
                    ));
                }
            }
            
            // 添加 TYPE 常量
            for (String constant : TYPE_CONSTANTS) {
                if (constant.toLowerCase().startsWith(lowerPrefix) || 
                    constant.toLowerCase().contains(lowerPrefix)) {
                    items.add(new SimpleCompletionItem(
                        constant, 
                        EditorColorScheme.LITERAL,
                        constant
                    ));
                }
            }
            
            // 添加 AREA 常量
            for (String constant : AREA_CONSTANTS) {
                if (constant.toLowerCase().startsWith(lowerPrefix) || 
                    constant.toLowerCase().contains(lowerPrefix)) {
                    items.add(new SimpleCompletionItem(
                        constant, 
                        EditorColorScheme.LITERAL,
                        constant
                    ));
                }
            }
        }
        
        // 添加项目并触发更新
        publisher.addItems(items);
        publisher.updateList();
    }

    /**
     * 判断字符是否是标识符的一部分
     */
    private boolean isIdentifierPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '.';
    }
}
