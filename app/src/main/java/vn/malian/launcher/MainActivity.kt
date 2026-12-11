package vn.malian.launcher

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import vn.malian.launcher.data.AccountStore
import vn.malian.launcher.databinding.ActivityMainBinding
import vn.malian.launcher.ui.AccountsFragment
import vn.malian.launcher.ui.ConsoleFragment
import vn.malian.launcher.ui.HomeFragment
import vn.malian.launcher.ui.InstancesFragment
import vn.malian.launcher.ui.SettingsFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) show(HomeFragment())

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> show(HomeFragment())
                R.id.nav_instances -> show(InstancesFragment())
                R.id.nav_accounts -> show(AccountsFragment())
                R.id.nav_console -> show(ConsoleFragment())
                R.id.nav_settings -> show(SettingsFragment())
            }
            true
        }

        binding.headerAccount.setOnClickListener {
            binding.bottomNav.selectedItemId = R.id.nav_accounts
        }

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
        updateHeader()
    }

    override fun onResume() {
        super.onResume()
        updateHeader()
    }

    private fun show(f: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, f)
            .commit()
    }

    fun openConsole() {
        binding.bottomNav.selectedItemId = R.id.nav_console
    }

    fun updateHeader() {
        val acc = AccountStore(this).active()
        binding.headerAccount.text = acc?.username ?: getString(R.string.not_logged_in)
    }
}
