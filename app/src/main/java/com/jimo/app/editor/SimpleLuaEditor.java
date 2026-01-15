package com.jimo.app.editor;

import android.content.Context;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.Log;

import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion;

/**
 * 简化的 Lua 编辑器
 * 基于 Sora Editor
 * 功能：行号显示、语法高亮、代码提示、缩放
 */
public class SimpleLuaEditor extends CodeEditor {
    
    public SimpleLuaEditor(Context context) {
        super(context);
        initEditor();
    }

    public SimpleLuaEditor(Context context, AttributeSet attrs) {
        super(context, attrs);
        initEditor();
    }

    public SimpleLuaEditor(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initEditor();
    }

    private void initEditor() {
        // ===== 设置 Lua 语言支持（代码补全） =====
        setEditorLanguage(new SimpleLuaLanguage());
        
        // ===== 基础设置 =====
        // 设置等宽字体
        setTypefaceText(Typeface.MONOSPACE);
        
        // 设置文本大小（14sp）
        setTextSize(14);
        
        // 显示行号
        setLineNumberEnabled(true);
        
        // 不自动换行
        setWordwrap(false);
        
        // ===== 交互功能 =====
        // 启用双指缩放
        setScalable(true);
        
        // 高亮当前行
        setHighlightCurrentLine(true);
        
        // ===== 代码补全设置 =====
        // 获取补全组件并配置
        EditorAutoCompletion completion = getComponent(EditorAutoCompletion.class);
        if (completion != null) {
            completion.setEnabled(true);
            Log.d("SimpleLuaEditor", "代码补全已启用");
        } else {
            Log.w("SimpleLuaEditor", "无法获取补全组件");
        }
        
        // ===== 撤销/重做（默认已启用） =====
        // Sora Editor 默认支持撤销/重做
    }

    /**
     * 设置文本内容
     */
    public void setTextContent(String text) {
        setText(text);
    }

    /**
     * 获取文本内容
     */
    public String getTextContent() {
        return getText().toString();
    }

    /**
     * 添加自定义函数名到代码提示
     * Note: Sora Editor 的 Lua 语言支持已内置常见函数，可以扩展
     */
    public void addCustomNames(String[] names) {
        // Sora Editor 的 LuaLanguage 已经内置了代码补全
        // 如需自定义，可以创建自定义 Language 类
    }

    /**
     * 添加包和方法到代码提示
     * Note: Sora Editor 支持通过自定义 Language 实现
     */
    public void addPackage(String packageName, String[] methods) {
        // Sora Editor 的补全功能已内置
        // 可通过创建自定义 CompletionProvider 实现
    }

    /**
     * 撤销
     */
    public void performUndo() {
        if (canUndo()) {
            undo();
        }
    }

    /**
     * 重做
     */
    public void performRedo() {
        if (canRedo()) {
            redo();
        }
    }

    /**
     * 是否可以撤销
     */
    @Override
    public boolean canUndo() {
        return super.canUndo();
    }

    /**
     * 是否可以重做
     */
    @Override
    public boolean canRedo() {
        return super.canRedo();
    }

    /**
     * 手动触发代码补全
     */
    public void showAutoCompletion() {
        EditorAutoCompletion completion = getComponent(EditorAutoCompletion.class);
        if (completion != null && completion.isEnabled()) {
            completion.requireCompletion();
            Log.d("SimpleLuaEditor", "手动触发补全");
        } else {
            Log.w("SimpleLuaEditor", "补全组件未启用或不可用");
        }
    }
}
