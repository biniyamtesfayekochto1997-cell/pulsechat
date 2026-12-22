package com.aistudio.pulsechat.kxmvcp

import android.util.Patterns
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.tasks.await

object AuthPasswordValidator {
    fun validate(
        password: String,
        email: String = "",
        displayName: String = ""
    ): String? {
        val trimmed = password.trim()
        if (trimmed.length < 8) {
            return "Password must be at least 8 characters long."
        }
        if (!trimmed.any { it.isUpperCase() }) {
            return "Password must include at least one uppercase letter (A-Z)."
        }
        if (!trimmed.any { it.isLowerCase() }) {
            return "Password must include at least one lowercase letter (a-z)."
        }
        if (!trimmed.any { it.isDigit() }) {
            return "Password must include at least one number (0-9)."
        }
        if (!trimmed.any { !it.isLetterOrDigit() }) {
            return "Password must include at least one special character (e.g., @, #, !, $)."
        }

        val lowerPass = trimmed.lowercase()
        val blockedPatterns = listOf(
            "12345678", "123456789", "1234567890", "00000000", "11111111",
            "password", "password1", "pass@123", "qwerty123", "admin123"
        )
        if (blockedPatterns.any { lowerPass.contains(it) }) {
            return "Avoid common or predictable passwords like 12345678 or password."
        }

        val emailPrefix = email.substringBefore("@").trim().lowercase()
        if (emailPrefix.length >= 3 && lowerPass.contains(emailPrefix)) {
            return "Password must not contain your email name."
        }

        val nameParts = displayName.lowercase().split(" ", ".", "_", "-").filter { it.length >= 3 }
        if (nameParts.any { lowerPass.contains(it) }) {
            return "Password must not contain your name."
        }

        return null
    }
}

class EmailAuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isCurrentUserEmailVerified(): Boolean = auth.currentUser?.isEmailVerified == true

    fun signUpWithEmail(
        email: String,
        password: String,
        firstName: String = "",
        lastName: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        val cleanFirstName = firstName.trim()
        val cleanLastName = lastName.trim()

        if (cleanFirstName.isBlank()) {
            onResult(false, "Please enter your first name.")
            return
        }
        if (cleanLastName.isBlank()) {
            onResult(false, "Please enter your last name.")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.")
            return
        }
        val fullDisplayName = "$cleanFirstName$cleanLastName".trim()
        val passwordError = AuthPasswordValidator.validate(
            password = password,
            email = cleanEmail,
            displayName = fullDisplayName
        )
        if (passwordError != null) {
            onResult(false, passwordError)
            return
        }

        auth.createUserWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val createdUser = task.result?.user
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(fullDisplayName)
                        .build()

                    val updateProfileTask = createdUser?.updateProfile(profileUpdates)
                    val finishVerification = {
                        createdUser?.sendEmailVerification()
                            ?.addOnCompleteListener { verifyTask ->
                                if (verifyTask.isSuccessful) {
                                    onResult(
                                        true,
                                        "Account created for $fullDisplayName. A verification link has been sent to your email. Please verify your email before signing in."
                                    )
                                } else {
                                    onResult(
                                        true,
                                        "Account created for $fullDisplayName, but we couldn't send the verification email. Please try again."
                                    )
                                }
                            } ?: onResult(
                            true,
                            "Account created for $fullDisplayName."
                        )
                    }

                    if (updateProfileTask != null) {
                        updateProfileTask.addOnCompleteListener { finishVerification() }
                    } else {
                        finishVerification()
                    }
                } else {
                    onResult(
                        false,
                        task.exception?.localizedMessage ?: "Sign up failed. Please try again."
                    )
                }
            }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        requireVerifiedEmail: Boolean = true,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.")
            return
        }
        if (password.isBlank()) {
            onResult(false, "Please enter your password.")
            return
        }

        auth.signInWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    onResult(false, "Invalid email or password.")
                    return@addOnCompleteListener
                }

                val user = auth.currentUser
                if (user == null) {
                    onResult(false, "Could not retrieve user information.")
                    return@addOnCompleteListener
                }

                user.reload().addOnCompleteListener { reloadTask ->
                    if (!reloadTask.isSuccessful) {
                        onResult(false, "Could not verify account status. Please check your internet connection.")
                        return@addOnCompleteListener
                    }

                    if (requireVerifiedEmail && !user.isEmailVerified) {
                        user.sendEmailVerification()
                        auth.signOut()
                        onResult(
                            false,
                            "Your email is not verified yet. A new verification link has been sent—please verify and sign in."
                        )
                    } else {
                        onResult(true, "Signed in successfully.")
                    }
                }
            }
    }

    fun resendVerificationEmail(onResult: (Boolean, String) -> Unit) {
        val user = auth.currentUser
        if (user == null) {
            onResult(false, "Please sign in first.")
            return
        }
        user.sendEmailVerification().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                onResult(true, "Verification email resent.")
            } else {
                onResult(false, task.exception?.localizedMessage ?: "Failed to send verification email.")
            }
        }
    }

    fun signOut() {
        auth.signOut()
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
                    onResult(true, "A password reset link has been sent to your email.")
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "Failed to send reset link.")
                }
            }
    }

    /**
     * Note: Firebase Auth password reset emails only change the account sign-in password,
     * not a custom 2FA code. Keep 2FA code changes/disabling behind current 2FA verification.
     */
    fun sendTwoFactorResetEmail(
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
                    onResult(
                        true,
                        "A password reset link has been sent to $cleanEmail. Note: this resets your sign-in password, not your 2FA code."
                    )
                } else {
                    onResult(
                        false,
                        task.exception?.localizedMessage ?: "Failed to send password reset email."
                    )
                }
            }
    }

    suspend fun currentIdToken(forceRefresh: Boolean = false): String? {
        val user = auth.currentUser ?: return null
        return try {
            user.getIdToken(forceRefresh).await()?.token
        } catch (_: Exception) {
            null
        }
    }
}
