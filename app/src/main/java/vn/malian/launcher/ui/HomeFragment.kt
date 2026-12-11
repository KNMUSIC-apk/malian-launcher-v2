package vn.malian.launcher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vn.malian.launcher.data.AccountStore
import vn.malian.launcher.data.Instance
import vn.malian.launcher.data.InstanceStore
import vn.malian.launcher.databinding.FragmentHomeBinding
import vn.malian.launcher.mc.GameService
import vn.malian.launcher.mc.RuntimeInstaller

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private var instances: List<Instance> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnPlay.setOnClickListener {
            val inst = selectedInstance() ?: return@setOnClickListener
            LaunchFlow.launch(this, inst)
        }
        binding.btnStop.setOnClickListener {
            GameService.stop(requireContext())
        }
        binding.btnCreate.setOnClickListener {
            InstanceDialog.show(requireContext(), viewLifecycleOwner, null) { inst ->
                InstanceStore(requireContext()).save(inst)
                reload()
            }
        }
        reload()

        // Cập nhật trạng thái game đang chạy mỗi giây
        viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                val running = GameService.isRunning(requireContext())
                binding.btnStop.visibility = if (running) View.VISIBLE else View.GONE
                binding.btnPlay.isEnabled = !running
                binding.txtState.text = if (running) "Game đang chạy" else ""
                delay(1000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun selectedInstance(): Instance? {
        val idx = binding.spinnerInstances.selectedItemPosition
        return instances.getOrNull(idx)
    }

    private fun reload() {
        val ctx = context ?: return
        instances = InstanceStore(ctx).list()
        if (instances.isEmpty()) {
            binding.spinnerInstances.adapter = ArrayAdapter(
                ctx, android.R.layout.simple_spinner_item, listOf("Chưa có instance — nhấn Tạo mới")
            )
            binding.btnPlay.isEnabled = false
        } else {
            binding.spinnerInstances.adapter = ArrayAdapter(
                ctx,
                android.R.layout.simple_spinner_item,
                instances.map { "${it.name}  •  ${it.versionId}" }
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            binding.btnPlay.isEnabled = true
        }

        val acc = AccountStore(ctx).active()
        val runtime = RuntimeInstaller(ctx).installed()
        binding.txtInfo.text = buildString {
            append("Tài khoản: ").append(acc?.username ?: "chưa đăng nhập")
            append("\nJava runtime: ")
            append(
                if (runtime.isEmpty()) "chưa cài (vào Cài đặt để tải)"
                else runtime.joinToString(", ") { "Java ${it.javaMajor}" }
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
