package com.gooseco.thechancer

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * A dialog to drag players into the order they are sitting in. [onDone] gets
 * the new order (player numbers, first seat first). Roles don't move with it:
 * a player keeps their number, name and card wherever they sit.
 */
object SeatingDialog {

    @SuppressLint("ClickableViewAccessibility")
    fun show(
        context: Context,
        order: List<Int>,
        name: (Int) -> String,
        done: (Int) -> Boolean,
        onDone: (List<Int>) -> Unit,
    ) {
        val seats = order.toMutableList()
        val list = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            val pad = (8 * resources.displayMetrics.density).toInt()
            setPadding(pad * 2, pad, pad * 2, 0)
            clipToPadding = false
        }
        lateinit var helper: ItemTouchHelper

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val seat: TextView = view.findViewById(R.id.seatNumber)
            val label: TextView = view.findViewById(R.id.seatName)
            val status: TextView = view.findViewById(R.id.seatStatus)
            val handle: View = view.findViewById(R.id.seatHandle)
        }

        val adapter = object : RecyclerView.Adapter<Holder>() {
            override fun getItemCount() = seats.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
                val holder = Holder(LayoutInflater.from(context).inflate(R.layout.seat_row, parent, false))
                holder.handle.setOnTouchListener { _, e ->
                    if (e.actionMasked == MotionEvent.ACTION_DOWN) helper.startDrag(holder)
                    false
                }
                return holder
            }
            override fun onBindViewHolder(holder: Holder, position: Int) {
                val player = seats[position]
                holder.seat.text = (position + 1).toString()
                holder.label.text = name(player)
                holder.status.visibility = if (done(player)) View.VISIBLE else View.GONE
            }
        }

        helper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(rv: RecyclerView, from: RecyclerView.ViewHolder, to: RecyclerView.ViewHolder): Boolean {
                val a = from.bindingAdapterPosition
                val b = to.bindingAdapterPosition
                seats.add(b, seats.removeAt(a))
                adapter.notifyItemMoved(a, b)
                return true
            }
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit
            override fun clearView(rv: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(rv, viewHolder)
                // Renumber the seats once the drop lands.
                rv.post { adapter.notifyItemRangeChanged(0, seats.size) }
            }
        })
        list.adapter = adapter
        helper.attachToRecyclerView(list)

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.seating_title)
            .setMessage(R.string.seating_body)
            .setView(list)
            .setPositiveButton(R.string.seating_done) { _, _ -> onDone(seats.toList()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
