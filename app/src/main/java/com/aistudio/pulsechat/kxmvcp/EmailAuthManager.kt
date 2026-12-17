package com.aistudio.pulsechat.kxmrcp

import android.util.Patterns
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

object AuthPasswordValidator {
    fun validate(password: String): String? {
        if (password.length < 8) {
            return "ፓስወርድ ቢያንስ 8 ቁምፊዎች መሆን አለበት።"
        }
        if (!password.any { it.isUpperCase() }) {
            return "ፓስወርድ ቢያንስ አንድ ትልቅ ፊደል (A-Z) ማካተት አለበት።"
        }
        if (!password.any { it.isLowerCase() }) {
            return "ፓስወርድ ቢያንስ አንድ ትንሽ ፊደል (a-z) ማካተት አለበት።"
        }
        if (!password.any { it.isDigit() }) {
            return "ፓስወርድ ቢያንስ አንድ ቁጥር (0-9) ማካተት አለበት።"
        }
        if (!password.any { !it.isLetterOrDigit() }) {
            return "ፓስወርድ ቢያንስ አንድ ልዩ ምልክት (እንደ @, #, !, $) ማካተት አለበት።"
        }
        return null
    }
}

class EmailAuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun signUpWithEmail(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "ትክክለኛ ኢሜይል ያስገቡ።")
            return
        }
        val passwordError = AuthPasswordValidator.validate(password)
        if (passwordError != null) {
            onResult(false, passwordError)
            return
        }

        auth.createUserWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    task.result?.user?.sendEmailVerification()
                    onResult(true, "መለያ ተፈጥሯል። የማረጋገጫ ሊንክ ወደ ኢሜይልዎ ተልኳል።")
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "መመዝገብ አልተሳካም።")
                }
            }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "ትክክለኛ ኢሜይል ያስገቡ።")
            return
        }
        if (password.isBlank()) {
            onResult(false, "ፓስወርድ ያስገቡ።")
            return
        }

        auth.signInWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "በተሳካ ሁኔታ ገብተዋል።")
                } else {
                    onResult(false, "ኢሜይል ወይም ፓስወርድ የተሳሳተ ነው።")
                }
            }
    }

    fun sendPasswordReset(
        email: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "ትክክለኛ ኢሜይል ያስገቡ።")
            return
        }
        auth.sendPasswordResetEmail(cleanEmail)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "ፓስወርድ መቀየሪያ ሊንክ ወደ ኢሜይልዎ ተልኳል።")
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "ሊንክ መላክ አልተሳካም።")
                }
            }
    }
}
