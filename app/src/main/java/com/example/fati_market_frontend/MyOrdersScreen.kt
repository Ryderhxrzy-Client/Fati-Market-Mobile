package com.fati_market

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fati_market.ui.components.*
import com.fati_market.ui.theme.LocalMarketAccents
import com.fati_market.ui.theme.PriceStyleLarge
import com.fati_market.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The buyer's order history.
 *
 * Doubles as their receipt drawer: every order opens a receipt they can read
 * on screen or download as a PDF to show at the store.
 */
@Composable
internal fun MyOrdersScreen(
    onDismiss: () -> Unit,
    onOpenChat: ((itemId: Int, itemTitle: String, itemPhoto: String) -> Unit)? = null,
) {
    BackHandler(onBack = onDismiss)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            MyOrdersContent(
                topBar = { MarketPageTopBar("My Orders", onDismiss) },
                onOpenChat = onOpenChat,
            )
        }
    }
}

/**
 * The order list itself, with whatever header the host wants above it.
 *
 * Lives on the student's Orders tab, and inside [MyOrdersScreen] when a
 * notification or the drawer opens it as an overlay.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyOrdersContent(
    topBar: @Composable () -> Unit,
    onOpenChat: ((itemId: Int, itemTitle: String, itemPhoto: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("fatimarket_prefs", 0) }
    val token = remember { prefs.getString("auth_token", "") ?: "" }
    val currentUserId = remember { prefs.getInt("user_id", 0) }
    val scope = rememberCoroutineScope()

    var orders by remember { mutableStateOf<List<MarketTransaction>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var openReceiptFor by remember { mutableStateOf<MarketTransaction?>(null) }
    var payingFor by remember { mutableStateOf<MarketTransaction?>(null) }
    var changingPaymentFor by remember { mutableStateOf<MarketTransaction?>(null) }
    var reviewingFor by remember { mutableStateOf<MarketTransaction?>(null) }
    var selectedTab by remember { mutableStateOf(OrderFilter.All) }

    LaunchedEffect(refreshKey) {
        // A pull already shows its own spinner, so do not also blank the list
        // out to skeletons underneath it.
        if (!refreshing) loading = true
        when (val result = withContext(Dispatchers.IO) { MarketplaceApi.fetchMyTransactions(token) }) {
            is MarketplaceApi.Result.Ok -> {
                // Orders where this user is the buyer; the same endpoint also
                // returns rows where they were the seller. If the payload
                // carries no buyer id, show everything rather than silently
                // filtering the list down to nothing.
                orders = result.value.filter {
                    it.buyerId == 0 || currentUserId == 0 || it.buyerId == currentUserId
                }
                error = null
            }
            is MarketplaceApi.Result.Failure -> error = result.message
        }
        loading = false
        refreshing = false
    }

    openReceiptFor?.let { order ->
        ReceiptDialog(
            transactionId = order.transactionId,
            token = token,
            onDismiss = { openReceiptFor = null },
        )
    }

    payingFor?.let { order ->
        PaymentProofDialog(
            transaction = order,
            token = token,
            onDismiss = { payingFor = null },
            onSubmitted = {
                payingFor = null
                refreshKey++
            },
        )
    }

    changingPaymentFor?.let { order ->
        ChangePaymentMethodDialog(
            order = order,
            token = token,
            onDismiss = { changingPaymentFor = null },
            onChanged = { updated ->
                changingPaymentFor = null
                orders = orders.map { if (it.transactionId == updated.transactionId) updated else it }
                Toast.makeText(context, "Payment method updated.", Toast.LENGTH_SHORT).show()
            },
        )
    }

    reviewingFor?.let { order ->
        WriteReviewDialog(
            order = order,
            token = token,
            onDismiss = { reviewingFor = null },
            onSubmitted = { savedReview ->
                reviewingFor = null
                orders = orders.map {
                    if (it.transactionId == order.transactionId) {
                        it.copy(review = savedReview, canReview = false)
                    } else {
                        it
                    }
                }
                Toast.makeText(context, "Thank you for your review!", Toast.LENGTH_SHORT).show()
            },
        )
    }

    Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0),
                topBar = topBar,
            ) { padding ->
                val visible = remember(orders, selectedTab) {
                    orders.filter { selectedTab.matches(it) }
                }

                Column(modifier = Modifier.padding(padding)) {

                // Tracking chips: where each order stands, at a glance.
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    items(OrderFilter.entries, key = { it.name }) { filter ->
                        val count = orders.count { filter.matches(it) }

                        ChoiceChip(
                            label = filter.label,
                            selected = selectedTab == filter,
                            onClick = { selectedTab = filter },
                            count = if (filter == OrderFilter.All) null else count,
                        )
                    }
                }

                when {
                    loading -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(Spacing.screen),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        repeat(4) {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                shape = MaterialTheme.shapes.medium,
                            )
                        }
                    }

                    error != null -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            icon = Icons.Filled.CloudOff,
                            title = "Could not load your orders",
                            message = error!!,
                            actionLabel = "Try again",
                            onAction = { refreshKey++ },
                        )
                    }

                    visible.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            icon = Icons.Filled.ReceiptLong,
                            title = if (selectedTab == OrderFilter.All) {
                                "No orders yet"
                            } else {
                                "Nothing ${selectedTab.label.lowercase()}"
                            },
                            message = if (selectedTab == OrderFilter.All) {
                                "Items you buy will appear here, along with a receipt " +
                                    "you can download."
                            } else {
                                "No orders are at this stage right now."
                            },
                        )
                    }

                    else -> PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = { refreshing = true; refreshKey++ },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(Spacing.screen),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            items(visible, key = { it.transactionId }) { order ->
                                OrderHistoryCard(
                                    order = order,
                                    onViewReceipt = { openReceiptFor = order },
                                    onOpenChat = onOpenChat?.let { fn -> { fn(order.itemId, order.itemTitle, order.itemPhoto ?: "") } },
                                    onPay = {
                                        if (order.paymentMethod == "paymongo" ||
                                            (order.paymentMethod == "cash" && order.downpaymentRequired)
                                        ) {
                                            scope.launch {
                                                val result = withContext(Dispatchers.IO) {
                                                    MarketplaceApi.createPayMongoCheckoutSession(token, order.transactionId)
                                                }
                                                if (result is MarketplaceApi.Result.Ok) {
                                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(result.value.checkoutUrl))
                                                    context.startActivity(intent)
                                                } else if (result is MarketplaceApi.Result.Failure) {
                                                    android.widget.Toast.makeText(context, result.message, android.widget.Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        } else {
                                            payingFor = order
                                        }
                                    },
                                    onChangePayment = { changingPaymentFor = order },
                                    onWriteReview = { reviewingFor = order },
                                )
                            }

                            item { Spacer(Modifier.safeAreaBottom().height(Spacing.xl)) }
                        }
                    }
                }
                }
            }
}

/**
 * The tracking stages a buyer thinks in.
 *
 * Deliberately coarser than the eight-state lifecycle: a buyer cares whether
 * they still owe money, whether someone is checking, and whether it is done.
 */
