package com.aistudio.pulsechat.kxmvcp

import android.util.Patterns
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

object AuthPasswordValidator {
    fun validate(password: String): String? {
        if (password.length < 8) {
            return "Password must be at least 8 characters."
        }
        if (!password.any { it.isUpperCase() }) {
            return "Password must include at least one uppercase letter (A-Z)."
        }
        if (!password.any { it.isLowerCase() }) {
            return "Password must include at least one lowercase letter (a-z)."
        }
        if (!password.any { it.isDigit() }) {
            return "Password must include at least one number (0-9)."
        }
        if (!password.any { !it.isLetterOrDigit() }) {
            return "Password must include at least one special character (e.g. @, #, !, $)."
        }
        return null
    }
}

class EmailAuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isCurrentUserVerified(): Boolean = auth.currentUser?.isEmailVerified == true

    fun signUpWithEmail(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.")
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
                    val user = task.result?.user
                    user?.sendEmailVerification()?.addOnCompleteListener { verifyTask ->
                        auth.signOut()
                        if (verifyTask.isSuccessful) {
                            onResult(
                                true,
                                "Account created! Verification link sent to $cleanEmail. Please verify your email, then Sign In."
                            )
                        } else {
                            onResult(
                                true,
                                "Account created! Please check $cleanEmail and verify before signing in."
                            )
                        }
                    } ?: run {
                        auth.signOut()
                        onResult(true, "Account created! Please verify your email before signing in.")
                    }
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "Sign up failed.")
                }
            }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        onResult: (Boolean, String, Boolean) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.", false)
            return
        }
        if (password.isBlank()) {
            onResult(false, "Please enter your password.", false)
            return
        }

        auth.signInWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    onResult(false, task.exception?.localizedMessage ?: "Invalid email or password.", false)
                    return@addOnCompleteListener
                }
                val user = auth.currentUser
                if (user == null) {
                    onResult(false, "Authentication session error.", false)
                    return@addOnCompleteListener
                }
                user.reload().addOnCompleteListener { reloadTask ->
                    if (!reloadTask.isSuccessful) {
                        onResult(
                            false,
                            reloadTask.exception?.localizedMessage ?: "Could not check email verification status.",
                            false
                        )
                        return@addOnCompleteListener
                    }
                    if (user.isEmailVerified) {
                        onResult(true, "Email verified. Signed in successfully.", false)
                    } else {
                        auth.signOut()
                        onResult(
                            false,
                            "Email not verified yet. Open your inbox/spam for $cleanEmail, tap the verification link, then Sign In again.",
                            true
                        )
                    }
                }
            }
    }

    fun resendVerificationEmail(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val activeUser = auth.currentUser
        if (activeUser != null) {
            activeUser.reload().addOnCompleteListener {
                if (activeUser.isEmailVerified) {
                    onResult(true, "Your email is already verified! Tap Sign In now.")
                } else {
                    activeUser.sendEmailVerification().addOnCompleteListener { sendTask ->
                        if (sendTask.isSuccessful) {
                            onResult(true, "Verification email resent to ${activeUser.email ?: email.trim()}.")
                        } else {
                            onResult(false, sendTask.exception?.localizedMessage ?: "Failed to resend verification email.")
                        }
                    }
                }
            }
            return
        }

        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() || password.isBlank()) {
            onResult(false, "Enter your email and password first to resend verification.")
            return
        }
        auth.signInWithEmailAndPassword(cleanEmail, password).addOnCompleteListener { signTask ->
            if (!signTask.isSuccessful || auth.currentUser == null) {
                onResult(false, signTask.exception?.localizedMessage ?: "Could not verify credentials.")
                return@addOnCompleteListener
            }
            val u = auth.currentUser!!
            u.reload().addOnCompleteListener {
                if (u.isEmailVerified) {
                    onResult(true, "Your email is already verified! Tap Sign In now.")
                } else {
                    u.sendEmailVerification().addOnCompleteListener { sendTask ->
                        auth.signOut()
                        if (sendTask.isSuccessful) {
                            onResult(true, "Verification email resent to $cleanEmail.")
                        } else {
                            onResult(false, sendTask.exception?.localizedMessage ?: "Failed to resend verification email.")
                        }
                    }
                }
            }
        }
    }

    fun sendPasswordReset(
        email: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.")
            return
        }
        auth.sendPasswordResetEmail(cleanEmail)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "Password reset link sent to your email.")
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "Failed to send reset link.")
                }
            }
    }

    fun reauthenticateCurrentUser(
        currentPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val user = auth.currentUser
        val currentEmail = user?.email?.trim().orEmpty()
        if (user == null || currentEmail.isBlank()) {
            onResult(false, "No signed-in account found.")
            return
        }
        if (currentPassword.isBlank()) {
            onResult(false, "Please enter your current password to verify account security.")
            return
        }
        val credential = EmailAuthProvider.getCredential(currentEmail, currentPassword)
        user.reauthenticate(credential).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                onResult(true, "Current password verified.")
            } else {
                onResult(false, task.exception?.localizedMessage ?: "Current password is incorrect.")
            }
        }
    }

    fun updateUserPasswordSecurely(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val passError = AuthPasswordValidator.validate(newPassword)
        if (passError != null) {
            onResult(false, passError)
            return
        }
        if (newPassword != confirmPassword) {
            onResult(false, "New password and confirmation do not match.")
            return
        }
        if (newPassword == currentPassword) {
            onResult(false, "New password must be different from your current password.")
            return
        }
        reauthenticateCurrentUser(currentPassword) { ok, authMsg ->
            if (!ok) {
                onResult(false, authMsg)
                return@reauthenticateCurrentUser
            }
            val user = auth.currentUser ?: run {
                onResult(false, "Session expired. Please sign in again.")
                return@reauthenticateCurrentUser
            }
            user.updatePassword(newPassword).addOnCompleteListener { updateTask ->
                if (updateTask.isSuccessful) {
                    onResult(true, "Password updated securely!")
                } else {
                    onResult(false, updateTask.exception?.localizedMessage ?: "Failed to update password.")
                }
            }
        }
    }

    fun updateUserEmailSecurely(
        db: FirebaseFirestore,
        currentPassword: String,
        newEmailRaw: String,
        onResult: (Boolean, String, String) -> Unit
    ) {
        val cleanNewEmail = newEmailRaw.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanNewEmail).matches()) {
            onResult(false, "Please enter a valid new email address.", "")
            return
        }
        val user = auth.currentUser
        if (user == null) {
            onResult(false, "No signed-in account found.", "")
            return
        }
        if (cleanNewEmail.equals(user.email?.trim(), ignoreCase = true)) {
            onResult(false, "This is already your current email address.", "")
            return
        }
        reauthenticateCurrentUser(currentPassword) { ok, authMsg ->
            if (!ok) {
                onResult(false, authMsg, "")
                return@reauthenticateCurrentUser
            }
            val activeUser = auth.currentUser ?: run {
                onResult(false, "Session expired. Please sign in again.", "")
                return@reauthenticateCurrentUser
            }
            activeUser.verifyBeforeUpdateEmail(cleanNewEmail).addOnCompleteListener { verifyUpdateTask ->
                if (verifyUpdateTask.isSuccessful) {
                    db.collection("users").document(activeUser.uid)
                        .set(
                            mapOf(
                                "pendingEmail" to cleanNewEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                    onResult(
                        true,
                        "Verification link sent to $cleanNewEmail. Tap the link in your new inbox to complete the email change; your account data remains safe.",
                        cleanNewEmail
                    )
                } else {
                    onResult(
                        false,
                        verifyUpdateTask.exception?.localizedMessage ?: "Failed to send email update verification.",
                        ""
                    )
                }
            }
        }
    }
}
