package com.example.myapp.ui.usage

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import com.example.myapp.R
import com.example.myapp.data.ComputerSync
import com.example.myapp.data.PunishmentConfig
import com.example.myapp.data.PunishmentManager
import com.example.myapp.data.UsageCollector
import com.example.myapp.data.UsageRecord
import com.example.myapp.data.UsageStore
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 使用情况：首页两个大按钮（读取当日使用情况 / 使用统计）。
 * - 读取当日使用情况：手机用系统使用情况自动读取，电脑从 GitHub 同步 JSON 后由 DeepSeek 总结；
 * - 使用统计：按日期汇总三台设备的使用时长。
 */
class UsageFragment : Fragment() {

    companion object {
        private const val TAG = "UsageFragment"
        private const val PREFS_NAME = "usage_prefs"

        // 电脑 JSON 总结使用 DeepSeek
        private const val DEEPSEEK_URL = "https://api.deepseek.com/v1/chat/completions"
        private const val DEEPSEEK_MODEL = "deepseek-v4-flash"
        private const val DEEPSEEK_PROMPT = """
请根据上面这份 JSON 汇总电脑使用情况，只输出一个 JSON 对象，不要输出其他文字，不要用 markdown 代码块：
{
  "is_screen_time": true,
  "page_type": "computer",
  "total_text": "总时长原文，例如 2小时18分钟",
  "total_minutes": 数字,
  "categories": [{"name": "应用名", "minutes": 数字}],
  "notes": "统计说明，没有则留空字符串"
}
要求：总时长 = 所有应用 seconds 之和，换算成分钟并四舍五入；categories 按应用列出 minutes（四舍五入，只列大于 0 的）；不要编造数据。
"""

    }

    private var landingView: View? = null
    private var uploadView: View? = null
    private var statsView: View? = null
    private var backCallback: OnBackPressedCallback? = null

    private var btnUploadToday: Button? = null
    private var tvUploadStatus: TextView? = null

    private var usageStore: UsageStore? = null
    private var btnToday: Button? = null
    private var btnWeek: Button? = null
    private var btnHistory: Button? = null
    private var btnDetail: Button? = null
    private var tvTotalLabel: TextView? = null
    private var tvTotalBig: TextView? = null
    private var tvTotalSub: TextView? = null
    private var tvAllowance: TextView? = null
    private var tvCardPcValue: TextView? = null
    private var tvCardPcSub1: TextView? = null
    private var tvCardPcSub2: TextView? = null
    private var tvCardMobileValue: TextView? = null
    private var tvCardMobileSub1: TextView? = null
    private var tvCardMobileSub2: TextView? = null
    private var detailView: View? = null
    private var btnDetailBack: ImageButton? = null
    private var tvDetailText: TextView? = null
    private var chartGroupRow: View? = null
    private var chartPc: SimpleBarChart? = null
    private var chartMobile: SimpleBarChart? = null
    private var chartWeek: SimpleBarChart? = null
    private var statsMain: View? = null
    private var calendarView: View? = null
    private var calendarGrid: LinearLayout? = null
    private var tvCalendarTitle: TextView? = null
    private var btnCalPrev: ImageButton? = null
    private var btnCalNext: ImageButton? = null

