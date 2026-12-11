package vn.malian.launcher.ui

import android.content.Context
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.malian.launcher.data.Instance
import vn.malian.launcher.data.SettingsStore
import vn.malian.launcher.mc.VersionManifest

/** Dialog tạo / chỉnh sửa instance: tên + phiên bản (tải manifest từ Mojang) + RAM. */
object InstanceDialog {

    fun show(
        context: Context,
        owner: LifecycleOwner,
        existing: Instance?,
        onSaved: (Instance) -> Unit
    ) {
        val dp = context.resources.displayMetrics.density
        val pad = (20 * dp).toInt()
        val settings = SettingsStore(context).get()

        val edtName = EditText(context).apply {
            hint = "Tên instance"
            setText(existing?.name ?: "")
        }
        val spinner = Spinner(context)
        val chkSnapshots = CheckBox(context).apply {
            text = "Hiện cả snapshot"
            isChecked = settings.showSnapshots
        }
        val edtRam = EditText(context).apply {
            hint = "RAM tối đa (MB)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText((existing?.maxRamMb ?: settings.defaultRamMb).toString())
        }
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(edtName)
            addView(spinner)
            addView(chkSnapshots)
            addView(edtRam)
        }

        val dialog = AlertDialog.Builder(context)
            .setTitle(if (existing == null) "Tạo instance" else "Chỉnh sửa instance")
            .setView(layout)
            .setPositiveButton("Lưu", null)
            .setNegativeButton("Hủy", null)
            .create()
        dialog.show()

        var versions: List<VersionManifest.Entry> = emptyList()
        var adapter: ArrayAdapter<String>? = null

        fun reloadVersions(includeSnapshots: Boolean) {
            owner.lifecycleScope.launch {
                val entries = withContext(Dispatchers.IO) {
                    try {
                        VersionManifest.entries(includeSnapshots)
                    } catch (e: Exception) {
                        emptyList()
                    }
                }
                versions = entries
                val labels = if (entries.isEmpty()) {
                    listOf(existing?.versionId ?: "1.21.4")
                } else {
                    entries.map { "${it.id} (${it.type})" }
                }
                adapter = ArrayAdapter(
                    context,
                    android.R.layout.simple_spinner_item,
                    labels
                ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                spinner.adapter = adapter
                // chọn sẵn version của instance đang sửa
                existing?.let { ex ->
                    val idx = entries.indexOfFirst { it.id == ex.versionId }
                    if (idx >= 0) spinner.setSelection(idx)
                }
            }
        }

        chkSnapshots.setOnCheckedChangeListener { _, checked -> reloadVersions(checked) }
        reloadVersions(settings.showSnapshots)

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val idx = spinner.selectedItemPosition.coerceAtLeast(0)
            val versionId = versions.getOrNull(idx)?.id
                ?: existing?.versionId
                ?: return@setOnClickListener
            val ram = edtRam.text.toString().toIntOrNull()?.coerceIn(512, 16384)
                ?: settings.defaultRamMb
            val inst = existing?.apply {
                name = edtName.text.toString().ifBlank { "Minecraft $versionId" }
                this.versionId = versionId
                maxRamMb = ram
            } ?: Instance.create(versionId, edtName.text.toString(), ram)
            settings.showSnapshots = chkSnapshots.isChecked
            SettingsStore(context).save(settings)
            onSaved(inst)
            dialog.dismiss()
        }
    }
}
