package com.github.toober77.quickmenu

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.github.toober77.quickmenu.data.QuickMenuRepository
import com.github.toober77.quickmenu.ui.MenuGridRenderer

/** 預覽頁：調整框體大小（65%–130%），右下角即時顯示與懸浮選單相同的宮格。 */
class PreviewActivity : Activity() {

    private lateinit var repository: QuickMenuRepository
    private lateinit var renderer: MenuGridRenderer
    private lateinit var stage: FrameLayout
    private lateinit var percentText: TextView
    private var navInsets = intArrayOf(0, 0, 0, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = QuickMenuRepository(this)
        renderer = MenuGridRenderer(this)
        setContentView(buildContent())
    }

    override fun onResume() {
        super.onResume()
        renderMenu()
    }

    private fun buildContent(): View {
        val root = FrameLayout(this)

        // 右下角預覽區
        stage = FrameLayout(this)
        root.addView(stage, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val topArea = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(4), dp(20), 0) }
        // 頂列：返回 + 預覽
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            contentDescription = getString(R.string.back)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = getDrawable(R.drawable.cell_ripple)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        top.addView(TextView(this).apply {
            text = getString(R.string.preview)
            textSize = 22f
            setTextColor(getColor(R.color.text_primary))
            setPadding(dp(8), 0, 0, 0)
        })
        topArea.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))

        // 框體大小
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(20), dp(16), dp(20), dp(12))
        }
        card.addView(TextView(this).apply {
            text = getString(R.string.box_size)
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val seek = SeekBar(this).apply {
            max = QuickMenuRepository.MAX_SIZE - QuickMenuRepository.MIN_SIZE
            progress = repository.menuSizePercent - QuickMenuRepository.MIN_SIZE
        }
        percentText = TextView(this).apply {
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
            gravity = Gravity.END
            text = "${repository.menuSizePercent}%"
        }
        row.addView(seek, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(percentText, LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(row)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = progress + QuickMenuRepository.MIN_SIZE
                percentText.text = "$pct%"
                if (fromUser) {
                    repository.menuSizePercent = pct
                    renderMenu()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        topArea.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(12); topMargin = dp(24)
        })
        root.addView(topArea, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.setOnApplyWindowInsetsListener { _, insets ->
            navInsets = sysBarInsets(insets)
            topArea.setPadding(dp(8) + navInsets[0], dp(4) + navInsets[1], dp(20) + navInsets[2], 0)
            renderMenu()
            insets
        }
        return root
    }

    private fun renderMenu() {
        stage.removeAllViews()
        val slots = repository.getSlots()
        val scale = repository.menuSizePercent / 100f
        val menu = renderer.buildCard(
            slots,
            QuickMenuRepository.firstVisibleSlot(slots),
            MenuGridRenderer.Options(scale = scale, lowSaturation = repository.lowSaturationIcons),
            firstColumn = QuickMenuRepository.firstVisibleColumn(slots),
        )
        val lp = FrameLayout.LayoutParams(renderer.cardWidthPx(scale, QuickMenuRepository.visibleColumnCount(slots)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = navInsets[2] + renderer.dp(12f)
            bottomMargin = navInsets[3] + renderer.dp(56f)
        }
        stage.addView(menu, lp)
    }

    private fun sysBarInsets(insets: WindowInsets): IntArray =
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            intArrayOf(b.left, b.top, b.right, b.bottom)
        } else {
            @Suppress("DEPRECATION")
            intArrayOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }

    private fun dp(v: Int) = renderer.dp(v.toFloat())
}
