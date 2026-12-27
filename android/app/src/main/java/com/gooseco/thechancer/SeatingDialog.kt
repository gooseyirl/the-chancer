package com.gooseco.thechancer

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * A dialog to put players in the order they are sitting in, as a poker
 * table ([TableSeatingView]) or a list, switchable at the top. [onDone] gets
 * the new order (player numbers, first seat first). Roles don't move with it:
 * a player keeps their number, name and card wherever they sit.
 */
object SeatingDialog {

    @SuppressLint("ClickableViewAccessibility", "NotifyDataSetChanged")
    fun show(
        context: Context,
        order: List<Int>,
        tableMode: Boolean,
        name: (Int) -> String,
        hasName: (Int) -> Boolean,
        done: (Int) -> Boolean,
        onMode: (table: Boolean) -> Unit,
        onDone: (List<Int>) -> Unit,
    ) {
        val seats = order.toMutableList()
        val root = LayoutInflater.from(context).inflate(R.layout.seating_dialog, null)
        val host = root.findViewById<FrameLayout>(R.id.seatingHost)
        val mode = root.findViewById<MaterialButtonToggleGroup>(R.id.seatingMode)

        val metrics = context.resources.displayMetrics
        val height = minOf((480 * metrics.density).toInt(), (metrics.heightPixels * 0.55f).toInt())
        val list = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
        }
        lateinit var helper: ItemTouchHelper

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val seat: TextView = view.findViewById(R.id.seatNumber)
            val chip: TextView = view.findViewById(R.id.seatChip)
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
                Chips.style(holder.chip, player, if (hasName(player)) name(player) else null)
                holder.label.text = name(player)
                val notes = buildList {
                    if (position == 0) add(context.getString(R.string.seating_first))
                    if (position == seats.size - 1) add(context.getString(R.string.seating_last))
                    if (done(player)) add(context.getString(R.string.seating_had_turn))
                }
                holder.status.text = notes.joinToString(" · ")
                holder.status.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
                holder.itemView.alpha = if (done(player)) 0.6f else 1f
            }
        }

        helper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(rv: RecyclerView, from: RecyclerView.ViewHolder, to: RecyclerView.ViewHolder): Boolean {
                val a = from.bindingAdapterPosition
                val b = to.bindingAdapterPosition
                seats.add(b, seats.removeAt(a))
                rv.adapter?.notifyItemMoved(a, b)
                return true
            }
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit
            override fun clearView(rv: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(rv, viewHolder)
                // Renumber the seats once the drop lands.
                rv.post { rv.adapter?.notifyItemRangeChanged(0, seats.size) }
            }
        })
        list.adapter = adapter
        helper.attachToRecyclerView(list)

        val table = TableSeatingView(context, seats, name, hasName, done, height) { }

        fun showMode(useTable: Boolean) {
            host.removeAllViews()
            if (useTable) {
                host.addView(table)
                table.refresh()
            } else {
                adapter.notifyDataSetChanged()
                host.addView(list)
            }
        }
        mode.check(if (tableMode) R.id.modeTable else R.id.modeList)
        showMode(tableMode)
        mode.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val useTable = id == R.id.modeTable
            onMode(useTable)
            showMode(useTable)
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.seating_title)
            .setMessage(R.string.seating_body)
            .setView(root)
            .setPositiveButton(R.string.seating_done) { _, _ -> onDone(seats.toList()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
