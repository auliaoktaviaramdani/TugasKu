package com.aor.tugasku

import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class Task(
    @get:Exclude var id: String = "",
    var title: String = "",
    var course: String = "",
    var deadline: Long = 0L,
    // Tanpa @PropertyName, Firestore menyimpan properti "isDone" sebagai field "done"
    @get:PropertyName("isDone") @set:PropertyName("isDone") var isDone: Boolean = false,
    var userId: String = "",
    var createdAt: Long = System.currentTimeMillis()
)