    private var currentPeriod = "today" // today / week / date
    private var shownDate = ""
    private var calendarYear = 0
    private var calendarMonth = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_usage, container, false)
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        usageStore = UsageStore(requireContext())
        landingView = view.findViewById(R.id.landing_view)
        uploadView = view.findViewById(R.id.upload_view)
        statsView = view.findViewById(R.id.stats_view)
        btnUploadToday = view.findViewById(R.id.btn_upload_today)
        tvUploadStatus = view.findViewById(R.id.tv_upload_status)
        btnHistory = view.findViewById(R.id.btn_history)
        btnToday = view.findViewById(R.id.btn_today)
        btnWeek = view.findViewById(R.id.btn_week)
        btnDetail = view.findViewById(R.id.btn_detail)
        tvTotalLabel = view.findViewById(R.id.tv_total_label)
        tvTotalBig = view.findViewById(R.id.tv_total_big)
        tvTotalSub = view.findViewById(R.id.tv_total_sub)
        tvAllowance = view.findViewById(R.id.tv_allowance)
        tvCardPcValue = view.findViewById(R.id.tv_card_pc_value)
        tvCardPcSub1 = view.findViewById(R.id.tv_card_pc_sub1)
        tvCardPcSub2 = view.findViewById(R.id.tv_card_pc_sub2)
        tvCardMobileValue = view.findViewById(R.id.tv_card_mobile_value)
        tvCardMobileSub1 = view.findViewById(R.id.tv_card_mobile_sub1)
        tvCardMobileSub2 = view.findViewById(R.id.tv_card_mobile_sub2)
        detailView = view.findViewById(R.id.detail_view)
        btnDetailBack = view.findViewById(R.id.btn_detail_back)
        tvDetailText = view.findViewById(R.id.tv_detail_text)
        chartGroupRow = view.findViewById(R.id.chart_group_row)
        chartPc = view.findViewById(R.id.chart_pc)
        chartMobile = view.findViewById(R.id.chart_mobile)
        chartWeek = view.findViewById(R.id.chart_week)
        statsMain = view.findViewById(R.id.stats_main)
        calendarView = view.findViewById(R.id.calendar_view)
        calendarGrid = view.findViewById(R.id.calendar_grid)
        tvCalendarTitle = view.findViewById(R.id.tv_calendar_title)
        btnCalPrev = view.findViewById(R.id.btn_cal_prev)
        btnCalNext = view.findViewById(R.id.btn_cal_next)

        // 首页两个大按钮
        btnUploadToday?.setOnClickListener { showUpload() }
        view.findViewById<Button>(R.id.btn_usage_stats).setOnClickListener { showStatsPage() }
        view.findViewById<ImageButton>(R.id.btn_upload_back).setOnClickListener { showLanding() }
        view.findViewById<ImageButton>(R.id.btn_stats_back).setOnClickListener { showLanding() }

        // 返回键：上传/统计页里按返回回到首页
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (detailView?.visibility == View.VISIBLE) {
                    closeDetailView()
                } else if (uploadView?.visibility == View.VISIBLE || statsView?.visibility == View.VISIBLE) {
                    showLanding()
                }
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback!!)

        // 自动读取手机使用情况（UsageStatsManager）
        view.findViewById<Button>(R.id.btn_auto_read).setOnClickListener {
            if (!UsageCollector.hasUsageAccess(requireContext())) {
                Toast.makeText(
                    requireContext(),
                    R.string.usage_auto_read_permission,
                    Toast.LENGTH_LONG
                ).show()
                try {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                } catch (e: Exception) {
                    // 部分 ROM 可能没有该设置页
                }
                return@setOnClickListener
            }
            val ok = UsageCollector.collectToday(requireContext())
            Toast.makeText(
                requireContext(),
                if (ok) R.string.usage_auto_read_ok else R.string.usage_auto_read_empty,
                Toast.LENGTH_SHORT
            ).show()
            if (ok) {
                PunishmentManager.refreshToday(requireContext())
                shownDate = today()
                currentPeriod = "today"
                updatePeriodButtons()
                renderPeriod()
                refreshLandingStatus()
            }
        }

        // GitHub 配置（电脑 JSON 中转）
        if (ComputerSync.hasGithubConfig(requireContext())) {
            view.findViewById<LinearLayout>(R.id.github_section).visibility = View.GONE
        } else {
            view.findViewById<Button>(R.id.btn_save_github).setOnClickListener {
                val owner = view.findViewById<EditText>(R.id.et_gh_owner).text.toString()
                val repo = view.findViewById<EditText>(R.id.et_gh_repo).text.toString()
                val token = view.findViewById<EditText>(R.id.et_gh_token).text.toString()
                if (owner.isBlank() || repo.isBlank()) {
                    Toast.makeText(requireContext(), R.string.usage_github_missing, Toast.LENGTH_SHORT)
                        .show()
                } else {
                    ComputerSync.saveGithubConfig(requireContext(), owner, repo, token)
                    view.findViewById<LinearLayout>(R.id.github_section).visibility = View.GONE
                    Toast.makeText(requireContext(), R.string.usage_github_saved, Toast.LENGTH_SHORT)
                        .show()
                }
            }
        }

        // 从 GitHub 同步电脑数据
        view.findViewById<Button>(R.id.btn_gh_sync).setOnClickListener {
            if (!ComputerSync.hasGithubConfig(requireContext())) {
                Toast.makeText(requireContext(), R.string.usage_gh_sync_fail, Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }
            Thread {
                val ok = ComputerSync.syncToday(requireContext())
                view?.post {
                    Toast.makeText(
                        requireContext(),
                        if (ok) R.string.usage_gh_sync_ok else R.string.usage_gh_sync_fail,
                        Toast.LENGTH_SHORT
                    ).show()
                    if (ok) {
                        PunishmentManager.refreshToday(requireContext())
                        shownDate = today()
                        currentPeriod = "today"
                        updatePeriodButtons()
                        renderPeriod()
                        refreshLandingStatus()
                    }
                }
            }.start()
        }

        // 使用统计：历史记录（日历）+ 本周/本日
        btnHistory?.setOnClickListener {
            if (calendarView?.visibility == View.VISIBLE) {
                closeCalendar()
            } else {
                openCalendar()
            }
        }
        btnCalPrev?.setOnClickListener {
            calendarMonth--
            if (calendarMonth < 0) {
                calendarMonth = 11
                calendarYear--
            }
            renderCalendar()
        }
        btnCalNext?.setOnClickListener {
            calendarMonth++
            if (calendarMonth > 11) {
                calendarMonth = 0
                calendarYear++
            }
            renderCalendar()
        }
        btnToday?.setOnClickListener {
            currentPeriod = "today"
            shownDate = today()
            updatePeriodButtons()
            renderPeriod()
        }
        btnWeek?.setOnClickListener {
            currentPeriod = "week"
            updatePeriodButtons()
            renderPeriod()
        }
        // 详细：进入独立页面
        btnDetail?.setOnClickListener { showDetailView() }
        btnDetailBack?.setOnClickListener { closeDetailView() }

        refreshLandingStatus()
        shownDate = today()
        currentPeriod = "today"
        updatePeriodButtons()
        renderPeriod()
        updateBackEnabled()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        updateBackEnabled()
    }

    // ---------- 三个视图切换 ----------

    private fun showLanding() {
        landingView?.visibility = View.VISIBLE
        uploadView?.visibility = View.GONE
        statsView?.visibility = View.GONE
        refreshLandingStatus()
        updateBackEnabled()
    }

    private fun showUpload() {
        landingView?.visibility = View.GONE
        uploadView?.visibility = View.VISIBLE
        statsView?.visibility = View.GONE
        updateBackEnabled()
    }

    private fun showStatsPage() {
        landingView?.visibility = View.GONE
        uploadView?.visibility = View.GONE
        statsView?.visibility = View.VISIBLE
        shownDate = today()
        currentPeriod = "today"
        updatePeriodButtons()
        renderPeriod()
        updateBackEnabled()
    }

    private fun showDetailView() {
        statsMain?.visibility = View.GONE
        calendarView?.visibility = View.GONE
        detailView?.visibility = View.VISIBLE
        updateBackEnabled()
    }

    private fun closeDetailView() {
        detailView?.visibility = View.GONE
        statsMain?.visibility = View.VISIBLE
        updateBackEnabled()
    }

    private fun updateBackEnabled() {
        backCallback?.isEnabled = !isHidden &&
            (uploadView?.visibility == View.VISIBLE ||
                statsView?.visibility == View.VISIBLE ||
                detailView?.visibility == View.VISIBLE)
    }

    /** 今日上传状态：3 台设备都传了就淡化按钮，但仍可进入 */
    private fun refreshLandingStatus() {
        val records = usageStore?.loadRecords(today()).orEmpty()
        val deviceCount = records.map { it.device }.count { it == "phone" || it == "computer" }
        btnUploadToday?.alpha = if (deviceCount >= 2) 0.5f else 1f
        tvUploadStatus?.text = if (deviceCount == 0) {
            getString(R.string.usage_upload_empty)
        } else {
            getString(R.string.usage_upload_count, deviceCount)
        }
    }

    /** 分组统计：电脑=工作/娱乐；移动端（手机）=娱乐/其他 */
    private data class GroupStats(
        val computerTotal: Int,
        val computerWork: Int,
        val computerEnt: Int,
        val mobileTotal: Int,
        val mobileEnt: Int,
        val mobileOther: Int,
        val total: Int,
        val entTotal: Int
    )

    private fun computeGroups(records: List<UsageRecord>): GroupStats {
        var computerTotal = 0
        var computerEnt = 0
        var mobileTotal = 0
        var mobileEnt = 0
        records.forEach { r ->
            when (r.device) {
                "computer" -> {
                    computerTotal += r.totalMinutes
                    computerEnt += r.categories
                        .filter { PunishmentConfig.isEntertainment(it.first, "computer") }
                        .sumOf { it.second }
                }
                "phone" -> {
                    mobileTotal += r.totalMinutes
                    mobileEnt += r.categories
                        .filter { PunishmentConfig.isEntertainment(it.first, r.device) }
                        .sumOf { it.second }
                }
                else -> {} // 平板不再计入移动端
            }
        }
        return GroupStats(
            computerTotal = computerTotal,
            computerWork = computerTotal - computerEnt,
            computerEnt = computerEnt,
            mobileTotal = mobileTotal,
            mobileEnt = mobileEnt,
            mobileOther = mobileTotal - mobileEnt,
            total = computerTotal + mobileTotal,
            entTotal = computerEnt + mobileEnt
        )
    }

    private fun mergeCategories(records: List<UsageRecord>): Map<String, Int> {
        val merged = mutableMapOf<String, Int>()
        records.forEach { record ->
            record.categories.forEach { (name, minutes) ->
                merged[name] = (merged[name] ?: 0) + minutes
            }
        }
        return merged
    }

    /** 电脑柱：工作/娱乐（无数据返回 null） */
    private fun buildPcBar(g: GroupStats): SimpleBarChart.Bar? {
        if (g.computerTotal <= 0) return null
        return SimpleBarChart.Bar(
            "电脑",
            listOf(
                SimpleBarChart.Segment("工作", g.computerWork, 0xFF546E7A.toInt()),
                SimpleBarChart.Segment("娱乐", g.computerEnt, 0xFFFB8C00.toInt())
            ).filter { it.value > 0 }
        )
    }

    /** 手机柱：娱乐/其他（无数据返回 null） */
    private fun buildMobileBar(g: GroupStats): SimpleBarChart.Bar? {
        if (g.mobileTotal <= 0) return null
        return SimpleBarChart.Bar(
            "手机",
            listOf(
                SimpleBarChart.Segment("娱乐", g.mobileEnt, 0xFFFB8C00.toInt()),
                SimpleBarChart.Segment("其他", g.mobileOther, 0xFF43A047.toInt())
            ).filter { it.value > 0 }
        )
    }

    // ---------- 使用统计 ----------

    /** 按当前模式（本日/本周/指定日期）渲染柱状图和明细 */
    private fun renderPeriod() {
        when (currentPeriod) {
            "week" -> renderWeek()
            else -> renderDay(shownDate)
        }
    }

    /** 本日（或日历选中的某天）：柱状图 = 电脑/移动端两组，明细 = 当天分组汇总 */
    private fun renderDay(date: String) {
        val records = usageStore?.loadRecords(date).orEmpty()
        val groups = computeGroups(records)

        // 电脑与移动端分开展示，两张图各自独立比例
        chartGroupRow?.visibility = View.VISIBLE
        chartWeek?.visibility = View.GONE
        val pcBar = buildPcBar(groups)
        chartPc?.visibility = if (pcBar != null) View.VISIBLE else View.GONE
        chartPc?.setData(if (pcBar != null) listOf(pcBar) else emptyList())
        val mobileBar = buildMobileBar(groups)
        chartMobile?.visibility = if (mobileBar != null) View.VISIBLE else View.GONE
        chartMobile?.setData(if (mobileBar != null) listOf(mobileBar) else emptyList())

        updateOverview(
            label = if (date == today()) "今日总使用" else "当日总使用",
            dateText = date,
            g = groups,
            records = records
        )
        renderDayDetail(date, records, groups)
        setAllowanceLine(date, groups.entTotal)
    }

    /** 本周：柱状图 = 周一至周日每天总时长，明细 = 本周分组汇总 */
    @SuppressLint("SetTextI18n")
    private fun renderWeek() {
        val now = Calendar.getInstance()
        val monday = now.clone() as Calendar
        monday.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        val dates = (0..6).map { offset ->
            val c = monday.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, offset)
            String.format(
                "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
            )
        }
        val records = dates.flatMap { usageStore?.loadRecords(it).orEmpty() }

        chartGroupRow?.visibility = View.GONE
        chartWeek?.visibility = View.VISIBLE
        tvAllowance?.visibility = View.GONE
        val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
        chartWeek?.setData(
            dates.mapIndexed { i, d ->
                val total = records.filter { it.date == d }.sumOf { it.totalMinutes }
                SimpleBarChart.Bar(
                    dayLabels[i],
                    listOf(SimpleBarChart.Segment("", total, 0xFF1E88E5.toInt()))
                )
            }
        )
        val groups = computeGroups(records)
        updateOverview(
            label = "本周总使用",
            dateText = "${dates.first()} ~ ${dates.last()}",
            g = groups,
            records = records
        )
        renderWeekDetail(records, groups)
    }

    /** 娱乐额度总览行（仅本日/指定日期模式） */
    @SuppressLint("SetTextI18n")
    private fun setAllowanceLine(date: String, entTotal: Int) {
        val tv = tvAllowance ?: return
        tv.visibility = View.VISIBLE
        val allowance = PunishmentManager.allowanceForDate(requireContext(), date)
        val overrun = maxOf(0, entTotal - allowance)
        tv.text = "今日娱乐额度：${formatMinutes(allowance)}" +
            " ｜ 实际 ${formatMinutes(entTotal)}" +
            " ｜ 超时 ${formatMinutes(overrun)}"
        if (PunishmentManager.isRestrictionActiveOnDate(requireContext(), date)) {
            tv.text = tv.text.toString() + "\n" + getString(R.string.usage_restriction_hint)
        }
    }

    /** 日历选中的日期 */
    private fun showDateStats(date: String) {
        currentPeriod = "date"
        shownDate = date
        updatePeriodButtons()
        renderPeriod()
    }

    private fun updatePeriodButtons() {
        btnToday?.alpha = if (currentPeriod == "today") 1f else 0.45f
        btnWeek?.alpha = if (currentPeriod == "week") 1f else 0.45f
    }

    /** 主界面总览：大字号总使用 + 电脑/移动端卡片 */
    @SuppressLint("SetTextI18n")
    private fun updateOverview(
        label: String,
        dateText: String,
        g: GroupStats,
        records: List<UsageRecord>
    ) {
        tvTotalLabel?.text = label
        if (records.isEmpty()) {
            tvTotalBig?.text = "—"
            tvTotalSub?.text = getString(R.string.usage_stats_empty)
            tvCardPcValue?.text = "—"
            tvCardPcSub1?.text = "工作：—"
            tvCardPcSub2?.text = "娱乐：—"
            tvCardMobileValue?.text = "—"
            tvCardMobileSub1?.text = "娱乐：—"
            tvCardMobileSub2?.text = "其他：—"
            return
        }
        tvTotalBig?.text = formatMinutes(g.total)
        tvTotalSub?.text = "$dateText · ${records.size} 台设备 · 娱乐合计 ${formatMinutes(g.entTotal)}"
        if (g.computerTotal > 0) {
            tvCardPcValue?.text = formatMinutes(g.computerTotal)
            tvCardPcSub1?.text = "工作：${formatMinutes(g.computerWork)}"
            tvCardPcSub2?.text = "娱乐：${formatMinutes(g.computerEnt)}"
        } else {
            tvCardPcValue?.text = "—"
            tvCardPcSub1?.text = "工作：—"
            tvCardPcSub2?.text = "娱乐：—"
        }
        if (g.mobileTotal > 0) {
            tvCardMobileValue?.text = formatMinutes(g.mobileTotal)
            tvCardMobileSub1?.text = "娱乐：${formatMinutes(g.mobileEnt)}"
            tvCardMobileSub2?.text = "其他：${formatMinutes(g.mobileOther)}"
        } else {
            tvCardMobileValue?.text = "—"
            tvCardMobileSub1?.text = "娱乐：—"
            tvCardMobileSub2?.text = "其他：—"
        }
    }

    /** 本日明细：电脑=工作/娱乐，移动端（手机）=娱乐/其他 */
    @SuppressLint("SetTextI18n")
    private fun renderDayDetail(date: String, records: List<UsageRecord>, g: GroupStats) {
        val tv = tvDetailText ?: return
        if (records.isEmpty()) {
            tv.text = getString(R.string.usage_stats_empty)
            return
        }

        val sb = StringBuilder()
        sb.append("本日详情\n")
        if (g.computerTotal > 0) {
            sb.append("电脑：").append(formatMinutes(g.computerTotal)).append("（工作 ")
                .append(formatMinutes(g.computerWork)).append(" / 娱乐 ")
                .append(formatMinutes(g.computerEnt)).append("）\n")
        }
        if (g.mobileTotal > 0) {
            sb.append("移动端（手机）：").append(formatMinutes(g.mobileTotal)).append("（娱乐 ")
                .append(formatMinutes(g.mobileEnt)).append(" / 其他 ")
                .append(formatMinutes(g.mobileOther)).append("）\n")
        }
        val merged = mergeCategories(records)
        if (merged.isNotEmpty()) {
            sb.append("合并条目：\n")
            merged.entries.sortedByDescending { it.value }.forEach { (name, minutes) ->
                sb.append("  ").append(name).append("：").append(minutes).append("分钟\n")
            }
        }
        sb.append("娱乐合计（三端）：").append(formatMinutes(g.entTotal))
        tv.text = sb.toString()
    }

    /** 本周明细 */
    @SuppressLint("SetTextI18n")
    private fun renderWeekDetail(records: List<UsageRecord>, g: GroupStats) {
        val tv = tvDetailText ?: return
        if (records.isEmpty()) {
            tv.text = getString(R.string.usage_stats_empty)
            return
        }

        val sb = StringBuilder()
        sb.append("本周详情（").append(records.size).append(" 条记录）\n")
        if (g.computerTotal > 0) {
            sb.append("电脑：").append(formatMinutes(g.computerTotal)).append("（工作 ")
                .append(formatMinutes(g.computerWork)).append(" / 娱乐 ")
                .append(formatMinutes(g.computerEnt)).append("）\n")
        }
        if (g.mobileTotal > 0) {
            sb.append("移动端（手机）：").append(formatMinutes(g.mobileTotal)).append("（娱乐 ")
                .append(formatMinutes(g.mobileEnt)).append(" / 其他 ")
                .append(formatMinutes(g.mobileOther)).append("）\n")
        }
        val merged = mergeCategories(records)
        if (merged.isNotEmpty()) {
            sb.append("合并条目：\n")
            merged.entries.sortedByDescending { it.value }.forEach { (name, minutes) ->
                sb.append("  ").append(name).append("：").append(minutes).append("分钟\n")
            }
        }
        sb.append("娱乐合计（周）：").append(formatMinutes(g.entTotal))
        tv.text = sb.toString()
    }

    // ---------- 日历 ----------

    private fun openCalendar() {
        val now = Calendar.getInstance()
        calendarYear = now.get(Calendar.YEAR)
        calendarMonth = now.get(Calendar.MONTH)
        // 隐藏统计主视图，避免与日历重叠
        statsMain?.visibility = View.GONE
        calendarView?.visibility = View.VISIBLE
        renderCalendar()
    }

    private fun closeCalendar() {
        calendarView?.visibility = View.GONE
        statsMain?.visibility = View.VISIBLE
    }

    @SuppressLint("SetTextI18n")
    private fun renderCalendar() {
        tvCalendarTitle?.text = "${calendarYear}年${calendarMonth + 1}月"
        val grid = calendarGrid ?: return
        grid.removeAllViews()

        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(calendarYear, calendarMonth, 1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstWeekday = cal.get(Calendar.DAY_OF_WEEK) // 1 = 周日
        val offset = (firstWeekday + 5) % 7 // 周一开头
        val totalCells = ((offset + daysInMonth + 6) / 7) * 7
        val recordDates = usageStore?.availableDates().orEmpty().toSet()
        val todayStr = today()
        val density = resources.displayMetrics.density

        for (r in 0 until totalCells / 7) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (c in 0 until 7) {
                val i = r * 7 + c
                val day = i - offset + 1
                val dateStr = if (day in 1..daysInMonth) {
                    String.format("%04d-%02d-%02d", calendarYear, calendarMonth + 1, day)
                } else null

                val cell = TextView(requireContext()).apply {
                    text = if (day in 1..daysInMonth) day.toString() else ""
                    gravity = Gravity.CENTER
                    textSize = 14f
                    isClickable = dateStr != null

                    val hasRecord = dateStr != null && dateStr in recordDates
                    if (hasRecord) {
                        setTextColor(0xFFFFFFFF.toInt())
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(0xFF1E88E5.toInt())
                        }
                    } else {
                        setTextColor(0xFF212121.toInt())
                    }
                    if (dateStr == todayStr) {
                        setTypeface(typeface, Typeface.BOLD)
                    }
                    if (dateStr != null) {
                        setOnClickListener {
                            closeCalendar()
                            showDateStats(dateStr)
                        }
                    }
                }
                val cellSize = (40 * density).toInt()
                val lp = LinearLayout.LayoutParams(cellSize, cellSize)
                val margin = (4 * density).toInt()
                lp.setMargins(margin, margin, margin, margin)
                row.addView(cell, lp)
            }
            grid.addView(row)
        }
    }

    private fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}小时${m}分钟" else "${m}分钟"
    }

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

}
