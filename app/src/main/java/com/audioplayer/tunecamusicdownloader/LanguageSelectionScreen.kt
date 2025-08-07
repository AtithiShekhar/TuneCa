package com.audioplayer.tunecamusicdownloader

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

private val auth by lazy { FirebaseAuth.getInstance() }
private val database by lazy { FirebaseDatabase.getInstance().reference }
@Composable
fun LanguageSelectionScreen(onLanguagesSelected: (List<String>) -> Unit) {
    val context = LocalContext.current
    var selectedLanguages by remember { mutableStateOf(setOf<String>()) }
    var isLoading by remember { mutableStateOf(false) }
    val languageOptions = remember {
        listOf("Hindi", "English", "Punjabi", "Tamil", "Telugu", "Marathi", "Bengali", "Gujarati", "Kannada", "Malayalam", "Urdu", "Bhojpuri")
    }

    // Refined color scheme
    val backgroundColor = Color(0xFFFAFAFA)
    val primaryColor = Color(0xFF1976D2)
    val primaryVariant = Color(0xFF1565C0)
    val secondaryColor = Color(0xFF616161)
    val surfaceColor = Color.White
    val onSurfaceColor = Color(0xFF1A1A1A)
    val onPrimaryColor = Color.White
    val dividerColor = Color(0xFFE0E0E0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.08f),
                        backgroundColor
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Section
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))

                // Icon Container
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    primaryColor,
                                    primaryVariant
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Language,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = onPrimaryColor
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Choose Your Languages",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurfaceColor,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Select the languages you prefer for your music experience. You can always change this later.",
                    fontSize = 15.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(32.dp))
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = surfaceColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        "Preferred Languages",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurfaceColor
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Select at least one language to continue",
                        fontSize = 13.sp,
                        color = secondaryColor
                    )
                    Spacer(Modifier.height(20.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(2.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(languageOptions) { language ->
                            val selected = selectedLanguages.contains(language)
                            FilterChip(
                                onClick = {
                                    selectedLanguages = if (selected) {
                                        selectedLanguages - language
                                    } else {
                                        selectedLanguages + language
                                    }
                                },
                                label = {
                                    Text(
                                        language,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                selected = selected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = primaryColor,
                                    selectedLabelColor = onPrimaryColor,
                                    containerColor = backgroundColor,
                                    labelColor = onSurfaceColor
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) primaryColor else dividerColor
                                ),
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = onPrimaryColor
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (selectedLanguages.isNotEmpty()) {
                    Text(
                        text = "${selectedLanguages.size} language${if (selectedLanguages.size > 1) "s" else ""} selected",
                        fontSize = 13.sp,
                        color = primaryColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(16.dp))
                }

                Button(
                    onClick = {
                        if (selectedLanguages.isEmpty()) {
                            Toast.makeText(context, "Please select at least one language", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        auth.currentUser?.uid?.let { userId ->
                            isLoading = true
                            val updates = mapOf(
                                "preferredLanguages" to selectedLanguages.toList(),
                                "languagesConfigured" to true,
                                "lastActive" to System.currentTimeMillis()
                            )
                            database.child("users").child(userId).updateChildren(updates)
                                .addOnSuccessListener {
                                    isLoading = false
                                    Toast.makeText(context, "Languages saved successfully!", Toast.LENGTH_SHORT).show()
                                    onLanguagesSelected(selectedLanguages.toList())
                                }
                                .addOnFailureListener {
                                    isLoading = false
                                    Toast.makeText(context, "Failed to save languages", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !isLoading && selectedLanguages.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        disabledContainerColor = secondaryColor.copy(alpha = 0.3f)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = onPrimaryColor,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = onPrimaryColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Continue",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = onPrimaryColor
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                TextButton(
                    onClick = {
                        auth.currentUser?.uid?.let { userId ->
                            isLoading = true
                            val updates = mapOf(
                                "preferredLanguages" to listOf("English"),
                                "languagesConfigured" to true,
                                "lastActive" to System.currentTimeMillis()
                            )
                            database.child("users").child(userId).updateChildren(updates)
                                .addOnSuccessListener {
                                    isLoading = false
                                    Toast.makeText(context, "Skipped language selection", Toast.LENGTH_SHORT).show()
                                    onLanguagesSelected(listOf("English"))
                                }
                                .addOnFailureListener {
                                    isLoading = false
                                    Toast.makeText(context, "Failed to skip language selection", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    enabled = !isLoading
                ) {
                    Text(
                        "Skip for now",
                        color = secondaryColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Loading Overlay
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = surfaceColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = primaryColor,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Saving your preferences...",
                            color = onSurfaceColor,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}