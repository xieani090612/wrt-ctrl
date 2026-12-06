package com.wrt.ctrl

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.wrt.ctrl.databinding.ItemGroupBinding

class GroupAdapter(
    private val onClick: (group: String, node: String) -> Unit
) : ListAdapter<ProxyGroup, GroupAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<ProxyGroup>() {
            override fun areItemsTheSame(a: ProxyGroup, b: ProxyGroup) = a.name == b.name
            override fun areContentsTheSame(a: ProxyGroup, b: ProxyGroup) =
                a.now == b.now && a.proxies == b.proxies
        }
    }

    fun submit(list: List<ProxyGroup>) = submitList(list)

    inner class VH(val b: ItemGroupBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemGroupBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val g = getItem(position)
        holder.b.tvGroup.text = g.name
        holder.b.tvNow.text = g.now.ifBlank { "未选择" }
        holder.b.tvCount.text = "${g.proxies.size} 个节点"
        holder.b.root.setOnClickListener {
            showPicker(holder, g)
        }
    }

    private fun showPicker(holder: VH, g: ProxyGroup) {
        val ctx = holder.b.root.context
        androidx.appcompat.app.AlertDialog.Builder(ctx)
            .setTitle(g.name)
            .setItems(g.proxies.toTypedArray()) { _, which ->
                onClick(g.name, g.proxies[which])
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
