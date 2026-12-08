@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.CardBalance
import tech.loveace.appv3.data.model.ConsumptionRecord
import tech.loveace.appv3.data.model.ElectricPurchaseQueryResult
import tech.loveace.appv3.data.model.SelectOption
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveDropdownField
import tech.loveace.appv3.ui.designsystem.ExpressiveFilterStrip
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveSlotGrid
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroAsymmetricShape
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.SegmentedListSkeleton
import tech.loveace.appv3.ui.designsystem.ShimmerPlaceholder
import tech.loveace.appv3.ui.designsystem.ShimmerScope
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalExtendedColors
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.YKTUiState
import tech.loveace.appv3.ui.viewmodel.YKTViewModel
import java.time.LocalDate

internal enum class ConsumptionDateFilter(val label: String) {
    ALL("本月全部"),
    LAST_7_DAYS("近 7 天"),
    TODAY("今天"),
}

private val QuickRechargeAmounts = listOf(
    10 to "10 元",
    50 to "50 元",
    100 to "100 元",
)

@Composable
fun YKTScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: YKTViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val snack = LocalExpressiveSnack.current
    val snackbarHostState = remember { SnackbarHostState() }
    var consumptionFilter by rememberSaveable { mutableStateOf(ConsumptionDateFilter.ALL) }

    LaunchedEffect(authViewModel.yktService, authViewModel.portalService) {
        authViewModel.yktService?.let {
            vm.init(it, authViewModel.portalService)
            vm.loadAll()
        }
    }

    LaunchedEffect(state.paymentResult) {
        state.paymentResult?.let { result ->
            val message = if (result.success) "充值成功: ${result.message}" else "充值失败: ${result.message}"
            if (snack != null) {
                snack.show(
                    message = message,
                    icon = if (result.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    tone = if (result.success) ExpressiveTone.SUCCESS else ExpressiveTone.ERROR,
                )
            } else {
                snackbarHostState.showSnackbar(message)
            }
            vm.clearPaymentResult()
        }
    }

    val bottomPadding = expressiveListBottomPadding(hasBottomNav = onBack == null)

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "一卡通",
                subtitle = if (state.consumptionTotal > 0) "本月消费 ${state.consumptionTotal} 笔" else null,
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = { vm.loadAll() },
                        shape = ExpressiveShapeKind.COOKIE_7,
                        enabled = !state.isLoading,
                    )
                },
            )
        },
        snackbarHost = {
            if (snack == null) SnackbarHost(snackbarHostState)
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = state.isLoading && state.balance != null,
            onRefresh = { vm.loadAll() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (isWide) {
                AdaptiveTwoPane(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    leftWeight = 0.44f,
                    rightWeight = 0.56f,
                    horizontalGap = 24.dp,
                    isWide = true,
                    first = {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(top = 12.dp, bottom = bottomPadding),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ExpressiveArrival(order = 0) {
                                BalanceSection(state = state, onRetry = { vm.loadBalance() })
                            }
                            ExpressiveArrival(order = 1) {
                                PaymentCard(state = state, vm = vm, authViewModel = authViewModel)
                            }
                        }
                    },
                    second = {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                        ) {
                            consumptionSection(
                                state = state,
                                vm = vm,
                                selectedFilter = consumptionFilter,
                                onSelectFilter = { consumptionFilter = it },
                            )
                        }
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomPadding,
                    ),
                ) {
                    item(key = "balance_section") {
                        ExpressiveArrival(order = 0) {
                            Box(Modifier.padding(bottom = 14.dp)) {
                                BalanceSection(state = state, onRetry = { vm.loadBalance() })
                            }
                        }
                    }
                    item(key = "payment_section") {
                        ExpressiveArrival(order = 1) {
                            Box(Modifier.padding(bottom = 18.dp)) {
                                PaymentCard(state = state, vm = vm, authViewModel = authViewModel)
                            }
                        }
                    }
                    consumptionSection(
                        state = state,
                        vm = vm,
                        selectedFilter = consumptionFilter,
                        onSelectFilter = { consumptionFilter = it },
                    )
                }
            }
        }
    }
}

// ── 余额区域（独立加载与独立重试） ──

