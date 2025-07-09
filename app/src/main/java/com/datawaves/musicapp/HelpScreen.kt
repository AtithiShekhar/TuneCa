package com.datawaves.musicapp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

data class FAQItem(
    val question: String,
    val answer: String
)

data class ContactInfo(
    val icon: ImageVector,
    val label: String,
    val value: String,
    val color: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onNavigateBack: () -> Unit
) {
    val faqItems = listOf(
        FAQItem(
            question = "How do I get started with the app?",
            answer = "To get started, simply download the app from the app store, create an account, and follow the onboarding process. You'll be guided through the main features and can start using the app immediately."
        ),
        FAQItem(
            question = "Is my data secure?",
            answer = "Yes, your data is completely secure. We use industry-standard encryption to protect your information and never share your personal data with third parties without your explicit consent."
        ),
        FAQItem(
            question = "Can I use the app offline?",
            answer = "Yes, many features of the app work offline. Your data will sync automatically when you reconnect to the internet. However, some features that require real-time data may not be available offline."
        ),
        FAQItem(
            question = "How do I reset my password?",
            answer = "To reset your password, go to the login screen and tap 'Forgot Password'. Enter your email address and we'll send you instructions to reset your password. Follow the link in the email to create a new password."
        ),
        FAQItem(
            question = "How can I export my data?",
            answer = "You can export your data by going to Settings > Data Management > Export Data. Choose your preferred format (CSV, JSON, or PDF) and your data will be prepared for download."
        ),
        FAQItem(
            question = "What payment methods do you accept?",
            answer = "We accept all major credit cards (Visa, MasterCard, American Express), PayPal, and digital wallets like Apple Pay and Google Pay. All transactions are processed securely."
        ),
        FAQItem(
            question = "How do I cancel my subscription?",
            answer = "To cancel your subscription, go to Settings > Subscription > Manage Subscription. You can cancel anytime and your subscription will remain active until the end of your current billing period."
        )
    )

    val contactInfo = listOf(
        ContactInfo(
            icon = Icons.Default.Person,
            label = "Developer",
            value = "Atithi Shekhar",
            color = Color(0xFF4CAF50)
        ),
        ContactInfo(
            icon = Icons.Default.Email,
            label = "Email",
            value = "datawaves@gmail.com",
            color = Color(0xFF2196F3)
        ),
        ContactInfo(
            icon = Icons.Default.Phone,
            label = "Phone",
            value = "+91 9696805245",
            color = Color(0xFFFF9800)
        )
    )

    var expandedItems by remember { mutableStateOf(setOf<Int>()) }
    var showContactDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2D2D2D))
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Help Center",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color(0xFF2D2D2D)
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF404040)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "FAQ",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = { showContactDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF404040)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Contact Us",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            items(faqItems.size) { index ->
                val item = faqItems[index]
                val isExpanded = expandedItems.contains(index)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            expandedItems = if (isExpanded) {
                                expandedItems - index
                            } else {
                                expandedItems + index
                            }
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF404040)
                    ),
                    shape = RoundedCornerShape(0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.question,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )

                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = Color.White
                            )
                        }
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = Color(0xFF606060)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = item.answer,
                                    color = Color(0xFFB0B0B0),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }
                }
            }
        }
        if (showContactDialog) {
            ContactDialog(
                contactInfo = contactInfo,
                onDismiss = { showContactDialog = false },
                title = "Contact Us",
                subtitle = "Get in touch with us"
            )
        }
    }
}

@Composable
fun ContactDialog(
    contactInfo: List<ContactInfo>,
    onDismiss: () -> Unit,
    title: String = "Contact DataWaves",
    subtitle: String = "Get in touch with us"
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF2D2D2D)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                Color(0xFF404040),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = Color(0xFFB0B0B0),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))

                contactInfo.forEach { contact ->
                    ContactInfoCard(
                        contactInfo = contact,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "We would love to hear from you",
                    fontSize = 12.sp,
                    color = Color(0xFF888888),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Light
                ) } } } }
@Composable
fun ContactInfoCard(
    contactInfo: ContactInfo,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable { }
            .border(
                width = 1.dp,
                color = contactInfo.color.copy(alpha = 0.3f),
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF404040)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        contactInfo.color.copy(alpha = 0.2f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = contactInfo.icon,
                    contentDescription = contactInfo.label,
                    tint = contactInfo.color,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = contactInfo.label,
                    fontSize = 12.sp,
                    color = Color(0xFFB0B0B0),
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = contactInfo.value,
                    fontSize = 16.sp,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                ) } } } }