package com.calmted.biblebyheart.account

import android.view.View
import android.widget.Toast
import com.calmted.biblebyheart.R

/** Says on screen that the person is signed in, from the screen of [view], then calls [done]. */
fun signedIn(view: View?, done: () -> Unit) {
    view?.let { Toast.makeText(it.context, R.string.sign_in_done, Toast.LENGTH_SHORT).show() }
    done()
}
