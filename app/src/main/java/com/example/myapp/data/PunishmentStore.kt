package com.example.myapp.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 惩罚状态的本地持久化：punishment_state.json
 */
class PunishmentStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "punishment_state.json")

    companion object {
        private const val TAG = "PunishmentStore"
    }

    fun load(): PunishmentState {
        if (!file.exists()) return PunishmentState()
        return try {
            val root = JSONObject(file.readText())
            val state = PunishmentState()
            val settlements = root.optJSONArray("settlements") ?: JSONArray()
            for (i in 0 until settlements.length()) {
                val o = settlements.getJSONObject(i)
                state.settlements[o.getString("date")] = DailySettlement.fromJson(o)
            }
            val reductions = root.optJSONArray("reductions") ?: JSONArray()
            for (i in 0 until reductions.length()) {
                state.reductions.add(PunishmentReduction.fromJson(reductions.getJSONObject(i)))
            }
            val carryovers = root.optJSONArray("carryovers") ?: JSONArray()
            for (i in 0 until carryovers.length()) {
                state.carryovers.add(CarryoverRecord.fromJson(carryovers.getJSONObject(i)))
            }
            val restrictions = root.optJSONArray("restrictions") ?: JSONArray()
            for (i in 0 until restrictions.length()) {
                state.restrictions.add(PunishmentRestriction.fromJson(restrictions.getJSONObject(i)))
            }
            state
        } catch (e: Exception) {
            Log.e(TAG, "读取状态失败，重置", e)
            PunishmentState()
        }
    }

    fun save(state: PunishmentState) {
        try {
            val root = JSONObject()
            val settlements = JSONArray()
            state.settlements.values.sortedBy { it.date }.forEach { settlements.put(it.toJson()) }
            root.put("settlements", settlements)
            val reductions = JSONArray()
            state.reductions.forEach { reductions.put(it.toJson()) }
            root.put("reductions", reductions)
            val carryovers = JSONArray()
            state.carryovers.forEach { carryovers.put(it.toJson()) }
            root.put("carryovers", carryovers)
            val restrictions = JSONArray()
            state.restrictions.forEach { restrictions.put(it.toJson()) }
            root.put("restrictions", restrictions)
            file.writeText(root.toString())
        } catch (e: Exception) {
            Log.e(TAG, "保存状态失败", e)
        }
    }
}
