/*
 * Copyright 2019-2026, Tomasz Żebrowski
 *
 * <p>Licensed to the Apache Software Foundation (ASF) under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional information regarding
 * copyright ownership. The ASF licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License. You may obtain a
 * copy of the License at
 *
 * <p>http://www.apache.org/licenses/LICENSE-2.0
 *
 * <p>Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either
 * express or implied. See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.obd.graphs.preferences.pid

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import org.obd.graphs.CustomPidRepository
import org.obd.graphs.R
import org.obd.graphs.bl.datalogger.isPrivate
import org.obd.graphs.preferences.CoreDialogFragment
import org.obd.graphs.ui.common.DragManageAdapter
import org.obd.graphs.ui.common.SwappableAdapter
import org.obd.graphs.ui.common.getScreenHeight
import org.obd.metrics.pid.PidDefinition

open class PidDefinitionDialogFragment(
    private val key: String,
    source: String,
    private val orderPrefKey: String? = null,
    private val dragReorderEnabled: Boolean = true,
    private val onDialogCloseListener: (() -> Unit) = {}
) : CoreDialogFragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var root: View
    private lateinit var categoryIndexBar: LinearLayout
    private lateinit var toolbarCard: View
    private lateinit var bottomPanelCard: View
    private var indexMarkers: List<IndexMarker> = emptyList()
    private var activeIndexMarker: IndexMarker? = null

    private val dialogMode: PidDefinitionDialogMode = PidDefinitionDialogMode.fromString(source)
    private val viewModel: PidDefinitionViewModel by viewModels {
        PidViewModelFactory(key, dialogMode, CustomPidRepository(requireContext().applicationContext), orderPrefKey)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        adjustRecyclerViewHeight(recyclerView, newConfig.orientation)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        requestWindowFeatures(scrimColor = ContextCompat.getColor(requireContext(), R.color.dialog_scrim))
        root = inflater.inflate(R.layout.dialog_pid, container, false)

        val adapter = PidDefinitionViewAdapter(
            context = context,
            data = emptyList(),
            editModeEnabled = dialogMode.isInteractive,
            onEditClicked = { clickedPid -> showEditBottomSheet(clickedPid) },
            onDeleteClicked = { clickedPid -> viewModel.delete(clickedPid) },
            onCategoryToggled = { category, checked -> viewModel.setCategoryChecked(category, checked) }
        )

        recyclerView = root.findViewById(R.id.recycler_view)
        recyclerView.layoutManager = GridLayoutManager(context, 1)
        recyclerView.adapter = adapter

        categoryIndexBar = root.findViewById(R.id.category_index_bar)
        toolbarCard = root.findViewById(R.id.toolbar_card)
        bottomPanelCard = root.findViewById(R.id.bottom_panel_card)

        // Keeps the RecyclerView's PID cards (which carry their own 8dp margin, unlike the
        // toolbar/button cards which get theirs directly) aligned to the toolbar's *actual*
        // rendered edges on every layout pass, not just once -- a one-shot post-layout callback
        // here was a race against the several layout passes this dialog goes through as its
        // content loads asynchronously, and could settle on a stale (pre-margin-change) position.
        // This keeps re-checking and self-corrects until it converges, however many passes it takes.
        toolbarCard.viewTreeObserver.addOnGlobalLayoutListener { syncRecyclerViewToToolbarEdges() }

        // Highlights whichever group marker corresponds to what's currently scrolled into view,
        // so the index bar also works as a "you are here" indicator, not just a jump target.
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                updateActiveIndexMarker()
            }
        })

        attachSearchView()
        if (dragReorderEnabled) {
            attachDragManager(recyclerView)
        }
        attachActionButtons()

        val fabAddPid = root.findViewById<View>(R.id.fab_add_pid)
        fabAddPid.visibility = if (dialogMode.isEdit) View.VISIBLE else View.GONE
        fabAddPid.setOnClickListener { showAddBottomSheet() }

        adjustRecyclerViewHeight(recyclerView, resources.configuration.orientation)
        observeViewModel(adapter)

        return root
    }

    private fun observeViewModel(adapter: PidDefinitionViewAdapter) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    adapter.updateData(state.filteredItems)
                    updateCategoryIndexBar(state.filteredItems)
                }
            }
        }
    }

    // A jump-to-group index along the left edge, so a long PID list doesn't require scrolling to
    // find a specific category (or the Selected group) -- only shown once there's more than one
    // group to jump between, and rebuilt whenever the visible group set changes (e.g. search).
    private fun updateCategoryIndexBar(items: List<PidDefinitionDetails>) {
        val anchors = LinkedHashMap<PidSection, Int>()
        items.forEachIndexed { index, item ->
            val section = sectionFor(item) ?: return@forEachIndexed
            anchors.putIfAbsent(section, index)
        }

        categoryIndexBar.removeAllViews()
        activeIndexMarker = null

        if (anchors.size < 2) {
            categoryIndexBar.visibility = View.GONE
            indexMarkers = emptyList()
            setContentIndexBarInset(reserved = false)
            return
        }

        categoryIndexBar.visibility = View.VISIBLE
        setContentIndexBarInset(reserved = true)
        indexMarkers = anchors.map { (section, position) ->
            val label = when (section) {
                is PidSection.Selected -> getString(R.string.pref_pid_manage_dialog_selected_pids_short)
                is PidSection.Category -> getString(section.category.shortStringRes)
            }
            val marker = createIndexMarker(label, position)
            categoryIndexBar.addView(marker.container)
            marker
        }
        updateActiveIndexMarker()
    }

    // Finds whichever marker's group the currently-first-visible PID card belongs to and
    // highlights it, clearing the highlight from whatever was previously active.
    private fun updateActiveIndexMarker() {
        if (indexMarkers.isEmpty()) return
        val layoutManager = recyclerView.layoutManager as? GridLayoutManager ?: return
        val firstVisible = layoutManager.findFirstVisibleItemPosition()
        if (firstVisible == RecyclerView.NO_POSITION) return

        val current = indexMarkers.lastOrNull { it.position <= firstVisible } ?: indexMarkers.first()
        if (current === activeIndexMarker) return

        activeIndexMarker?.let { setIndexMarkerHighlighted(it, false) }
        setIndexMarkerHighlighted(current, true)
        activeIndexMarker = current
    }

    private fun setIndexMarkerHighlighted(marker: IndexMarker, highlighted: Boolean) {
        if (highlighted) {
            marker.container.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8f, resources.displayMetrics)
                setColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.philippine_green))
            }
            marker.label.setTextColor(Color.WHITE)
        } else {
            val outValue = TypedValue()
            requireContext().theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
            marker.container.setBackgroundResource(outValue.resourceId)
            marker.label.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.dialog_text_primary))
        }
    }

    private data class IndexMarker(val position: Int, val container: FrameLayout, val label: TextView)

    // The toolbar (search bar) and button row get pushed right by the same amount while the
    // index bar is showing, so it gets its own real column instead of floating on top of card
    // content -- only the start margin changes, so neither loses any width, they just move over.
    // The RecyclerView's own margin is kept in sync separately (see
    // syncRecyclerViewToToolbarEdges), since dp arithmetic alone doesn't reliably predict where
    // the toolbar ends up in this wrap-content-sized dialog window.
    private fun setContentIndexBarInset(reserved: Boolean) {
        fun dp(value: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()
        val startPx = dp(if (reserved) 36f else 8f)

        applyMarginStart(toolbarCard, startPx)
        applyMarginStart(bottomPanelCard, startPx)
    }

    private fun applyMarginStart(view: View, marginPx: Int) {
        (view.layoutParams as? RelativeLayout.LayoutParams)?.let {
            if (it.marginStart != marginPx) {
                it.marginStart = marginPx
                view.layoutParams = it
            }
        }
    }

    // Aligns the RecyclerView's PID cards (which carry their own 8dp margin, unlike the
    // toolbar/button cards which get theirs directly from the layout) to the toolbar's *actual
    // rendered* edges, re-checked on every layout pass rather than assumed from dp math -- this
    // dialog's wrap-content-sized window doesn't leave the plain end-margin gap dp arithmetic
    // expects, and the toolbar's margin can go through several passes as content loads
    // asynchronously, so this keeps re-syncing until it settles instead of guessing once.
    private fun syncRecyclerViewToToolbarEdges() {
        val cardOwnMarginPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8f, resources.displayMetrics).toInt()
        val targetLeft = toolbarCard.left - cardOwnMarginPx
        val targetRight = toolbarCard.right + cardOwnMarginPx
        (recyclerView.layoutParams as? RelativeLayout.LayoutParams)?.let {
            val targetRightMargin = root.width - targetRight
            if (it.leftMargin != targetLeft || it.rightMargin != targetRightMargin) {
                it.leftMargin = targetLeft
                it.rightMargin = targetRightMargin
                recyclerView.layoutParams = it
            }
        }
    }

    // The rotated text is drawn via a TextView whose *unrotated* width/height are swapped
    // relative to the marker's real (rotated) footprint, centered inside a same-sized container --
    // that's what keeps the rotated glyphs aligned inside their own marker instead of drifting.
    private fun createIndexMarker(label: String, targetPosition: Int): IndexMarker {
        val thicknessPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 22f, resources.displayMetrics).toInt()
        val lengthPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 40f, resources.displayMetrics).toInt()
        val spacingPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, resources.displayMetrics).toInt()

        val labelView = TextView(requireContext()).apply {
            text = label
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.dialog_text_primary))
            gravity = Gravity.CENTER
            rotation = -90f
            layoutParams = FrameLayout.LayoutParams(lengthPx, thicknessPx, Gravity.CENTER)
        }

        val container = FrameLayout(requireContext()).apply {
            clipChildren = false
            addView(labelView)
            layoutParams = LinearLayout.LayoutParams(thicknessPx, lengthPx).apply { bottomMargin = spacingPx }
            val outValue = TypedValue()
            requireContext().theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
            setBackgroundResource(outValue.resourceId)
            setOnClickListener {
                (recyclerView.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(targetPosition, 0)
            }
        }

        return IndexMarker(targetPosition, container, labelView)
    }

    private fun showAddBottomSheet() {
        val bottomSheet = EditPidBottomSheet(null, dialogMode) { formData ->
            if (dialogMode.isEdit) {
                val parsedType = parseValueType(formData.valueType)
                val newPid = PidDefinition(
                    System.currentTimeMillis(),
                    formData.length,
                    formData.formula ?: "",
                    formData.mode ?: "",
                    formData.pidCode ?: "",
                    formData.units ?: "",
                    formData.description ?: "",
                    formData.min,
                    formData.max,
                    parsedType,
                    PidDefinition.Overrides(formData.canHeader, formData.batch, formData.canNetwork)
                ).apply {
                    group = org.obd.metrics.pid.PIDsGroup.LIVEDATA
                    longDescription = formData.longDescription
                    stable = formData.stable
                    alert.lowerThreshold = formData.lowerThreshold
                    alert.upperThreshold = formData.upperThreshold
                }
                viewModel.save(newPid)
            }
        }
        bottomSheet.show(childFragmentManager, "AddPidBottomSheet")
    }

    private fun showEditBottomSheet(pidItem: PidDefinitionDetails) {
        // A private module's PID (ResourceProvider) only edits its alert thresholds: its definition is never shown.
        val sheetMode = if (pidItem.source.isPrivate) PidDefinitionDialogMode.Alert else dialogMode
        val bottomSheet = EditPidBottomSheet(pidItem, sheetMode) { formData ->
            if (sheetMode.isEdit) {
                val parsedType = parseValueType(formData.valueType)
                pidItem.source.apply {
                    length = formData.length
                    formula = formData.formula ?: ""
                    mode = formData.mode ?: ""
                    pid = formData.pidCode ?: ""
                    units = formData.units ?: ""
                    description = formData.description ?: ""
                    min = formData.min
                    max = formData.max
                    type = parsedType
                    overrides = PidDefinition.Overrides(formData.canHeader, formData.batch, formData.canNetwork)
                    longDescription = formData.longDescription
                    stable = formData.stable
                    alert.lowerThreshold = formData.lowerThreshold
                    alert.upperThreshold = formData.upperThreshold
                }
            } else {
                pidItem.source.apply {
                    alert.lowerThreshold = formData.lowerThreshold
                    alert.upperThreshold = formData.upperThreshold
                }
            }

            viewModel.update(pidItem)

            recyclerView.post {
                getAdapter().notifyDataSetChanged()
            }
        }
        bottomSheet.show(childFragmentManager, "EditPidBottomSheet")
    }

    private fun parseValueType(valueType: String): org.obd.metrics.pid.ValueType {
        return try {
            org.obd.metrics.pid.ValueType.valueOf(valueType)
        } catch (e: Exception) {
            org.obd.metrics.pid.ValueType.DOUBLE
        }
    }

    private fun adjustRecyclerViewHeight(recyclerView: RecyclerView, orientation: Int) {
        recyclerView.layoutParams.height = if (dialogMode.isInteractive) {
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, getScreenHeight() * 0.2f, resources.displayMetrics).toInt()
            } else {
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, getScreenHeight() * 0.6f, resources.displayMetrics).toInt()
            }
        } else {
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, getScreenHeight() * 0.65f, resources.displayMetrics).toInt()
            } else {
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, getScreenHeight() * 0.85f, resources.displayMetrics).toInt()
            }
        }
    }

    private fun attachSearchView() {
        val toolbar = root.findViewById<Toolbar>(R.id.custom_dialog_layout_toolbar)
        toolbar.inflateMenu(R.menu.pids_dialog_menu)
        val searchView = toolbar.menu.findItem(R.id.menu_searchview).actionView as SearchView

        searchView.setIconifiedByDefault(true)
        searchView.isIconified = false
        searchView.queryHint = getString(R.string.pref_pids_search_hint)

        val textColor = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.dialog_text_primary)
        val hintColor = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.dialog_text_secondary)

        val searchEditText = searchView.findViewById<android.widget.EditText>(androidx.appcompat.R.id.search_src_text)
        searchEditText?.let {
            it.setTextColor(textColor)
            it.setHintTextColor(hintColor)
        }

        val searchIcon = searchView.findViewById<android.widget.ImageView>(androidx.appcompat.R.id.search_mag_icon)
        searchIcon?.setColorFilter(textColor)

        val closeIcon = searchView.findViewById<android.widget.ImageView>(androidx.appcompat.R.id.search_close_btn)
        closeIcon?.setColorFilter(textColor)

        toolbar.navigationIcon?.setTint(textColor)

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                viewModel.onSearchQueryChanged(query)
                return false
            }

            override fun onQueryTextChange(newValue: String): Boolean {
                viewModel.onSearchQueryChanged(newValue)
                return false
            }
        })
    }

    private fun attachActionButtons() {
        val btnSave = root.findViewById<Button>(R.id.pid_list_save)
        btnSave.visibility = if (dialogMode.isInteractive) View.GONE else View.VISIBLE
        btnSave.setOnClickListener {
            val overflow = viewModel.gaugeOverflow()
            if (overflow > 0) {
                val message = getString(R.string.pref_aa_performance_bottom_pids_overflow, overflow)
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            }
            viewModel.persistSelection()
        }

        root.findViewById<Button>(R.id.action_close_window).setOnClickListener {
            dialog?.dismiss()
            onDialogCloseListener.invoke()
        }

        val btnSelectAll = root.findViewById<Button>(R.id.pid_list_select_all)
        btnSelectAll.visibility = if (dialogMode.isInteractive) View.GONE else View.VISIBLE
        btnSelectAll.setOnClickListener {
            if (dialogMode.warnsOnSelectAll) {
                Toast.makeText(requireContext(), R.string.pref_pid_select_all_warning, Toast.LENGTH_LONG).show()
            }
            viewModel.toggleSelectAll(true)
        }

        val btnDeselectAll = root.findViewById<Button>(R.id.pid_list_deselect_all)
        btnDeselectAll.visibility = if (dialogMode.isInteractive) View.GONE else View.VISIBLE
        btnDeselectAll.setOnClickListener {
            viewModel.toggleSelectAll(false)
        }
    }

    private fun attachDragManager(recyclerView: RecyclerView) {
        val swappableAdapter = object : SwappableAdapter {
            override fun swapItems(fromPosition: Int, toPosition: Int) {
                getAdapter().swapItems(fromPosition, toPosition)
            }

            override fun storePreferences(context: Context) {
                viewModel.reorderItems(getAdapter().data)
            }
        }

        val callback = DragManageAdapter(
            requireContext(),
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            ItemTouchHelper.ACTION_STATE_DRAG,
            swappableAdapter
        )

        ItemTouchHelper(callback).attachToRecyclerView(recyclerView)
    }

    private fun getAdapter() = (recyclerView.adapter as PidDefinitionViewAdapter)
}
