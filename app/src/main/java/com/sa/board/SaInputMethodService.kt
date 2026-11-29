package com.sa.board

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.InputConnection

class SaInputMethodService : InputMethodService() {
    override fun onCreateInputView(): View = SaKeyboardView(this).apply { setService(this@SaInputMethodService) }
    fun type(value: String) { currentInputConnection?.commitText(value, 1) }
    fun delete() {
        val ic: InputConnection = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingText(1, 0)
    }
    fun enter() {
        val ic = currentInputConnection ?: return
        ic.sendKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ENTER))
    }
}
