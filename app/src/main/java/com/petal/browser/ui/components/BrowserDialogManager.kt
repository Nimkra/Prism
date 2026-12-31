package com.petal.browser.ui.components

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.GridView
import androidx.cardview.widget.CardView
import com.petal.browser.R
import com.petal.browser.activity.MainActivity
import com.petal.browser.view.GridAdapter
import com.petal.browser.view.GridItem
import com.petal.browser.unit.PetalAndroidUtils
import java.util.LinkedList

// Kotlin manager handling the legacy filter dialog for MainActivity.
object BrowserDialogManager {

    private const val TAG = "BrowserDialogManager"

    @JvmStatic
    fun showDialogFilter(activity: MainActivity) {
        val context: Context = activity
        val builder = com.petal.browser.ui.components.PetalAlertDialogBuilder(context)
        val dialogView = View.inflate(context, R.layout.dialog_menu, null)
        builder.setTitle(R.string.setting_filter)
        builder.setIcon(R.drawable.icon_filter)
        builder.setView(dialogView)

        val dialog = builder.create()
        dialog.show()
        PetalAndroidUtils.setupDialog(context, dialog)

        val cardView = dialogView.findViewById<CardView>(R.id.item_CardViewItem)
        cardView?.visibility = View.GONE

        val menuGrid = dialogView.findViewById<GridView>(R.id.menu_grid)
        val gridList: MutableList<GridItem> = LinkedList()
        activity.sp.edit().putString("showFilterDialogX", "true").apply()
        PetalAndroidUtils.addFilterItems(activity, gridList)

        val gridAdapter = GridAdapter(context, gridList)
        menuGrid.numColumns = 2
        menuGrid.horizontalSpacing = 20
        menuGrid.verticalSpacing = 20
        menuGrid.adapter = gridAdapter

        if (menuGrid.layoutParams is ViewGroup.MarginLayoutParams) {
            val p = menuGrid.layoutParams as ViewGroup.MarginLayoutParams
            p.setMargins(56, 56, 56, 56)
            menuGrid.requestLayout()
        }

        gridAdapter.notifyDataSetChanged()
        menuGrid.setOnItemClickListener { _, _, position, _ ->
            activity.filter = true
            activity.filterBy = gridList[position].data.toLong()
            dialog.cancel()
            activity.bottom_navigation?.selectedItemId = R.id.page_2
        }
        dialog.setOnCancelListener {
            activity.sp.edit().putString("showFilterDialogX", "false").apply()
        }
    }
}
