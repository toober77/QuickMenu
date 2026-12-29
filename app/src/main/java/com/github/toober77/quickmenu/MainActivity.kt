package com.github.toober77.quickmenu

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.GeneralIcon
import com.github.toober77.quickmenu.data.InstalledApp
import com.github.toober77.quickmenu.data.InstalledApps
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository
import com.github.toober77.quickmenu.ui.MenuGridRenderer
import com.github.toober77.appupdater.ReleaseNotes
import com.github.toober77.quickmenu.update.UpdateSectionController

/** 設定頁：純深色，中央為 4×4 編輯宮格（點空格新增、點格子編輯、長按拖曳移動 / 互換）。 */
class MainActivity : Activity() {

    private lateinit var repository: QuickMenuRepository
    private lateinit var renderer: MenuGridRenderer
    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var gridHolder: FrameLayout
    private var pendingSlot = -1
    private lateinit var outsideSwitch: Switch
    private lateinit var outsideActionRow: LinearLayout
    private lateinit var outsideActionIcon: ImageView
    private lateinit var outsideActionText: TextView
    private lateinit var updateSection: UpdateSectionController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = QuickMenuRepository(this)
        renderer = MenuGridRenderer(this)
        updateSection = UpdateSectionController(this)
        setContentView(buildContent())
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        renderGrid()
        refreshOutsideAction()
        // 更新區塊由各發行變體決定：github 在設定頁檢查更新，play 為空實作
        updateSection.onResume()
    }

    override fun onDestroy() {
        updateSection.onDestroy()
        super.onDestroy()
    }

    private fun refreshOutsideAction() {
        if (!::outsideActionRow.isInitialized) return
        val enabled = repository.outsideActionEnabled
        outsideActionRow.visibility = if (enabled) View.VISIBLE else View.GONE
        val action = repository.outsideAction
        if (action == null) {
            outsideActionIcon.setImageDrawable(null)
            outsideActionText.text = getString(R.string.outside_action_none)
            outsideActionText.setTextColor(getColor(R.color.text_secondary))
        } else {
            outsideActionIcon.setImageDrawable(renderer.iconFor(action, repository.lowSaturationIcons))
            outsideActionText.text = action.defaultLabel(this)
            outsideActionText.setTextColor(getColor(R.color.text_primary))
        }
    }

    private fun showOutsideActionDialog() {
        if (repository.outsideAction == null) {
            showPicker(SLOT_OUTSIDE_ACTION)
            return
        }
        darkDialog()
            .setItems(arrayOf(getString(R.string.replace_item), getString(R.string.remove))) { _, which ->
                if (which == 0) showPicker(SLOT_OUTSIDE_ACTION)
                else { repository.outsideAction = null; refreshOutsideAction() }
            }
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_CREATE_SHORTCUT || resultCode != RESULT_OK || data == null) return
        @Suppress("DEPRECATION")
        val shortcut = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
        if (shortcut == null || pendingSlot == SLOT_NONE) {
            Toast.makeText(this, R.string.shortcut_failed, Toast.LENGTH_SHORT).show()
            return
        }
        @Suppress("DEPRECATION")
        val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)
            ?: shortcut.component?.let { InstalledApps.label(this, it.packageName) }
            ?: getString(R.string.pick_shortcut)
        placeItem(pendingSlot, QuickMenuItem.IntentShortcut(shortcut.toUri(Intent.URI_INTENT_SCHEME), name))
        pendingSlot = SLOT_NONE
    }

    // ---------- UI ----------

    private fun buildContent(): View {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(24))
        }

        // 頂列：QuickMenu + 預覽
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTextColor(getColor(R.color.text_primary))
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(pill(getString(R.string.preview), R.drawable.pill_outline) { startActivity(Intent(this, PreviewActivity::class.java)) })
        content.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))

        // 狀態列
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(16), dp(8), dp(8), dp(8))
        }
        statusDot = View(this).apply { background = getDrawable(R.drawable.dot) }
        strip.addView(statusDot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(10) })
        statusText = TextView(this).apply { textSize = 14f; setTextColor(getColor(R.color.text_secondary)) }
        strip.addView(statusText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        strip.addView(pill(getString(R.string.settings), R.drawable.pill_filled) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        content.addView(strip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        // 4×4 編輯宮格
        gridHolder = FrameLayout(this)
        content.addView(gridHolder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(28) })

        // 低彩度圖示
        val lowRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(16), dp(4), dp(12), dp(4))
        }
        lowRow.addView(TextView(this).apply {
            text = getString(R.string.low_saturation)
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = Switch(this).apply {
            isChecked = repository.lowSaturationIcons
            setOnCheckedChangeListener { _, checked -> repository.lowSaturationIcons = checked; renderGrid() }
        }
        lowRow.addView(sw)
        lowRow.setOnClickListener { sw.toggle() }
        content.addView(lowRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(28) })

        // 點外圍時執行動作
        val outsideRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(16), dp(4), dp(12), dp(4))
        }
        outsideRow.addView(TextView(this).apply {
            text = getString(R.string.outside_action)
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        outsideSwitch = Switch(this).apply {
            isChecked = repository.outsideActionEnabled
            setOnCheckedChangeListener { _, checked ->
                repository.outsideActionEnabled = checked
                refreshOutsideAction()
                if (checked && repository.outsideAction == null) showPicker(SLOT_OUTSIDE_ACTION)
            }
        }
        outsideRow.addView(outsideSwitch)
        outsideRow.setOnClickListener { outsideSwitch.toggle() }
        content.addView(outsideRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(12) })

        outsideActionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(16), dp(4), dp(12), dp(4))
            isClickable = true
            setOnClickListener { showOutsideActionDialog() }
        }
        outsideActionIcon = ImageView(this)
        outsideActionRow.addView(outsideActionIcon, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(12) })
        outsideActionText = TextView(this).apply { textSize = 15f; setTextColor(getColor(R.color.text_primary)) }
        outsideActionRow.addView(outsideActionText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(outsideActionRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8) })

        // 設定頁底部區塊：github 變體加上「檢查更新」，play 變體不加任何東西
        updateSection.attach(content)

        // 「查看更新說明」：兩個變體都有，只有使用者點擊時才顯示（捷徑型 app，不呼叫 showIfLaunchedFromLauncher）
        content.addView(
            releaseNotesRow(),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8) },
        )

        return ScrollView(this).apply {
            addView(content)
            isFillViewport = true
            setOnApplyWindowInsetsListener { v, insets ->
                val b = sysBarInsets(insets)
                v.setPadding(b[0], b[1], b[2], b[3])
                insets
            }
        }
    }

    private fun releaseNotesRow(): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = getDrawable(R.drawable.surface_card_bg)
        setPadding(dp(16), dp(4), dp(16), dp(4))
        isClickable = true
        isFocusable = true
        tag = "release_notes_row"
        addView(TextView(this@MainActivity).apply {
            text = getString(R.string.view_release_notes)
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        setOnClickListener { ReleaseNotes.show(this@MainActivity, R.string.release_notes) }
    }

    private fun circle() = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL }

    private fun pill(text: String, bg: Int, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(getColor(R.color.text_primary))
        gravity = Gravity.CENTER
        background = getDrawable(bg)
        setPadding(dp(18), dp(8), dp(18), dp(8))
        isClickable = true
        setOnClickListener { onClick() }
    }

    private fun refreshStatus() {
        val enabled = isServiceEnabled()
        statusText.text = getString(if (enabled) R.string.status_enabled else R.string.status_disabled)
        statusDot.backgroundTintList = ColorStateList.valueOf(getColor(if (enabled) R.color.ok else R.color.warn))
    }

    private fun renderGrid() {
        gridHolder.removeAllViews()
        val slots = repository.getSlots()
        val cells = HashMap<Int, FrameLayout>()
        val card = renderer.buildCard(
            slots, 0,
            MenuGridRenderer.Options(
                scale = 1f,
                lowSaturation = repository.lowSaturationIcons,
                editor = true,
                onCellClick = { index ->
                    val item = slots.getOrNull(index)
                    if (item == null) showPicker(index) else showEditDialog(index, item)
                },
                onCellLongClick = { index, view ->
                    if (slots.getOrNull(index) == null) false
                    else {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                        val shadow = View.DragShadowBuilder(view)
                        view.startDragAndDrop(ClipData.newPlainText("slot", index.toString()), shadow, index, 0)
                        true
                    }
                },
            ),
        ) { index, cell ->
            cells[index] = cell
            cell.setOnDragListener { v, e -> onDrag(v, e, index) }
        }
        // 4 欄：單格維持與原本相近的大小，窄螢幕時不超出可用寬度
        val width = minOf(renderer.cardWidthPx(1.25f, QuickMenuRepository.GRID), resources.displayMetrics.widthPixels - dp(40))
        gridHolder.addView(card, FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
    }

    private fun onDrag(v: View, e: DragEvent, index: Int): Boolean {
        val from = e.localState as? Int ?: return false
        when (e.action) {
            DragEvent.ACTION_DRAG_STARTED -> return true
            DragEvent.ACTION_DRAG_ENTERED -> if (from != index) v.foreground = getDrawable(R.drawable.cell_drop_highlight)
            DragEvent.ACTION_DRAG_EXITED -> v.foreground = null
            DragEvent.ACTION_DROP -> {
                v.foreground = null
                if (from != index) {
                    repository.moveOrSwap(from, index)
                    renderGrid()
                }
            }
            DragEvent.ACTION_DRAG_ENDED -> v.foreground = null
        }
        return true
    }

    private fun placeItem(slot: Int, item: QuickMenuItem) {
        if (slot == SLOT_OUTSIDE_ACTION) {
            repository.outsideAction = item
            refreshOutsideAction()
            return
        }
        if (slot !in 0 until QuickMenuRepository.SLOT_COUNT) return
        repository.setSlot(slot, item)
        renderGrid()
    }

    // ---------- 選擇項目 ----------

    private fun showPicker(slot: Int) {
        val options = arrayOf(getString(R.string.pick_system), getString(R.string.pick_app), getString(R.string.pick_shortcut))
        darkDialog()
            .setTitle(R.string.add_item)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showSystemActions(slot)
                    1 -> showAppPicker(slot)
                    2 -> pickShortcutApp(slot)
                }
            }
            .show()
    }

    private fun showSystemActions(slot: Int) {
        // 「點外圍時執行動作」不提供「取消」（點外圍本身就會收起選單）
        val actions = BuiltInAction.entries.filter { it.isSupported && (slot != SLOT_OUTSIDE_ACTION || it.usableAsOutsideAction) }
        val lowSat = repository.lowSaturationIcons
        val adapter = object : BaseAdapter() {
            override fun getCount() = actions.size
            override fun getItem(position: Int) = actions[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val a = actions[position]
                return iconRow(convertView, renderer.iconFor(QuickMenuItem.BuiltIn(a), lowSat), getString(a.labelRes))
            }
        }
        val list = ListView(this).apply { this.adapter = adapter; divider = null }
        val dialog = darkDialog().setTitle(R.string.pick_system).setView(list).setNegativeButton(R.string.cancel, null).create()
        list.setOnItemClickListener { _, _, pos, _ ->
            placeItem(slot, QuickMenuItem.BuiltIn(actions[pos]))
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun showAppPicker(slot: Int) {
        val apps = InstalledApps.list(this)
        val lowSat = repository.lowSaturationIcons
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), 0) }
        val search = EditText(this).apply {
            hint = getString(R.string.search_apps)
            isSingleLine = true
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_secondary))
        }
        val listView = ListView(this).apply { divider = null }
        container.addView(search)
        container.addView(listView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(400)))

        var filtered: List<InstalledApp> = apps
        val adapter = object : BaseAdapter() {
            override fun getCount() = filtered.size
            override fun getItem(position: Int) = filtered[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val app = filtered[position]
                val icon = app.icon.constantState?.newDrawable()?.mutate() ?: app.icon
                return iconRow(convertView, renderer.iconFor(QuickMenuItem.App(app.packageName, app.label), lowSat) ?: icon, app.label)
            }
        }
        listView.adapter = adapter
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                filtered = if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                adapter.notifyDataSetChanged()
            }
        })
        val dialog = darkDialog().setTitle(R.string.pick_app).setView(container).setNegativeButton(R.string.cancel, null).create()
        listView.setOnItemClickListener { _, _, position, _ ->
            val app = filtered[position]
            placeItem(slot, QuickMenuItem.App(app.packageName, app.label))
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun iconRow(convertView: View?, icon: android.graphics.drawable.Drawable?, label: String): View {
        val row = (convertView as? LinearLayout) ?: LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(10))
            addView(ImageView(context), LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(16) })
            addView(TextView(context).apply { textSize = 16f; setTextColor(getColor(R.color.text_primary)) })
        }
        (row.getChildAt(0) as ImageView).setImageDrawable(icon)
        (row.getChildAt(1) as TextView).text = label
        return row
    }

    /** 舊式捷徑：列出有回應 ACTION_CREATE_SHORTCUT 的 activity。 */
    private fun pickShortcutApp(slot: Int) {
        val pm = packageManager
        val configs = pm.queryIntentActivities(Intent(Intent.ACTION_CREATE_SHORTCUT), PackageManager.MATCH_ALL)
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        if (configs.isEmpty()) {
            Toast.makeText(this, R.string.no_apps, Toast.LENGTH_SHORT).show()
            return
        }
        val labels = configs.map { ri ->
            val l = ri.loadLabel(pm).toString()
            val app = InstalledApps.label(this, ri.activityInfo.packageName)
            if (app != null && app != l) "$l（$app）" else l
        }.toTypedArray()
        darkDialog()
            .setTitle(R.string.pick_shortcut)
            .setItems(labels) { _, which ->
                val ri = configs[which]
                pendingSlot = slot
                val create = Intent(Intent.ACTION_CREATE_SHORTCUT)
                    .setComponent(ComponentName(ri.activityInfo.packageName, ri.activityInfo.name))
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(create, REQ_CREATE_SHORTCUT)
                } catch (e: Exception) {
                    Toast.makeText(this, R.string.shortcut_failed, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- 編輯 ----------

    private fun showEditDialog(slot: Int, item: QuickMenuItem) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(8), dp(24), 0) }
        val input = EditText(this).apply {
            hint = getString(R.string.label_hint)
            setText(item.displayLabel(this@MainActivity))
            setSelection(text.length)
            isSingleLine = true
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_secondary))
        }
        box.addView(input)
        val showSwitch = Switch(this)
        box.addView(switchRow(getString(R.string.show_label), showSwitch, item.showLabel))

        // 顯示圖示
        val iconSwitch = Switch(this)
        box.addView(switchRow(getString(R.string.show_icon), iconSwitch, item.showIcon))

        // 圖示：目前的預覽 + 名稱，點擊開啟通用圖示選擇器
        var chosenIconId: String? = item.customIconId
        val iconPreview = ImageView(this)
        val iconName = TextView(this).apply { textSize = 15f; setTextColor(getColor(R.color.text_secondary)) }
        fun refreshIconRow() {
            val general = GeneralIcon.fromId(chosenIconId)
            iconPreview.setImageDrawable(
                if (general != null) getDrawable(general.iconRes)
                else renderer.iconFor(item.withAppearance(item.customLabel, item.showLabel, true, null), repository.lowSaturationIcons)
            )
            iconName.text = getString(general?.labelRes ?: R.string.icon_default)
            iconPreview.alpha = if (iconSwitch.isChecked) 1f else 0.35f
        }
        val iconRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(4))
            isClickable = true
            background = getDrawable(R.drawable.cell_ripple)
        }
        iconRow.addView(TextView(this).apply {
            text = getString(R.string.icon)
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        iconRow.addView(iconName, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) })
        iconRow.addView(iconPreview, LinearLayout.LayoutParams(dp(28), dp(28)))
        iconRow.setOnClickListener {
            showIconPicker(item, chosenIconId) { picked ->
                chosenIconId = picked
                refreshIconRow()
            }
        }
        iconSwitch.setOnCheckedChangeListener { _, _ -> refreshIconRow() }
        refreshIconRow()
        box.addView(iconRow)

        darkDialog()
            .setTitle(item.defaultLabel(this))
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ ->
                val typed = input.text.toString().trim()
                val custom = if (typed == item.defaultLabel(this)) null else typed
                repository.setSlot(slot, item.withAppearance(custom, showSwitch.isChecked, iconSwitch.isChecked, chosenIconId))
                renderGrid()
            }
            .setNeutralButton(R.string.remove) { _, _ -> repository.setSlot(slot, null); renderGrid() }
            .setNegativeButton(R.string.replace_item) { _, _ -> showPicker(slot) }
            .show()
    }

    private fun switchRow(label: String, sw: Switch, checked: Boolean): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        sw.isChecked = checked
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        return row
    }

    /**
     * 通用圖示選擇器（深色）：格狀排列，第一項為「預設圖示」（恢復原本的 App／系統圖示），其後為所有通用圖示。
     * @param onPicked 回傳選到的通用圖示 ID；選「預設圖示」時為 null
     */
    private fun showIconPicker(item: QuickMenuItem, current: String?, onPicked: (String?) -> Unit) {
        val scroll = ScrollView(this)
        val grid = android.widget.GridLayout(this).apply {
            columnCount = 4
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        scroll.addView(grid)
        val dialog = darkDialog().setTitle(R.string.icon).setView(scroll).setNegativeButton(R.string.cancel, null).create()
        val choices: List<GeneralIcon?> = listOf<GeneralIcon?>(null) + GeneralIcon.entries
        val currentId = GeneralIcon.fromId(current)?.id
        for (choice in choices) {
            val selected = choice?.id == currentId
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(10), dp(4), dp(8))
                background = getDrawable(if (selected) R.drawable.icon_choice_selected else R.drawable.cell_ripple)
                isClickable = true
            }
            cell.addView(ImageView(this).apply {
                setImageDrawable(
                    if (choice != null) getDrawable(choice.iconRes)
                    else renderer.iconFor(item.withAppearance(item.customLabel, item.showLabel, true, null), repository.lowSaturationIcons)
                )
            }, LinearLayout.LayoutParams(dp(32), dp(32)))
            cell.addView(TextView(this).apply {
                text = getString(choice?.labelRes ?: R.string.icon_default)
                textSize = 11f
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(getColor(if (selected) R.color.text_primary else R.color.text_secondary))
                setPadding(0, dp(4), 0, 0)
            })
            cell.contentDescription = getString(choice?.labelRes ?: R.string.icon_default)
            cell.setOnClickListener {
                onPicked(choice?.id)
                dialog.dismiss()
            }
            grid.addView(cell, android.widget.GridLayout.LayoutParams().apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
            })
        }
        dialog.show()
    }

    private fun darkDialog() = AlertDialog.Builder(this, R.style.Theme_QuickMenu_Dialog)

    // ---------- 狀態 ----------

    private fun isServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val me = ComponentName(this, com.github.toober77.quickmenu.service.QuickMenuAccessibilityService::class.java)
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { ComponentName.unflattenFromString(it.id) == me }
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

    companion object {
        private const val REQ_CREATE_SHORTCUT = 1002
        private const val SLOT_NONE = -1
        /** 選擇器的目標是「點外圍時的動作」而不是某一格。 */
        private const val SLOT_OUTSIDE_ACTION = -2
    }
}
