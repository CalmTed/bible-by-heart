package com.calmted.biblebyheart.ui.kit

import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.InputMethodManager
import android.widget.EditText

/** Puts the cursor in the field and brings up the keyboard, once the field is on the screen. */
fun EditText.openKeyboard() {
    post {
        requestFocus()
        context.getSystemService(InputMethodManager::class.java)?.showSoftInput(this, 0)
    }
}

/** Runs [action] after every change of the text, such as a form checking what it holds. */
fun EditText.onTextEdited(action: () -> Unit) {
    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) = action()
    })
}
