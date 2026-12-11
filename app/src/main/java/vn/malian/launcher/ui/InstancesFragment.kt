package vn.malian.launcher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.malian.launcher.R
import vn.malian.launcher.data.Instance
import vn.malian.launcher.data.InstanceStore
import vn.malian.launcher.databinding.FragmentInstancesBinding

class InstancesFragment : Fragment() {

    private var _binding: FragmentInstancesBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: InstanceStore

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInstancesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        store = InstanceStore(requireContext())
        binding.listInstances.layoutManager = LinearLayoutManager(requireContext())
        binding.listInstances.adapter = adapter
        binding.btnAddInstance.setOnClickListener {
            InstanceDialog.show(requireContext(), viewLifecycleOwner, null) { inst ->
                store.save(inst)
                reload()
            }
        }
        reload()
    }

    override fun onResume() {
        super.onResume()
        if (::store.isInitialized) reload()
    }

    private val adapter = object : ListAdapter<Instance, VH>(DIFF) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_instance, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val inst = getItem(position)
            holder.bind(inst,
                onPlay = { LaunchFlow.launch(this@InstancesFragment, inst) },
                onEdit = {
                    InstanceDialog.show(requireContext(), viewLifecycleOwner, inst) { updated ->
                        store.save(updated)
                        reload()
                    }
                },
                onDelete = {
                    AlertDialog.Builder(requireContext())
                        .setTitle("Xóa instance")
                        .setMessage("Xóa \"${inst.name}\"? File save trong thư mục instance vẫn được giữ.")
                        .setPositiveButton("Xóa") { _, _ ->
                            store.delete(inst.id)
                            reload()
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                })
        }
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.txtInstName)
        private val sub: TextView = view.findViewById(R.id.txtInstSub)
        private val btnPlay: View = view.findViewById(R.id.btnInstPlay)
        private val btnEdit: View = view.findViewById(R.id.btnInstEdit)
        private val btnDelete: View = view.findViewById(R.id.btnInstDelete)

        fun bind(i: Instance, onPlay: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
            name.text = i.name
            sub.text = "${i.versionId}  •  ${i.maxRamMb} MB RAM"
            btnPlay.setOnClickListener { onPlay() }
            btnEdit.setOnClickListener { onEdit() }
            btnDelete.setOnClickListener { onDelete() }
        }
    }

    private fun reload() {
        adapter.submitList(store.list())
        binding.txtEmpty.visibility = if (store.list().isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Instance>() {
            override fun areItemsTheSame(a: Instance, b: Instance) = a.id == b.id
            override fun areContentsTheSame(a: Instance, b: Instance) = a == b
        }
    }
}
