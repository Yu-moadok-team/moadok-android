package com.moadok.ui.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.home.HomeScreen
import com.moadok.ui.login.LoginScreen
import com.moadok.ui.mailreview.MailReviewScreen
import com.moadok.ui.mailreview.MailReviewViewModel
import com.moadok.ui.mailreview.addImported
import com.moadok.ui.mailreview.registeredNames
import com.moadok.ui.mypage.MyPageScreen
import com.moadok.ui.party.PartyFormScreen
import com.moadok.ui.party.PartyListScreen
import com.moadok.ui.signup.SignUpScreen
import com.moadok.ui.subscription.detail.SubscriptionDetailScreen
import com.moadok.ui.subscription.form.SubscriptionFormScreen
import com.moadok.ui.subscription.list.SubscriptionListScreen
import com.moadok.ui.theme.MoadokColors

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

// 파티 탭(SCR-05)은 5주차(FN-16~19) 구현 범위라 2주차 빌드에는 포함하지 않음
// 목업 순서는 홈 / 구독 / 파티 / 마이 이므로, 파티 화면이 생기면 구독과 마이 사이에 추가하세요.
private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "홈", Icons.Outlined.Home),
    BottomTab(Routes.SUBSCRIPTION_LIST, "구독", Icons.Outlined.CreditCard),
    BottomTab(Routes.PARTY_LIST, "파티", Icons.Outlined.Group),
    BottomTab(Routes.MY_PAGE, "마이", Icons.Outlined.Person)
)

@Composable
fun MoadokNavHost(
    appContainer: AppContainer,
    isLoggedIn: Boolean,
    initialSubscriptionId: String? = null,
    onInitialSubscriptionHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = Color.White,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = MoadokColors.Border)
                    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != tab.route) {
                                        navController.navigate(tab.route) {
                                            popUpTo(Routes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        tab.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MoadokColors.Brand,
                                    selectedTextColor = MoadokColors.Brand,
                                    indicatorColor = MoadokColors.BrandSoft,
                                    unselectedIconColor = MoadokColors.TextSecondary,
                                    unselectedTextColor = MoadokColors.TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = if (isLoggedIn) Routes.HOME else Routes.LOGIN,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.LOGIN) {
                LoginScreen(
                    appContainer = appContainer,
                    onLoginSuccess = {
                        navController.navigate(Routes.HOME) { popUpTo(0) }
                    },
                    onNavigateToSignUp = { navController.navigate(Routes.SIGN_UP) }
                )
            }
            composable(Routes.SIGN_UP) {
                SignUpScreen(
                    appContainer = appContainer,
                    onBack = { navController.popBackStack() },
                    onSignUpSuccess = {
                        // SCR-02(권한설정)는 3주차 범위라, 2주차 빌드는 가입 성공 시 홈으로 바로 이동
                        navController.navigate(Routes.HOME) { popUpTo(0) }
                    }
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    appContainer = appContainer,
                    onSeeAllClick = { navController.navigate(Routes.SUBSCRIPTION_LIST) },
                    onItemClick = { id -> navController.navigate(Routes.subscriptionDetail(id)) }
                )
            }
            composable(Routes.SUBSCRIPTION_LIST) {
                SubscriptionListScreen(
                    appContainer = appContainer,
                    onItemClick = { id -> navController.navigate(Routes.subscriptionDetail(id)) },
                    onAddClick = { navController.navigate(Routes.SUBSCRIPTION_ADD) }
                )
            }
            composable(Routes.SUBSCRIPTION_ADD) {
                SubscriptionFormScreen(
                    appContainer = appContainer,
                    subscriptionId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.navigate(Routes.SUBSCRIPTION_LIST) {
                            popUpTo(Routes.SUBSCRIPTION_LIST) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.SUBSCRIPTION_ADD_FOR_PARTY) {
                // 파티 만들기 화면에서 새 구독 추가: 저장하면 파티 화면으로 돌아가고 새 구독이 자동 선택됨
                SubscriptionFormScreen(
                    appContainer = appContainer,
                    subscriptionId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.SUBSCRIPTION_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id")
                SubscriptionFormScreen(
                    appContainer = appContainer,
                    subscriptionId = id,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.SUBSCRIPTION_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id") ?: return@composable
                SubscriptionDetailScreen(
                    appContainer = appContainer,
                    subscriptionId = id,
                    onBack = { navController.popBackStack() },
                    onEditClick = { navController.navigate(Routes.subscriptionEdit(id)) },
                    onDeleted = { navController.popBackStack() }
                )
            }
            composable(Routes.MY_PAGE) {
                MyPageScreen(
                    appContainer = appContainer,
                    onLoggedOut = {
                        navController.navigate(Routes.LOGIN) { popUpTo(0) }
                    },
                    onOpenMailReview = { navController.navigate(Routes.MAIL_REVIEW) }
                )
            }
            composable(Routes.MAIL_REVIEW) {
                val context = LocalContext.current
                val repo = appContainer.subscriptionRepository
                val vm: MailReviewViewModel = viewModel(
                    factory = ViewModelFactory {
                        MailReviewViewModel(
                            searcher = appContainer.paymentMailSearcher,
                            parser = appContainer.paymentMailParser,
                            registeredNames = { repo.registeredNames() },
                            register = { list -> repo.addImported(list) }
                        )
                    }
                )
                MailReviewScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onRegistered = { count ->
                        Toast.makeText(context, "구독 ${count}개를 등록했어요", Toast.LENGTH_SHORT).show()
                        navController.navigate(Routes.HOME) { popUpTo(0) }   // SCR-03
                    },
                    onAddManually = { navController.navigate(Routes.SUBSCRIPTION_ADD) }   // SCR-07
                )
            }
            composable(Routes.PARTY_LIST) {
                PartyListScreen(
                    appContainer = appContainer,
                    onAdd = { navController.navigate(Routes.PARTY_ADD) },
                    onEdit = { id -> navController.navigate(Routes.partyEdit(id)) }
                )
            }
            composable(Routes.PARTY_ADD) {
                PartyFormScreen(
                    appContainer = appContainer,
                    partyId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onAddSubscription = { navController.navigate(Routes.SUBSCRIPTION_ADD_FOR_PARTY) }
                )
            }
            composable(
                route = Routes.PARTY_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                PartyFormScreen(
                    appContainer = appContainer,
                    partyId = entry.arguments?.getString("id"),
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onAddSubscription = { navController.navigate(Routes.SUBSCRIPTION_ADD_FOR_PARTY) }
                )
            }
        }

        // FN-13: 알림을 눌러 들어온 경우 구독 상세(SCR-06)로 이동. NavHost 그래프가 만들어진 뒤에 실행돼야 함
        LaunchedEffect(initialSubscriptionId) {
            if (isLoggedIn && initialSubscriptionId != null) {
                navController.navigate(Routes.subscriptionDetail(initialSubscriptionId))
                onInitialSubscriptionHandled()
            }
        }
    }
}