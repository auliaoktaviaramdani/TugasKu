package com.aor.tugasku

import android.content.res.ColorStateList
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.widget.CompoundButtonCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TaskAdapter(
    private val onToggleDone: (Task, Boolean) -> Unit,
    private val onEditClick: (Task) -> Unit,
    private val onDeleteClick: (Task) -> Unit
) : ListAdapter<Task, TaskAdapter.TaskViewHolder>(DIFF) {

    class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val card: MaterialCardView = itemView as MaterialCardView
        val viewAccent: View = itemView.findViewById(R.id.viewAccent)
        val cbDone: CheckBox = itemView.findViewById(R.id.cbDone)
        val tvTitle: TextView = itemView.findViewById(R.id.tvTitle)
        val tvCourse: TextView = itemView.findViewById(R.id.tvCourse)
        val ivDeadline: ImageView = itemView.findViewById(R.id.ivDeadline)
        val tvDeadline: TextView = itemView.findViewById(R.id.tvDeadline)
        val btnEdit: ImageButton = itemView.findViewById(R.id.btnEdit)
        val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_task, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = getItem(position)
        val ctx = holder.itemView.context

        holder.tvTitle.text = task.title
        holder.tvCourse.text = task.course

        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        holder.tvDeadline.text = "Deadline: ${sdf.format(Date(task.deadline))}"

        // ---- Warna per mata kuliah (mata kuliah sama = warna sama) ----
        val index = Math.floorMod(
            task.course.trim().lowercase(Locale.ROOT).hashCode(),
            PALETTES.size
        )
        val palette = PALETTES[index]
        val accent = ContextCompat.getColor(ctx, palette.accent)
        val tint = ContextCompat.getColor(ctx, palette.tint)
        val dark = ContextCompat.getColor(ctx, palette.dark)

        holder.card.setCardBackgroundColor(tint)
        holder.card.strokeColor = ColorUtils.setAlphaComponent(accent, 70)
        holder.viewAccent.setBackgroundColor(accent)

        holder.tvCourse.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.white))
        holder.tvCourse.setTextColor(dark)

        CompoundButtonCompat.setButtonTintList(holder.cbDone, ColorStateList.valueOf(accent))
        ImageViewCompat.setImageTintList(holder.btnEdit, ColorStateList.valueOf(dark))

        // ---- Status deadline: merah jika telat ----
        val overdue = !task.isDone && task.deadline < System.currentTimeMillis()
        val deadlineColor = ContextCompat.getColor(
            ctx, if (overdue) R.color.tk_red else R.color.tk_text_secondary
        )
        holder.tvDeadline.setTextColor(deadlineColor)
        ImageViewCompat.setImageTintList(holder.ivDeadline, ColorStateList.valueOf(deadlineColor))

        // ---- Status selesai: judul tercoret dan kartu memudar ----
        holder.tvTitle.setTextColor(
            ContextCompat.getColor(ctx, if (task.isDone) R.color.tk_text_secondary else R.color.tk_text_primary)
        )
        holder.tvTitle.paintFlags = if (task.isDone) {
            holder.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            holder.tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        holder.itemView.alpha = if (task.isDone) 0.6f else 1f

        // Lepas listener dulu supaya isChecked tidak memicu update Firestore saat bind
        holder.cbDone.setOnCheckedChangeListener(null)
        holder.cbDone.isChecked = task.isDone
        holder.cbDone.setOnCheckedChangeListener { _, checked -> onToggleDone(task, checked) }

        holder.btnEdit.setOnClickListener { onEditClick(task) }
        holder.btnDelete.setOnClickListener { onDeleteClick(task) }
    }

    private data class Palette(val accent: Int, val tint: Int, val dark: Int)

    companion object {
        private val PALETTES = listOf(
            Palette(R.color.tk_accent_purple, R.color.tk_tint_purple, R.color.tk_dark_purple),
            Palette(R.color.tk_accent_blue, R.color.tk_tint_blue, R.color.tk_dark_blue),
            Palette(R.color.tk_accent_green, R.color.tk_tint_green, R.color.tk_dark_green),
            Palette(R.color.tk_accent_pink, R.color.tk_tint_pink, R.color.tk_dark_pink),
            Palette(R.color.tk_accent_orange, R.color.tk_tint_orange, R.color.tk_dark_orange),
            Palette(R.color.tk_accent_teal, R.color.tk_tint_teal, R.color.tk_dark_teal)
        )

        private val DIFF = object : DiffUtil.ItemCallback<Task>() {
            override fun areItemsTheSame(oldItem: Task, newItem: Task) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Task, newItem: Task) = oldItem == newItem
        }
    }
}