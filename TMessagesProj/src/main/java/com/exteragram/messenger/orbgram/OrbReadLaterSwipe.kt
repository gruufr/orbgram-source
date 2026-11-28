/*
 OrbGram: swipe a "Read later" row from right to left to take it off the list
 (the message itself stays in the chat). A red strip with a trash icon shows
 under the row while it moves.
*/

package com.exteragram.messenger.orbgram

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme

object OrbReadLaterSwipe {

    /**
     * @param canSwipe true for rows that are list entries
     * @param onSwiped removes the entry at the adapter position; false if nothing was removed
     */
    fun attach(list: RecyclerView, canSwipe: (Int) -> Boolean, onSwiped: (Int) -> Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val icon = ContextCompat.getDrawable(list.context, R.drawable.msg_delete)?.mutate()

        val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false

            override fun getSwipeDirs(rv: RecyclerView, vh: RecyclerView.ViewHolder): Int =
                if (canSwipe(vh.adapterPosition)) ItemTouchHelper.LEFT else 0

            override fun getSwipeThreshold(vh: RecyclerView.ViewHolder) = 0.4f

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
                if (!onSwiped(vh.adapterPosition)) {
                    list.adapter?.notifyItemChanged(vh.adapterPosition)
                }
            }

            override fun onChildDraw(c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder, dX: Float, dY: Float, actionState: Int, active: Boolean) {
                val v = vh.itemView
                if (dX < 0) {
                    paint.color = Theme.getColor(Theme.key_text_RedBold)
                    c.drawRect(v.right + dX, v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat(), paint)
                    icon?.let {
                        val size = dp(24f)
                        val right = v.right - dp(22f)
                        val top = v.top + (v.height - size) / 2
                        it.colorFilter = PorterDuffColorFilter(0xFFFFFFFF.toInt(), PorterDuff.Mode.SRC_IN)
                        it.setBounds(right - size, top, right, top + size)
                        it.alpha = (minOf(1f, -dX / dp(72f)) * 255).toInt()
                        it.draw(c)
                    }
                }
                super.onChildDraw(c, rv, vh, dX, dY, actionState, active)
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(list)
    }
}
