package com.wrt.ctrl

import android.content.res.Configuration
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.wrt.ctrl.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var rulesetActive: String = "strict"
    private var rulesetItems: List<RulesetItem> = emptyList()
    private val api by lazy { Api(this) }

    private val groupAdapter = GroupAdapter(
        onSelect = { group, node ->
        lifecycleScope.launch {
            b.progress.visibility = View.VISIBLE
            val ok = api.select(group, node)
            b.progress.visibility = View.GONE
            toast(if (ok) "已切换到 $node" else "切换失败")
            refresh()
        }
    },
        onTestSpeed = { group -> testSpeed(group) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        setupInsets()
        setupRecycler()

        b.swipe.setOnRefreshListener { refresh() }
        b.fabDark.setOnClickListener { toggleTheme() }
        b.fabSettings.setOnClickListener { showSettings() }
        b.cardStatus.setOnClickListener { refresh() }
        b.btnRule.setOnClickListener { setMode("rule") }
        b.btnDirect.setOnClickListener { setMode("direct") }
        b.btnGlobal.setOnClickListener { setMode("global") }
        b.btnRuleset.setOnClickListener { showRulesetPicker() }

        refresh()
    }

    /** 处理状态栏/导航栏遮挡：给内容和 FAB 加内边距 */
    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val sys = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )

            // 滚动内容：顶部留状态栏高度，左右已有 padding，底部留给导航栏
            b.scroll.updatePadding(
                top = sys.top + dp(8),
                bottom = sys.bottom + dp(96)
            )

            // FAB 上移，避开导航栏
            (b.fabDark.layoutParams as ViewGroup.MarginLayoutParams).apply {
                bottomMargin = sys.bottom + dp(20)
                b.fabDark.layoutParams = this
            }
            (b.fabSettings.layoutParams as ViewGroup.MarginLayoutParams).apply {
                bottomMargin = sys.bottom + dp(20)
                b.fabSettings.layoutParams = this
            }

            insets
        }
        ViewCompat.requestApplyInsets(b.root)
    }

    /** 按屏幕宽度决定列数：手机 1 列，平板 2 列，横屏大屏 2-3 列 */
    private fun setupRecycler() {
        val w = resources.configuration.screenWidthDp
        val cols = when {
            w >= 900 -> 3
            w >= 600 -> 2
            else -> 1
        }
        b.recycler.layoutManager = GridLayoutManager(this, cols)
        b.recycler.adapter = groupAdapter
        // 双列时给子项加间距
        if (cols > 1) {
            b.recycler.addItemDecoration(SpaceDecoration(cols, dp(10)))
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        setupRecycler()
        refresh()
    }

    private fun setMode(mode: String) {
        lifecycleScope.launch {
            b.progress.visibility = View.VISIBLE
            val ok = api.setMode(mode)
            b.progress.visibility = View.GONE
            toast(
                when {
                    !ok -> "切换失败"
                    mode == "rule" -> "已切换到分流模式"
                    mode == "direct" -> "已关闭代理"
                    else -> "已切换到全局模式"
                }
            )
            refresh()
        }
    }

    /** 测试某组全部节点延迟 */
    private fun testSpeed(group: String) {
        lifecycleScope.launch {
            groupAdapter.setTesting(group, true)
            toast("正在测试 ${group} 的节点…")
            val res = api.testAllDelays(group)
            groupAdapter.setTesting(group, false)
            if (res == null) {
                toast("测速失败，检查 R6S 连接")
                return@launch
            }
            groupAdapter.setDelays(group, res.delays)
            val ok = res.delays.values.count { it > 0 }
            val total = res.delays.size
            val best = res.delays.values.filter { it > 0 }.minOrNull()
            toast(
                if (best != null) "$ok/$total 可用，最快 ${best}ms"
                else "全部节点超时"
            )
        }
    }

    private fun refresh() {
        lifecycleScope.launch {
            b.progress.visibility = View.VISIBLE
            val st = api.status()
            b.swipe.isRefreshing = false

            if (st == null) {
                b.tvCore.text = "离线"
                b.tvMode.text = "无法连接"
                b.tvSummary.text = Prefs.displayHost(this@MainActivity)
                b.recycler.visibility = View.GONE
                b.tvEmpty.visibility = View.VISIBLE
                b.tvEmpty.text = "连接失败\n请检查 R6S 地址与网络"
                highlightMode(null)
                b.progress.visibility = View.GONE
                return@launch
            }

            b.tvCore.text = st.core ?: "未知"
            b.tvMode.text = when (st.mode) {
                "rule" -> "规则模式 · 分流"
                "global" -> "全局代理"
                "direct" -> "直连 · 代理已关闭"
                else -> st.mode ?: "—"
            }
            b.tvSummary.text = Prefs.displayHost(this@MainActivity)
            highlightMode(st.mode)

            api.rulesets()?.let { rs ->
                rulesetActive = rs.active
                rulesetItems = rs.items
                val cur = rs.items.firstOrNull { it.id == rs.active }?.name ?: rs.active
                b.btnRuleset.text = "分流域：$cur"
            }

            val groups = api.groups() ?: emptyList()
            if (groups.isEmpty()) {
                b.recycler.visibility = View.GONE
                b.tvEmpty.visibility = View.VISIBLE
                b.tvEmpty.text = "没有可用的代理组"
            } else {
                b.recycler.visibility = View.VISIBLE
                b.tvEmpty.visibility = View.GONE
                groupAdapter.submit(groups)
            }
            b.progress.visibility = View.GONE
        }
    }

    private fun showRulesetPicker() {
        if (rulesetItems.isEmpty()) {
            toast("还没拿到分流域列表")
            return
        }
        val names = rulesetItems.map { it.name }.toTypedArray()
        val idx = rulesetItems.indexOfFirst { it.id == rulesetActive }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("选择分流域")
            .setSingleChoiceItems(names, idx) { d, which ->
                d.dismiss()
                applyRuleset(rulesetItems[which].id)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun applyRuleset(id: String) {
        lifecycleScope.launch {
            b.progress.visibility = View.VISIBLE
            val ok = api.setRuleset(id)
            b.progress.visibility = View.GONE
            toast(if (ok) "已切换分流域" else "切换失败")
            refresh()
        }
    }

    private fun highlightMode(mode: String?) {
        val active = ContextCompat.getColor(this, R.color.brand)
        val normal = ContextCompat.getColor(this, R.color.text_secondary)
        b.btnRule.setTextColor(if (mode == "rule") active else normal)
        b.btnDirect.setTextColor(if (mode == "direct") active else normal)
        b.btnGlobal.setTextColor(if (mode == "global") active else normal)
    }

    private fun toggleTheme() {
        val night = resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK
        val target = if (night == Configuration.UI_MODE_NIGHT_YES)
            AppCompatDelegate.MODE_NIGHT_NO
        else
            AppCompatDelegate.MODE_NIGHT_YES
        AppCompatDelegate.setDefaultNightMode(target)
    }

    private fun showSettings() {
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), 0)
        }
        val etHost = EditText(this).apply {
            hint = "R6S 地址（如 192.168.10.1）"
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_URI
            setText(Prefs.getHost(this@MainActivity))
        }
        val etPort = EditText(this).apply {
            hint = "端口（默认 80）"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Prefs.getPort(this@MainActivity))
        }
        ll.addView(etHost)
        ll.addView(etPort)

        AlertDialog.Builder(this)
            .setTitle("连接设置")
            .setView(ll)
            .setPositiveButton("保存") { _, _ ->
                Prefs.setHost(this, etHost.text.toString())
                Prefs.setPort(this, etPort.text.toString())
                refresh()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()
}
