package com.fati_market

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fati_market.ui.components.*
import com.fati_market.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val StarGold = Color(0xFFF59E0B)
private val StarInactive = Color(0xFF9CA3AF)

private val QUICK_REVIEW_TAGS = listOf(
    "Great condition",
    "Smooth pickup at Ofelia's Store",
    "Worth the price",
    "Accurate description",
    "Friendly service",
)

internal fun ratingLabel(rating: Int): String = when (rating) {
    1 -> "Poor"
    2 -> "Fair"
    3 -> "Good"
    4 -> "Very Good"
    else -> "Excellent"
}

/** Read-only row of 5 stars. */
@Composable
internal fun RatingStarsRow(
    rating: Int,
    starSize: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 1..5) {
            Icon(
                imageVector = if (i <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                tint = if (i <= rating) StarGold else StarInactive,
                modifier = Modifier.size(starSize),
            )
        }
    }
}

/**
 * Compact display of a buyer's submitted review, shown on completed order cards
 * in both My Orders and Admin Transactions.
 */
@Composable
internal fun OrderReviewCard(
    review: TransactionReview,
    label: String = "Your review",
    modifier: Modifier = Modifier,
) {
    MarketPanel(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Overline(label)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                RatingStarsRow(rating = review.rating, starSize = 15.dp)
                Text(
                    text = "${review.rating}.0",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = StarGold,
                )
            }
        }
        if (!review.comment.isNullOrBlank()) {
            Text(
                text = review.comment,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Dates.short(review.createdAt)?.let { date ->
            Text(
                text = "Reviewed on $date",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Shopee-style modal allowing a buyer to rate (1-5 stars) and comment on a
 * completed transaction.
 */
@Composable
internal fun WriteReviewDialog(
    order: MarketTransaction,
    token: String,
    onDismiss: () -> Unit,
    onSubmitted: (TransactionReview) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen, vertical = Spacing.lg),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Icon(
                            Icons.Filled.RateReview,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Rate & Review",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(onClick = { if (!submitting) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                // Item header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    order.itemPhoto?.let { photo ->
                        AsyncImage(
                            model = photo,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MaterialTheme.shapes.extraSmall),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.itemTitle,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = order.receiptNo.ifBlank { "Order #${order.transactionId}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Interactive star picker
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(
                        text = "How was your purchase experience?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (star in 1..5) {
                            IconButton(
                                onClick = { rating = star },
                                enabled = !submitting,
                            ) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "$star star",
                                    tint = if (star <= rating) StarGold else StarInactive,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${rating}/5 · ${ratingLabel(rating)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StarGold,
                    )
                }

                // Quick tags (Shopee-style)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    items(QUICK_REVIEW_TAGS) { tag ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !submitting) {
                                    val trimmed = comment.trim().trimEnd(',').trimEnd()
                                    val next = if (trimmed.isEmpty()) tag else "$trimmed, $tag"
                                    if (next.length <= 1000) comment = next
                                },
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = Spacing.md, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Comment box
                OutlinedTextField(
                    value = comment,
                    onValueChange = { if (it.length <= 1000) comment = it; error = null },
                    label = { Text("Share your review (optional)") },
                    placeholder = { Text("Tell other buyers about the item condition and store pickup...") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                    enabled = !submitting,
                    shape = MaterialTheme.shapes.small,
                )

                error?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                PrimaryButton(
                    text = "Submit review",
                    loading = submitting,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            submitting = true
                            error = null
                            val res = withContext(Dispatchers.IO) {
                                MarketplaceApi.submitTransactionReview(
                                    token = token,
                                    transactionId = order.transactionId,
                                    rating = rating,
                                    comment = comment,
                                )
                            }
                            submitting = false
                            when (res) {
                                is MarketplaceApi.Result.Ok -> onSubmitted(res.value)
                                is MarketplaceApi.Result.Failure -> error = res.message
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * Shopee-style verified buyer reviews preview section displayed on the Item
 * Detail screen so prospective buyers can see real feedback before reserving.
 */
@Composable
internal fun BuyerReviewsSection(
    token: String,
    modifier: Modifier = Modifier,
) {
    var summary by remember { mutableStateOf<ReviewsSummary?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showAllDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val res = withContext(Dispatchers.IO) { MarketplaceApi.fetchStoreReviews(token) }
        if (res is MarketplaceApi.Result.Ok) {
            summary = res.value
        }
        loading = false
    }

    if (showAllDialog) {
        AllReviewsDialog(
            token = token,
            initialSummary = summary,
            onDismiss = { showAllDialog = false },
        )
    }

    MarketPanel(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Buyer reviews", style = MaterialTheme.typography.titleMedium)
                val s = summary
                if (s != null && s.totalReviews > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        RatingStarsRow(rating = s.averageRating.toInt().coerceIn(1, 5), starSize = 14.dp)
                        Text(
                            text = String.format(Locale.US, "%.1f/5 (%d %s)", s.averageRating, s.totalReviews, if (s.totalReviews == 1) "review" else "reviews"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (!loading) {
                    Text(
                        text = "No buyer reviews yet — be the first after your pickup!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if ((summary?.totalReviews ?: 0) > 0) {
                TextButton(onClick = { showAllDialog = true }) {
                    Text("See all")
                }
            }
        }

        when {
            loading -> Text(
                text = "Loading reviews...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            summary != null && summary!!.reviews.isNotEmpty() -> {
                summary!!.reviews.take(3).forEachIndexed { idx, review ->
                    if (idx > 0) SoftDivider()
                    ReviewFeedRow(review = review)
                }
            }
        }
    }
}

@Composable
private fun ReviewFeedRow(review: TransactionReview) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (!review.reviewerPhoto.isNullOrBlank()) {
                AsyncImage(
                    model = review.reviewerPhoto,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = review.reviewerName,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    RatingStarsRow(rating = review.rating, starSize = 13.dp)
                    Dates.short(review.createdAt)?.let { d ->
                        Text(
                            text = "· $d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (!review.comment.isNullOrBlank()) {
            Text(
                text = review.comment,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Text(
            text = "Purchased: ${review.itemTitle}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AllReviewsDialog(
    token: String,
    initialSummary: ReviewsSummary?,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    var selectedStar by remember { mutableStateOf<Int?>(null) }
    var summary by remember { mutableStateOf(initialSummary) }
    var loading by remember { mutableStateOf(initialSummary == null) }

    LaunchedEffect(selectedStar) {
        loading = true
        val res = withContext(Dispatchers.IO) {
            MarketplaceApi.fetchStoreReviews(token, ratingFilter = selectedStar)
        }
        if (res is MarketplaceApi.Result.Ok) {
            summary = res.value
        }
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Scaffold(
                topBar = { MarketPageTopBar("Buyer Reviews", onBack = onDismiss) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0),
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    // Summary banner + star filter chips
                    summary?.let { s ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.screen, vertical = Spacing.md),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.lg),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f", s.averageRating),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = StarGold,
                                    )
                                    RatingStarsRow(rating = s.averageRating.toInt().coerceIn(1, 5), starSize = 15.dp)
                                    Text(
                                        text = "${s.totalReviews} verified",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    (5 downTo 1).forEach { star ->
                                        val count = s.breakdown[star] ?: 0
                                        val frac = if (s.totalReviews > 0) count.toFloat() / s.totalReviews else 0f
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                        ) {
                                            Text("$star★", style = MaterialTheme.typography.labelSmall)
                                            LinearProgressIndicator(
                                                progress = { frac },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = StarGold,
                                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            )
                                            Text(
                                                "$count",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            item {
                                ChoiceChip(
                                    label = "All",
                                    selected = selectedStar == null,
                                    onClick = { selectedStar = null },
                                    count = s.totalReviews,
                                )
                            }
                            items((5 downTo 1).toList()) { star ->
                                ChoiceChip(
                                    label = "$star ★",
                                    selected = selectedStar == star,
                                    onClick = { selectedStar = if (selectedStar == star) null else star },
                                    count = s.breakdown[star] ?: 0,
                                )
                            }
                        }
                    }

                    when {
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        summary == null || summary!!.reviews.isEmpty() -> Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                icon = Icons.Filled.RateReview,
                                title = "No reviews found",
                                message = if (selectedStar != null) {
                                    "No $selectedStar-star reviews yet."
                                } else {
                                    "Completed orders with buyer reviews will show up here."
                                },
                            )
                        }
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(Spacing.screen),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            items(summary!!.reviews, key = { it.reviewId }) { review ->
                                MarketCard {
                                    ReviewFeedRow(review = review)
                                }
                            }
                            item { Spacer(Modifier.safeAreaBottom().height(Spacing.xl)) }
                        }
                    }
                }
            }
        }
    }
}
