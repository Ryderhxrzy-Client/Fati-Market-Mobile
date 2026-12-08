package com.fati_market.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fati_market.ui.components.PrimaryButton
import com.fati_market.ui.components.SoftDivider
import com.fati_market.ui.theme.Spacing

private data class TermsSection(
    val heading: String,
    val intro: String? = null,
    val bullets: List<String> = emptyList(),
)

private val TERMS_SECTIONS = listOf(
    TermsSection(
        heading = "1. About Fati-Market",
        intro = "Fati-Market is a mobile application where used school supplies are listed, reserved, and sold. Ofelia's Store acts as the intermediary. Items are inspected, valued, and handed over at the store, and the store administrator manages listings, reservations, and transactions. The app is a capstone project of students of Our Lady of Fatima University – Antipolo Campus.",
    ),
    TermsSection(
        heading = "2. Accounts",
        bullets = listOf(
            "You may sign in with a Gmail account through Google Sign-In, or register with another email address through a One-Time Password (OTP).",
            "Signing in confirms that you own the email address. It does not confirm that you are a student or employee of the university.",
            "Give accurate information, keep your account secure, and do not share your account or OTP. You are responsible for activity under your account.",
            "If you are under 18, you need the permission of a parent or guardian to use the app.",
        ),
    ),
    TermsSection(
        heading = "3. Listing Items (Sellers)",
        bullets = listOf(
            "Items you upload stay private until Ofelia's Store inspects them. The store may approve or reject any item and assigns its point value.",
            "You must own the item and describe it truthfully, including its condition, with real photos.",
            "Prohibited items include illegal, stolen, counterfeit, hazardous, or non-school items that the store does not accept.",
            "Items are handed to the store through coordination with the administrator in the in-app chat.",
        ),
    ),
    TermsSection(
        heading = "4. Reservations, Down Payment, and Pick-up (Buyers)",
        bullets = listOf(
            "A 50% down payment is required to reserve an item, to prevent bogus reservations. The item is reserved once the down payment is paid, and you will receive a QR/pick-up code to show at the store.",
            "You choose a pick-up date from the days the store is open (8:00 AM to 6:00 PM). Pick-up is scheduled from the next open day, and the administrator may change the date when needed.",
            "The remaining balance is paid at the store when you collect the item. Inspection, payment, and pick-up are all done at Ofelia's Store.",
            "If the item is not picked up by the closing time of the scheduled pick-up date, the reservation is marked Overdue and the administrator decides on the next action.",
        ),
    ),
    TermsSection(
        heading = "5. Refund Policy",
        bullets = listOf(
            "The down payment is refundable only if you have a valid reason, approved by the store administrator. Examples of valid reasons are: the item is no longer available or was sold, the item is not as described, the store is closed or unable to serve you on the scheduled date, or you have an emergency and informed the administrator through the in-app chat before the cutoff time.",
            "The down payment is non-refundable if you do not pick up the item and do not inform the administrator before the cutoff (no-show or \"ghosting\"), or if you cancel because you changed your mind, unless the administrator approves otherwise.",
            "Approved refunds are returned through the original payment method within 3–5 working days. Payment processing fees, if any, are not refundable.",
            "The administrator's decision on refunds is final, subject to the process in Section 10.",
        ),
    ),
    TermsSection(
        heading = "6. Points",
        bullets = listOf(
            "One (1) point is equivalent to ₱1.00 and can be used to reduce the price of items bought through the app.",
            "Points are earned only when you complete a purchase through the app. You earn one (1) point for every ₱100.00 spent, credited once the administrator marks the order as completed.",
            "Points have no cash value and cannot be transferred.",
        ),
    ),
    TermsSection(
        heading = "7. Payments",
        intro = "Online payments are processed by a third-party payment provider. We do not store your card or e-wallet details. Cash payments are made at Ofelia's Store.",
    ),
    TermsSection(
        heading = "8. User Conduct",
        intro = "You agree not to post false or misleading listings, harass or threaten other users or the administrator, use the chat for non-transaction purposes, attempt to avoid the store's inspection and payment process, or try to hack or damage the app.",
    ),
    TermsSection(
        heading = "9. Account Suspension",
        intro = "The administrator may warn, suspend, or remove accounts for violations of these terms, including repeated no-shows, false listings, or abusive behavior.",
    ),
    TermsSection(
        heading = "10. Disputes and Concerns",
        intro = "Contact the administrator first through the in-app chat. Your concern will be reviewed and answered as soon as possible.",
    ),
    TermsSection(
        heading = "11. Privacy and Your Data",
        intro = "We collect your name, email address, profile information, item photos and details, chat messages, and transaction records to run the app, as stated in the Data Privacy Act of 2012 (Republic Act No. 10173).",
        bullets = listOf(
            "Your data is seen only by the store administrator and the researchers, and shared with the payment provider as needed for payments.",
            "It is kept secure and used only for operating the app and for academic research of this study. Reports will not identify you.",
            "You may ask to view, correct, or delete your data by contacting Mrs. Ofelia.",
        ),
    ),
    TermsSection(
        heading = "12. Limitation of Responsibility",
        intro = "The app is provided \"as is\" as part of a research study. To the extent allowed by law, the developers and the university are not responsible for losses caused by other users' misconduct, interruptions in internet or payment services, or errors in the information users provide.",
    ),
    TermsSection(
        heading = "13. Changes to These Terms",
        intro = "We may update these terms. We will show a notice in the app, and continued use means you accept the updated terms.",
    ),
)

@Composable
internal fun TermsAndConditionsDialog(
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = Spacing.screen, vertical = Spacing.lg),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Gavel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Terms and Conditions",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                SoftDivider()

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Text(
                        text = "Please read these Terms and Conditions before you create an account. By checking the box below and signing up, you agree to follow them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    TERMS_SECTIONS.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(
                                text = section.heading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            section.intro?.let { paragraph ->
                                Text(
                                    text = paragraph,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            section.bullets.forEach { bullet ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = bullet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(Spacing.sm))
                }

                SoftDivider()

                // Footer actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Close")
                    }
                    PrimaryButton(
                        text = "I Agree",
                        compact = true,
                        modifier = Modifier.weight(1.5f),
                        onClick = onAccept,
                    )
                }
            }
        }
    }
}
