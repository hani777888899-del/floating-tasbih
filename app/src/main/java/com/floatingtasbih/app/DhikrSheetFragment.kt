package com.floatingtasbih.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.floatingtasbih.app.databinding.DialogAddDhikrBinding
import com.floatingtasbih.app.databinding.ItemDhikrBinding
import com.floatingtasbih.app.databinding.SheetDhikrBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class DhikrSheetFragment : BottomSheetDialogFragment() {

    private var _binding: SheetDhikrBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: TasbihStorage
    private lateinit var adapter: DhikrAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetDhikrBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storage = TasbihStorage(requireContext())

        adapter = DhikrAdapter(
            onSelect = { item ->
                storage.setActiveDhikr(item.id)
                dismiss()
            },
            onDelete = { item ->
                confirmDelete(item)
            }
        )

        binding.rvDhikrList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDhikrList.adapter = adapter
        refreshList()

        binding.btnAddDhikr.setOnClickListener {
            showAddDialog()
        }

        binding.btnRestoreDefaults.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("استعادة الأذكار الافتراضية")
                .setMessage("هل تريد استعادة قائمة الأذكار الأساسية؟")
                .setPositiveButton(R.string.confirm) { _, _ ->
                    storage.restoreDefaultAzkar()
                    refreshList()
                    Toast.makeText(requireContext(), "تمت استعادة الأذكار الافتراضية", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun refreshList() {
        val list = storage.getAzkarList()
        val activeId = storage.getActiveDhikrId()
        val palette = storage.getThemePalette()
        adapter.submit(list, activeId, palette)
    }

    private fun showAddDialog() {
        val dialogBinding = DialogAddDhikrBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.add_dhikr)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val text = dialogBinding.etDhikrText.text?.toString()?.trim().orEmpty()
                if (text.isEmpty()) {
                    dialogBinding.etDhikrText.error = getString(R.string.empty_dhikr_error)
                    return@setOnClickListener
                }
                val targetRaw = dialogBinding.etDhikrTarget.text?.toString()?.trim().orEmpty()
                val target = targetRaw.toIntOrNull()?.coerceAtLeast(0) ?: 33
                storage.addDhikr(text, target)
                refreshList()
                dialog.dismiss()
                Toast.makeText(requireContext(), "تمت إضافة الذكر بنجاح", Toast.LENGTH_SHORT).show()
            }
        }
        dialog.show()
    }

    private fun confirmDelete(item: DhikrItem) {
        if (storage.getAzkarList().size <= 1) {
            Toast.makeText(requireContext(), "يجب الإبقاء على ذكر واحد على الأقل", Toast.LENGTH_SHORT).show()
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("حذف الذكر")
            .setMessage("هل تريد حذف «${item.text}»؟")
            .setPositiveButton(R.string.delete) { _, _ ->
                if (storage.deleteDhikr(item.id)) {
                    refreshList()
                    Toast.makeText(requireContext(), "تم حذف الذكر", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class DhikrAdapter(
        private val onSelect: (DhikrItem) -> Unit,
        private val onDelete: (DhikrItem) -> Unit
    ) : RecyclerView.Adapter<DhikrAdapter.VH>() {

        private var items: List<DhikrItem> = emptyList()
        private var activeId: String = ""
        private var palette: ThemePalette = ThemePalette.GOLD

        fun submit(newItems: List<DhikrItem>, newActiveId: String, newPalette: ThemePalette) {
            items = newItems
            activeId = newActiveId
            palette = newPalette
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemDhikrBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val isActive = item.id == activeId
            with(holder.binding) {
                tvItemDhikrText.text = item.text
                val targetLabel = if (item.target > 0) "الهدف: ${item.target}" else "مفتوح (∞)"
                tvItemDhikrMeta.text = "$targetLabel  •  الإجمالي: ${item.totalCount}"
                ivActiveCheck.visibility = if (isActive) View.VISIBLE else View.INVISIBLE
                ivActiveCheck.setColorFilter(palette.accentBright)
                itemRoot.setOnClickListener { onSelect(item) }
                btnDeleteDhikr.setOnClickListener { onDelete(item) }
            }
        }

        class VH(val binding: ItemDhikrBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
