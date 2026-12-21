package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.GoogleAuthHelper
import com.example.auth.authStateFlow
import com.example.audio.MetronomeEngine
import com.example.audio.PitchDetector
import com.example.billing.PlayBillingManager
import com.example.data.AcademyRepository
import com.example.data.CloudSyncRepository
import com.example.data.CommunityRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import com.example.model.CourseLevel
import com.example.model.PaymentMethod
import com.example.model.SubscriptionTier
import com.example.model.activeRankDays
import com.example.ui.achievements.AchievementsScreen
import com.example.ui.certificates.CertificatesScreen
import com.example.ui.community.ChallengesScreen
import com.example.ui.community.DirectMessagesModal
import com.example.ui.community.FeedScreen
import com.example.ui.community.GroupsScreen
import com.example.ui.community.LearnHubScreen
import com.example.ui.community.ConcertsReelsContent
import com.example.ui.community.PlayConcertsModal
import com.example.ui.community.LoginScreen
import com.example.ui.community.NotificationsModal
import com.example.ui.community.OnboardingScreen
import com.example.ui.community.ProfileScreen
import com.example.ui.community.SubscriptionModal
import com.example.ui.community.UserProfileModal
import com.example.ui.community.membershipRankFor
import com.example.ui.instrument.InstrumentDetailScreen
import com.example.ui.instrument.InstrumentsScreen
import com.example.ui.learning.MyLearningScreen
import com.example.ui.lesson.LessonScreen
import com.example.ui.practice.PracticeStudioScreen
import com.example.ui.practice.StudioTab
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.MusicAcademyTheme
import com.example.ui.theme.MvBorderGlow
import com.example.ui.theme.MvGradMain
import com.example.ui.theme.MvGradPink
import com.example.ui.theme.MvPink
import com.example.ui.theme.MvPurpleLight
import com.example.ui.theme.MvPurplePale
import com.example.ui.theme.MvTextMain
import com.example.ui.theme.MvTextMuted
import com.example.ui.theme.MvTextSoft
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.woodBackground
import com.example.ui.web.SingleFileWebViewScreen
import kotlinx.coroutines.launch

sealed interface Screen {
    // Learning Academy mode (Default)
    data object Learn : Screen
    data object MyLearning : Screen
    data object Practice : Screen
    data object Achievements : Screen
    data object Certificates : Screen
    data object Instruments : Screen
    data object Settings : Screen
    data object SingleFileHtml : Screen
    data class InstrumentDetail(val slug: String, val level: CourseLevel = CourseLevel.BASIC) : Screen
    data class LessonView(val slug: String, val level: CourseLevel, val lessonSlug: String) : Screen

    // Standalone Concerts Social App mode
    data object Feed : Screen
    data object Reels : Screen
    data object LiveConcerts : Screen
    data object Groups : Screen
    data object Challenges : Screen
    data object Profile : Screen
}

enum class AppMode { LEARNING, CONCERTS }

enum class LearnNavTab(val label: String, val icon: ImageVector, val screen: Screen) {
    LEARN("Learn", Icons.Default.School, Screen.Learn),
    COURSES("Courses", Icons.AutoMirrored.Filled.MenuBook, Screen.MyLearning),
    STUDIO("Studio", Icons.Default.Piano, Screen.Practice),
    BADGES("Badges", Icons.Default.EmojiEvents, Screen.Achievements)
}

