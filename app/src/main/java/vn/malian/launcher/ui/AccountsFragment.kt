package vn.malian.launcher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.malian.launcher.MainActivity
import vn.malian.launcher.auth.MicrosoftAuth
import vn.malian.launcher.auth.OfflineAuth
import vn.malian.launcher.data.Account
import vn.malian.launcher.data.AccountStore
import vn.malian.launcher.data.AccountType
import vn.malian.launcher.databinding.FragmentAccountsBinding

class AccountsFragment : Fragment() {

    private var _binding: FragmentAccountsBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: AccountStore
    private var loginJob: Job? = null
    @Volatile private var cancelled = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAccountsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        store = AccountStore(requireContext())
        binding.listAccounts.layoutManager = LinearLayoutManager(requireContext())
        binding.listAccounts.adapter = adapter

        binding.btnMicrosoft.setOnClickListener { startMicrosoftLogin() }
        binding.btnOffline.setOnClickListener { offlineLogin() }
        binding.btnCancelCode.setOnClickListener {
            cancelled = true
            loginJob?.cancel()
            hideCodePanel()
        }
        binding.btnCopyCode.setOnClickListener {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("code", binding.txtCode.text))
            Toast.makeText(requireContext(), "Đã copy mã", Toast.LENGTH_SHORT).show()
        }
        reload()
    }

    private val adapter = object : ListAdapter<Account, VH>(DIFF) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = layoutInflater.inflate(
                vn.malian.launcher.R.layout.item_account, parent, false
            )
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val a = getItem(position)
            val active = store.active()?.id == a.id
            holder.bind(a, active,
                onUse = {
                    store.setActive(a.id)
                    reload()
                    (activity as? MainActivity)?.updateHeader()
                },
                onDelete = {
                    store.remove(a.id)
                    reload()
                    (activity as? MainActivity)?.updateHeader()
                })
        }
    }

    private val layoutInflater: LayoutInflater
        get() = LayoutInflater.from(requireContext())

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(vn.malian.launcher.R.id.txtAccName)
        private val sub: TextView = view.findViewById(vn.malian.launcher.R.id.txtAccSub)
        private val btnUse: View = view.findViewById(vn.malian.launcher.R.id.btnUse)
        private val btnDelete: View = view.findViewById(vn.malian.launcher.R.id.btnDeleteAcc)
        private val badge: TextView = view.findViewById(vn.malian.launcher.R.id.txtActive)

        fun bind(a: Account, active: Boolean, onUse: () -> Unit, onDelete: () -> Unit) {
            name.text = a.username
            sub.text = if (a.type == AccountType.MICROSOFT) "Microsoft" else "Offline"
            badge.visibility = if (active) View.VISIBLE else View.GONE
            btnUse.visibility = if (active) View.GONE else View.VISIBLE
            btnUse.setOnClickListener { onUse() }
            btnDelete.setOnClickListener { onDelete() }
        }
    }

    private fun startMicrosoftLogin() {
        cancelled = false
        showError(null)
        binding.btnMicrosoft.isEnabled = false
        loginJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val dc = withContext(Dispatchers.IO) { MicrosoftAuth.requestDeviceCode() }
                binding.txtCode.text = dc.userCode
                binding.txtVerifyUrl.text = dc.verificationUri
                binding.panelCode.visibility = View.VISIBLE
                binding.btnOpenBrowser.setOnClickListener {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dc.verificationUri)))
                }
                val (msAccess, msRefresh) = withContext(Dispatchers.IO) {
                    MicrosoftAuth.pollForToken(dc) { cancelled }
                }
                binding.txtCode.text = "Đang xác thực với Xbox Live..."
                val session = withContext(Dispatchers.IO) {
                    MicrosoftAuth.loginMinecraft(msAccess)
                }
                val account = MicrosoftAuth.toAccount(session, msRefresh)
                withContext(Dispatchers.IO) { store.save(account) }
                store.setActive(account.id)
                hideCodePanel()
                reload()
                (activity as? MainActivity)?.updateHeader()
                Toast.makeText(
                    requireContext(),
                    "Xin chào ${session.username}!",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: CancellationException) {
                // đã hủy
            } catch (e: Exception) {
                hideCodePanel()
                showError(e.message)
            } finally {
                binding.btnMicrosoft.isEnabled = true
            }
        }
    }

    private fun offlineLogin() {
        val name = binding.edtOfflineName.text.toString()
        try {
            val account = OfflineAuth.create(name)
            store.save(account)
            store.setActive(account.id)
            binding.edtOfflineName.text.clear()
            reload()
            (activity as? MainActivity)?.updateHeader()
            showError(null)
        } catch (e: Exception) {
            showError(e.message)
        }
    }

    private fun hideCodePanel() {
        binding.panelCode.visibility = View.GONE
    }

    private fun showError(msg: String?) {
        binding.txtError.visibility = if (msg == null) View.GONE else View.VISIBLE
        binding.txtError.text = msg ?: ""
    }

    private fun reload() {
        adapter.submitList(store.list())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        loginJob?.cancel()
        _binding = null
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Account>() {
            override fun areItemsTheSame(a: Account, b: Account) = a.id == b.id
            override fun areContentsTheSame(a: Account, b: Account) = a == b
        }
    }
}
