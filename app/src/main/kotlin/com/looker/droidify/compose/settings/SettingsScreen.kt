package com.looker.droidify.compose.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.looker.droidify.R
import com.looker.droidify.compose.components.BackButton
import com.looker.droidify.compose.settings.SettingsViewModel.Companion.cleanUpIntervals
import com.looker.droidify.compose.settings.SettingsViewModel.Companion.localeCodesList
import com.looker.droidify.compose.settings.components.ActionSettingItem
import com.looker.droidify.compose.settings.components.AutoUpdateExclusionsItem
import com.looker.droidify.compose.settings.components.LicensesDialog
import com.looker.droidify.compose.settings.components.SelectionSettingItem
import com.looker.droidify.compose.settings.components.SwitchSettingItem
import com.looker.droidify.compose.settings.components.TextInputSettingItem
import com.looker.droidify.compose.settings.components.WarningBanner
import com.looker.droidify.compose.settings.components.settingsGroup
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.model.AutoSync
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.datastore.model.LegacyInstallerComponent
import com.looker.droidify.datastore.model.ProxyType
import com.looker.droidify.datastore.model.SelfUpdateInterval
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.ui.repository.RepositoryStateFormatter
import com.looker.droidify.utility.common.SdkCheck
import com.looker.droidify.utility.common.extension.getPackageInfoCompat
import com.looker.droidify.utility.common.extension.openLink
import com.looker.droidify.utility.common.isIgnoreBatteryEnabled
import com.looker.droidify.utility.common.requestBatteryFreedom
import java.util.*
import kotlin.time.Duration

private const val BACKUP_MIME_TYPE = "application/json"
private const val SETTINGS_BACKUP_NAME = "openstore_settings"
private const val REPO_BACKUP_NAME = "openstore_repos"

