package com.example.myapp

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.myapp.ui.courses.CoursesFragment
import com.example.myapp.ui.report.ReportFragment
import com.example.myapp.ui.settings.SettingsFragment
import com.example.myapp.ui.sop.SopFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.io.File

/**
 * 应用主界面：负责四个底部导航页面之间的切换。
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG_COURSES = "courses"
        private const val TAG_SOP = "sop"
        private const val TAG_REPORT = "report"
        private const val TAG_SETTINGS = "settings"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        removeRetiredFeatureData()
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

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
                R.id.nav_sop -> showFragment(TAG_SOP) { SopFragment() }
                R.id.nav_report -> showFragment(TAG_REPORT) { ReportFragment() }
                R.id.nav_settings -> showFragment(TAG_SETTINGS) { SettingsFragment() }
            }
            true // 返回 true 表示本次选中已处理
        }

        // 首次进入默认选中首页（旋转屏幕后由系统恢复之前的选中状态）
        if (savedInstanceState == null) {
            bottomNavigation.selectedItemId = R.id.nav_courses
        }
    }

    /** 清除旧版本遗留的限制配置、GitHub 凭据和屏幕使用记录。 */
    private fun removeRetiredFeatureData() {
        deleteSharedPreferences("restriction_prefs")
        deleteSharedPreferences("usage_prefs")
        deleteFile("punishment_state.json")
        File(filesDir, "usage_records").deleteRecursively()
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
