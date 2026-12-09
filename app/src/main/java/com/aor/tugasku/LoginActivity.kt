package com.aor.tugasku

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()

        // Sudah ada sesi login -> langsung ke halaman utama
        if (auth.currentUser != null) {
            navigateToMain()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        val tvRegisterLink = findViewById<TextView>(R.id.tvRegisterLink)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty()) {
                etEmail.error = "Email tidak boleh kosong"
                return@setOnClickListener
            }
            if (password.isEmpty()) {
                etPassword.error = "Password tidak boleh kosong"
                return@setOnClickListener
            }

            progressBar.visibility = View.VISIBLE
            btnLogin.isEnabled = false

            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    progressBar.visibility = View.GONE
                    btnLogin.isEnabled = true
                    if (task.isSuccessful) {
                        Toast.makeText(this, "Login berhasil!", Toast.LENGTH_SHORT).show()
                        navigateToMain()
                    } else {
                        Toast.makeText(
                            this,
                            "Login gagal: ${task.exception?.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
        }

        tvRegisterLink.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // Email yang sudah diketik di form login dibawa ke dialog reset
        tvForgotPassword.setOnClickListener {
            showResetPasswordDialog(etEmail.text.toString().trim())
        }
    }

    // ---------- RESET PASSWORD ----------
    private fun showResetPasswordDialog(prefillEmail: String) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_reset_password, null)
        val etResetEmail = view.findViewById<TextInputEditText>(R.id.etResetEmail)
        etResetEmail.setText(prefillEmail)

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton("Kirim", null)
            .setNegativeButton("Batal", null)
            .create()

        dialog.setOnShowListener {
            val btnSend = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            btnSend.setOnClickListener {
                val email = etResetEmail.text.toString().trim()

                if (email.isEmpty()) {
                    etResetEmail.error = "Email tidak boleh kosong"
                    return@setOnClickListener
                }
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    etResetEmail.error = "Format email tidak valid"
                    return@setOnClickListener
                }

                btnSend.isEnabled = false
                FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnCompleteListener { task ->
                        btnSend.isEnabled = true
                        if (task.isSuccessful) {
                            dialog.dismiss()
                            AlertDialog.Builder(this)
                                .setTitle("Email terkirim")
                                .setMessage(
                                    "Tautan reset password telah dikirim ke $email.\n\n" +
                                            "Cek kotak masuk, dan jika belum ada, cek juga folder spam."
                                )
                                .setPositiveButton("OK", null)
                                .show()
                        } else {
                            Toast.makeText(
                                this,
                                resetErrorMessage(task.exception),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            }
        }
        dialog.show()
    }

    private fun resetErrorMessage(e: Exception?): String = when (e) {
        is FirebaseAuthInvalidUserException -> "Gagal: email tidak terdaftar."
        is FirebaseAuthInvalidCredentialsException -> "Gagal: format email tidak valid."
        is FirebaseNetworkException -> "Gagal: tidak ada koneksi internet."
        else -> "Gagal mengirim email reset: ${e?.message}"
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}