private enum class OrderFilter(val label: String) {
    All("All"),
    ToPay("To pay"),
    Pending("Pending"),
    Paid("Paid"),
    Completed("Completed"),
    Cancelled("Cancelled");

    fun matches(order: MarketTransaction): Boolean = when (this) {
        All -> true
        // Still owes money, or the proof was declined and must be redone.
        ToPay -> !order.isTerminal && order.paymentStatus == "unpaid"
        // Submitted, waiting on the admin.
        Pending -> !order.isTerminal && (order.paymentStatus == "proof_submitted" || order.paymentStatus == "partially_paid")
        // Payment settled but not yet handed over.
        Paid -> !order.isTerminal && order.paymentStatus == "verified"
        Completed -> order.status == "completed"
        Cancelled -> order.status == "cancelled" || order.status == "rejected"
    }
}

/** One row in the history. */
@Composable
private fun OrderHistoryCard(
    order: MarketTransaction,
    onViewReceipt: () -> Unit,
    onPay: () -> Unit,
    onChangePayment: () -> Unit,
    onWriteReview: () -> Unit,
    onOpenChat: (() -> Unit)? = null,
) {
    val accents = LocalMarketAccents.current

    val hasReceipt = order.paymentStatus == "verified" || order.paymentStatus == "partially_paid"

    MarketCard(onClick = if (hasReceipt) onViewReceipt else null) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (order.itemPhoto != null) {
                AsyncImage(
                    model = order.itemPhoto,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(MaterialTheme.shapes.small),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(order.itemTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    order.receiptNo.ifBlank { "Order #${order.transactionId}" } +
                        (Dates.short(order.createdAt)?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TransactionStatusPill(order.status, paymentMethod = order.paymentMethod)
            }

            Column(horizontalAlignment = Alignment.End) {
                PriceTag(Money.format(order.amountDue), size = PriceSize.Small)
                if (order.pointsUsed > 0) {
                    Text(
                        "-${order.pointsUsed} pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.reward,
                    )
                }
            }
        }

        // The reward only lands once Admin completes the order, so say which.
        if (order.rewardPointsToCredit > 0) {
            Text(
                if (order.rewardPointsCredited) {
                    "You earned ${order.rewardPointsToCredit} point(s) from this order."
                } else {
                    "You will earn ${order.rewardPointsToCredit} point(s) once this is completed."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SoftDivider()

        if (order.status == "overdue") {
            InfoBanner(
                title = "Reservation Overdue",
                text = "Your scheduled pick-up date has passed. Please visit the store or contact admin to reschedule.",
                tone = StatusTone.Danger,
                icon = Icons.Filled.EventBusy,
            )
        }

        // How it is being paid, and where that payment stands. A buyer
        // scanning this list wants both without opening anything.
        MarketPanel {
            SummaryRow(
                label = "Payment method",
                value = when (order.paymentMethod) {
                    "paymongo" -> "PayMongo (GCash)"
                    "gcash" -> "GCash"
                    "points_full" -> "Paid with points"
                    else -> if (order.downpaymentRequired) {
                        "50% PayMongo + 50% cash at pickup"
                    } else {
                        "Cash at store"
                    }
                },
            )
            SummaryRow(
                label = "Payment status",
                // One wording for the whole app: the same helper the order
                // card's pill uses, so this row and that pill can never
                // disagree about one order.
                value = paymentStateLabel(
                    paymentStatus = order.paymentStatus,
                    paymentMethod = order.paymentMethod,
                    orderStatus = order.status,
                    isFullPointsCheckout = order.isFullPointsCheckout,
                ),
                valueColor = when {
                    order.paymentStatus == "verified" -> accents.success
                    order.paymentStatus == "partially_paid" -> accents.info
                    order.paymentStatus == "rejected" -> MaterialTheme.colorScheme.error
                    isApprovedCashPickup(order.paymentStatus, order.paymentMethod, order.status) ->
                        accents.info
                    order.paymentStatus == "unpaid" -> accents.warning
                    else -> null
                },
            )
            if (order.paymentMethod == "cash" && order.paymentStatus == "partially_paid") {
                SummaryRow(
                    label = "Amount paid",
                    value = order.downpaymentAmountFormatted.ifBlank {
                        Money.format(order.downpaymentAmount)
                    },
                    valueColor = accents.success,
                    emphasized = true,
                )
                SummaryRow(
                    label = "Remaining balance",
                    value = order.remainingBalanceFormatted.ifBlank {
                        Money.format(order.remainingBalance)
                    },
                )
            }
            (order.pickupDateFormatted ?: order.pickupDate)?.let { sched ->
                SummaryRow(
                    label = "Pick-up schedule",
                    value = sched,
                    valueColor = if (order.status == "overdue") MaterialTheme.colorScheme.error else null,
                )
            }
        }

        // The backend reserves the item the moment a checkout is created.
        // It is held until 6:00 PM during store hours of the scheduled pickup date.
        // If it passes 6:00 PM, it becomes overdue and admin handles relisting/extension/sale.
        if (!order.isTerminal && order.status != "overdue" && order.reservedUntil != null) {
            val remaining = Dates.timeUntil(order.reservedUntil)

            if (remaining != null) {
                InfoBanner(
                    title = "Reserved for you",
                    text = "No one else can buy this item. Held until " +
                        (Dates.short(order.reservedUntil) ?: "-") +
                        " · $remaining left",
                    tone = if (order.paymentStatus == "unpaid") StatusTone.Warning else StatusTone.Success,
                    icon = Icons.Filled.Lock,
                )
            }
        }

        val stillOwes = order.paymentStatus == "unpaid" && !order.isTerminal

        // A cash order that Admin has approved needs no action in the app: the
        // buyer walks in with their pickup code and pays there. Saying anything
        // else here sent them looking for a payment screen that cannot exist.
        val approvedCashPickup = order.paymentMethod == "cash" &&
            (order.status == "reserved" || order.status == "ready_for_pickup")

        val partiallyPaidCash = order.paymentMethod == "cash" &&
            order.paymentStatus == "partially_paid"

        if (partiallyPaidCash) {
            InfoBanner(
                title = "Partially paid",
                text = "You paid ${order.downpaymentAmountFormatted.ifBlank { Money.format(order.downpaymentAmount) }}. " +
                    "Pay the remaining ${order.remainingBalanceFormatted.ifBlank { Money.format(order.remainingBalance) }} in cash when you collect the item.",
                tone = StatusTone.Info,
                icon = Icons.Filled.Payments,
            )
        } else if (stillOwes && approvedCashPickup) {
            InfoBanner(
                title = "Approved - pay at the store",
                text = "Show your pickup code when you collect the item and hand over " +
                    Money.format(order.remainingBalance) + " in cash. It is marked paid then.",
                tone = StatusTone.Info,
                icon = StoreLogoIcon,
            )
        } else if (stillOwes) {
            PrimaryButton(
                text = if (order.paymentMethod == "gcash") "Payment details" else "Continue payment",
                onClick = onPay,
                modifier = Modifier.fillMaxWidth(),
                icon = GcashLogoIcon,
            )

            // Nothing paid or approved yet, so the buyer can still switch
            // between cash and GCash - the same choice the checkout offered.
            if (order.canChangePaymentMethod) {
                SecondaryButton(
                    text = "Change payment method",
                    onClick = onChangePayment,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.SwapHoriz,
                )
            }
        }

        if (order.refundStatus != null) {
            val isCompleted = order.isRefundCompleted
            val isFailed = order.isRefundFailed
            val refundAmt = order.refundAmountFormatted ?: Money.format(order.amountDue)
            val tone = when {
                isCompleted -> StatusTone.Success
                isFailed -> StatusTone.Danger
                else -> StatusTone.Info
            }
            val title = when {
                isCompleted -> "Refund Completed ($refundAmt)"
                isFailed -> "Refund Issue ($refundAmt)"
                else -> "Refund Processing ($refundAmt)"
            }
            val text = when {
                isCompleted -> {
                    "Refund completed" +
                        (order.refundReference?.let { " (Ref: $it)" } ?: "") +
                        (order.refundedAt?.let { " on $it" } ?: "") +
                        ". The amount of $refundAmt has been successfully refunded to your account."
                }
                isFailed -> {
                    "Your refund could not be completed automatically. Please message the store admin in chat for assistance."
                }
                else -> {
                    "Your refund of $refundAmt is currently being processed via ${order.paymentMethod.uppercase()} (typically takes 3–5 business days). If you have not received it after this period, please message the store admin in chat."
                }
            }
            val icon = when {
                isCompleted -> Icons.Filled.CheckCircle
                isFailed -> Icons.Filled.ErrorOutline
                else -> Icons.Filled.HourglassTop
            }

            InfoBanner(
                title = title,
                text = text,
                tone = tone,
                icon = icon,
            )
        } else if (order.paymentStatus == "rejected") {
            InfoBanner(
                title = "Payment declined",
                text = order.cancelReason ?: "The admin declined this payment.",
                tone = StatusTone.Danger,
                icon = Icons.Filled.ErrorOutline,
            )
        } else if (order.status == "cancelled" && order.cancelReason != null) {
            InfoBanner(
                title = "Order Cancelled",
                text = order.cancelReason,
                tone = StatusTone.Danger,
                icon = Icons.Filled.Cancel,
            )
        }

        // A receipt for money that has not changed hands would be a false
        // record, so it only appears once the admin has verified the payment.
        if (order.paymentStatus == "verified") {
            SecondaryButton(
                text = "View receipt",
                onClick = onViewReceipt,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.ReceiptLong,
            )
        }

        // Shopee-style review & rating once the transaction is completed.
        if (order.status == "completed") {
            if (order.review != null) {
                OrderReviewCard(
                    review = order.review,
                    label = "Your review",
                )
            } else {
                PrimaryButton(
                    text = "Rate & review",
                    onClick = onWriteReview,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.RateReview,
                )
            }
        }

        // Proof the item actually changed hands: the photograph Ofelia takes at
        // the counter. The buyer's copy of it, so they can see who collected
        // their order - and have something to point at if it was not them.
        order.handoverPhoto?.let { photo ->
            var viewing by remember(photo) { mutableStateOf(false) }

            val caption = "Photographed at the counter when the item was handed over" +
                (Dates.short(order.completedAt)?.let { " · $it" } ?: "")

            if (viewing) {
                OrderPhotoViewer(
                    title = "Handover proof",
                    imageUrl = photo,
                    caption = caption,
                    onDismiss = { viewing = false },
                )
            }

            SoftDivider()

            Overline("Handover proof")

            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AsyncImage(
                model = photo,
                contentDescription = "Handover proof",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable { viewing = true },
            )

            Text(
                "Tap to enlarge",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        // The walk-in code. Shown for any open order: Ofelia scans it at the
        // counter to pull this order up, take the handover photo, and
        // complete it - and for a cash order, to take the payment first.
        PickupQrButton(order = order, modifier = Modifier.fillMaxWidth())

        if (onOpenChat != null) {
            SecondaryButton(
                text = "Chat with store",
                onClick = onOpenChat,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Chat,
            )
        }
    }
}

/**
 * Switch an unpaid order between cash and GCash.
 *
 * The same options the checkout offers, drawn by the same composable. The
 * server decides whether the order can still change, and its refusal is shown
 * as-is.
 */
@Composable
private fun ChangePaymentMethodDialog(
    order: MarketTransaction,
    token: String,
    onDismiss: () -> Unit,
    onChanged: (MarketTransaction) -> Unit,
) {
    val scope = rememberCoroutineScope()

    var method by remember { mutableStateOf(order.paymentMethod) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Change payment method") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "Amount due: " + Money.format(order.amountDue),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                PaymentMethodOptions(
                    selected = method,
                    onSelect = {
                        method = it
                        error = null
                    },
                )

                error?.let {
                    InfoBanner(text = it, tone = StatusTone.Danger, icon = Icons.Filled.ErrorOutline)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && method != order.paymentMethod,
                onClick = {
                    scope.launch {
                        saving = true
                        error = null

                        when (val result = withContext(Dispatchers.IO) {
                            MarketplaceApi.changePaymentMethod(token, order.transactionId, method)
                        }) {
                            is MarketplaceApi.Result.Ok -> onChanged(result.value)
                            is MarketplaceApi.Result.Failure -> error = result.message
                        }

                        saving = false
                    }
                },
            ) {
                Text(if (saving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        },
    )
}

/**
 * The receipt itself, with a download.
 *
 * Fetched fresh rather than built from the list row, so what is shown - and
 * what gets exported - is the server's record, not a local approximation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReceiptDialog(
    transactionId: Int,
    token: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accents = LocalMarketAccents.current

    var receipt by remember { mutableStateOf<Receipt?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(transactionId) {
        loading = true
        when (val result = withContext(Dispatchers.IO) {
            MarketplaceApi.fetchReceipt(token, transactionId)
        }) {
            is MarketplaceApi.Result.Ok -> { receipt = result.value; error = null }
            is MarketplaceApi.Result.Failure -> error = result.message
        }
        loading = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                MarketPageTopBar(
                    title = "Receipt",
                    onBack = onDismiss,
                    navigationIcon = Icons.Filled.Close,
                    navigationContentDescription = "Close",
                )

                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }

                    error != null || receipt == null -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            icon = Icons.Filled.ErrorOutline,
                            title = "Receipt unavailable",
                            message = error ?: "This order has no receipt yet.",
                        )
                    }

                    else -> {
                        val r = receipt!!

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(Spacing.screen),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            if (r.paymentStatus == "partially_paid") {
                                InfoBanner(
                                    title = "Partial payment receipt",
                                    text = "The PayMongo downpayment is paid. The remaining " +
                                        "${Money.format(r.remainingBalance)} is still unpaid and is due in cash at pickup.",
                                    tone = StatusTone.Info,
                                    icon = Icons.Filled.Payments,
                                )
                            } else if (!r.isOfficial) {
                                InfoBanner(
                                    title = "Provisional receipt",
                                    text = "The admin has not verified this payment yet. " +
                                        "It becomes official once they do.",
                                    tone = StatusTone.Warning,
                                    icon = Icons.Filled.HourglassTop,
                                )
                            }

                            MarketCard(contentPadding = PaddingValues(Spacing.xl)) {
                                // -- Header --------------------------------
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                                ) {
                                    Text(r.storeName, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        when {
                                            r.paymentStatus == "partially_paid" -> "Partial Payment Receipt"
                                            r.isOfficial -> "Official Receipt"
                                            else -> "Provisional Receipt"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(Spacing.xs))
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                        Text(
                                            r.receiptNo,
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(
                                                horizontal = Spacing.md,
                                                vertical = Spacing.xs,
                                            ),
                                        )
                                    }
                                }

                                Spacer(Modifier.height(Spacing.sm))
                                SoftDivider()

                                // -- Who / when ----------------------------
                                Overline("Buyer (Issued to)")
                                Text(
                                    r.buyerName.ifBlank { r.buyerEmail },
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                if (r.buyerName.isNotBlank() && r.buyerEmail.isNotBlank() && r.buyerName != r.buyerEmail) {
                                    Text(
                                        r.buyerEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Spacer(Modifier.height(Spacing.sm))

                                val sellerDisplay = r.sellerName.ifBlank { r.sellerEmail.ifBlank { r.storeName } }
                                Overline("Seller (Original owner)")
                                Text(
                                    sellerDisplay,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                if (r.sellerEmail.isNotBlank() && r.sellerEmail != sellerDisplay) {
                                    Text(
                                        r.sellerEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    "Facilitated via ${r.storeName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Dates.full(r.issuedAt)?.let {
                                    Spacer(Modifier.height(Spacing.xs))
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                SoftDivider()

                                // -- Item ----------------------------------
                                Overline("Item")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                                ) {
                                    r.itemPhoto?.let { photo ->
                                        AsyncImage(
                                            model = photo,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(MaterialTheme.shapes.small),
                                        )
                                    }
                                    Text(r.itemTitle, style = MaterialTheme.typography.titleMedium)
                                }

                                SoftDivider()

                                // -- Money ---------------------------------
                                SummaryRow("Item price", Money.format(r.subtotal))
                                SummaryRow("Points used", "${r.pointsUsed}")
                                SummaryRow(
                                    label = "Points discount",
                                    value = "-" + Money.format(r.pointsDiscountAmount),
                                    valueColor = accents.reward,
                                )

                                SoftDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("AMOUNT PAID", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        Money.format(r.amountPaid),
                                        style = PriceStyleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                if (r.paymentStatus == "partially_paid") {
                                    SummaryRow(
                                        label = "Remaining balance",
                                        value = Money.format(r.remainingBalance),
                                        emphasized = true,
                                    )
                                    SummaryRow(
                                        label = "Remaining status",
                                        value = "Unpaid",
                                        valueColor = MaterialTheme.colorScheme.error,
                                        emphasized = true,
                                    )
                                }

                                SoftDivider()

                                SummaryRow("Payment method", r.paymentMethodLabel)
                                r.paymentReference?.let { SummaryRow("PayMongo reference", it) }
                                (r.pickupDateFormatted ?: r.pickupDate)?.let { sched ->
                                    SummaryRow("Pick-up schedule", sched)
                                }
                                if (r.rewardPointsEarned > 0) {
                                    SummaryRow(
                                        label = "Reward points earned",
                                        value = "+${r.rewardPointsEarned}",
                                        valueColor = accents.reward,
                                    )
                                }

                                Spacer(Modifier.height(Spacing.xs))
                                Text(
                                    "Keep this receipt as your proof of transaction.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            // -- Download --------------------------------------
                            // Inside the page, so it scrolls with the receipt
                            // instead of hanging over the gesture bar.
                            PrimaryButton(
                            text = "Download receipt (PDF)",
                            icon = Icons.Filled.Download,
                            loading = saving,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    saving = true
                                    val result = withContext(Dispatchers.IO) {
                                        ReceiptPdf.save(context, r)
                                    }
                                    saving = false

                                    when (result) {
                                        is ReceiptPdf.Result.Saved -> {
                                            Toast.makeText(
                                                context,
                                                "Saved to Downloads: ${result.displayName}",
                                                Toast.LENGTH_LONG,
                                            ).show()

                                            context.startActivity(
                                                Intent.createChooser(
                                                    ReceiptPdf.shareIntent(result.uri),
                                                    "Share receipt",
                                                )
                                            )
                                        }

                                        is ReceiptPdf.Result.Failed -> Toast.makeText(
                                            context,
                                            result.message,
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                }
                            },
                            )

                            SafeAreaBottomSpacer()
                        }
                    }
                }
            }
        }
    }
}
