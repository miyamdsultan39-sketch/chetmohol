package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.FriendshipStatus
import com.example.data.local.UserEntity
import com.example.ui.PulseChatViewModel
import com.example.ui.screens.*
import com.example.ui.theme.PulseChatTheme

object AppRoutes {
    const val HOME = "home"
    const val FRIENDS = "friends"
    const val NOTICES = "notices"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val PRIVATE_CHAT = "private_chat/{conversationId}"
    const val GROUP_CHAT = "group_chat/{conversationId}"
    const val CREATE_GROUP = "create_group"
    const val GROUP_INFO = "group_info/{conversationId}"
    const val USER_PROFILE = "user_profile/{userId}"
    const val EDIT_PROFILE = "edit_profile"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"

    fun privateChat(id: String) = "private_chat/$id"
    fun groupChat(id: String) = "group_chat/$id"
    fun groupInfo(id: String) = "group_info/$id"
    fun userProfile(id: String) = "user_profile/$id"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PulseChatViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
            val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
            val authError by viewModel.authError.collectAsStateWithLifecycle()

            var splashFinished by remember { mutableStateOf(false) }
            var showRegistration by remember { mutableStateOf(false) }

            PulseChatTheme(themeMode = settings.themeMode) {
                if (!splashFinished) {
                    SplashScreen(
                        isReady = allUsers.isNotEmpty() || currentUser != null,
                        onFinished = { splashFinished = true }
                    )
                } else {
                    val user = currentUser
                    if (user == null) {
                        if (showRegistration) {
                            BackHandler {
                                viewModel.clearAuthError()
                                showRegistration = false
                            }
                            RegistrationScreen(
                                authError = authError,
                                onBack = {
                                    viewModel.clearAuthError()
                                    showRegistration = false
                                },
                                onRegister = { name, phone, handle, pin, bio ->
                                    viewModel.registerAccount(name, phone, handle, pin, bio)
                                },
                                onDismissError = viewModel::clearAuthError
                            )
                        } else {
                            LoginScreen(
                                users = allUsers,
                                authError = authError,
                                onLoginWithMobile = viewModel::loginWithMobile,
                                onQuickLogin = viewModel::loginAsUser,
                                onNavigateToRegister = {
                                    viewModel.clearAuthError()
                                    showRegistration = true
                                },
                                onDismissError = viewModel::clearAuthError
                            )
                        }
                    } else {
                        showRegistration = false
                        ChatMoholMainScaffold(viewModel = viewModel, currentUser = user)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMoholMainScaffold(
    viewModel: PulseChatViewModel,
    currentUser: UserEntity
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val memberships by viewModel.memberships.collectAsStateWithLifecycle()
    val allMembers by viewModel.allMembers.collectAsStateWithLifecycle()
    val friendships by viewModel.friendships.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val notices by viewModel.notices.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val unreadNotificationCount = remember(notifications) { notifications.count { !it.isRead } }
    val unreadNoticeCount = remember(notices, currentUser.id) {
        notices.count { currentUser.id !in it.readByUserIds.split(",") }
    }
    val pendingRequestCount = remember(friendships, currentUser.id) {
        friendships.count { it.friendId == currentUser.id && it.status == FriendshipStatus.PENDING.name }
    }
    val totalUnreadChats = remember(memberships) { memberships.sumOf { it.unreadCount } }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val topLevelRoutes = setOf(
        AppRoutes.HOME,
        AppRoutes.FRIENDS,
        AppRoutes.NOTICES,
        AppRoutes.PROFILE,
        AppRoutes.SETTINGS
    )
    val showBottomBar = currentRoute in topLevelRoutes

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = showBottomBar && maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail {
                    NavigationRailItem(
                        selected = currentRoute == AppRoutes.HOME,
                        onClick = { navigateTab(navController, AppRoutes.HOME) },
                        icon = { Icon(Icons.Filled.Home, null) },
                        label = { Text(stringResource(R.string.tab_home)) }
                    )
                    NavigationRailItem(
                        selected = currentRoute == AppRoutes.FRIENDS,
                        onClick = { navigateTab(navController, AppRoutes.FRIENDS) },
                        icon = { Icon(Icons.Filled.People, null) },
                        label = { Text(stringResource(R.string.tab_friends)) }
                    )
                    NavigationRailItem(
                        selected = currentRoute == AppRoutes.NOTICES,
                        onClick = { navigateTab(navController, AppRoutes.NOTICES) },
                        icon = { Icon(Icons.Filled.Campaign, null) },
                        label = { Text(stringResource(R.string.tab_notices)) }
                    )
                    NavigationRailItem(
                        selected = currentRoute == AppRoutes.PROFILE,
                        onClick = { navigateTab(navController, AppRoutes.PROFILE) },
                        icon = { Icon(Icons.Filled.Person, null) },
                        label = { Text(stringResource(R.string.tab_profile)) }
                    )
                    NavigationRailItem(
                        selected = currentRoute == AppRoutes.SETTINGS,
                        onClick = { navigateTab(navController, AppRoutes.SETTINGS) },
                        icon = { Icon(Icons.Filled.Settings, null) },
                        label = { Text(stringResource(R.string.tab_settings)) }
                    )
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showBottomBar && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == AppRoutes.HOME,
                                onClick = { navigateTab(navController, AppRoutes.HOME) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (totalUnreadChats > 0) {
                                                Badge { Text(totalUnreadChats.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (currentRoute == AppRoutes.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                            contentDescription = stringResource(R.string.tab_home)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.tab_home)) },
                                modifier = Modifier.testTag("nav_tab_home")
                            )
                            NavigationBarItem(
                                selected = currentRoute == AppRoutes.FRIENDS,
                                onClick = { navigateTab(navController, AppRoutes.FRIENDS) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (pendingRequestCount > 0) {
                                                Badge { Text(pendingRequestCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (currentRoute == AppRoutes.FRIENDS) Icons.Filled.People else Icons.Outlined.PeopleOutline,
                                            contentDescription = stringResource(R.string.tab_friends)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.tab_friends)) },
                                modifier = Modifier.testTag("nav_tab_friends")
                            )
                            NavigationBarItem(
                                selected = currentRoute == AppRoutes.NOTICES,
                                onClick = { navigateTab(navController, AppRoutes.NOTICES) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (unreadNoticeCount > 0) {
                                                Badge { Text(unreadNoticeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (currentRoute == AppRoutes.NOTICES) Icons.Filled.Campaign else Icons.Outlined.Campaign,
                                            contentDescription = stringResource(R.string.tab_notices)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.tab_notices)) },
                                modifier = Modifier.testTag("nav_tab_notices")
                            )
                            NavigationBarItem(
                                selected = currentRoute == AppRoutes.PROFILE,
                                onClick = { navigateTab(navController, AppRoutes.PROFILE) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (unreadNotificationCount > 0) {
                                                Badge { Text(unreadNotificationCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (currentRoute == AppRoutes.PROFILE) Icons.Filled.Person else Icons.Outlined.PersonOutline,
                                            contentDescription = stringResource(R.string.tab_profile)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.tab_profile)) },
                                modifier = Modifier.testTag("nav_tab_profile")
                            )
                            NavigationBarItem(
                                selected = currentRoute == AppRoutes.SETTINGS,
                                onClick = { navigateTab(navController, AppRoutes.SETTINGS) },
                                icon = {
                                    Icon(
                                        if (currentRoute == AppRoutes.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.tab_settings)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_settings)) },
                                modifier = Modifier.testTag("nav_tab_settings")
                            )
                        }
                    }
                },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable(AppRoutes.HOME) {
                        HomeScreen(
                            currentUser = currentUser,
                            allUsers = allUsers,
                            conversations = conversations,
                            memberships = memberships,
                            allMembers = allMembers,
                            friendships = friendships,
                            blocks = blocks,
                            unreadNotificationCount = unreadNotificationCount,
                            unreadNoticeCount = unreadNoticeCount,
                            onToggleOnline = viewModel::toggleOnlineStatus,
                            onOpenPrivateChat = { convoId ->
                                navController.navigate(AppRoutes.privateChat(convoId))
                            },
                            onOpenGroupChat = { convoId ->
                                navController.navigate(AppRoutes.groupChat(convoId))
                            },
                            onStartDirectChatWithPeer = { peerId ->
                                viewModel.openDirectChat(peerId) { chatId ->
                                    navController.navigate(AppRoutes.privateChat(chatId))
                                }
                            },
                            onOpenCreateGroup = { navController.navigate(AppRoutes.CREATE_GROUP) },
                            onOpenFriendsTab = { navigateTab(navController, AppRoutes.FRIENDS) },
                            onOpenNoticesTab = { navigateTab(navController, AppRoutes.NOTICES) },
                            onOpenNotifications = { navController.navigate(AppRoutes.NOTIFICATIONS) },
                            onOpenAdminPanel = { navController.navigate(AppRoutes.ADMIN) }
                        )
                    }

                    composable(AppRoutes.FRIENDS) {
                        FriendsScreen(
                            currentUser = currentUser,
                            allUsers = allUsers,
                            friendships = friendships,
                            blocks = blocks,
                            onSendRequest = viewModel::sendFriendRequest,
                            onAcceptRequest = viewModel::acceptFriendRequest,
                            onRemoveOrDecline = viewModel::removeOrDeclineFriendship,
                            onStartChat = { peerId ->
                                viewModel.openDirectChat(peerId) { chatId ->
                                    navController.navigate(AppRoutes.privateChat(chatId))
                                }
                            },
                            onOpenUserProfile = { userId ->
                                navController.navigate(AppRoutes.userProfile(userId))
                            }
                        )
                    }

                    composable(AppRoutes.NOTICES) {
                        NoticesScreen(
                            currentUser = currentUser,
                            notices = notices,
                            allUsers = allUsers,
                            onCreateNotice = viewModel::createNotice,
                            onTogglePin = viewModel::togglePinNotice,
                            onDeleteNotice = viewModel::deleteNotice,
                            onMarkRead = viewModel::markNoticeRead
                        )
                    }

                    composable(AppRoutes.PROFILE) {
                        ProfileScreen(
                            currentUser = currentUser,
                            unreadNotificationCount = unreadNotificationCount,
                            onToggleOnline = viewModel::toggleOnlineStatus,
                            onEditProfile = { navController.navigate(AppRoutes.EDIT_PROFILE) },
                            onOpenNotifications = { navController.navigate(AppRoutes.NOTIFICATIONS) },
                            onOpenSettings = { navigateTab(navController, AppRoutes.SETTINGS) },
                            onOpenAdminPanel = { navController.navigate(AppRoutes.ADMIN) },
                            onLogout = viewModel::logout
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        AccountSettingsScreen(
                            currentUser = currentUser,
                            settings = settings,
                            allUsers = allUsers,
                            blocks = blocks,
                            onBack = { navigateTab(navController, AppRoutes.HOME) },
                            onThemeChange = viewModel::setThemeMode,
                            onChatNotifChange = viewModel::setChatNotifications,
                            onNoticeNotifChange = viewModel::setNoticeNotifications,
                            onSoundChange = viewModel::setSoundEnabled,
                            onAutoReplyChange = viewModel::setAutoReplyEnabled,
                            onPrivacyChange = viewModel::updatePrivacySettings,
                            onUnblockUser = viewModel::unblockUser,
                            onLogout = viewModel::logout
                        )
                    }

                    composable(AppRoutes.CREATE_GROUP) {
                        CreateGroupScreen(
                            currentUser = currentUser,
                            allUsers = allUsers,
                            onBack = { navController.popBackStack() },
                            onCreateGroup = { title, desc, memberIds ->
                                viewModel.createGroup(title, desc, memberIds) { groupId ->
                                    navController.navigate(AppRoutes.groupChat(groupId)) {
                                        popUpTo(AppRoutes.CREATE_GROUP) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.PRIVATE_CHAT,
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val convoId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                        ConversationHost(
                            convoId = convoId,
                            viewModel = viewModel,
                            currentUser = currentUser,
                            allUsers = allUsers,
                            blocks = blocks,
                            onBack = { navController.popBackStack() },
                            onOpenGroupInfo = { id -> navController.navigate(AppRoutes.groupInfo(id)) },
                            onOpenUserProfile = { uid -> navController.navigate(AppRoutes.userProfile(uid)) }
                        )
                    }

                    composable(
                        route = AppRoutes.GROUP_CHAT,
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val convoId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                        ConversationHost(
                            convoId = convoId,
                            viewModel = viewModel,
                            currentUser = currentUser,
                            allUsers = allUsers,
                            blocks = blocks,
                            onBack = { navController.popBackStack() },
                            onOpenGroupInfo = { id -> navController.navigate(AppRoutes.groupInfo(id)) },
                            onOpenUserProfile = { uid -> navController.navigate(AppRoutes.userProfile(uid)) }
                        )
                    }

                    composable(
                        route = AppRoutes.GROUP_INFO,
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val convoId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                        val conversation by viewModel.observeConversation(convoId).collectAsStateWithLifecycle(null)
                        val members by viewModel.observeMembers(convoId).collectAsStateWithLifecycle(emptyList())

                        GroupInfoScreen(
                            conversation = conversation,
                            members = members,
                            currentUser = currentUser,
                            allUsers = allUsers,
                            onBack = { navController.popBackStack() },
                            onUpdateGroupInfo = { title, desc -> viewModel.updateGroupInfo(convoId, title, desc) },
                            onAddMember = { uid -> viewModel.addGroupMember(convoId, uid) },
                            onRemoveMember = { uid -> viewModel.removeGroupMember(convoId, uid) },
                            onUpdateMemberRole = { uid, role -> viewModel.updateGroupMemberRole(convoId, uid, role) },
                            onOpenUserProfile = { uid -> navController.navigate(AppRoutes.userProfile(uid)) },
                            onLeaveGroup = {
                                viewModel.removeGroupMember(convoId, currentUser.id)
                                navController.popBackStack(AppRoutes.HOME, inclusive = false)
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.USER_PROFILE,
                        arguments = listOf(navArgument("userId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val userId = backStackEntry.arguments?.getString("userId") ?: return@composable
                        val targetUser = remember(allUsers, userId) { allUsers.find { it.id == userId } }

                        UserProfileScreen(
                            user = targetUser,
                            currentUser = currentUser,
                            friendships = friendships,
                            blocks = blocks,
                            onBack = { navController.popBackStack() },
                            onMessageUser = { uid ->
                                viewModel.openDirectChat(uid) { chatId ->
                                    navController.navigate(AppRoutes.privateChat(chatId))
                                }
                            },
                            onSendRequest = viewModel::sendFriendRequest,
                            onAcceptRequest = viewModel::acceptFriendRequest,
                            onRemoveOrDecline = viewModel::removeOrDeclineFriendship,
                            onBlockUser = viewModel::blockUser,
                            onUnblockUser = viewModel::unblockUser,
                            onReportUser = { uid, reason, details ->
                                viewModel.submitReport(uid, null, reason, details)
                            }
                        )
                    }

                    composable(AppRoutes.EDIT_PROFILE) {
                        EditProfileScreen(
                            currentUser = currentUser,
                            onBack = { navController.popBackStack() },
                            onSave = { name, handle, bio, phone, avatarUri, color ->
                                viewModel.updateProfile(name, handle, bio, phone, avatarUri, color) {
                                    navController.popBackStack()
                                }
                            },
                            onClearAvatar = viewModel::clearAvatar
                        )
                    }

                    composable(AppRoutes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notifications = notifications,
                            onBack = { navController.popBackStack() },
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            onClearAll = viewModel::clearNotifications,
                            onNotificationClick = { notif ->
                                viewModel.markNotificationRead(notif.id)
                                when (notif.type) {
                                    "MESSAGE" -> if (notif.targetId.isNotBlank()) {
                                        navController.navigate(AppRoutes.privateChat(notif.targetId))
                                    }
                                    "GROUP" -> if (notif.targetId.isNotBlank()) {
                                        navController.navigate(AppRoutes.groupChat(notif.targetId))
                                    }
                                    "NOTICE" -> navigateTab(navController, AppRoutes.NOTICES)
                                    "FRIEND" -> if (notif.targetId.isNotBlank()) {
                                        navController.navigate(AppRoutes.userProfile(notif.targetId))
                                    }
                                    "ADMIN" -> navController.navigate(AppRoutes.ADMIN)
                                }
                            }
                        )
                    }

                    composable(AppRoutes.ADMIN) {
                        AdminPanelScreen(
                            currentUser = currentUser,
                            allUsers = allUsers,
                            conversations = conversations,
                            reports = reports,
                            notices = notices,
                            onBack = { navController.popBackStack() },
                            onUpdateUserRole = viewModel::updateUserRole,
                            onSetSuspended = viewModel::setUserSuspended,
                            onResetWarnings = viewModel::resetWarnings,
                            onResolveReport = viewModel::resolveReport,
                            onCreateNotice = viewModel::createNotice,
                            onDeleteNotice = viewModel::deleteNotice
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationHost(
    convoId: String,
    viewModel: PulseChatViewModel,
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    blocks: List<com.example.data.local.BlockEntity>,
    onBack: () -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val conversation by viewModel.observeConversation(convoId).collectAsStateWithLifecycle(null)
    val messages by viewModel.observeMessages(convoId).collectAsStateWithLifecycle(emptyList())
    val members by viewModel.observeMembers(convoId).collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(convoId, messages.size) {
        viewModel.markConversationOpened(convoId)
    }

    ChatDetailScreen(
        conversation = conversation,
        messages = messages,
        members = members,
        currentUser = currentUser,
        allUsers = allUsers,
        blocks = blocks,
        onBack = onBack,
        onOpenGroupInfo = onOpenGroupInfo,
        onOpenUserProfile = onOpenUserProfile,
        onSendText = { text, replyId -> viewModel.sendTextMessage(convoId, text, replyId) },
        onSendImage = { uri -> viewModel.sendImageMessage(convoId, uri) },
        onSendVideo = { uri -> viewModel.sendVideoMessage(convoId, uri) },
        onCreateVoiceFile = viewModel::createVoiceFile,
        onSendVoice = { path, dur -> viewModel.sendVoiceMessage(convoId, path, dur) },
        onDeleteForMe = viewModel::deleteMessageForMe,
        onDeleteForEveryone = viewModel::deleteMessageForEveryone,
        onBlockUser = viewModel::blockUser,
        onUnblockUser = viewModel::unblockUser,
        onReport = viewModel::submitReport,
        onShowMessage = viewModel::showStatus
    )
}

private fun navigateTab(navController: androidx.navigation.NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