enum class ConcertsNavTab(val label: String, val icon: ImageVector, val screen: Screen) {
    FEED("Feed", Icons.Default.Home, Screen.Feed),
    REELS("Reels", Icons.Default.PlayCircle, Screen.Reels),
    LIVE("Live", Icons.Default.LiveTv, Screen.LiveConcerts),
    GROUPS("Groups", Icons.Default.Groups, Screen.Groups),
    PROFILE("Profile", Icons.Default.Person, Screen.Profile)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val academyRepo = remember { AcademyRepository(context) }
            val communityRepo = remember { CommunityRepository(context) }
            val cloudSyncRepo = remember(context) { CloudSyncRepository(context) }
            val academyState by academyRepo.state.collectAsStateWithLifecycle()
            val communityState by communityRepo.state.collectAsStateWithLifecycle()
            val firebaseUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            // Silent auto sign-in via Credential Manager (GetGoogleIdOption)
            LaunchedEffect(Unit) {
                if (communityState.currentUser == null) {
                    val restored = GoogleAuthHelper.attemptAutoSignIn(context)
                    if (restored != null) {
                        val signedIn = communityRepo.signInWithGoogleUser(
                            uid = restored.uid,
                            displayName = restored.displayName.orEmpty().ifBlank { "Musician" },
                            email = restored.email.orEmpty()
                        )
                        academyRepo.setUserName(signedIn.name)
                    }
                }
            }

