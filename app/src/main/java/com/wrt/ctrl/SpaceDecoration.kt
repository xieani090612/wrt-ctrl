package com.wrt.ctrl

import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** 为 GridLayoutManager 的子项加均匀间距 */
class SpaceDecoration(
    private val spanCount: Int,
    private val spacing: Int
) : RecyclerView.ItemDecoration() {

    override fun getItemOffsets(
        outRect: Rect, view: View,
        parent: RecyclerView, state: RecyclerView.State
    ) {
        val pos = parent.getChildAdapterPosition(view)
        if (pos == RecyclerView.NO_POSITION) return
        val col = pos % spanCount
        outRect.left = col * spacing / spanCount
        outRect.right = spacing - (col + 1) * spacing / spanCount
        if (pos >= spanCount) outRect.top = spacing
    }
}