private const val FOXY_DROID_TITLE = "FoxyDroid"
private const val FOXY_DROID_URL = "https://github.com/kitsunyan/foxy-droid"
private const val DROID_IFY_TITLE = "Droid-ify"
private const val DROID_IFY_URL = "https://github.com/Droid-ify/client"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBackClick: () -> Unit,
    onSelfUpdateClick: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isBackgroundAllowed by viewModel.isBackgroundAllowed.collectAsStateWithLifecycle()
    val selfUpdateChecking by viewModel.selfUpdateChecking.collectAsStateWithLifecycle()

    // Check again on every resume: the answer arrives after the system dialog closes (R-48).
    LifecycleResumeEffect(Unit) {
        viewModel.updateBackgroundAccessState(context.isIgnoreBatteryEnabled())
        onPauseOrDispose { }
    }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
    ) { uri -> uri?.let { viewModel.exportSettings(it) } }

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importSettings(it) } }

    val exportReposLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
    ) { uri -> uri?.let { viewModel.exportRepos(it) } }

    val importReposLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importRepos(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings)) },
                navigationIcon = { BackButton(onBackClick) },
                // The tonal toolbar of the other screens.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        snackbarHost = { SnackbarHost(viewModel.snackbarHostState) },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            // Always present and never empty: the list keeps its first visible item in place, so a
            // notice added above it would stay out of sight.
            item(key = "battery notice") {
                Spacer(modifier = Modifier.height(1.dp))
                if (!isBackgroundAllowed &&
                    (settings.autoSync != AutoSync.NEVER || settings.selfUpdateEnabled)
                ) {
                    WarningBanner(
                        title = stringResource(R.string.require_background_access),
                        description = stringResource(
                            if (settings.selfUpdateEnabled) {
                                R.string.self_update_require_background_access_DESC
                            } else {
                                R.string.require_background_access_DESC
                            },
                        ),
                        onClick = {
                            context.requestBatteryFreedom()
                        },
                    )
                }
            }

            settingsGroup(R.string.prefs_personalization) {
                setting(R.string.prefs_language_title) {
                    LanguageSetting(
                        selectedLanguage = settings.language,
                        onLanguageSelected = viewModel::setLanguage,
                    )
                }

                setting(R.string.theme) {
                    ThemeSetting(
                        selectedTheme = settings.theme,
                        onThemeSelected = viewModel::setTheme,
                    )
                }

                if (SdkCheck.isSnowCake) {
                    setting(R.string.material_you) {
                        SwitchSettingItem(
                            title = stringResource(R.string.material_you),
                            description = stringResource(R.string.material_you_desc),
                            checked = settings.dynamicTheme,
                            onCheckedChange = viewModel::setDynamicTheme,
                        )
                    }
                }
            }

            settingsGroup(R.string.updates) {
                setting(R.string.auto_update) {
                    SwitchSettingItem(
                        title = stringResource(R.string.auto_update),
                        description = stringResource(R.string.auto_update_apps),
                        checked = settings.autoUpdate,
                        onCheckedChange = viewModel::setAutoUpdate,
                    )
                }

                setting(R.string.auto_update_exclusions) { AutoUpdateExclusionsItem(enabled = settings.autoUpdate) }

                setting(R.string.notify_about_updates) {
                    SwitchSettingItem(
                        title = stringResource(R.string.notify_about_updates),
                        description = stringResource(R.string.notify_about_updates_summary),
                        checked = settings.notifyUpdate,
                        onCheckedChange = viewModel::setNotifyUpdates,
                    )
                }

                setting(R.string.unstable_updates) {
                    SwitchSettingItem(
                        title = stringResource(R.string.unstable_updates),
                        description = stringResource(R.string.unstable_updates_summary),
                        checked = settings.unstableUpdate,
                        onCheckedChange = viewModel::setUnstableUpdates,
                    )
                }

                setting(R.string.incompatible_versions) {
                    SwitchSettingItem(
                        title = stringResource(R.string.incompatible_versions),
                        description = stringResource(R.string.incompatible_versions_summary),
                        checked = settings.incompatibleVersions,
                        onCheckedChange = viewModel::setIncompatibleUpdates,
                    )
                }

            }

            settingsGroup(R.string.sync_repositories) {
                setting(R.string.sync_repositories_automatically) {
                    AutoSyncSetting(
                        selectedAutoSync = settings.autoSync,
                        onAutoSyncSelected = viewModel::setAutoSync,
                    )
                }

                setting(R.string.cleanup_title) {
                    CleanUpIntervalSetting(
                        selectedInterval = settings.cleanUpInterval,
                        onIntervalSelected = viewModel::setCleanUpInterval,
                    )
                }

                if (settings.cleanUpInterval == Duration.INFINITE) {
                    setting(R.string.force_clean_up) {
                        ActionSettingItem(
                            title = stringResource(R.string.force_clean_up),
                            description = stringResource(R.string.force_clean_up_DESC),
                            onClick = { viewModel.forceCleanup(context) },
                        )
                    }
                }

                setting(R.string.download_stats) {
                    SwitchSettingItem(
                        title = stringResource(R.string.download_stats),
                        description = stringResource(R.string.download_statistics_summary),
                        checked = settings.dlStatsEnabled,
                        onCheckedChange = viewModel::setDownloadStatisticsEnabled,
                    )
                }

                setting(R.string.reproducibility_logs) {
                    SwitchSettingItem(
                        title = stringResource(R.string.reproducibility_logs),
                        description = stringResource(R.string.reproducibility_logs_summary),
                        checked = settings.rbLogsEnabled,
                        onCheckedChange = viewModel::setReproducibilityLogsEnabled,
                    )
                }
            }

            settingsGroup(R.string.install_types) {
                setting(R.string.installer) {
                    InstallerTypeSetting(
                        selectedInstaller = settings.installerType,
                        onInstallerSelected = { viewModel.setInstaller(context, it) },
                    )
                }

                if (settings.installerType == InstallerType.LEGACY) {
                    setting(R.string.legacyInstallerComponent) {
                        LegacyInstallerComponentSetting(
                            selectedComponent = settings.legacyInstallerComponent,
                            onComponentSelected = viewModel::setLegacyInstallerComponent,
                        )
                    }
                }

                if (settings.installerType != InstallerType.LEGACY) {
                    setting(R.string.delete_apk_on_install) {
                        SwitchSettingItem(
                            title = stringResource(R.string.delete_apk_on_install),
                            description = stringResource(R.string.delete_apk_on_install_summary),
                            checked = settings.deleteApkOnInstall,
                            onCheckedChange = viewModel::setDeleteApkOnInstall,
                        )
                    }
                }
            }

            settingsGroup(R.string.proxy) {
                setting(R.string.proxy_type) {
                    ProxyTypeSetting(
                        selectedProxyType = settings.proxy.type,
                        onProxyTypeSelected = viewModel::setProxyType,
                    )
                }

                if (settings.proxy.type != ProxyType.DIRECT) {
                    setting(R.string.proxy_host) {
                        TextInputSettingItem(
                            title = stringResource(R.string.proxy_host),
                            value = settings.proxy.host,
                            onValueChange = viewModel::setProxyHost,
                        )
                    }

                    setting(R.string.proxy_port) {
                        TextInputSettingItem(
                            title = stringResource(R.string.proxy_port),
                            value = settings.proxy.port.toString(),
                            onValueChange = viewModel::setProxyPort,
                        )
                    }
                }
            }

            settingsGroup(R.string.import_export) {
                setting(R.string.import_settings_title) {
                    ActionSettingItem(
                        title = stringResource(R.string.import_settings_title),
                        description = stringResource(R.string.import_settings_DESC),
                        onClick = { importSettingsLauncher.launch(arrayOf(BACKUP_MIME_TYPE)) },
                    )
                }

                setting(R.string.export_settings_title) {
                    ActionSettingItem(
                        title = stringResource(R.string.export_settings_title),
                        description = stringResource(R.string.export_settings_DESC),
                        onClick = { exportSettingsLauncher.launch(SETTINGS_BACKUP_NAME) },
                    )
                }

                setting(R.string.import_repos_title) {
                    ActionSettingItem(
                        title = stringResource(R.string.import_repos_title),
                        description = stringResource(R.string.import_repos_DESC),
                        onClick = { importReposLauncher.launch(arrayOf(BACKUP_MIME_TYPE)) },
                    )
                }

                setting(R.string.export_repos_title) {
                    ActionSettingItem(
                        title = stringResource(R.string.export_repos_title),
                        description = stringResource(R.string.export_repos_DESC),
                        onClick = { exportReposLauncher.launch(REPO_BACKUP_NAME) },
                    )
                }
            }

            settingsGroup(R.string.self_update_group) {
                setting(R.string.self_update_auto) {
                    SwitchSettingItem(
                        title = stringResource(R.string.self_update_auto),
                        description = stringResource(R.string.self_update_auto_DESC),
                        checked = settings.selfUpdateEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setSelfUpdateEnabled(enabled)
                            if (enabled) context.requestBatteryFreedom()
                        },
                    )
                }

                if (settings.selfUpdateEnabled) {
                    setting(R.string.self_update_frequency) {
                        SelfUpdateIntervalSetting(
                            selectedInterval = settings.selfUpdateInterval,
                            onIntervalSelected = viewModel::setSelfUpdateInterval,
                        )
                    }
                }

                val pending = settings.selfUpdatePendingRelease
                if (pending != null) {
                    setting(R.string.self_update_available) {
                        ActionSettingItem(
                            title = stringResource(
                                R.string.self_update_available,
                                pending.tagName.removePrefix("v"),
                            ),
                            description = stringResource(R.string.self_update_view_details),
                            onClick = onSelfUpdateClick,
                        )
                    }
                }

                setting(R.string.self_update_check_now) {
                    ActionSettingItem(
                        title = stringResource(R.string.self_update_check_now),
                        description = selfUpdateStatusDescription(
                            context = context,
                            settings = settings,
                            checking = selfUpdateChecking,
                        ),
                        onClick = viewModel::checkSelfUpdate,
                        enabled = !selfUpdateChecking,
                    )
                }
            }

            settingsGroup(R.string.credits) {
                setting(R.string.special_credits) {
                    ActionSettingItem(
                        title = stringResource(R.string.special_credits),
                        description = FOXY_DROID_TITLE,
                        onClick = { context.openLink(FOXY_DROID_URL) },
                    )
                }

                setting(R.string.application_name) {
                    val currentVersion = remember {
                        context.packageManager
                            .getPackageInfoCompat(context.packageName)!!
                            .versionName!!
                    }
                    ActionSettingItem(
                        title = stringResource(R.string.application_name),
                        description = "$currentVersion · dado",
                        onClick = { context.openLink("https://github.com/PicciHud/openstore") },
                    )
                }

                setting(DROID_IFY_TITLE) {
                    ActionSettingItem(
                        title = DROID_IFY_TITLE,
                        description = "LooKeR",
                        onClick = { context.openLink(DROID_IFY_URL) },
                    )
                }

                setting(R.string.third_party_licenses) {
                    var showLicenses by rememberSaveable { mutableStateOf(false) }
                    ActionSettingItem(
                        title = stringResource(R.string.third_party_licenses),
                        description = stringResource(R.string.third_party_licenses_summary),
                        onClick = { showLicenses = true },
                    )
                    if (showLicenses) {
                        LicensesDialog(onDismiss = { showLicenses = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageSetting(
    selectedLanguage: String,
    onLanguageSelected: (String) -> Unit,
) {
    val context = LocalContext.current
    SelectionSettingItem(
        title = stringResource(R.string.prefs_language_title),
        selectedValue = selectedLanguage,
        values = localeCodesList,
        onValueSelected = onLanguageSelected,
        valueToString = { code ->
            context.translateLocale(context.getLocaleOfCode(code))
        },
    )
}

@Composable
private fun ThemeSetting(
    selectedTheme: Theme,
    onThemeSelected: (Theme) -> Unit,
) {
    SelectionSettingItem(
        title = stringResource(R.string.theme),
        dialogTitle = stringResource(R.string.themes),
        selectedValue = selectedTheme,
        values = Theme.entries,
        onValueSelected = onThemeSelected,
        valueToString = { theme ->
            when (theme) {
                Theme.SYSTEM -> stringResource(R.string.system)
                Theme.LIGHT -> stringResource(R.string.light)
                Theme.DARK -> stringResource(R.string.dark)
            }
        },
    )
}

@Composable
private fun AutoSyncSetting(
    selectedAutoSync: AutoSync,
    onAutoSyncSelected: (AutoSync) -> Unit,
) {
    SelectionSettingItem(
        title = stringResource(R.string.sync_repositories_automatically),
        selectedValue = selectedAutoSync,
        values = AutoSync.entries,
        onValueSelected = onAutoSyncSelected,
        valueToString = { autoSync ->
            when (autoSync) {
                AutoSync.NEVER -> stringResource(R.string.never)
                AutoSync.WIFI_ONLY -> stringResource(R.string.only_on_wifi)
                AutoSync.WIFI_PLUGGED_IN -> stringResource(R.string.only_on_wifi_with_charging)
                AutoSync.ALWAYS -> stringResource(R.string.always)
            }
        },
    )
}

@Composable
private fun CleanUpIntervalSetting(
    selectedInterval: Duration,
    onIntervalSelected: (Duration) -> Unit,
) {
    SelectionSettingItem(
        title = stringResource(R.string.cleanup_title),
        selectedValue = selectedInterval,
        values = cleanUpIntervals,
        onValueSelected = onIntervalSelected,
        valueToString = { duration -> duration.toDisplayString() },
    )
}

@Composable
private fun InstallerTypeSetting(
    selectedInstaller: InstallerType,
    onInstallerSelected: (InstallerType) -> Unit,
) {
    SelectionSettingItem(
        title = stringResource(R.string.installer),
        selectedValue = selectedInstaller,
        values = InstallerType.entries.filter { it != InstallerType.LEGACY },
        onValueSelected = onInstallerSelected,
        valueToString = { installer ->
            when (installer) {
                InstallerType.LEGACY -> stringResource(R.string.legacy_installer)
                InstallerType.SESSION -> stringResource(R.string.session_installer)
                InstallerType.SHIZUKU -> stringResource(R.string.shizuku_installer)
                InstallerType.ROOT -> stringResource(R.string.root_installer)
            }
        },
    )
}

@Composable
private fun LegacyInstallerComponentSetting(
    selectedComponent: LegacyInstallerComponent?,
    onComponentSelected: (LegacyInstallerComponent?) -> Unit,
) {
    val context = LocalContext.current
    val installerOptions = remember { context.getInstallerOptions() }

    SelectionSettingItem(
        title = stringResource(R.string.legacyInstallerComponent),
        selectedValue = selectedComponent ?: LegacyInstallerComponent.Unspecified,
        values = installerOptions,
        onValueSelected = onComponentSelected,
        valueToString = { component ->
            when (component) {
                is LegacyInstallerComponent.Component -> {
                    val appLabel = runCatching {
                        val info = context.packageManager.getApplicationInfo(component.clazz, 0)
                        context.packageManager.getApplicationLabel(info).toString()
                    }.getOrElse { component.clazz }
                    "$appLabel (${component.activity})"
                }

                LegacyInstallerComponent.Unspecified -> stringResource(R.string.unspecified)
                LegacyInstallerComponent.AlwaysChoose -> stringResource(R.string.always_choose)
            }
        },
    )
}

@Composable
private fun ProxyTypeSetting(
    selectedProxyType: ProxyType,
    onProxyTypeSelected: (ProxyType) -> Unit,
) {
    SelectionSettingItem(
        title = stringResource(R.string.proxy_type),
        selectedValue = selectedProxyType,
        values = ProxyType.entries,
        onValueSelected = onProxyTypeSelected,
        valueToString = { proxyType ->
            when (proxyType) {
                ProxyType.DIRECT -> stringResource(R.string.no_proxy)
                ProxyType.HTTP -> stringResource(R.string.http_proxy)
                ProxyType.SOCKS -> stringResource(R.string.socks_proxy)
            }
        },
    )
}

@Composable
private fun SelfUpdateIntervalSetting(
    selectedInterval: SelfUpdateInterval,
    onIntervalSelected: (SelfUpdateInterval) -> Unit,
) {
    SelectionSettingItem(
        title = stringResource(R.string.self_update_frequency),
        selectedValue = selectedInterval,
        values = SelfUpdateInterval.entries,
        onValueSelected = onIntervalSelected,
        valueToString = { interval ->
            when (interval) {
                SelfUpdateInterval.EVERY_12_HOURS ->
                    stringResource(R.string.self_update_interval_12_hours)
                SelfUpdateInterval.DAILY -> stringResource(R.string.self_update_interval_daily)
                SelfUpdateInterval.WEEKLY -> stringResource(R.string.self_update_interval_weekly)
            }
        },
    )
}

/** The status line under "Check now": progress or the last check time. A pending update has
 * its own row above. */
@Composable
private fun selfUpdateStatusDescription(
    context: Context,
    settings: Settings,
    checking: Boolean,
): String {
    if (checking) return stringResource(R.string.self_update_checking)
    val lastCheck = settings.lastSelfUpdateCheck
        ?: return stringResource(R.string.self_update_never_checked)
    return stringResource(
        R.string.self_update_last_check,
        RepositoryStateFormatter.formatTimestamp(
            context,
            lastCheck.toEpochMilliseconds(),
            stringResource(R.string.never),
        ),
    )
}

@Composable
private fun Duration.toDisplayString(): String {
    if (this == Duration.INFINITE) return stringResource(R.string.never)
    val hours = inWholeHours.toInt()
    return if (hours >= 24) {
        val days = inWholeDays.toInt()
        pluralStringResource(R.plurals.days, days, days)
    } else {
        pluralStringResource(R.plurals.hours, hours, hours)
    }
}

@Suppress("DEPRECATION")
private fun Context.getInstallerOptions(): List<LegacyInstallerComponent> {
    val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
        setDataAndType("content://".toUri(), "application/vnd.android.package-archive")
    }
    val activities = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return listOf(
        LegacyInstallerComponent.Unspecified,
        LegacyInstallerComponent.AlwaysChoose,
    ) + activities.map {
        LegacyInstallerComponent.Component(
            clazz = it.activityInfo.packageName,
            activity = it.activityInfo.name,
        )
    }
}

@Suppress("DEPRECATION")
private fun Context.getLocaleOfCode(localeCode: String): Locale? = when {
    localeCode.isEmpty() -> if (SdkCheck.isNougat) {
        resources.configuration.locales[0]
    } else {
        resources.configuration.locale
    }

    localeCode.contains("-r") -> Locale(localeCode.substring(0, 2), localeCode.substring(4))
    localeCode.contains("_") -> Locale(localeCode.substring(0, 2), localeCode.substring(3))
    localeCode == "system" -> null
    else -> Locale(localeCode)
}

private fun Context.translateLocale(locale: Locale?): String {
    val country = locale?.getDisplayCountry(locale)
    val language = locale?.getDisplayLanguage(locale)
    return if (locale != null) {
        val capitalizedLanguage = language?.replaceFirstChar { it.uppercase(Locale.getDefault()) }
        val countrySuffix = if (country?.isNotEmpty() == true && country.compareTo(
                language.toString(),
                ignoreCase = true,
            ) != 0
        ) {
            "($country)"
        } else {
            ""
        }
        "$capitalizedLanguage$countrySuffix"
    } else {
        getString(R.string.system)
    }
}