            MusicAcademyTheme(darkTheme = academyState.isDarkMode) {
                val user = communityState.currentUser
                when {
                    user == null -> {
                        LoginScreen(
                            onGoogleSignedIn = { uid, displayName, email ->
                                val signedIn = communityRepo.signInWithGoogleUser(uid, displayName, email)
                                academyRepo.setUserName(signedIn.name)
                            },
                            onContinueOffline = { name ->
                                val signedIn = communityRepo.signIn(name, "guest")
                                academyRepo.setUserName(signedIn.name)
                            }
                        )
                    }
                    !user.onboarded -> {
                        OnboardingScreen(
                            onComplete = { instruments, skillLevel, goal ->
                                communityRepo.completeOnboarding(instruments, skillLevel, goal)
                            }
                        )
                    }
                    else -> {
                        androidx.compose.runtime.key(firebaseUser?.uid ?: "offline") {
                            MainAppShell(
                                academyRepo = academyRepo,
                                communityRepo = communityRepo,
                                cloudSyncRepo = cloudSyncRepo,
                                isGoogleSignedIn = firebaseUser != null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppShell(
    academyRepo: AcademyRepository,
    communityRepo: CommunityRepository,
    cloudSyncRepo: CloudSyncRepository,
    isGoogleSignedIn: Boolean
) {
    val academyState by academyRepo.state.collectAsStateWithLifecycle()
    val communityState by communityRepo.state.collectAsStateWithLifecycle()
    // Launch directly into the Learning Academy section by default!
    var appMode by remember { mutableStateOf(AppMode.LEARNING) }
    val navStack = remember { mutableStateListOf<Screen>(Screen.Learn) }
    val currentScreen = navStack.lastOrNull() ?: if (appMode == AppMode.LEARNING) Screen.Learn else Screen.Feed
    var selectedStudioTab by remember { mutableStateOf(StudioTab.PIANO) }

    var showSubscriptionModal by remember { mutableStateOf(false) }
    var showNotificationsModal by remember { mutableStateOf(false) }
    var showMessagesModal by remember { mutableStateOf(false) }
    var showLiveRoomsModal by remember { mutableStateOf(false) }
    var liveRoomInitialId by remember { mutableStateOf<String?>(null) }
    var dmTargetUserId by remember { mutableStateOf<String?>(null) }
    var viewedProfileUserId by remember { mutableStateOf<String?>(null) }

    val metronomeEngine = remember { MetronomeEngine() }
    val context = LocalContext.current
    val pitchDetector = remember { PitchDetector(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Real Google Play Billing manager for Verified & Pro subscriptions
    val billingManager = remember(context) {
        PlayBillingManager(
            context = context,
            onPurchaseVerified = { tier, _, orderId, isRestore ->
                val prevSeason = communityRepo.state.value.currentUser?.subscriptionSeasonCount ?: 0
                communityRepo.activateSubscription(
                    tier = tier,
                    method = PaymentMethod.GOOGLE_PLAY,
                    grantXp = !isRestore,
                    orderId = orderId
                )
                val newSeason = communityRepo.state.value.currentUser?.subscriptionSeasonCount ?: 1
                val newDays = communityRepo.state.value.currentUser?.activeRankDays() ?: 1
                val rank = membershipRankFor(newDays)
                if (!isRestore) {
                    showSubscriptionModal = false
                    showMessage("✓ ${tier.displayName} active · ${rank.emoji} ${rank.title} Rank (Day $newDays)! +100 XP")
                } else if (newSeason > prevSeason) {
                    showMessage("${rank.emoji} ${rank.title} Rank · Day $newDays ($newDays Pts)! (+100 XP)")
                }
            },
            onNoActivePlaySubscription = {
                if (communityRepo.lastSubscriptionMethodId() == PaymentMethod.GOOGLE_PLAY.id &&
                    communityRepo.isCurrentUserVerified()
                ) {
                    communityRepo.cancelSubscription()
                    showMessage("Your Google Play subscription is no longer active.")
                }
            },
            onStatusToast = { msg -> showMessage(msg) }
        )
    }

    DisposableEffect(billingManager) {
        billingManager.startConnection()
        onDispose { billingManager.release() }
    }

    // Expiry cleanup & Daily practice check (+10 XP on new day)
    LaunchedEffect(Unit) {
        if (communityRepo.purgeExpiredSubscriptionIfNeeded()) {
            showMessage("⏳ Rank & daily points reset to 0 — renew monthly to rebuild!")
        }
        if (communityRepo.checkDailyStreak()) {
            showMessage("🔥 Daily streak updated! +10 XP")
        }
    }

    // Level-up toast listener
    LaunchedEffect(communityState.levelUpBanner) {
        communityState.levelUpBanner?.let { msg ->
            showMessage(msg)
            communityRepo.clearLevelUpBanner()
        }
    }

    // Keep Community display name synced when edited in Settings
    LaunchedEffect(academyState.userName) {
        if (academyState.userName.isNotBlank() && academyState.userName != "Guest") {
            communityRepo.syncUserName(academyState.userName)
        }
    }

    // Cloud Firestore profile sync (strictly gated behind real Google Sign-In)
    val meForSync = communityState.currentUser
    LaunchedEffect(
        isGoogleSignedIn,
        meForSync?.name,
        meForSync?.xp,
        meForSync?.level,
        meForSync?.tier,
        meForSync?.bio,
        meForSync?.bestRankDays,
        communityState.totalChallengesCompleted
    ) {
        if (isGoogleSignedIn && meForSync != null) {
            cloudSyncRepo.upsertUserProfile(
                user = meForSync,
                totalChallengesCompleted = communityState.totalChallengesCompleted
            )
        }
    }

    // Cloud blockedUsers listener
    LaunchedEffect(isGoogleSignedIn) {
        if (isGoogleSignedIn) {
            cloudSyncRepo.observeBlockedUsers().collect { list ->
                communityRepo.applyCloudBlockedUsers(list.associate { it.blockedUserId to it.displayName })
            }
        }
    }

    val handleReportContent: (String, String, String, String) -> Unit = { targetType, targetId, reason, details ->
        if (!isGoogleSignedIn) {
            showMessage("Sign in with Google to send reports to moderation.")
        } else {
            scope.launch {
                val res = cloudSyncRepo.submitReport(targetType, targetId, reason, details)
                if (res.isSuccess) {
                    showMessage("Report submitted. Thank you for keeping MusicVerse safe.")
                } else {
                    showMessage("Couldn't submit report right now. Please try again.")
                }
            }
        }
    }

    val handleBlockUser: (String, String) -> Unit = { userId, displayName ->
        communityRepo.blockUser(userId, displayName)
        if (isGoogleSignedIn) {
            scope.launch {
                cloudSyncRepo.blockUser(userId, displayName)
            }
        }
    }

    val handleUnblockUser: (String) -> Unit = { userId ->
        communityRepo.unblockUser(userId)
        if (isGoogleSignedIn) {
            scope.launch {
                cloudSyncRepo.unblockUser(userId)
            }
        }
    }

    // Academy toast and milestone banner listener
    LaunchedEffect(academyState.toastMessage) {
        academyState.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            academyRepo.clearToast()
        }
    }

    // Clean up audio tools on dispose
    DisposableEffect(Unit) {
        onDispose {
            metronomeEngine.stop()
            pitchDetector.stop()
        }
    }

    fun openConcertsSocialApp(startScreen: Screen = Screen.Feed) {
        appMode = AppMode.CONCERTS
        navStack.clear()
        navStack.add(startScreen)
    }

    fun returnToLearningApp() {
        appMode = AppMode.LEARNING
        navStack.clear()
        navStack.add(Screen.Learn)
    }

    // Back handling: pop nested screens first, or exit Concerts Social App back to Learning!
    BackHandler(enabled = navStack.size > 1 || appMode == AppMode.CONCERTS) {
        if (navStack.size > 1) {
            navStack.removeAt(navStack.lastIndex)
        } else if (appMode == AppMode.CONCERTS) {
            returnToLearningApp()
        }
    }

    fun navigateTo(screen: Screen) {
        navStack.add(screen)
    }

    fun navigateBack() {
        if (navStack.size > 1) {
            navStack.removeAt(navStack.lastIndex)
        } else if (appMode == AppMode.CONCERTS) {
            returnToLearningApp()
        }
    }

    fun switchTab(tabScreen: Screen) {
        navStack.clear()
        navStack.add(tabScreen)
    }

    fun openUserProfile(userId: String) {
        if (userId == "me" || userId == communityState.currentUser?.id) {
            appMode = AppMode.CONCERTS
            switchTab(Screen.Profile)
        } else {
            viewedProfileUserId = userId
        }
    }

    val isLearnTopLevel = appMode == AppMode.LEARNING && currentScreen in listOf(
        Screen.Learn,
        Screen.MyLearning,
        Screen.Practice,
        Screen.Achievements
    )

    val isConcertsTopLevel = appMode == AppMode.CONCERTS && currentScreen in listOf(
        Screen.Feed,
        Screen.Reels,
        Screen.LiveConcerts,
        Screen.Groups,
        Screen.Profile
    )

    val showBottomBar = isLearnTopLevel || isConcertsTopLevel

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .woodBackground(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            if (showBottomBar) {
                val barBorderColor = if (appMode == AppMode.CONCERTS) MvPink.copy(alpha = 0.55f) else MvBorderGlow
                val activeBrush = if (appMode == AppMode.CONCERTS) Brush.verticalGradient(MvGradPink) else Brush.verticalGradient(MvGradMain)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (appMode == AppMode.CONCERTS) Color(0xF5140C1E) else Color(0xF00D1224))
                            .border(1.2.dp, barBorderColor, RoundedCornerShape(22.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (appMode == AppMode.LEARNING) {
                            LearnNavTab.entries.forEach { tab ->
                                val isSelected = currentScreen == tab.screen
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) activeBrush
                                            else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                        )
                                        .clickable {
                                            if (!isSelected) switchTab(tab.screen)
                                        }
                                        .testTag("learn_nav_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = if (isSelected) Color.White else MvPurplePale.copy(alpha = 0.72f),
                                            modifier = Modifier.size(if (isSelected) 24.dp else 22.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = tab.label,
                                            fontFamily = PlusJakartaSans,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSelected) Color.White else MvTextSoft,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        } else {
                            ConcertsNavTab.entries.forEach { tab ->
                                val isSelected = currentScreen == tab.screen
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) activeBrush
                                            else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                        )
                                        .clickable {
                                            if (!isSelected) switchTab(tab.screen)
                                        }
                                        .testTag("concerts_nav_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = if (isSelected) Color.White else MvPurplePale.copy(alpha = 0.72f),
                                            modifier = Modifier.size(if (isSelected) 24.dp else 22.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = tab.label,
                                            fontFamily = PlusJakartaSans,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSelected) Color.White else MvTextSoft,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            when (val screen = currentScreen) {
                is Screen.Feed -> {
                    FeedScreen(
                        communityRepo = communityRepo,
                        onOpenSubscription = { showSubscriptionModal = true },
                        onOpenNotifications = { showNotificationsModal = true },
                        onOpenMessages = {
                            dmTargetUserId = null
                            showMessagesModal = true
                        },
                        onOpenLiveRooms = { roomId ->
                            if (roomId == null) {
                                switchTab(Screen.Reels)
                            } else {
                                liveRoomInitialId = roomId
                                showLiveRoomsModal = true
                            }
                        },
                        onViewUserProfile = { openUserProfile(it) },
                        onShowMessage = { showMessage(it) },
                        onBackToLearn = { returnToLearningApp() },
                        onOpenChallenges = { navigateTo(Screen.Challenges) },
                        onReportContent = handleReportContent,
                        onBlockUser = handleBlockUser
                    )
                }
                is Screen.Reels -> {
                    ConcertsReelsContent(
                        communityRepo = communityRepo,
                        initialTab = 0,
                        isEmbeddedTab = true,
                        onBack = { returnToLearningApp() },
                        onOpenSubscription = { showSubscriptionModal = true },
                        onShowMessage = { showMessage(it) },
                        onReportContent = handleReportContent,
                        onBlockUser = handleBlockUser
                    )
                }
                is Screen.LiveConcerts -> {
                    ConcertsReelsContent(
                        communityRepo = communityRepo,
                        initialTab = 1,
                        isEmbeddedTab = true,
                        onBack = { returnToLearningApp() },
                        onOpenSubscription = { showSubscriptionModal = true },
                        onShowMessage = { showMessage(it) },
                        onReportContent = handleReportContent,
                        onBlockUser = handleBlockUser
                    )
                }
                is Screen.Groups -> {
                    GroupsScreen(
                        communityRepo = communityRepo,
                        onOpenSubscription = { showSubscriptionModal = true },
                        onShowMessage = { showMessage(it) }
                    )
                }
                is Screen.Challenges -> {
                    ChallengesScreen(
                        communityRepo = communityRepo,
                        onOpenSubscription = { showSubscriptionModal = true },
                        onViewUserProfile = { openUserProfile(it) },
                        onShowMessage = { showMessage(it) }
                    )
                }
                is Screen.Learn -> {
                    LearnHubScreen(
                        academyRepo = academyRepo,
                        onSelectInstrument = { slug -> navigateTo(Screen.InstrumentDetail(slug)) },
                        onOpenLesson = { slug, level, lSlug ->
                            navigateTo(Screen.LessonView(slug, level, lSlug))
                        },
                        onOpenPracticeTab = { tab ->
                            selectedStudioTab = tab
                            navigateTo(Screen.Practice)
                        },
                        onNavigateToMyLearning = { switchTab(Screen.MyLearning) },
                        onNavigateToAchievements = { switchTab(Screen.Achievements) },
                        onNavigateToCertificates = { navigateTo(Screen.Certificates) },
                        onOpenConcertsApp = { openConcertsSocialApp(Screen.Feed) },
                        onOpenSettings = { navigateTo(Screen.Settings) }
                    )
                }
                is Screen.Practice -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xE60A0D1A))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (navStack.size > 1) {
                                IconButton(
                                    onClick = { navigateBack() },
                                    modifier = Modifier.testTag("practice_back_btn")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MvPurpleLight
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            } else {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            com.example.ui.community.GlowingMusicIcon(
                                emoji = selectedStudioTab.emoji,
                                colorKey = selectedStudioTab.name,
                                size = 38.dp,
                                emojiSize = 21.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Practice Studio",
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MvTextMain,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${selectedStudioTab.label} Mode",
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 11.sp,
                                    color = MvPurplePale,
                                    maxLines = 1
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isMetro = selectedStudioTab == StudioTab.METRONOME
                                val isTuner = selectedStudioTab == StudioTab.TUNER
                                Box(
                                    modifier = Modifier
                                        .clickable { selectedStudioTab = StudioTab.METRONOME }
                                        .padding(vertical = 6.dp)
                                        .testTag("studio_header_metro_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isMetro) Color(0xFFF59E0B) else Color(0x33F59E0B)
                                            )
                                            .border(
                                                1.dp,
                                                Color(0xFFFBBF24).copy(alpha = if (isMetro) 1f else 0.55f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("⏱️", fontSize = 13.sp)
                                        Text(
                                            text = "Metro",
                                            fontFamily = PlusJakartaSans,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isMetro) Color(0xFF1E1B4B) else Color(0xFFFDE68A),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clickable { selectedStudioTab = StudioTab.TUNER }
                                        .padding(vertical = 6.dp)
                                        .testTag("studio_header_tuner_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isTuner) Color(0xFF06B6D4) else Color(0x3306B6D4)
                                            )
                                            .border(
                                                1.dp,
                                                Color(0xFF67E8F9).copy(alpha = if (isTuner) 1f else 0.55f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("🎯", fontSize = 13.sp)
                                        Text(
                                            text = "Tuner",
                                            fontFamily = PlusJakartaSans,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isTuner) Color(0xFF0A0D1A) else Color(0xFF67E8F9),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(Brush.horizontalGradient(MvGradMain))
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            PracticeStudioScreen(
                                repository = academyRepo,
                                metronomeEngine = metronomeEngine,
                                pitchDetector = pitchDetector,
                                initialTab = selectedStudioTab,
                                onTabSelected = { selectedStudioTab = it }
                            )
                        }
                    }
                }
                is Screen.Profile -> {
                    ProfileScreen(
                        communityRepo = communityRepo,
                        academyRepo = academyRepo,
                        onOpenSubscription = { showSubscriptionModal = true },
                        onOpenLiveRooms = {
                            liveRoomInitialId = null
                            showLiveRoomsModal = true
                        },
                        onViewUserProfile = { openUserProfile(it) },
                        onNavigateToAchievements = { navigateTo(Screen.Achievements) },
                        onNavigateToCertificates = { navigateTo(Screen.Certificates) },
                        onNavigateToSettings = { navigateTo(Screen.Settings) },
                        onSignOut = {
                            metronomeEngine.stop()
                            pitchDetector.stop()
                            scope.launch {
                                GoogleAuthHelper.signOut(context)
                                communityRepo.signOut()
                            }
                        },
                        onShowMessage = { showMessage(it) }
                    )
                }
                is Screen.Instruments -> {
                    InstrumentsScreen(
                        repository = academyRepo,
                        onSelectInstrument = { slug -> navigateTo(Screen.InstrumentDetail(slug)) }
                    )
                }
                is Screen.MyLearning -> {
                    MyLearningScreen(
                        repository = academyRepo,
                        onNavigateToInstrument = { slug -> navigateTo(Screen.InstrumentDetail(slug)) },
                        onNavigateToBrowse = { switchTab(Screen.Learn) },
                        onNavigateToCertificates = { navigateTo(Screen.Certificates) }
                    )
                }
                is Screen.Settings -> {
                    SettingsScreen(
                        repository = academyRepo,
                        onNavigateToAchievements = { navigateTo(Screen.Achievements) },
                        onNavigateToCertificates = { navigateTo(Screen.Certificates) },
                        onOpenSingleFileHtml = { navigateTo(Screen.SingleFileHtml) },
                        onNavigateBack = { navigateBack() },
                        accountEmail = Firebase.auth.currentUser?.email ?: communityState.currentUser?.email,
                        isGoogleSignedIn = isGoogleSignedIn,
                        blockedUsers = communityState.blockedUsers,
                        onUnblockUser = { uid ->
                            handleUnblockUser(uid)
                            showMessage("User unblocked")
                        },
                        onDeleteAccount = {
                            metronomeEngine.stop()
                            pitchDetector.stop()
                            scope.launch {
                                if (isGoogleSignedIn) {
                                    cloudSyncRepo.deleteUserCloudData()
                                    val fbUser = Firebase.auth.currentUser
                                    if (fbUser != null) {
                                        val deleteAuthRes = runCatching { fbUser.delete().await() }
                                        if (deleteAuthRes.isFailure) {
                                            showMessage("Cloud data removed. Please sign in again to finish deleting Google login.")
                                        }
                                    }
                                    GoogleAuthHelper.signOut(context)
                                }
                                academyRepo.resetAllProgress()
                                communityRepo.clearAllLocalData()
                            }
                        }
                    )
                }
                is Screen.SingleFileHtml -> {
                    SingleFileWebViewScreen(
                        onNavigateBack = { navigateBack() }
                    )
                }
                is Screen.InstrumentDetail -> {
                    InstrumentDetailScreen(
                        instrumentSlug = screen.slug,
                        initialLevel = screen.level,
                        repository = academyRepo,
                        onNavigateBack = { navigateBack() },
                        onOpenLesson = { lSlug, lvl ->
                            navigateTo(Screen.LessonView(screen.slug, lvl, lSlug))
                        },
                        onOpenPracticeTab = { tab ->
                            selectedStudioTab = tab
                            navigateTo(Screen.Practice)
                        }
                    )
                }
                is Screen.LessonView -> {
                    LessonScreen(
                        instrumentSlug = screen.slug,
                        level = screen.level,
                        lessonSlug = screen.lessonSlug,
                        repository = academyRepo,
                        onNavigateBack = { navigateBack() },
                        onNavigateToLesson = { nextSlug ->
                            navStack.removeAt(navStack.lastIndex)
                            navStack.add(Screen.LessonView(screen.slug, screen.level, nextSlug))
                        }
                    )
                }
                is Screen.Achievements -> {
                    AchievementsScreen(
                        repository = academyRepo,
                        onNavigateBack = {
                            if (navStack.size > 1) navigateBack() else switchTab(Screen.Learn)
                        }
                    )
                }
                is Screen.Certificates -> {
                    CertificatesScreen(
                        repository = academyRepo,
                        onNavigateBack = { navigateBack() },
                        onNavigateToCourses = {
                            appMode = AppMode.LEARNING
                            switchTab(Screen.Learn)
                        }
                    )
                }
            }
        }
    }

    if (showSubscriptionModal) {
        val me = communityState.currentUser
        SubscriptionModal(
            billingManager = billingManager,
            userName = me?.name ?: academyState.userName.ifBlank { "Artist" },
            userAvatarColorHex = me?.avatarColorHex ?: 0xFF7C3AED,
            currentTier = me?.tier ?: SubscriptionTier.FREE,
            isCurrentlyVerified = communityRepo.isCurrentUserVerified(),
            currentRankDays = me?.activeRankDays() ?: 0,
            bestRankDays = me?.bestRankDays ?: 0,
            onDismiss = { showSubscriptionModal = false }
        )
    }

    if (showNotificationsModal) {
        NotificationsModal(
            communityRepo = communityRepo,
            onDismiss = { showNotificationsModal = false },
            onViewUserProfile = { openUserProfile(it) }
        )
    }

    if (showMessagesModal) {
        DirectMessagesModal(
            communityRepo = communityRepo,
            initialUserId = dmTargetUserId,
            onDismiss = {
                showMessagesModal = false
                dmTargetUserId = null
            },
            onOpenSubscription = { showSubscriptionModal = true },
            onShowMessage = { showMessage(it) }
        )
    }

    viewedProfileUserId?.let { uid ->
        UserProfileModal(
            userId = uid,
            communityRepo = communityRepo,
            onDismiss = { viewedProfileUserId = null },
            onMessageUser = { targetId ->
                dmTargetUserId = targetId
                showMessagesModal = true
            },
            onOpenSubscription = { showSubscriptionModal = true },
            onShowMessage = { showMessage(it) },
            onReportContent = handleReportContent,
            onBlockUser = handleBlockUser
        )
    }

    if (showLiveRoomsModal) {
        PlayConcertsModal(
            communityRepo = communityRepo,
            initialLiveRoomId = liveRoomInitialId,
            onDismiss = {
                showLiveRoomsModal = false
                liveRoomInitialId = null
            },
            onOpenSubscription = { showSubscriptionModal = true },
            onShowMessage = { showMessage(it) },
            onReportContent = handleReportContent,
            onBlockUser = handleBlockUser
        )
    }
}