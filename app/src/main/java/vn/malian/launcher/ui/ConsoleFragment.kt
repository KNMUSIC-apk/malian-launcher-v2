package vn.malian.launcher.ui

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vn.malian.launcher.databinding.FragmentConsoleBinding
import vn.malian.launcher.mc.GameService
import java.io.RandomAccessFile

/** Đọc log trực tiếp từ file mà GameService (process :game) ghi ra. */
class ConsoleFragment : Fragment() {

    private var _binding: FragmentConsoleBinding? = null
    private val binding get() = _binding!!
    private val lines = ArrayList<String>()
    private var offset = 0L

    private val adapter = object : RecyclerView.Adapter<LogVH>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LogVH {
            val tv = TextView(parent.context).apply {
                typeface = Typeface.MONOSPACE
                textSize = 11f
                setTextColor(0xFFB9C4D0.toInt())
                val p = (parent.context.resources.displayMetrics.density * 4).toInt()
                setPadding(p, p / 2, p, p / 2)
            }
            return LogVH(tv)
        }

        override fun getItemCount() = lines.size
        override fun onBindViewHolder(holder: LogVH, position: Int) {
            holder.tv.text = lines[position]
        }
    }

    class LogVH(val tv: TextView) : RecyclerView.ViewHolder(tv)

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentConsoleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.listLog.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.listLog.adapter = adapter

        binding.btnClearLog.setOnClickListener {
            lines.clear()
            adapter.notifyDataSetChanged()
            offset = GameService.logFile(requireContext()).let { if (it.isFile) it.length() else 0 }
        }
        binding.btnStopGame.setOnClickListener {
            GameService.stop(requireContext())
        }

        viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                tailLog()
                val running = GameService.isRunning(requireContext())
                binding.btnStopGame.visibility = if (running) View.VISIBLE else View.GONE
                binding.txtConsoleState.text =
                    if (running) "● Game đang chạy" else "Chưa có game đang chạy"
                delay(700)
            }
        }
    }

    private fun tailLog() {
        val ctx = context ?: return
        val f = GameService.logFile(ctx)
        if (!f.isFile) return
        try {
            if (f.length() < offset) {
                // game mới đã ghi đè file → đọc lại từ đầu
                offset = 0
                lines.clear()
                adapter.notifyDataSetChanged()
            }
            if (f.length() == offset) return
            RandomAccessFile(f, "r").use { raf ->
                raf.seek(offset)
                val start = lines.size
                while (true) {
                    val raw = raf.readLine() ?: break
                    // readLine đọc ISO-8859-1 → convert lại UTF-8
                    lines.add(String(raw.toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8))
                }
                offset = raf.filePointer
                if (lines.size > 2000) {
                    val keep = lines.takeLast(1500)
                    lines.clear()
                    lines.addAll(keep)
                    adapter.notifyDataSetChanged()
                } else if (lines.size > start) {
                    adapter.notifyItemRangeInserted(start, lines.size - start)
                }
                binding.listLog.scrollToPosition((lines.size - 1).coerceAtLeast(0))
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