@Composable
private fun BalanceSection(state: YKTUiState, onRetry: () -> Unit) {
    val balance = state.balance
    val balanceError = state.error
    when {
        balance != null -> BalanceHeroCard(
            balance = balance,
            isRefreshing = state.isLoading,
            onRefresh = onRetry,
        )
        state.isLoading -> ShimmerScope {
            ShimmerPlaceholder(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                shape = HeroAsymmetricShape,
            )
        }
        balanceError != null -> YKTErrorCard(message = balanceError, onRetry = onRetry)
        else -> ShimmerScope {
            ShimmerPlaceholder(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                shape = HeroAsymmetricShape,
            )
        }
    }
}

@Composable
private fun BalanceHeroCard(
    balance: CardBalance,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val isLowBalance = balance.balance < 20.0
    val heroTone = if (isLowBalance) ExpressiveTone.WARNING else ExpressiveTone.PRIMARY
    val onHero = if (isLowBalance) {
        LocalExtendedColors.current.onWarning
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = heroTone,
        filled = true,
        contentPadding = PaddingValues(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_12,
                size = 44.dp,
                containerColor = onHero.copy(alpha = 0.18f),
                contentColor = onHero,
                icon = Icons.Rounded.CreditCard,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "校园卡余额",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onHero,
                )
                if (isLowBalance) {
                    Text(
                        text = "余额偏低，建议及时充值",
                        style = MaterialTheme.typography.labelSmall,
                        color = onHero.copy(alpha = 0.85f),
                    )
                }
            }
            ExpressiveIconAction(
                icon = Icons.Rounded.Refresh,
                contentDescription = "刷新余额",
                onClick = onRefresh,
                enabled = !isRefreshing,
                shape = ExpressiveShapeKind.CIRCLE,
                tone = if (isLowBalance) ExpressiveTone.WARNING else ExpressiveTone.PRIMARY,
                filled = false,
                size = 36.dp,
            )
        }

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Start,
        ) {
            Text(
                text = "¥",
                style = RibbonNumeric.Large,
                color = onHero.copy(alpha = 0.9f),
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "%.2f".format(balance.balance),
                style = RibbonNumeric.XL,
                color = onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "元",
                style = RibbonNumeric.Caption,
                color = onHero.copy(alpha = 0.78f),
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
    }
}

// ── 电费充值卡片 ──

@Composable
private fun PaymentCard(
    state: YKTUiState,
    vm: YKTViewModel,
    authViewModel: AuthViewModel,
) {
    var showPasswordDialog by remember { mutableStateOf(false) }

    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 28.dp,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.COOKIE_6,
                    size = 42.dp,
                    tone = if (state.isPaymentUnlocked) ExpressiveTone.WARNING else ExpressiveTone.SURFACE_HIGH,
                    icon = Icons.Rounded.ElectricBolt,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "电费充值",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (state.isPaymentUnlocked) "校园卡余额直充寝室电费" else "需验证登录密码后操作",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressivePillTag(
                    text = if (state.isPaymentUnlocked) "已解锁" else "已锁定",
                    tone = if (state.isPaymentUnlocked) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING,
                    icon = if (state.isPaymentUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                )
            }

            if (state.isPaymentUnlocked) {
                UnlockedPaymentContent(state = state, vm = vm)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.SQUARE,
                        size = 56.dp,
                        tone = ExpressiveTone.SURFACE_HIGH,
                        icon = Icons.Rounded.LockOpen,
                    )
                    Text(
                        text = "充值功能已锁定",
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "点击下方按钮验证密码后解锁",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    FilledTonalButton(
                        onClick = { showPasswordDialog = true },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("验证密码解锁", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showPasswordDialog) {
        PasswordVerifyDialog(
            onVerify = { password ->
                if (authViewModel.verifyPassword(password)) {
                    showPasswordDialog = false
                    vm.unlockPayment()
                    true
                } else {
                    false
                }
            },
            onDismiss = { showPasswordDialog = false },
        )
    }
}

// ── 密码验证对话框 ──

@Composable
private fun PasswordVerifyDialog(
    onVerify: (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_6,
                size = 48.dp,
                tone = ExpressiveTone.WARNING,
                icon = Icons.Rounded.Lock,
            )
        },
        title = {
            Text(
                text = "解锁充值功能",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.TERTIARY,
                    radius = 18.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "为保护账户安全，请输入登录时使用的 UAAP 密码或 VPN 密码进行验证。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = { Text("密码") },
                    placeholder = { Text("请输入 UAAP 密码或 VPN 密码") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = OutlinedTextFieldDefaults.roundedShape,
                    colors = OutlinedTextFieldDefaults.tonalColors(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg ->
                        { Text(msg, color = MaterialTheme.colorScheme.error) }
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (password.isEmpty()) {
                        error = "请输入密码"
                        return@Button
                    }
                    isVerifying = true
                    if (!onVerify(password)) {
                        error = "密码错误，请输入登录时使用的 UAAP 密码或 VPN 密码"
                        isVerifying = false
                    }
                },
                shape = CircleShape,
                enabled = !isVerifying,
            ) {
                Text("验证", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = CircleShape,
            ) {
                Text("取消")
            }
        },
    )
}

// ── 已解锁的充值内容 ──

@Composable
private fun UnlockedPaymentContent(state: YKTUiState, vm: YKTViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        state.studentInfo?.let { info ->
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.PRIMARY,
                filled = false,
                radius = 22.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.CIRCLE,
                        size = 38.dp,
                        tone = ExpressiveTone.PRIMARY,
                        filled = true,
                        icon = Icons.Rounded.Person,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = info.name,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "学号: ${info.studentId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    ExpressivePillTag(
                        text = "¥${"%.2f".format(info.balance)}",
                        tone = ExpressiveTone.PRIMARY,
                        filled = true,
                    )
                }
            }
        }

        PaymentSelectors(state = state, vm = vm)
        PaymentAmountInput(state = state, vm = vm)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = { vm.loadPurchaseHistory() },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("购电记录", fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = { vm.lockPayment() },
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("锁定")
            }
        }

        state.purchaseHistory?.let { PurchaseHistorySection(it) }
    }
}

