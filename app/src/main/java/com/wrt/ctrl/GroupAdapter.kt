package com.wrt.ctrl

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.wrt.ctrl.databinding.ItemGroupBinding

class GroupAdapter(
    private val onSelect: (group: String, node: String) -> Unit,
    private val onTestSpeed: (group: String) -> Unit
) : ListAdapter<ProxyGroup, GroupAdapter.VH>(DIFF) {

    /** 各组的延迟缓存：组名 → (节点 → ms) */
    private val delayCache = mutableMapOf<String, Map<String, Int>>()
    /** 正在测速的组 */
    private val testing = mutableSetOf<String>()

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<ProxyGroup>() {
            override fun areItemsTheSame(a: ProxyGroup, b: ProxyGroup) = a.name == b.name
            override fun areContentsTheSame(a: ProxyGroup, b: ProxyGroup) = a.now == b.now
        }
    }

    fun submit(list: List<ProxyGroup>) = submitList(list)

    fun setTesting(group: String, on: Boolean) {
        if (on) testing.add(group) else testing.remove(group)
        notifyItemChanged(currentList.indexOfFirst { it.name == group })
    }

    fun setDelays(group: String, delays: Map<String, Int>) {
        delayCache[group] = delays
        notifyItemChanged(currentList.indexOfFirst { it.name == group })
    }

    fun delaysOf(group: String): Map<String, Int> = delayCache[group] ?: emptyMap()

    inner class VH(val b: ItemGroupBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemGroupBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: VH, position: Int) {
        val g = getItem(position)
        holder.b.tvGroup.text = g.name
        holder.b.tvCount.text = "${g.proxies.size} 节点"

        val dl = delayCache[g.name]
        val nowMs = dl?.get(g.now)?.takeIf { it > 0 }
        holder.b.tvNow.text = buildString {
            append(g.now.ifBlank { "未选择" })
            if (nowMs != null) append("  ·  ${nowMs}ms")
        }

        // 测速中状态
        val isTesting = testing.contains(g.name)
        holder.b.btnSpeed.isEnabled = !isTesting
        holder.b.btnSpeed.alpha = if (isTesting) 0.4f else 1f
        holder.b.btnSpeed.setOnClickListener {
            onTestSpeed(g.name)
        }

        // 组名右侧显示最优延迟
        if (dl != null && dl.isNotEmpty()) {
            val best = dl.values.filter { it > 0 }.minOrNull()
            holder.b.tvCount.text = if (best != null)
                "${g.proxies.size} 节点 · 最快 ${best}ms"
            else "${g.proxies.size} 节点 · 全部超时"
        }

        holder.b.root.setOnClickListener { showPicker(holder, g) }
    }

    private fun showPicker(holder: VH, g: ProxyGroup) {
        val ctx = holder.b.root.context
        val dl = delayCache[g.name] ?: emptyMap()

        // 按延迟排序：有延迟的排前面（升序），超时的排后面
        val sorted = g.proxies.sortedWith(
            compareBy(
                { val d = dl[it] ?: -2; if (d > 0) 0 else 1 },
                { dl[it]?.takeIf { d -> d > 0 } ?: Int.MAX_VALUE }
            )
        )

        // 生成带延迟的显示文本
        val labels = sorted.map { name ->
            val ms = dl[name]
            when {
                ms == null -> name
                ms > 0 -> "$name    ${ms}ms"
                else -> "$name    超时"
            }
        }.toTypedArray()

        val current = g.proxies.indexOf(g.now)

        androidx.appcompat.app.AlertDialog.Builder(ctx)
            .setTitle("${g.name}  ·  选择节点")
            .setSingleChoiceItems(labels, if (current >= 0) current else -1) { dlg, which ->
                onSelect(g.name, sorted[which])
                dlg.dismiss()
            }
            .setNeutralButton("测速") { _, _ ->
                onTestSpeed(g.name)
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
