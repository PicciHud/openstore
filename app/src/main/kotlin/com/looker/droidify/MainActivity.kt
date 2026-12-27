package com.looker.droidify

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.activity.viewModels
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import com.google.android.material.R as MaterialR
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.looker.droidify.data.model.toPackageName
import com.looker.droidify.database.CursorOwner
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.extension.getThemeRes
import com.looker.droidify.datastore.extension.isDarkTheme
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.datastore.get
import com.looker.droidify.installer.InstallManager
import com.looker.droidify.installer.installers.session.InstallConfirmations
import com.looker.droidify.installer.installers.session.SessionConflict
import com.looker.droidify.installer.model.InstallItem
import com.looker.droidify.service.ManualRefreshViewModel
import com.looker.droidify.service.SelfUpdateManager
import com.looker.droidify.ui.PagePopGesture
import com.looker.droidify.ui.PageStack
import com.looker.droidify.ui.appDetail.AppDetailFragment
import com.looker.droidify.ui.appDetail.AppDetailViewModel
import com.looker.droidify.ui.favourites.FavouritesFragment
import com.looker.droidify.ui.repository.EditRepositoryFragment
import com.looker.droidify.ui.repository.RepositoriesFragment
import com.looker.droidify.ui.repository.RepositoryFragment
import com.looker.droidify.ui.selfUpdate.SelfUpdateFragment
import com.looker.droidify.ui.settings.SettingsFragment
import com.looker.droidify.ui.tabsFragment.TabsFragment
import com.looker.droidify.utility.common.DeeplinkType
import com.looker.droidify.utility.common.InvalidDeeplink
import com.looker.droidify.utility.common.SdkCheck
import com.looker.droidify.utility.common.cache.Cache
import com.looker.droidify.utility.common.deeplinkType
import com.looker.droidify.utility.common.extension.homeAsUp
import com.looker.droidify.utility.common.extension.inputManager
import com.looker.droidify.utility.common.getInstallPackageName
import com.looker.droidify.utility.common.log
import com.looker.droidify.utility.common.requestNotificationPermission
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    companion object {
        const val ACTION_UPDATES = "${BuildConfig.APPLICATION_ID}.intent.action.UPDATES"
        const val ACTION_SEARCH = "${BuildConfig.APPLICATION_ID}.intent.action.SEARCH"
        const val ACTION_SELF_UPDATE = "${BuildConfig.APPLICATION_ID}.intent.action.SELF_UPDATE"
        const val EXTRA_CHECK_UPDATES = "check_updates"
        const val ACTION_INSTALL = "${BuildConfig.APPLICATION_ID}.intent.action.INSTALL"
        const val ACTION_INSTALL_DETAILS = "${BuildConfig.APPLICATION_ID}.intent.action.INSTALL_DETAILS"
        const val EXTRA_CACHE_FILE_NAME =
            "${BuildConfig.APPLICATION_ID}.intent.extra.CACHE_FILE_NAME"
    }

    internal val manualRefresh: ManualRefreshViewModel by viewModels()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    @Inject
    lateinit var installer: InstallManager

    @Inject
    lateinit var selfUpdateManager: SelfUpdateManager

    lateinit var cursorOwner: CursorOwner
        private set

    private var onBackPressedCallback: OnBackPressedCallback? = null

    /** Whether a page covers the tabs: Back then belongs to the page, not to the tabs. */
    internal val hasPageOnTop: Boolean get() = pages.canGoBack

    /** Follows a predictive back gesture with the view of the page being closed. */
    private val pagePopGesture by lazy {
        PagePopGesture(
            pageView = { pages.page?.view },
            close = { popFragment() },
        )
    }

    /** The tabs and the pages over them; the tabs are kept, not rebuilt on the way back. */
    private val pages by lazy {
        PageStack(
            activity = this,
            containerId = R.id.main_content,
            createHome = { TabsFragment() },
            slideIn = R.animator.slide_in,
            slideInKeep = R.animator.slide_in_keep,
            slideOut = R.animator.slide_out,
        )
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface CustomUserRepositoryInjector {
        fun settingsRepository(): SettingsRepository
    }

    private fun collectChange() {
        val hiltEntryPoint =
            EntryPointAccessors.fromApplication(this, CustomUserRepositoryInjector::class.java)
        val newSettings = hiltEntryPoint.settingsRepository().get { theme to dynamicTheme }
        runBlocking {
            val (theme, dynamicTheme) = newSettings.first()
            applyTheme(theme, dynamicTheme)
        }
        lifecycleScope.launch {
            newSettings.drop(1).collect { (theme, dynamicTheme) ->
                applyTheme(theme, dynamicTheme)
                recreate()
            }
        }
    }

    private fun applyTheme(theme: Theme, dynamicTheme: Boolean) {
        val configuration = resources.configuration
        setTheme(configuration.getThemeRes(theme, dynamicTheme))
        if (!SdkCheck.isSnowCake || !dynamicTheme) return
        val overlay = if (configuration.isDarkTheme(theme)) {
            MaterialR.style.ThemeOverlay_Material3_DynamicColors_Dark
        } else {
            MaterialR.style.ThemeOverlay_Material3_DynamicColors_Light
        }
        this.theme.applyStyle(overlay, true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        collectChange()
        super.onCreate(savedInstanceState)
        manualRefresh.resumePendingRequest()
        val rootView = FrameLayout(this).apply { id = R.id.main_content }
        addContentView(
            rootView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        requestNotificationPermission(request = notificationPermission::launch)

        supportFragmentManager.addFragmentOnAttachListener { _, _ ->
            hideKeyboard()
        }

        if (savedInstanceState == null) {
            cursorOwner = CursorOwner()
            supportFragmentManager.commit {
                add(cursorOwner, CursorOwner::class.java.name)
            }
        } else {
            cursorOwner =
                supportFragmentManager.findFragmentByTag(CursorOwner::class.java.name) as CursorOwner
        }

        lifecycleScope.launch { installer.checkBoot(foreground = true) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { installer.conflicts.collect { showSessionConflict(it) } }
                installer.confirmations.newRequests.collect { request ->
                    val detail = pages.page as? AppDetailFragment
                    if (detail != null && detail.showsPackage(request.packageName)) {
                        showConfirmation(detail, request)
                    }
                }
            }
        }

        pages.restoreFrom(savedInstanceState)
        if (savedInstanceState == null) {
            pages.startHome()
            if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
                handleIntent(intent)
            }
        }

        @Suppress("DEPRECATION")
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            && Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM
        ) {
            window.statusBarColor = resources.getColor(android.R.color.transparent, theme)
            window.navigationBarColor = resources.getColor(android.R.color.transparent, theme)
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }

        backHandler()
    }

    override fun onResume() {
        super.onResume()
        // Returning from the system installer may not recreate the process.
        lifecycleScope.launch { selfUpdateManager.reconcilePendingRelease() }
    }

    override fun onDestroy() {
        conflictDialog?.dismiss()
        super.onDestroy()
        onBackPressedCallback = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pages.saveTo(outState)
    }

    private fun backHandler() {
        if (onBackPressedCallback == null) {
            onBackPressedCallback = object : OnBackPressedCallback(enabled = false) {
                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    // The gesture starts first: stopping an earlier animation settles it, and
                    // that can conceal the preview of a cancelled gesture before this one.
                    pagePopGesture.start(backEvent.touchX)
                    pages.revealHomeForPreview()
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    pagePopGesture.progressed(backEvent.progress)
                }

                override fun handleOnBackPressed() {
                    hideKeyboard()
                    pagePopGesture.commit()
                }

                override fun handleOnBackCancelled() {
                    // The tabs stay visible while the page springs back, and hide afterwards.
                    pagePopGesture.cancelled { pages.concealHomeAfterCancelledPreview() }
                }
            }
            onBackPressedDispatcher.addCallback(
                this,
                onBackPressedCallback!!,
            )
        }
        onBackPressedCallback?.isEnabled = pages.canGoBack
        refreshTabsBackCallback()
    }

    /**
     * The tabs re-evaluate their Back actions whenever the pages change: a back-gesture
     * preview can leave them visible, so closing the last page causes no hidden change.
     */
    private fun refreshTabsBackCallback() {
        (pages.home as? TabsFragment)?.refreshBackCallback()
    }

    private fun pushFragment(fragment: Fragment) {
        pages.push(fragment)
        backHandler()
    }

    private fun popFragment(): Boolean {
        val popped = pages.pop()
        if (popped) backHandler()
        return popped
    }

    private fun hideKeyboard() {
        inputManager?.hideSoftInputFromWindow((currentFocus ?: window.decorView).windowToken, 0)
    }

    internal fun onToolbarCreated(toolbar: Toolbar) {
        if (pages.canGoBack) {
            toolbar.navigationIcon = toolbar.context.homeAsUp
            toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_UPDATES -> {
                navigateToTabsFragment()
                val tabsFragment = pages.current as TabsFragment
                tabsFragment.closeSearch()
                tabsFragment.selectUpdates()
                // Only the launcher shortcut asks for a fresh check; the updates notification
                // just opens the list.
                if (intent?.getBooleanExtra(EXTRA_CHECK_UPDATES, false) == true) {
                    tabsFragment.refreshRepositories()
                }
                backHandler()
            }

            ACTION_SEARCH -> {
                navigateToTabsFragment()
                val tabsFragment = pages.current as TabsFragment
                tabsFragment.closeSearch()
                tabsFragment.selectExplore()
                tabsFragment.activateSearch("")
                backHandler()
            }

            ACTION_SELF_UPDATE -> {
                navigateSelfUpdate()
            }

            ACTION_INSTALL_DETAILS -> {
                val request = installer.confirmations.resolve(intent)
                if (request != null) {
                    showConfirmation(installDetails(request.packageName), request)
                } else {
                    // A previous process owned the confirmation. Never execute a supplied prompt.
                    val name = intent.getInstallPackageName ?: return
                    val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                    if (id < 0) return
                    lifecycleScope.launch {
                        this@MainActivity.withResumed { Unit }
                        val conflict = installer.previousSession(name, id)
                        this@MainActivity.withResumed {
                            if (conflict == null) {
                                Toast.makeText(this@MainActivity, R.string.session_unavailable, Toast.LENGTH_LONG).show()
                            } else {
                                installDetails(name)
                                showSessionConflict(conflict)
                            }
                        }
                    }
                }
            }

            ACTION_INSTALL -> {
                val packageName = intent.getInstallPackageName
                if (!packageName.isNullOrEmpty()) {
                    installDetails(packageName)
                    val cacheFile = intent.getStringExtra(EXTRA_CACHE_FILE_NAME) ?: return
                    // This activity is exported, so any app can send this intent. Install only a
                    // downloaded release of this package, never an arbitrary path (R-20).
                    lifecycleScope.launch {
                        val isKnownRelease = withContext(Dispatchers.IO) {
                            Cache.isReleaseFileName(cacheFile) &&
                                Database.ProductAdapter.hasReleaseFile(packageName, cacheFile)
                        }
                        if (isKnownRelease) {
                            // Wait for the foreground collector even on a cold notification start.
                            this@MainActivity.withResumed { Unit }
                            if (!installer.canUseDownload(packageName, cacheFile)) {
                                Toast.makeText(this@MainActivity, R.string.session_download_again, Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            val installItem = InstallItem(
                                packageName = packageName.toPackageName(),
                                installFileName = cacheFile,
                            )
                            installer install installItem
                        } else {
                            log("Ignored install request for $packageName", "MainActivity", Log.WARN)
                        }
                    }
                }
            }

            Intent.ACTION_VIEW -> {
                // A malformed link from another app must not crash OpenStore (R-21).
                val deeplink = try {
                    intent.deeplinkType()
                } catch (e: InvalidDeeplink) {
                    log("Ignored invalid link: ${e.message}", "MainActivity", Log.WARN)
                    Toast.makeText(this, R.string.cannot_open_link, Toast.LENGTH_SHORT).show()
                    null
                }
                when (deeplink) {
                    is DeeplinkType.AppDetail -> {
                        val fragment = pages.current
                        if (fragment !is AppDetailFragment) {
                            navigateProduct(deeplink.packageName, deeplink.repoAddress)
                        }
                    }

                    is DeeplinkType.AppSearch -> {
                        doSearchInTabsFragment(deeplink.query)
                    }

                    is DeeplinkType.AddRepository -> {
                        navigateAddRepository(repoAddress = deeplink.address)
                    }

                    null -> {}
                }
            }

            Intent.ACTION_SHOW_APP_INFO -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val packageName = intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME)

                    if (packageName != null && pages.current !is AppDetailFragment) {
                        navigateProduct(packageName)
                    }
                }
            }
        }
    }

    private var conflictDialog: AlertDialog? = null

    private fun showSessionConflict(conflict: SessionConflict) {
        if (conflict.ids.isEmpty()) {
            Toast.makeText(this, R.string.session_unavailable, Toast.LENGTH_LONG).show()
            return
        }
        if (conflictDialog?.isShowing == true) return
        conflictDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.session_previous)
            .setMessage(getString(R.string.session_discard_message, conflict.packageName, conflict.ids.size))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    val message = if (installer.discardSessions(conflict)) {
                        R.string.session_download_again
                    } else {
                        R.string.session_unavailable
                    }
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
            }
            .show()
    }

    private fun AppDetailFragment.showsPackage(packageName: String): Boolean =
        arguments?.getString(AppDetailViewModel.ARG_PACKAGE_NAME) == packageName

    private fun installDetails(packageName: String): AppDetailFragment {
        val current = pages.current as? AppDetailFragment
        val detail = current?.takeIf { it.showsPackage(packageName) } ?: AppDetailFragment(packageName)
        pages.showOverHome(detail)
        backHandler()
        return detail
    }

    private var confirmationGeneration = 0L

    private fun showConfirmation(detail: AppDetailFragment, request: InstallConfirmations.Request) {
        val generation = ++confirmationGeneration
        detail.lifecycleScope.launch {
            detail.withResumed {
                detail.requireView().doOnPreDraw {
                    if (generation != confirmationGeneration || !detail.isResumed ||
                        pages.page !== detail || !detail.showsPackage(request.packageName) ||
                        !installer.confirmations.isPending(request)
                    ) return@doOnPreDraw

                    // Launch from the visible page, without bringing an older installer task forward.
                    val prompt = Intent(request.prompt).apply {
                        flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
                    }
                    try {
                        startActivity(prompt)
                    } catch (e: ActivityNotFoundException) {
                        Log.w("MainActivity", "No activity for the confirmation", e)
                    } catch (e: SecurityException) {
                        Log.w("MainActivity", "Cannot open the confirmation", e)
                    }
                }
                detail.requireView().invalidate()
            }
        }
    }

    private fun navigateToTabsFragment() {
        if (pages.current !is TabsFragment) {
            pages.backToHome()
            backHandler()
        }
    }

    fun doSearchInTabsFragment(query: String) {
        navigateToTabsFragment()
        val tabsFragment = pages.current as TabsFragment
        tabsFragment.activateSearch(query)
    }

    fun navigateFavourites() = pushFragment(FavouritesFragment())
    fun navigateProduct(packageName: String, repoAddress: String? = null) =
        pushFragment(AppDetailFragment(packageName, repoAddress))

    fun navigateRepositories() = pushFragment(RepositoriesFragment())
    fun navigatePreferences() = pushFragment(SettingsFragment.newInstance())
    fun navigateSelfUpdate() = pushFragment(SelfUpdateFragment.newInstance())
    fun navigateAddRepository(repoAddress: String? = null) =
        pushFragment(EditRepositoryFragment(null, repoAddress))

    fun navigateRepository(repositoryId: Long) =
        pushFragment(RepositoryFragment(repositoryId))

    fun navigateEditRepository(repositoryId: Long) =
        pushFragment(EditRepositoryFragment(repositoryId, null))
}