// ── 级联选择器 ──

@Composable
private fun PaymentSelectors(state: YKTUiState, vm: YKTViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionDropdownField(
            label = "校区",
            options = state.dorms,
            selected = state.selectedDorm,
            enabled = state.dorms.isNotEmpty(),
            onSelect = { vm.selectDorm(it) },
        )
        OptionDropdownField(
            label = "楼栋",
            options = state.buildings,
            selected = state.selectedBuilding,
            enabled = state.buildings.isNotEmpty(),
            onSelect = { vm.selectBuilding(it) },
        )
        OptionDropdownField(
            label = "楼层",
            options = state.floors,
            selected = state.selectedFloor,
            enabled = state.floors.isNotEmpty(),
            onSelect = { vm.selectFloor(it) },
        )
        OptionDropdownField(
            label = "房间",
            options = state.rooms,
            selected = state.selectedRoom,
            enabled = state.rooms.isNotEmpty(),
            onSelect = { vm.selectRoom(it) },
        )
        if (state.loadingOptions) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                ExpressiveLoadingIndicator(modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在加载选项...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OptionDropdownField(
    label: String,
    options: List<SelectOption>,
    selected: SelectOption?,
    enabled: Boolean,
    onSelect: (SelectOption) -> Unit,
) {
    val mappedOptions = remember(options) { options.map { it to it.name } }
    ExpressiveDropdownField(
        label = label,
        selectedText = selected?.name ?: "",
        options = mappedOptions,
        onSelect = onSelect,
        placeholder = "请选择$label",
        enabled = enabled,
    )
}

// ── 充值金额 ──

@Composable
private fun PaymentAmountInput(state: YKTUiState, vm: YKTViewModel) {
    var amountText by rememberSaveable { mutableStateOf("") }
    val selectedAmount = amountText.toIntOrNull()
    val canPay = state.selectedRoom != null && !state.isPaying && (selectedAmount ?: 0) > 0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
            label = { Text("充值金额（元）") },
            placeholder = { Text("请输入正整数金额") },
            modifier = Modifier.fillMaxWidth(),
            shape = OutlinedTextFieldDefaults.roundedShape,
            colors = OutlinedTextFieldDefaults.tonalColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
        )

        ExpressiveSlotGrid(
            options = QuickRechargeAmounts,
            selected = setOfNotNull(selectedAmount),
            columns = 3,
            onToggle = { amount -> amountText = amount.toString() },
        )

        ExpressiveCard(
            modifier = Modifier.fillMaxWidth(),
            tone = ExpressiveTone.SECONDARY,
            filled = false,
            radius = 18.dp,
            contentPadding = PaddingValues(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "充值金额必须为正整数，将从校园卡余额中扣除",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        Button(
            onClick = { amountText.toIntOrNull()?.let { vm.payElectricity(it) } },
            enabled = canPay,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = CircleShape,
        ) {
            if (state.isPaying) {
                ExpressiveLoadingIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Icon(Icons.Rounded.ElectricBolt, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.isPaying) "充值中..." else "确认充值",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// ── 购电记录 ──

@Composable
private fun PurchaseHistorySection(history: ElectricPurchaseQueryResult) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ExpressiveSectionHeader(
            title = "购电记录",
            count = history.records.size,
            countTone = ExpressiveTone.SUCCESS,
            trailing = {
                Text(
                    text = "${history.startDate} ~ ${history.endDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        if (history.records.isEmpty()) {
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.SURFACE,
                radius = 20.dp,
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "近 30 天暂无购电记录",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Text(
                text = "共 ${history.records.size} 条，合计 ${"%.2f".format(history.totalAmount)} 元",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            ExpressiveSegmentedColumn {
                history.records.forEachIndexed { index, record ->
                    ExpressiveSegmentedRow(
                        index = index,
                        count = history.records.size,
                        title = record.roomInfo.ifBlank { record.area.ifBlank { "寝室购电" } },
                        subtitle = record.purchaseDate,
                        icon = Icons.Rounded.ElectricBolt,
                        badgeShape = ExpressiveShapeKind.COOKIE_6,
                        badgeTone = ExpressiveTone.SUCCESS,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        trailingContent = {
                            Text(
                                text = "${"%.2f".format(record.amount)} 元",
                                style = RibbonNumeric.Medium,
                                color = LocalExtendedColors.current.success,
                            )
                        },
                    )
                }
            }
        }
    }
}

// ── 本月消费（门户 cube 74507：分页、首页失败替换列表、翻页失败内联展示） ──

private fun filterConsumptionRecords(
    records: List<ConsumptionRecord>,
    filter: ConsumptionDateFilter,
): List<ConsumptionRecord> {
    if (filter == ConsumptionDateFilter.ALL) return records
    val today = LocalDate.now()
    val cutoff = when (filter) {
        ConsumptionDateFilter.ALL -> return records
        ConsumptionDateFilter.LAST_7_DAYS -> today.minusDays(6)
        ConsumptionDateFilter.TODAY -> today
    }
    return records.filter { record ->
        val rawDate = record.date.trim()
        val normalized = rawDate.replace('/', '-').replace('.', '-').take(10)
        val parsed = runCatching { LocalDate.parse(normalized) }.getOrNull()
        when {
            parsed != null -> !parsed.isBefore(cutoff)
            filter == ConsumptionDateFilter.TODAY -> normalized == today.toString()
            else -> true
        }
    }
}

internal fun LazyListScope.consumptionSection(
    state: YKTUiState,
    vm: YKTViewModel,
    selectedFilter: ConsumptionDateFilter = ConsumptionDateFilter.ALL,
    onSelectFilter: ((ConsumptionDateFilter) -> Unit)? = null,
) {
    item(key = "consumption_header") {
        Box(Modifier.padding(bottom = 10.dp)) {
            ExpressiveSectionHeader(
                title = "本月消费",
                count = when {
                    state.consumptionTotal > 0 -> state.consumptionTotal
                    state.consumption.isNotEmpty() -> state.consumption.size
                    else -> null
                },
                countTone = ExpressiveTone.PRIMARY,
                prominent = true,
                trailing = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新消费记录",
                        onClick = { vm.reloadConsumption() },
                        enabled = !state.isConsumptionLoading,
                        shape = ExpressiveShapeKind.CIRCLE,
                        size = 34.dp,
                    )
                },
            )
        }
    }

    val error = state.consumptionError
    when {
        state.consumption.isNotEmpty() -> {
            val filteredRecords = filterConsumptionRecords(state.consumption, selectedFilter)

            if (onSelectFilter != null) {
                item(key = "consumption_filter") {
                    Box(Modifier.padding(bottom = 10.dp)) {
                        ExpressiveFilterStrip(
                            options = ConsumptionDateFilter.entries.map { it to it.label },
                            selected = selectedFilter,
                            onSelect = onSelectFilter,
                            contentPadding = PaddingValues(0.dp),
                        )
                    }
                }
            }

            if (filteredRecords.isEmpty()) {
                item(key = "consumption_filter_empty") {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 28.dp,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "“${selectedFilter.label}”范围内暂无消费记录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (onSelectFilter != null) {
                                TextButton(
                                    onClick = { onSelectFilter(ConsumptionDateFilter.ALL) },
                                    shape = CircleShape,
                                ) {
                                    Text("查看本月全部")
                                }
                            }
                        }
                    }
                }
            } else {
                expressiveSegmentedItems(
                    items = filteredRecords,
                    key = { index, record -> "consumption_${record.id}_$index" },
                ) { index, count, record ->
                    ConsumptionSegmentedRow(
                        index = index,
                        count = count,
                        record = record,
                    )
                }
            }

            item(key = "consumption_footer") {
                ConsumptionFooter(
                    state = state,
                    filteredCount = filteredRecords.size,
                    isFiltered = selectedFilter != ConsumptionDateFilter.ALL,
                    onLoadMore = { vm.loadMoreConsumption() },
                )
            }
        }
        state.isConsumptionLoading -> {
            item(key = "consumption_loading") {
                SegmentedListSkeleton(rows = 5)
            }
        }
        error != null -> {
            item(key = "consumption_error") {
                YKTErrorCard(message = error, onRetry = { vm.reloadConsumption() })
            }
        }
        state.consumptionLoaded -> {
            item(key = "consumption_empty") {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.SURFACE_LOW,
                    radius = 28.dp,
                    contentPadding = PaddingValues(8.dp),
                ) {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "本月暂无消费记录",
                        description = "当前月份还没有校园卡消费流水",
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsumptionSegmentedRow(
    index: Int,
    count: Int,
    record: ConsumptionRecord,
) {
    val isRefundOrTopUp = record.amount.trim().startsWith("+")
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = record.area.ifBlank { "校园消费" },
        subtitle = "${record.date} ${record.time}".trim(),
        icon = Icons.Rounded.ReceiptLong,
        badgeShape = ExpressiveShapeKind.COOKIE_9,
        badgeTone = if (isRefundOrTopUp) ExpressiveTone.SUCCESS else ExpressiveTone.SECONDARY,
        trailingContent = {
            Text(
                text = "¥${record.amount}",
                style = RibbonNumeric.Medium,
                color = if (isRefundOrTopUp) LocalExtendedColors.current.success else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 68.dp),
            )
        },
    )
}

@Composable
private fun ConsumptionFooter(
    state: YKTUiState,
    filteredCount: Int,
    isFiltered: Boolean,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.consumption.size < state.consumptionTotal) {
            FilledTonalButton(
                onClick = onLoadMore,
                enabled = !state.isConsumptionLoading,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isConsumptionLoading) {
                    ExpressiveLoadingIndicator(modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("加载中...")
                } else {
                    Text("加载更多", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Text(
            text = if (isFiltered) {
                "筛选匹配 $filteredCount 条 · 已加载 ${state.consumption.size} / ${state.consumptionTotal} 条"
            } else {
                "已显示 ${state.consumption.size} 条，共 ${state.consumptionTotal} 条"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        // 翻页错误内联显示在列表下方，不替换已加载的消费记录
        state.consumptionError?.let { error ->
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.ERROR,
                filled = false,
                radius = 20.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onLoadMore,
                        shape = CircleShape,
                    ) {
                        Text("重试", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** 错误卡：错误文案 + 重试（余额失败与本月消费首页失败共用） */
@Composable
internal fun YKTErrorCard(message: String, onRetry: () -> Unit) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.ERROR,
        filled = false,
        radius = 28.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.FLOWER,
                size = 40.dp,
                tone = ExpressiveTone.ERROR,
                filled = true,
                icon = Icons.Rounded.ErrorOutline,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            FilledTonalButton(
                onClick = onRetry,
                shape = CircleShape,
            ) {
                Text("重试", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
