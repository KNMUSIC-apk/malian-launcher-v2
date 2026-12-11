package vn.malian.launcher.ui

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import vn.malian.launcher.MalianApp
import vn.malian.launcher.R
import vn.malian.launcher.data.Settings
import vn.malian.launcher.data.SettingsStore
import vn.malian.launcher.databinding.FragmentSettingsBinding
import vn.malian.launcher.mc.RuntimeInstaller

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var settingsStore: SettingsStore
    private lateinit var runtimeInstaller: RuntimeInstaller
    private lateinit var settings: Settings

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            val ctx = context ?: return@registerForActivityResult
            viewLifecycleOwner.lifecycleScope.launch {
                val dlg = progressDialog("Đang nhập runtime...")
                try {
                    val rt = runtimeInstaller.importFromUri(uri)
                    dlg.dismiss()
                    Toast.makeText(ctx, "Đã cài ${rt.id} (Java ${rt.javaMajor})", Toast.LENGTH_LONG).show()
                    reloadRuntimes()
                } catch (e: Exception) {
                    dlg.dismiss()
                    showError("Nhập runtime thất bại", e.message)
                }
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        settingsStore = SettingsStore(requireContext())
        runtimeInstaller = RuntimeInstaller(requireContext())
        settings = settingsStore.get()

        binding.edtGameDir.setText(settings.gameDir)
        binding.edtRam.setText(settings.defaultRamMb.toString())
        binding.edtRuntimeRepo.setText(settings.runtimeRepo)
        binding.chkSnapshots.isChecked = settings.showSnapshots

        binding.spinnerRenderer.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            listOf("auto", "gl4es", "virgl", "zink")
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        val renderers = listOf("auto", "gl4es", "virgl", "zink")
        binding.spinnerRenderer.setSelection(renderers.indexOf(settings.renderer).coerceAtLeast(0))

        binding.btnResetDir.setOnClickListener {
            binding.edtGameDir.setText(MalianApp.defaultGameDir(requireContext()).absolutePath)
        }
        binding.btnSave.setOnClickListener { save() }

        binding.listRuntimes.layoutManager = LinearLayoutManager(requireContext())
        binding.listRuntimes.adapter = runtimeAdapter

        binding.btnDownloadRuntime.setOnClickListener { downloadRuntimeDialog() }
        binding.btnImportRuntime.setOnClickListener {
            importLauncher.launch(arrayOf("*/*"))
        }

        reloadRuntimes()
    }

    private fun save() {
        settings.gameDir = binding.edtGameDir.text.toString().ifBlank {
            MalianApp.defaultGameDir(requireContext()).absolutePath
        }
        settings.defaultRamMb =
            binding.edtRam.text.toString().toIntOrNull()?.coerceIn(512, 16384) ?: 3072
        settings.renderer = binding.spinnerRenderer.selectedItem.toString()
        settings.runtimeRepo = binding.edtRuntimeRepo.text.toString()
            .ifBlank { Settings.DEFAULT_RUNTIME_REPO }
        settings.showSnapshots = binding.chkSnapshots.isChecked
        settingsStore.save(settings)
        Toast.makeText(requireContext(), "Đã lưu cài đặt", Toast.LENGTH_SHORT).show()
    }

    private fun downloadRuntimeDialog() {
        val ctx = requireContext()
        val dp = ctx.resources.displayMetrics.density
        val spinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(
                ctx, android.R.layout.simple_spinner_item,
                listOf("Java 21 (Minecraft 1.20.5+)", "Java 17 (Minecraft 1.18–1.20.4)", "Java 8 (Minecraft cũ)")
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        val edtRepo = EditText(ctx).apply {
            setText(settings.runtimeRepo)
        }
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = (20 * dp).toInt()
            setPadding(p, p / 2, p, 0)
            addView(TextView(ctx).apply { text = "Chọn phiên bản Java:" })
            addView(spinner)
            addView(TextView(ctx).apply { text = "GitHub repo chứa builds:" })
            addView(edtRepo)
        }
        AlertDialog.Builder(ctx)
            .setTitle("Tải Java runtime")
            .setView(layout)
            .setPositiveButton("Tải") { _, _ ->
                val major = when (spinner.selectedItemPosition) {
                    0 -> 21
                    1 -> 17
                    else -> 8
                }
                val repo = edtRepo.text.toString().ifBlank { Settings.DEFAULT_RUNTIME_REPO }
                settings.runtimeRepo = repo
                settingsStore.save(settings)
                downloadRuntime(repo, major)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun downloadRuntime(repo: String, major: Int) {
        val ctx = requireContext()
        val dp = ctx.resources.displayMetrics.density
        val txt = TextView(ctx)
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = (20 * dp).toInt()
            setPadding(p, p / 2, p, 0)
            addView(txt)
            addView(bar)
        }
        val dlg = AlertDialog.Builder(ctx)
            .setTitle("Tải Java $major runtime")
            .setView(layout)
            .setCancelable(false)
            .create()
        dlg.show()

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val rt = runtimeInstaller.installFromGitHub(
                    repo, major,
                    onStage = { s -> txt.post { txt.text = s; bar.isIndeterminate = true } },
                    onBytes = { done, total ->
                        txt.post {
                            if (total > 0) {
                                bar.isIndeterminate = false
                                bar.progress = ((done * 100) / total).toInt()
                                txt.text = "Tải %.1f / %.1f MB".format(
                                    done / 1048576f, total / 1048576f
                                )
                            } else {
                                txt.text = "Đã tải %.1f MB".format(done / 1048576f)
                            }
                        }
                    }
                )
                dlg.dismiss()
                Toast.makeText(ctx, "Đã cài ${rt.id} (Java ${rt.javaMajor})", Toast.LENGTH_LONG).show()
                reloadRuntimes()
            } catch (e: Exception) {
                dlg.dismiss()
                showError("Tải runtime thất bại", e.message)
            }
        }
    }

    private fun progressDialog(title: String): AlertDialog {
        val ctx = requireContext()
        val bar = ProgressBar(ctx).apply { isIndeterminate = true }
        val p = (24 * ctx.resources.displayMetrics.density).toInt()
        val layout = LinearLayout(ctx).apply {
            setPadding(p, p / 2, p, 0)
            addView(bar)
        }
        val d = AlertDialog.Builder(ctx).setTitle(title).setView(layout).setCancelable(false).create()
        d.show()
        return d
    }

    private fun showError(title: String, msg: String?) {
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setMessage(msg ?: "Lỗi không xác định")
            .setPositiveButton("OK", null)
            .show()
    }

    private val runtimeAdapter = object :
        ListAdapter<RuntimeInstaller.InstalledRuntime, RTVH>(RT_DIFF) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RTVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_runtime, parent, false)
            return RTVH(v)
        }

        override fun onBindViewHolder(holder: RTVH, position: Int) {
            val rt = getItem(position)
            holder.bind(rt) {
                AlertDialog.Builder(requireContext())
                    .setTitle("Xóa runtime")
                    .setMessage("Xóa ${rt.id}?")
                    .setPositiveButton("Xóa") { _, _ ->
                        runtimeInstaller.delete(rt.id)
                        reloadRuntimes()
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }
    }

    class RTVH(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.txtRtName)
        private val sub: TextView = view.findViewById(R.id.txtRtSub)
        private val btnDelete: View = view.findViewById(R.id.btnRtDelete)

        fun bind(rt: RuntimeInstaller.InstalledRuntime, onDelete: () -> Unit) {
            name.text = "${rt.id}  •  Java ${rt.javaMajor}"
            sub.text = rt.dir.absolutePath
            btnDelete.setOnClickListener { onDelete() }
        }
    }

    private fun reloadRuntimes() {
        val list = runtimeInstaller.installed()
        runtimeAdapter.submitList(list)
        binding.txtNoRuntime.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private val RT_DIFF =
            object : DiffUtil.ItemCallback<RuntimeInstaller.InstalledRuntime>() {
                override fun areItemsTheSame(
                    a: RuntimeInstaller.InstalledRuntime,
                    b: RuntimeInstaller.InstalledRuntime
                ) = a.id == b.id

                override fun areContentsTheSame(
                    a: RuntimeInstaller.InstalledRuntime,
                    b: RuntimeInstaller.InstalledRuntime
                ) = a == b
            }
    }
}
