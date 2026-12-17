package com.nathanb.lock.ui.screens.onboarding

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathanb.lock.R
import com.nathanb.lock.data.model.SetupStatus
import com.nathanb.lock.data.model.blockRule
import com.nathanb.lock.nfc.NdefWriteResult
import com.nathanb.lock.ui.theme.LightLockColors
import com.nathanb.lock.ui.theme.LockTheme
import com.nathanb.lock.ui.viewmodel.LockViewModel
import com.nathanb.lock.util.PermissionHelper
import kotlinx.coroutines.launch

private const val PAGE_WELCOME = 0
private const val PAGE_SCAN = 1
private const val PAGE_MOMENT = 2
private const val PAGE_STEPS = 3
private const val PAGE_PERMISSIONS = 4
private const val PAGE_APPS = 5
private const val PAGE_NFC = 6
private const val PAGE_DONE = 7
private const val PAGE_COUNT = 8

@Composable
fun OnboardingScreen(
    viewModel: LockViewModel,
    onOnboardingComplete: () -> Unit,
) {
    val colors = LockTheme.colors
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()

    val pendingUid by viewModel.pendingPairingUid.collectAsStateWithLifecycle()
    val pairingWriteResult by viewModel.pairingWriteResult.collectAsStateWithLifecycle()
    val pairingWriteExhaustedUid by viewModel.pairingWriteExhaustedUid.collectAsStateWithLifecycle()
    val nfcTags by viewModel.nfcTags.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()
    var hasCompleted by remember { mutableStateOf(false) }
    var nfcPairingSuccess by remember { mutableStateOf(false) }
    // Held here, not in the page: the pager drops pages that are two steps away.
    val selectedApps = remember { mutableStateMapOf<String, Boolean>() }
    var savedApps by remember { mutableStateOf<List<String>?>(null) }

    val setupStatus = SetupStatus(
        permissionsOk = PermissionHelper.isAccessibilityServiceEnabled(context)
            && PermissionHelper.canDrawOverlays(context),
        hasApps = profiles.firstOrNull()?.blockRule?.isEmpty == false,
        hasNfcTag = nfcTags.isNotEmpty(),
    )

    LaunchedEffect(pendingUid) {
        if (pendingUid != null && pagerState.currentPage == PAGE_NFC) {
            viewModel.confirmPairingWithName(pendingUid!!, context.getString(R.string.nfc_tags_default_name))
            // Trigger success animation — completion happens in onSuccessAnimationEnd
            nfcPairingSuccess = true
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == PAGE_NFC) {
            viewModel.enableNfcPairing()
        } else {
            viewModel.nfcManager.disablePairingMode()
        }
    }

    // Saved once the app page is behind. An empty choice still creates the default profile: later flows (home checklist app picker, NFC
    // fallback) need a real profile id.
    LaunchedEffect(pagerState.settledPage) {
        val apps = selectedApps.filter { it.value }.keys.toList()
        if (pagerState.settledPage > PAGE_APPS && apps != savedApps) {
            savedApps = apps
            viewModel.createDefaultProfile(apps)
        }
    }

    BackHandler(enabled = pagerState.currentPage >= PAGE_SCAN) {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        }
    }

    fun goNext() {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
    }

    fun complete() {
        if (hasCompleted) return
        hasCompleted = true
        viewModel.completeSetup()
        onOnboardingComplete()
    }

    // NFC scan on completion page → lock activates → go to home
    LaunchedEffect(lockState.isLocked, pagerState.currentPage) {
        if (lockState.isLocked && pagerState.currentPage == PAGE_DONE) {
            complete()
        }
    }

    // The illustrated pages are light in both themes: dots and status bar icons follow.
    val onIllustratedPage = pagerState.currentPage in PAGE_SCAN..PAGE_STEPS
    val dotColors = if (onIllustratedPage) LightLockColors else colors
    DarkStatusBarIcons(enabled = onIllustratedPage)

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            // Swiping is for the presentation; from the permissions on, each step is a choice
            // made with its buttons. settledPage, not currentPage: the latter changes halfway
            // through the swipe and would cut it there.
            userScrollEnabled = pagerState.settledPage < PAGE_PERMISSIONS,
            beyondViewportPageCount = 1,
        ) { page ->
            when (page) {
                PAGE_WELCOME -> WelcomePage(onNext = ::goNext)
                PAGE_SCAN -> ScanStepPage(onNext = ::goNext)
                PAGE_MOMENT -> MomentStepPage(onNext = ::goNext)
                PAGE_STEPS -> StepsStepPage(onNext = ::goNext)
                PAGE_PERMISSIONS -> PermissionsPage(onNext = ::goNext)
                PAGE_APPS -> AppPickerPage(
                    viewModel = viewModel,
                    selectedApps = selectedApps,
                    onNext = ::goNext,
                    onSkip = {
                        selectedApps.clear()
                        goNext()
                    },
                )
                PAGE_NFC -> NfcPairingPage(
                    isSuccess = nfcPairingSuccess,
                    // Write interrupted: the page keeps waiting, recontacting the tag retries.
                    writeInterrupted = pairingWriteResult == NdefWriteResult.TRANSIENT_FAILURE,
                    writeExhausted = pairingWriteExhaustedUid != null,
                    onPairAnyway = { viewModel.pairAnywayWithoutWrite() },
                    onSkip = ::goNext,
                    // The user may have left meanwhile, and the page next door replays it.
                    onSuccessAnimationEnd = { if (pagerState.currentPage == PAGE_NFC) goNext() },
                )
                PAGE_DONE -> CompletionPage(
                    isVisible = pagerState.currentPage == PAGE_DONE,
                    setupStatus = setupStatus,
                    onComplete = ::complete,
                )
            }
        }

        // Hide dots on completion page
        if (pagerState.currentPage < PAGE_DONE) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(PAGE_COUNT - 1) { index ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (index == pagerState.currentPage) dotColors.primary
                                else if (pagerState.currentPage == PAGE_WELCOME) Color.White.copy(alpha = 0.4f)
                                else dotColors.onSurfaceVariant.copy(alpha = 0.2f),
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

/** Forces dark status bar icons while [enabled], then puts back what was there. */
@Composable
private fun DarkStatusBarIcons(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val window = (view.context as? Activity)?.window
        if (!enabled || window == null) return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(window, view)
        val previous = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = true
        onDispose { controller.isAppearanceLightStatusBars = previous }
    }
}
