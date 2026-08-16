package com.example.myapp.ui.settings

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myapp.R
import com.example.myapp.data.RequestResult
import com.example.myapp.data.RestrictionConfig
import com.example.myapp.data.RestrictionPhase
import com.example.myapp.data.RestrictionStore
import com.example.myapp.service.PunishmentAccessibilityService
import java.util.Locale
import kotlin.math.ceil

/**
 * 设置
 */
class SettingsFragment : Fragment() {
    private lateinit var store: RestrictionStore
    private lateinit var adapter: RestrictedAppAdapter
    private lateinit var accessibilityStatus: TextView
    private lateinit var noApps: TextView
    private lateinit var recycler: RecyclerView
    private val handler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            if (isAdded && !isHidden) {
                refresh()
                handler.postDelayed(this, 1000L)
            }
        }
    }
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = RestrictionStore(requireContext())
        accessibilityStatus = view.findViewById(R.id.tv_accessibility_status)
        noApps = view.findViewById(R.id.tv_no_apps)
        recycler = view.findViewById(R.id.recycler_restricted_apps)
        adapter = RestrictedAppAdapter(::showDurationDialog)
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        view.findViewById<Button>(R.id.btn_open_accessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        view.findViewById<Button>(R.id.btn_choose_apps).setOnClickListener { showAppPicker() }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (::store.isInitialized) {
            updateAccessibilityStatus()
            handler.removeCallbacks(refreshRunnable)
            handler.post(refreshRunnable)
        }
    }

    override fun onPause() {
        handler.removeCallbacks(refreshRunnable)
        super.onPause()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            handler.removeCallbacks(refreshRunnable)
        } else if (::store.isInitialized) {
            refresh()
            handler.removeCallbacks(refreshRunnable)
            handler.post(refreshRunnable)
        }
    }

    override fun onDestroyView() {
        handler.removeCallbacks(refreshRunnable)
        super.onDestroyView()
    }

    private fun refresh() {
        if (!::store.isInitialized || !isAdded) return
        updateAccessibilityStatus()
        val pm = requireContext().packageManager
        val rows = store.selectedPackages().map { packageName ->
            val appInfo = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
            val label = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: packageName
            val status = store.status(packageName)
            val phase = status?.phase ?: RestrictionPhase.RESTRICTED
            val remaining = status?.remainingMs ?: 0L
            val statusText = when (phase) {
                RestrictionPhase.RESTRICTED -> getString(R.string.restriction_status_restricted)
                RestrictionPhase.WAITING -> getString(R.string.restriction_status_waiting, formatRemaining(remaining))
                RestrictionPhase.OPEN -> getString(R.string.restriction_status_open, formatRemaining(remaining))
                RestrictionPhase.UNLOCKED -> getString(R.string.restriction_status_unlocked, formatRemaining(remaining))
            }
            RestrictedAppRow(packageName, label, phase, statusText, phase == RestrictionPhase.RESTRICTED)
        }.sortedBy { it.label.lowercase(Locale.getDefault()) }
        adapter.submitList(rows)
        noApps.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        recycler.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun updateAccessibilityStatus() {
        if (!::accessibilityStatus.isInitialized) return
        accessibilityStatus.setText(
            if (isAccessibilityServiceEnabled()) R.string.restriction_accessibility_on
            else R.string.restriction_accessibility_off
        )
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(requireContext(), PunishmentAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(requireContext().contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private data class LaunchableApp(val packageName: String, val label: String)

    private fun launchableApps(): List<LaunchableApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return requireContext().packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { LaunchableApp(it.activityInfo.packageName, it.loadLabel(requireContext().packageManager).toString()) }
            .filter { it.packageName != requireContext().packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun showAppPicker() {
        val apps = launchableApps()
        if (apps.isEmpty()) {
            Toast.makeText(requireContext(), R.string.restriction_app_picker_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val selected = store.selectedPackages().toMutableSet()
        val checked = apps.map { it.packageName in selected }.toBooleanArray()
        lateinit var dialog: AlertDialog
        val builder = AlertDialog.Builder(requireContext())
            .setTitle(R.string.restriction_app_picker_title)
            .setMultiChoiceItems(apps.map { it.label }.toTypedArray(), checked) { _, which, isChecked ->
                val packageName = apps[which].packageName
                if (packageName in RestrictionConfig.MANDATORY_PACKAGES && !isChecked) {
                    selected += packageName
                    dialog.listView?.setItemChecked(which, true)
                    Toast.makeText(requireContext(), R.string.restriction_mandatory_app, Toast.LENGTH_SHORT).show()
                } else if (isChecked) {
                    selected += packageName
                } else {
                    selected -= packageName
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.restriction_picker_save) { _, _ ->
                store.updateSelectedPackages(selected)
                refresh()
            }
        dialog = builder.create()
        dialog.show()
    }

    private fun showDurationDialog(row: RestrictedAppRow) {
        val options = RestrictionConfig.OPEN_DURATION_OPTIONS_MINUTES
        var selectedIndex = 0
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.restriction_duration_title)
            .setSingleChoiceItems(options.map { getString(R.string.restriction_duration_minutes, it) }.toTypedArray(), selectedIndex) { _, which -> selectedIndex = which }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.restriction_duration_confirm) { _, _ ->
                when (store.requestOpen(row.packageName, options[selectedIndex])) {
                    RequestResult.STARTED -> {
                        Toast.makeText(requireContext(), R.string.restriction_request_started, Toast.LENGTH_SHORT).show()
                        refresh()
                    }
                    RequestResult.ALREADY_ACTIVE -> Toast.makeText(requireContext(), R.string.restriction_already_active, Toast.LENGTH_SHORT).show()
                    RequestResult.GLOBALLY_UNLOCKED -> Toast.makeText(requireContext(), R.string.restriction_globally_unlocked, Toast.LENGTH_SHORT).show()
                    else -> Toast.makeText(requireContext(), R.string.restriction_request_failed, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun formatRemaining(milliseconds: Long): String {
        val seconds = ceil(milliseconds.coerceAtLeast(0L) / 1000.0).toLong()
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
    }
}
