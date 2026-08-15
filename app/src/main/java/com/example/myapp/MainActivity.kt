package com.example.myapp

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.myapp.ui.courses.CoursesFragment
import com.example.myapp.data.PunishmentManager
import com.example.myapp.service.UsageMonitorService
import com.example.myapp.ui.report.ReportFragment
import com.example.myapp.ui.settings.SettingsFragment
import com.example.myapp.ui.usage.UsageFragment
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * 应用的主界面：负责底部导航栏，以及三个页面（首页 / 日报 / 设置）之间的切换。
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG_COURSES = "courses"
        private const val TAG_REPORT = "report"
        private const val TAG_SETTINGS = "settings"
        private const val TAG_USAGE = "usage"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // 娱乐惩罚：初始化定时检测与补结算，并申请通知权限
        PunishmentManager.init(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        // 前台常驻服务：防止被滑动清除后影响闹钟结算与娱乐限制
        ContextCompat.startForegroundService(
            this,
            Intent(this, UsageMonitorService::class.java)
        )

        // 处理系统栏：只给根布局留出顶部和左右的空间；
        // 底部交给 BottomNavigationView 自己处理，否则按钮下方会出现多余的空白
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_courses -> showFragment(TAG_COURSES) { CoursesFragment() }
                R.id.nav_report -> showFragment(TAG_REPORT) { ReportFragment() }
                R.id.nav_settings -> showFragment(TAG_SETTINGS) { SettingsFragment() }
                R.id.nav_usage -> showFragment(TAG_USAGE) { UsageFragment() }
            }
            true // 返回 true 表示本次选中已处理
        }

        // 首次进入默认选中首页（旋转屏幕后由系统恢复之前的选中状态）
        if (savedInstanceState == null) {
            bottomNavigation.selectedItemId = R.id.nav_courses
        }
    }

    /**
     * 在同一个容器里切换 Fragment：
     * 已经创建过的页面直接显示（保留页面状态，比如日报里填的内容），没创建过的才新建。
     */
    private fun showFragment(tag: String, createFragment: () -> Fragment) {
        val fragmentManager = supportFragmentManager
        val transaction = fragmentManager.beginTransaction()

        // 先把当前所有已添加的 Fragment 隐藏
        fragmentManager.fragments.forEach { fragment ->
            if (fragment.isAdded) {
                transaction.hide(fragment)
            }
        }

        // 查找目标 Fragment：存在则显示，不存在则新建并加入容器
        var target = fragmentManager.findFragmentByTag(tag)
        if (target == null) {
            target = createFragment()
            transaction.add(R.id.fragment_container, target, tag)
        } else {
            transaction.show(target)
        }
        transaction.commit()
    }
}
