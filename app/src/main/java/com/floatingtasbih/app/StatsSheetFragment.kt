package com.floatingtasbih.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.floatingtasbih.app.databinding.ItemStatBinding
import com.floatingtasbih.app.databinding.SheetStatsBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class StatsSheetFragment : BottomSheetDialogFragment() {

    private var _binding: SheetStatsBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: TasbihStorage
    private lateinit var adapter: StatsAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storage = TasbihStorage(requireContext())

        adapter = StatsAdapter()
        binding.rvStatsList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvStatsList.adapter = adapter
        refresh()

        binding.btnResetStats.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.stats_reset_all)
                .setMessage(R.string.stats_reset_confirm)
                .setPositiveButton(R.string.confirm) { _, _ ->
                    storage.resetAllStats()
                    refresh()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun refresh() {
        val palette = storage.getThemePalette()
        binding.tvStatsToday.text = storage.getTodayCount().toString()
        binding.tvStatsToday.setTextColor(palette.accentBright)
        binding.tvStatsAllTime.text = storage.getAllTimeTotal().toString()
        binding.tvStatsAllTime.setTextColor(palette.accentBright)
        val sorted = storage.getAzkarList().sortedByDescending { it.totalCount }
        adapter.submit(sorted, palette)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class StatsAdapter : RecyclerView.Adapter<StatsAdapter.VH>() {

        private var items: List<DhikrItem> = emptyList()
        private var palette: ThemePalette = ThemePalette.GOLD

        fun submit(newItems: List<DhikrItem>, newPalette: ThemePalette) {
            items = newItems
            palette = newPalette
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemStatBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.binding.tvStatDhikr.text = item.text
            holder.binding.tvStatValue.text = item.totalCount.toString()
            holder.binding.tvStatValue.setTextColor(palette.accentBright)
        }

        class VH(val binding: ItemStatBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
