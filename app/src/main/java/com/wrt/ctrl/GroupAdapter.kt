package com.wrt.ctrl

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.wrt.ctrl.databinding.ItemGroupBinding

class GroupAdapter(
    private val onSelect: (group: String, node: String) -> Unit,
    private val onTestSpeed: (group: String) -> Unit
) : ListAdapter<ProxyGroup, GroupAdapter.VH>(DIFF) {

    /** 延迟缓存：组名 → (节点 → ms) */
    private val delayCache = mutableMapOf<String, Map<String, Int>>()
    /** 测速中的组 */
    private val testing = mutableSetOf<String>()
    /** 已展开的组 */
    private val expanded = mutableSetOf<String>()

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<ProxyGroup>() {
            override fun areItemsTheSame(a: ProxyGroup, b: ProxyGroup) = a.name == b.name
            override fun areContentsTheSame(a: ProxyGroup, b: ProxyGroup) =
                a.now == b.now && a.proxies.size == b.proxies.size
        }
    }

    fun submit(list: List<ProxyGroup>) = submitList(list)

    fun setTesting(group: String, on: Boolean) {
        if (on) testing.add(group) else testing.remove(group)
        refreshItem(group)
    }

    fun setDelays(group: String, delays: Map<String, Int>) {
        delayCache[group] = delays
        refreshItem(group)
    }

    fun delaysOf(group: String): Map<String, Int> = delayCache[group] ?: emptyMap()

    private fun refreshItem(group: String) {
        val i = currentList.indexOfFirst { it.name == group }
        if (i >= 0) notifyItemChanged(i)
    }

    inner class VH(val b: ItemGroupBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemGroupBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: VH, position: Int) {
        val g = getItem(position)
        val dl = delayCache[g.name] ?: emptyMap()
        val isExpanded = expanded.contains(g.name)
        val isTesting = testing.contains(g.name)

        // ---- 头部 ----
        holder.b.tvGroup.text = g.name

        val best = dl.values.filter { it > 0 }.minOrNull()
        holder.b.tvCount.text = when {
            isTesting -> "测速中…"
            best != null -> "${g.proxies.size} · 最快 ${best}ms"
            dl.isNotEmpty() -> "${g.proxies.size} · 全超时"
            else -> "${g.proxies.size} 节点"
        }

        // 当前节点 + 延迟
        val nowMs = dl[g.now]?.takeIf { it > 0 }
        holder.b.tvNow.text = buildString {
            append(g.now.ifBlank { "未选择" })
            if (nowMs != null) append("   ${nowMs}ms")
        }

        // 测速按钮
        holder.b.btnSpeed.isEnabled = !isTesting
        holder.b.btnSpeed.alpha = if (isTesting) 0.4f else 1f
        holder.b.btnSpeed.setOnClickListener { onTestSpeed(g.name) }

        // 展开箭头：展开时旋转 180°
        holder.b.ivExpand.rotation = if (isExpanded) 180f else 0f

        // 点击头部切换展开
        holder.b.header.setOnClickListener {
            if (isExpanded) expanded.remove(g.name) else expanded.add(g.name)
            refreshItem(g.name)
        }

        // ---- 展开区 ----
        if (isExpanded) {
            holder.b.nodeContainer.visibility = View.VISIBLE
            holder.b.nodeContainer.removeAllViews()

            // 排序：有延迟升序 → 无延迟 → 超时
            val sorted = g.proxies.sortedWith(
                compareBy(
                    { n ->
                        val d = dl[n]
                        when {
                            d == null -> 1          // 未测
                            d > 0 -> 0              // 有延迟
                            else -> 2               // 超时
                        }
                    },
                    { n -> dl[n]?.takeIf { it > 0 } ?: Int.MAX_VALUE }
                )
            )

            val ctx = holder.b.root.context
            for (node in sorted) {
                val row = LayoutInflater.from(ctx)
                    .inflate(R.layout.item_node, holder.b.nodeContainer, false)

                row.findViewById<TextView>(R.id.tvNodeName).text = node

                val delayTv = row.findViewById<TextView>(R.id.tvNodeDelay)
                val ms = dl[node]
                when {
                    ms == null -> {
                        delayTv.text = "—"
                        delayTv.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    }
                    ms > 0 -> {
                        delayTv.text = "${ms}ms"
                        delayTv.setTextColor(delayColor(ctx, ms))
                    }
                    else -> {
                        delayTv.text = "超时"
                        delayTv.setTextColor(ContextCompat.getColor(ctx, R.color.delay_bad))
                    }
                }

                // 当前选中标记
                row.findViewById<ImageView>(R.id.ivCurrent).visibility =
                    if (node == g.now) View.VISIBLE else View.INVISIBLE

                row.setOnClickListener {
                    onSelect(g.name, node)
                }

                holder.b.nodeContainer.addView(row)
            }
        } else {
            holder.b.nodeContainer.visibility = View.GONE
            holder.b.nodeContainer.removeAllViews()
        }
    }

    /** 按延迟分档着色：<100 绿，<200 橙，其余红 */
    private fun delayColor(ctx: android.content.Context, ms: Int): Int =
        ContextCompat.getColor(
            ctx,
            when {
                ms < 100 -> R.color.delay_good
                ms < 200 -> R.color.delay_mid
                else -> R.color.delay_bad
            }
        )
}
