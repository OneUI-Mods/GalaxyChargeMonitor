package dev.ryuya.galaxycharge

import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textview.MaterialTextView

/** 説明や再取得ボタンも一覧と一緒にスクロールさせ、狭い画面でも一覧の高さを確保する。 */
internal class SettingsHeader(private val header: View) : RecyclerView.Adapter<SettingsHeader.Holder>() {
    class Holder(val frame: FrameLayout) : RecyclerView.ViewHolder(frame)

    override fun getItemCount() = 1
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(FrameLayout(parent.context).apply { layoutParams = RecyclerView.LayoutParams(-1, -2) })

    override fun onBindViewHolder(holder: Holder, position: Int) {
        if (header.parent === holder.frame) return
        (header.parent as? ViewGroup)?.removeView(header)
        holder.frame.addView(header, FrameLayout.LayoutParams(-1, -2))
    }
}

internal class SettingsAdapter(
    private val label: (String, Int, Boolean) -> MaterialTextView,
    private val dp: (Int) -> Int,
) : ListAdapter<SettingRow, SettingsAdapter.Holder>(object : DiffUtil.ItemCallback<SettingRow>() {
    override fun areItemsTheSame(oldItem: SettingRow, newItem: SettingRow) = oldItem.key == newItem.key
    override fun areContentsTheSame(oldItem: SettingRow, newItem: SettingRow) = oldItem.hasSameContent(newItem)
}) {
    inner class Holder(card: MaterialCardView) : RecyclerView.ViewHolder(card) {
        private val title = label("", 16, true)
        private val key = label("", 11, false).apply { typeface = Typeface.MONOSPACE }
        private val value = label("", 15, true)
        private val details = label("", 12, false)
        private lateinit var row: SettingRow

        init {
            card.addView(LinearLayout(card.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                addView(title)
                addView(key)
                addView(value)
                addView(details)
            })
            card.setOnClickListener {
                val context = card.context
                MaterialAlertDialogBuilder(context)
                    .setTitle(row.key)
                    .setMessage(context.getString(R.string.raw_bytes) + "\n" + row.hex)
                    .setPositiveButton(R.string.close, null)
                    .show()
                    .findViewById<android.widget.TextView>(android.R.id.message)
                    ?.apply {
                        setLineSpacing(dp(4).toFloat(), 1f)
                        setTextIsSelectable(true)
                    }
            }
        }

        fun bind(item: SettingRow) {
            row = item
            val japanese = itemView.resources.configuration.locales[0].language == "ja"
            title.text = if (japanese) item.japaneseTitle else item.englishTitle
            key.text = item.key
            value.text = if (item.presence) itemView.context.getString(R.string.present_flag) else item.display
            details.text = item.details
            details.visibility = if (japanese && item.details != null) View.VISIBLE else View.GONE
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(MaterialCardView(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            radius = dp(16).toFloat()
            strokeWidth = 0
            cardElevation = 0f
            setCardBackgroundColor(
                MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh)
            )
        })

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))
}
