package com.example.myapp.ui.settings

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.myapp.R
import com.example.myapp.data.RestrictionPhase

data class RestrictedAppRow(
    val packageName: String,
    val label: String,
    val phase: RestrictionPhase,
    val statusText: String,
    val canRequest: Boolean
)

class RestrictedAppAdapter(
    private val onRequestOpen: (RestrictedAppRow) -> Unit
) : RecyclerView.Adapter<RestrictedAppAdapter.ViewHolder>() {

    private val rows = mutableListOf<RestrictedAppRow>()

    fun submitList(items: List<RestrictedAppRow>) {
        rows.clear()
        rows.addAll(items)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder = ViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_restricted_app, parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(rows[position])

    override fun getItemCount(): Int = rows.size

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val name = view.findViewById<TextView>(R.id.tv_app_name)
        private val packageName = view.findViewById<TextView>(R.id.tv_app_package)
        private val status = view.findViewById<TextView>(R.id.tv_app_status)
        private val request = view.findViewById<Button>(R.id.btn_request_open)

        fun bind(row: RestrictedAppRow) {
            name.text = row.label
            packageName.text = row.packageName
            status.text = row.statusText
            request.isEnabled = row.canRequest
            request.setOnClickListener { onRequestOpen(row) }
        }
    }
}
