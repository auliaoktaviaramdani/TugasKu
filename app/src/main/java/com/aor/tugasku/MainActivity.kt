package com.aor.tugasku

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private enum class TaskFilter { ALL, PENDING, DONE }

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: TaskAdapter
    private var listener: ListenerRegistration? = null

    private lateinit var rvTasks: RecyclerView
    private lateinit var tvEmptyState: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvUserEmail: TextView
    private lateinit var btnLogout: ImageButton
    private lateinit var fabAddTask: FloatingActionButton
    private lateinit var chipGroupFilter: ChipGroup
    private lateinit var btnFilter: ImageButton
    private lateinit var tvSummary: TextView
    private lateinit var tvPercent: TextView
    private lateinit var progressSummary: LinearProgressIndicator

    // Semua tugas dari listener; filter dijalankan di sisi aplikasi
    private var allTasks: List<Task> = emptyList()
    private var currentFilter = TaskFilter.ALL

    private val dateFormat =
        SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(
                    this,
                    "Izin notifikasi ditolak",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {

        // Memasang Splash Screen sebelum super.onCreate()
        val splashScreen = installSplashScreen()

        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        val needLogin = currentUser == null

        // Animasi logo saat Splash Screen keluar
        splashScreen.setOnExitAnimationListener { splashScreenView ->

            // Setelah animasi selesai: buang splash, lalu ke Login jika belum login
            fun finishSplash() {
                splashScreenView.remove()
                if (needLogin) navigateToLogin()
            }

            val root = splashScreenView.view as? FrameLayout
            if (root == null) {
                finishSplash()
                return@setOnExitAnimationListener
            }

            // Logo dipasang sendiri (tidak bergantung pada iconView,
            // karena di Android 12+ iconView bukan ImageView)
            val size = (160 * resources.displayMetrics.density).toInt()
            val logo = ImageView(this).apply {
                setImageResource(R.mipmap.ic_launcher)
                layoutParams = FrameLayout.LayoutParams(size, size, Gravity.CENTER)
                scaleX = 0.1f
                scaleY = 0.1f
            }
            root.addView(logo)

            // Animasi membesar dengan efek memantul
            logo.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(600)
                .setInterpolator(OvershootInterpolator(1.5f))
                .withEndAction {
                    // Tahan sebentar agar logo terlihat, lalu tutup splash
                    logo.postDelayed({ finishSplash() }, 300)
                }
                .start()
        }

        enableEdgeToEdge()

        if (currentUser == null) {
            // Pindah ke Login dilakukan setelah animasi splash selesai
            return
        }

        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                bars.left,
                bars.top,
                bars.right,
                bars.bottom
            )
            insets
        }

        db = FirebaseFirestore.getInstance()

        tvUserEmail = findViewById(R.id.tvUserEmail)
        btnLogout = findViewById(R.id.btnLogout)
        rvTasks = findViewById(R.id.rvTasks)
        tvEmptyState = findViewById(R.id.tvEmptyState)
        progressBar = findViewById(R.id.progressBar)
        fabAddTask = findViewById(R.id.fabAddTask)
        chipGroupFilter = findViewById(R.id.chipGroupFilter)
        btnFilter = findViewById(R.id.btnFilter)
        tvSummary = findViewById(R.id.tvSummary)
        tvPercent = findViewById(R.id.tvPercent)
        progressSummary = findViewById(R.id.progressSummary)

        tvUserEmail.text = currentUser.email

        btnLogout.setOnClickListener {
            auth.signOut()
            Toast.makeText(
                this,
                "Berhasil logout",
                Toast.LENGTH_SHORT
            ).show()
            navigateToLogin()
        }

        setupRecyclerView()
        setupFilter()
        listenToTasks(currentUser.uid)

        fabAddTask.setOnClickListener {
            showTaskDialog(null)
        }

        createNotificationChannel()
        requestNotificationPermission()
        fetchFcmToken()
    }

    private fun setupRecyclerView() {
        adapter = TaskAdapter(
            onToggleDone = { task, checked ->
                toggleDone(task, checked)
            },
            onEditClick = { task ->
                showTaskDialog(task)
            },
            onDeleteClick = { task ->
                confirmDeleteTask(task)
            }
        )

        rvTasks.layoutManager = LinearLayoutManager(this)
        rvTasks.adapter = adapter
    }

    // ---------- FILTER ----------
    private fun setupFilter() {

        // Chip filter
        chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> TaskFilter.PENDING
                R.id.chipDone -> TaskFilter.DONE
                else -> TaskFilter.ALL
            }

            applyFilter()
        }

        // Tombol ikon filter -> menu pilihan
        btnFilter.setOnClickListener {
            showFilterMenu(it)
        }
    }

    private fun showFilterMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)

        popup.menu.add(0, R.id.chipAll, 0, "Semua")
        popup.menu.add(0, R.id.chipPending, 1, "Belum selesai")
        popup.menu.add(0, R.id.chipDone, 2, "Selesai")

        popup.menu.setGroupCheckable(0, true, true)

        // Tandai pilihan yang sedang aktif
        val activeId = when (currentFilter) {
            TaskFilter.ALL -> R.id.chipAll
            TaskFilter.PENDING -> R.id.chipPending
            TaskFilter.DONE -> R.id.chipDone
        }

        popup.menu.findItem(activeId)?.isChecked = true

        popup.setOnMenuItemClickListener { item ->
            currentFilter = when (item.itemId) {
                R.id.chipPending -> TaskFilter.PENDING
                R.id.chipDone -> TaskFilter.DONE
                else -> TaskFilter.ALL
            }

            chipGroupFilter.check(item.itemId)
            applyFilter()
            true
        }

        popup.show()
    }

    // Tombol ungu penuh jika filter aktif, lavender jika "Semua"
    private fun updateFilterButton() {
        val active = currentFilter != TaskFilter.ALL

        btnFilter.setBackgroundResource(
            if (active) {
                R.drawable.bg_icon_button_active
            } else {
                R.drawable.bg_icon_button
            }
        )

        ImageViewCompat.setImageTintList(
            btnFilter,
            ColorStateList.valueOf(
                ContextCompat.getColor(
                    this,
                    if (active) R.color.white else R.color.tk_primary
                )
            )
        )
    }

    private fun applyFilter() {
        val filtered = when (currentFilter) {
            TaskFilter.ALL -> allTasks
            TaskFilter.PENDING -> allTasks.filter { !it.isDone }
            TaskFilter.DONE -> allTasks.filter { it.isDone }
        }

        updateFilterButton()
        adapter.submitList(filtered)

        if (filtered.isEmpty()) {
            tvEmptyState.text = when {
                allTasks.isEmpty() ->
                    "Belum ada tugas.\nKlik tombol (+) untuk menambah tugas baru."

                currentFilter == TaskFilter.PENDING ->
                    "Tidak ada tugas yang belum selesai.\nSemua tugas sudah beres!"

                else ->
                    "Belum ada tugas yang selesai."
            }

            tvEmptyState.visibility = View.VISIBLE
            rvTasks.visibility = View.GONE

        } else {
            tvEmptyState.visibility = View.GONE
            rvTasks.visibility = View.VISIBLE
        }
    }

    // ---------- RINGKASAN PROGRES ----------
    private fun updateSummary() {
        val total = allTasks.size
        val done = allTasks.count { it.isDone }
        val percent = if (total == 0) 0 else done * 100 / total

        tvSummary.text = "$done dari $total tugas selesai"
        tvPercent.text = "$percent%"

        progressSummary.setProgressCompat(percent, true)
    }

    // ---------- READ (REALTIME) ----------
    private fun listenToTasks(userId: String) {
        progressBar.visibility = View.VISIBLE

        listener = db.collection("tasks")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->

                progressBar.visibility = View.GONE

                if (error != null) {
                    Log.e("TugasKu", "Listener error", error)

                    Toast.makeText(
                        this,
                        "Error memuat data: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()

                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener

                allTasks = snapshot.documents
                    .mapNotNull { doc ->
                        doc.toObject(Task::class.java)?.also {
                            it.id = doc.id
                        }
                    }
                    // Belum selesai di atas, lalu deadline terdekat
                    .sortedWith(
                        compareBy<Task> { it.isDone }
                            .thenBy { it.deadline }
                    )

                updateSummary()
                applyFilter()
            }
    }

    // ---------- UPDATE: TANDAI SELESAI ----------
    private fun toggleDone(task: Task, checked: Boolean) {
        db.collection("tasks")
            .document(task.id)
            .update("isDone", checked)
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Gagal mengubah status: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    // ---------- CREATE & UPDATE: DIALOG ----------
    private fun showTaskDialog(taskToEdit: Task?) {

        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_task, null)

        val ivDialogIcon =
            dialogView.findViewById<ImageView>(R.id.ivDialogIcon)

        val tvDialogTitle =
            dialogView.findViewById<TextView>(R.id.tvDialogTitle)

        val tvDialogSubtitle =
            dialogView.findViewById<TextView>(R.id.tvDialogSubtitle)

        val etTitle =
            dialogView.findViewById<TextInputEditText>(R.id.etTitle)

        val etCourse =
            dialogView.findViewById<TextInputEditText>(R.id.etCourse)

        val etDeadline =
            dialogView.findViewById<TextInputEditText>(R.id.etDeadline)

        val btnCancel =
            dialogView.findViewById<MaterialButton>(R.id.btnCancel)

        val btnSave =
            dialogView.findViewById<MaterialButton>(R.id.btnSave)

        var selectedDeadline =
            taskToEdit?.deadline ?: System.currentTimeMillis()

        if (taskToEdit != null) {
            ivDialogIcon.setImageResource(R.drawable.ic_edit)
            tvDialogTitle.text = "Edit Tugas"
            tvDialogSubtitle.text = "Perbarui detail tugasmu"

            etTitle.setText(taskToEdit.title)
            etCourse.setText(taskToEdit.course)

            btnSave.text = "Simpan"

        } else {
            ivDialogIcon.setImageResource(R.drawable.ic_add)
            tvDialogTitle.text = "Tambah Tugas"
            tvDialogSubtitle.text = "Isi detail tugas kuliahmu"

            btnSave.text = "Tambah"
        }

        etDeadline.setText(
            dateFormat.format(Date(selectedDeadline))
        )

        etDeadline.setOnClickListener {
            val cal = Calendar.getInstance().apply {
                timeInMillis = selectedDeadline
            }

            DatePickerDialog(
                this,
                { _, year, month, day ->
                    val picked = Calendar.getInstance()

                    picked.set(year, month, day, 23, 59, 0)

                    selectedDeadline = picked.timeInMillis

                    etDeadline.setText(
                        dateFormat.format(Date(selectedDeadline))
                    )
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        // Latar jendela transparan
        val inset = (16 * resources.displayMetrics.density).toInt()

        dialog.window?.setBackgroundDrawable(
            InsetDrawable(
                ColorDrawable(Color.TRANSPARENT),
                inset
            )
        )

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSave.setOnClickListener {

            val title = etTitle.text.toString().trim()
            val course = etCourse.text.toString().trim()

            if (title.isEmpty()) {
                etTitle.error = "Judul tidak boleh kosong"
                return@setOnClickListener
            }

            if (course.isEmpty()) {
                etCourse.error = "Mata kuliah tidak boleh kosong"
                return@setOnClickListener
            }

            val uid = auth.currentUser?.uid
                ?: return@setOnClickListener

            btnSave.isEnabled = false

            if (taskToEdit != null) {

                val data = mapOf(
                    "title" to title,
                    "course" to course,
                    "deadline" to selectedDeadline
                )

                db.collection("tasks")
                    .document(taskToEdit.id)
                    .update(data)
                    .addOnSuccessListener {
                        Toast.makeText(
                            this,
                            "Tugas diperbarui!",
                            Toast.LENGTH_SHORT
                        ).show()

                        dialog.dismiss()
                    }
                    .addOnFailureListener { e ->
                        btnSave.isEnabled = true

                        Toast.makeText(
                            this,
                            "Gagal memperbarui: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

            } else {

                val newTask = Task(
                    title = title,
                    course = course,
                    deadline = selectedDeadline,
                    isDone = false,
                    userId = uid,
                    createdAt = System.currentTimeMillis()
                )

                db.collection("tasks")
                    .add(newTask)
                    .addOnSuccessListener {
                        Toast.makeText(
                            this,
                            "Tugas ditambahkan!",
                            Toast.LENGTH_SHORT
                        ).show()

                        dialog.dismiss()
                    }
                    .addOnFailureListener { e ->
                        btnSave.isEnabled = true

                        Toast.makeText(
                            this,
                            "Gagal menambahkan: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
        }

        dialog.show()
    }

    // ---------- DELETE ----------
    private fun confirmDeleteTask(task: Task) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Tugas")
            .setMessage("Yakin ingin menghapus tugas '${task.title}'?")
            .setPositiveButton("Hapus") { _, _ ->

                db.collection("tasks")
                    .document(task.id)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(
                            this,
                            "Tugas dihapus!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            this,
                            "Gagal menghapus: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    // ---------- FIREBASE CLOUD MESSAGING ----------
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = android.app.NotificationChannel(
                "tugasku_channel",
                "Pengingat Tugas",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi pengingat tugas kuliah"
            }

            getSystemService(
                android.app.NotificationManager::class.java
            ).createNotificationChannel(channel)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }
    }

    private fun fetchFcmToken() {
        FirebaseMessaging.getInstance().token
            .addOnCompleteListener { task ->

                if (task.isSuccessful) {
                    Log.i("FCMToken", "=== FCM TOKEN SUCCESS ===")
                    Log.i("FCMToken", task.result ?: "Token null")
                    Log.i("FCMToken", "=========================")

                } else {
                    Log.e(
                        "FCMToken",
                        "=== FCM TOKEN FAILED ===",
                        task.exception
                    )
                }
            }
    }

    // ---------- NAVIGASI LOGIN ----------
    private fun navigateToLogin() {
        val intent = Intent(
            this,
            LoginActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
        finish()
    }

    // ---------- DESTROY ----------
    override fun onDestroy() {
        listener?.remove()
        super.onDestroy()
    }
}