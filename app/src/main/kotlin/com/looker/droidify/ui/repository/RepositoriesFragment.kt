package com.looker.droidify.ui.repository

import android.database.Cursor
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.looker.droidify.Droidify
import com.looker.droidify.R
import com.looker.droidify.database.CursorOwner
import com.looker.droidify.database.Database
import com.looker.droidify.databinding.RepositoriesSyncButtonBinding
import com.looker.droidify.databinding.ScreenRepositoriesBinding
import com.looker.droidify.service.Connection
import com.looker.droidify.service.SyncService
import com.looker.droidify.ui.ScreenFragment
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.systemBarsMargin
import com.looker.droidify.utility.common.extension.systemBarsPadding
import com.looker.droidify.utility.extension.mainActivity
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.ScanQRCode

class RepositoriesFragment : ScreenFragment(), CursorOwner.Callback {

    private var _binding: ScreenRepositoriesBinding? = null
    private val binding get() = _binding!!

    private val syncConnection = Connection(SyncService::class.java)

    private val headerAdapter = RepositoriesHeaderAdapter()

    private val scanQrCodeLauncher = registerForActivityResult(ScanQRCode()) { result ->
        when (result) {
            is QRResult.QRSuccess -> {
                val content = result.content.rawValue?.trim().orEmpty()
                if (content.isEmpty()) {
                    Snackbar
                        .make(
                            requireView(),
                            R.string.invalid_address,
                            Snackbar.LENGTH_SHORT,
                        ).show()
                    return@registerForActivityResult
                }
                mainActivity.navigateAddRepository(repoAddress = content)
            }

            is QRResult.QRUserCanceled -> Unit
            is QRResult.QRMissingPermission -> {
                Snackbar.make(
                    requireView(),
                    R.string.qr_camera_permission_required,
                    Snackbar.LENGTH_LONG,
                ).show()
            }

            is QRResult.QRError -> {
                Snackbar.make(
                    requireView(),
                    R.string.qr_scan_failed,
                    Snackbar.LENGTH_SHORT,
                ).show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        super.onCreateView(inflater, container, savedInstanceState)
        _binding = ScreenRepositoriesBinding.inflate(inflater, container, false)
        val view = fragmentBinding.root.apply {
            binding.scanQr.apply {
                setOnClickListener { scanQrCodeLauncher.launch(null) }
            }
            binding.addRepo.apply {
                setOnClickListener { mainActivity.navigateAddRepository() }
                systemBarsMargin(16.dp)
            }
            binding.recyclerView.apply {
                layoutManager = LinearLayoutManager(context)
                isMotionEventSplittingEnabled = false
                setHasFixedSize(true)
                val repositoriesAdapter = RepositoriesAdapter(
                    navigate = { mainActivity.navigateRepository(it.id) },
                ) { repository, isEnabled ->
                    repository.enabled != isEnabled &&
                        syncConnection.binder?.setEnabled(repository, isEnabled) == true
                }
                adapter = ConcatAdapter(headerAdapter, repositoriesAdapter)
                systemBarsPadding(
                    fabPadding = resources.getDimensionPixelSize(R.dimen.repositories_fab_space),
                )
            }
            fragmentBinding.fragmentContent.addView(binding.root)
        }
        handleFab()
        return view
    }

    private fun handleFab() {
        binding.recyclerView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (scrollY > oldScrollY) {
                binding.addRepo.shrink()
                binding.scanQr.hide()
            } else {
                binding.addRepo.extend()
                binding.scanQr.show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        syncConnection.bind(requireContext())
        mainActivity.cursorOwner.attach(this, CursorOwner.Request.Repositories)
        mainActivity.onToolbarCreated(toolbar)
        if (toolbar.navigationIcon != null) showCircularBackButton()
        // The list header shows the large title.
        toolbar.title = null
        addSyncButton()
    }

    private fun addSyncButton() {
        val syncButton = RepositoriesSyncButtonBinding.inflate(LayoutInflater.from(toolbar.context))
        syncButton.root.setOnClickListener {
            (requireActivity().application as Droidify).forceRepositorySync()
        }
        toolbar.menu.add(Menu.NONE, Menu.NONE, Menu.NONE, R.string.force_sync_repositories)
            .setActionView(syncButton.root)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
    }

    override fun onDestroyView() {
        super.onDestroyView()

        _binding = null
        syncConnection.unbind(requireContext())
        mainActivity.cursorOwner.detach(this)
    }

    override fun onCursorData(request: CursorOwner.Request, cursor: Cursor?) {
        val concat = binding.recyclerView.adapter as ConcatAdapter
        concat.adapters.filterIsInstance<RepositoriesAdapter>().single().cursor = cursor
        headerAdapter.activeCount = cursor?.countEnabled()
    }

    private fun Cursor.countEnabled(): Int =
        (0 until count).count { position ->
            moveToPosition(position)
            Database.RepositoryAdapter.transform(this).enabled
        }
}
